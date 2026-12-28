@file:Suppress("DEPRECATION")
package com.unshoo.pixelmusic.data.kalin

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Lock-free real-time PCM audio spectrum bus fed directly from ExoPlayer's [KalinAudioSpectrumProcessor].
 *
 * Zero permissions required (no `RECORD_AUDIO` needed), works identically with local files,
 * YouTube Music, Navidrome, Jellyfin, wired headphones, and Bluetooth audio.
 *
 * When [activeConsumers] is 0 (e.g. player collapsed, visualizer disabled, or battery saver on),
 * FFT analysis is completely bypassed so CPU/battery overhead is essentially zero.
 */
object KalinAudioSpectrumBus {
    const val BAND_COUNT = 32
    private const val UPDATE_MIN_INTERVAL_NS = 30_000_000L // ~33 Hz max

    private val activeConsumers = AtomicInteger(0)

    @Volatile
    private var lastUpdateNanos: Long = 0L

    @Volatile
    var rms: Float = 0f
        private set

    @Volatile
    var bassPeak: Float = 0f
        private set

    @Volatile
    var lastFrameNanos: Long = 0L
        private set

    private val smoothedBands = FloatArray(BAND_COUNT)
    private val snapshotBands = FloatArray(BAND_COUNT)
    private val lock = Any()

    fun registerConsumer() {
        activeConsumers.incrementAndGet()
    }

    fun unregisterConsumer() {
        while (true) {
            val current = activeConsumers.get()
            if (current <= 0) return
            if (activeConsumers.compareAndSet(current, current - 1)) {
                if (current == 1) {
                    clear()
                }
                return
            }
        }
    }

    fun hasActiveConsumers(): Boolean = activeConsumers.get() > 0

    fun shouldProcessFrame(nowNanos: Long): Boolean {
        if (activeConsumers.get() <= 0) return false
        return (nowNanos - lastUpdateNanos) >= UPDATE_MIN_INTERVAL_NS
    }

    fun publishBands(rawBands: FloatArray, frameRms: Float, frameBass: Float, nowNanos: Long) {
        lastUpdateNanos = nowNanos
        lastFrameNanos = nowNanos
        synchronized(lock) {
            val count = min(rawBands.size, BAND_COUNT)
            for (i in 0 until count) {
                val target = rawBands[i].coerceIn(0f, 1f)
                val prev = smoothedBands[i]
                // Fast attack, smooth musical decay
                smoothedBands[i] = if (target > prev) {
                    prev + (target - prev) * 0.62f
                } else {
                    prev + (target - prev) * 0.24f
                }
            }
            rms = if (frameRms > rms) rms + (frameRms - rms) * 0.58f else rms + (frameRms - rms) * 0.22f
            bassPeak = if (frameBass > bassPeak) {
                bassPeak + (frameBass - bassPeak) * 0.68f
            } else {
                bassPeak + (frameBass - bassPeak) * 0.20f
            }
        }
    }

    /** Copies the latest smoothed 32-band spectrum into [out] (zero allocation). */
    fun readBandsInto(out: FloatArray): Float {
        val now = System.nanoTime()
        val stale = (now - lastFrameNanos) > 280_000_000L
        synchronized(lock) {
            val count = min(out.size, BAND_COUNT)
            if (stale) {
                for (i in 0 until count) {
                    smoothedBands[i] *= 0.86f
                    out[i] = smoothedBands[i]
                }
                rms *= 0.84f
                bassPeak *= 0.84f
            } else {
                System.arraycopy(smoothedBands, 0, out, 0, count)
            }
            return rms
        }
    }

    fun snapshotBands(): FloatArray {
        synchronized(lock) {
            System.arraycopy(smoothedBands, 0, snapshotBands, 0, BAND_COUNT)
            return snapshotBands.clone()
        }
    }

    fun clear() {
        synchronized(lock) {
            smoothedBands.fill(0f)
            rms = 0f
            bassPeak = 0f
        }
    }
}

/**
 * Transparent pass-through Media3 [AudioProcessor] that computes a real 64-point Radix-2 FFT
 * on decoded PCM audio frames and publishes 32 logarithmic frequency bands to [KalinAudioSpectrumBus].
 *
 * Audio samples are forwarded completely unmodified — zero alteration to fidelity or latency.
 */
@androidx.annotation.OptIn(UnstableApi::class)
class KalinAudioSpectrumProcessor : AudioProcessor {

    private companion object {
        const val FFT_SIZE = 64 // 32 real positive-frequency bins, ultra-fast on mid-range CPUs
        const val HALF_FFT = FFT_SIZE / 2
    }

    private var audioFormat: AudioFormat = AudioFormat.NOT_SET
    private var outputBuffer: ByteBuffer = AudioProcessor.EMPTY_BUFFER
    private var inputEnded = false

    // Pre-allocated zero-GC scratch arrays
    private val sampleRing = FloatArray(FFT_SIZE)
    private var ringWritePos = 0
    private var accumulatedSamples = 0
    private val real = FloatArray(FFT_SIZE)
    private val imag = FloatArray(FFT_SIZE)
    private val window = FloatArray(FFT_SIZE) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (FFT_SIZE - 1)))).toFloat()
    }
    private val rawBands = FloatArray(KalinAudioSpectrumBus.BAND_COUNT)

    override fun configure(inputAudioFormat: AudioFormat): AudioFormat {
        val supported = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT ||
            inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        audioFormat = if (supported && inputAudioFormat.channelCount > 0) {
            inputAudioFormat
        } else {
            AudioFormat.NOT_SET
        }
        return inputAudioFormat
    }

    override fun isActive(): Boolean = audioFormat != AudioFormat.NOT_SET

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return

        // Only analyze PCM samples when a visualizer UI is actually visible and active.
        val nowNanos = System.nanoTime()
        if (audioFormat != AudioFormat.NOT_SET && KalinAudioSpectrumBus.shouldProcessFrame(nowNanos)) {
            analyzeBuffer(inputBuffer, audioFormat, nowNanos)
        }

        // Transparent pass-through: hand off buffer bytes unmodified without re-encoding.
        val remaining = inputBuffer.remaining()
        if (outputBuffer.capacity() < remaining) {
            outputBuffer = ByteBuffer.allocateDirect(remaining).order(ByteOrder.nativeOrder())
        } else {
            outputBuffer.clear()
        }
        outputBuffer.put(inputBuffer)
        outputBuffer.flip()
    }

    private fun analyzeBuffer(buffer: ByteBuffer, format: AudioFormat, nowNanos: Long) {
        val dup = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        val channels = format.channelCount.coerceAtLeast(1)
        val isFloat = format.encoding == C.ENCODING_PCM_FLOAT
        val bytesPerSample = if (isFloat) 4 else 2
        val bytesPerFrame = channels * bytesPerSample
        val frameCount = dup.remaining() / bytesPerFrame
        if (frameCount <= 0) return

        // Stride lightly over large buffers so we capture representative energy quickly.
        val stride = (frameCount / FFT_SIZE).coerceAtLeast(1)
        var frameIdx = 0
        var sumSq = 0f
        var sampledCount = 0

        while (frameIdx < frameCount) {
            val basePos = dup.position() + frameIdx * bytesPerFrame
            if (basePos + bytesPerFrame > dup.limit()) break

            var mono = 0f
            for (ch in 0 until channels) {
                val sampleOffset = basePos + ch * bytesPerSample
                val v = if (isFloat) {
                    dup.getFloat(sampleOffset).coerceIn(-1f, 1f)
                } else {
                    dup.getShort(sampleOffset) / 32768f
                }
                mono += v
            }
            mono /= channels.toFloat()
            sampleRing[ringWritePos] = mono
            ringWritePos = (ringWritePos + 1) % FFT_SIZE
            if (accumulatedSamples < FFT_SIZE) accumulatedSamples++
            sumSq += mono * mono
            sampledCount++
            frameIdx += stride
        }

        if (accumulatedSamples < FFT_SIZE || sampledCount == 0) return

        for (i in 0 until FFT_SIZE) {
            val idx = (ringWritePos + i) % FFT_SIZE
            real[i] = sampleRing[idx] * window[i]
            imag[i] = 0f
        }

        fftInPlace(real, imag)

        // Map FFT magnitude bins onto 32 smooth perceptual bands with gentle high-frequency boost
        var bassAccum = 0f
        for (b in 0 until KalinAudioSpectrumBus.BAND_COUNT) {
            val binIdx = b.coerceIn(1, HALF_FFT - 1)
            val re = real[binIdx]
            val im = imag[binIdx]
            val mag = sqrt(re * re + im * im) / (FFT_SIZE * 0.28f)
            val trebleBoost = 1f + (b.toFloat() / KalinAudioSpectrumBus.BAND_COUNT) * 1.45f
            val normalized = (ln(1f + mag * trebleBoost * 2.6f) / 1.9f).coerceIn(0f, 1f)
            rawBands[b] = normalized
            if (b < 5) bassAccum += normalized
        }

        val frameRms = (sqrt(sumSq / sampledCount) * 2.4f).coerceIn(0f, 1f)
        val frameBass = (bassAccum / 5f).coerceIn(0f, 1f)
        KalinAudioSpectrumBus.publishBands(rawBands, frameRms, frameBass, nowNanos)
    }

    /** Iterative Radix-2 Cooley-Tukey FFT (zero allocations). */
    private fun fftInPlace(re: FloatArray, im: FloatArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = (-2.0 * PI / len)
            val wLenR = cos(ang).toFloat()
            val wLenI = sin(ang).toFloat()
            val half = len / 2
            var i = 0
            while (i < n) {
                var wr = 1f
                var wi = 0f
                for (k in 0 until half) {
                    val ur = re[i + k]
                    val ui = im[i + k]
                    val vr = re[i + k + half] * wr - im[i + k + half] * wi
                    val vi = re[i + k + half] * wi + im[i + k + half] * wr
                    re[i + k] = ur + vr
                    im[i + k] = ui + vi
                    re[i + k + half] = ur - vr
                    im[i + k + half] = ui - vi
                    val nextWr = wr * wLenR - wi * wLenI
                    wi = wr * wLenI + wi * wLenR
                    wr = nextWr
                }
                i += len
            }
            len = len shl 1
        }
    }

    override fun getOutput(): ByteBuffer {
        val pending = outputBuffer
        outputBuffer = AudioProcessor.EMPTY_BUFFER
        return pending
    }

    override fun isEnded(): Boolean = inputEnded && outputBuffer === AudioProcessor.EMPTY_BUFFER

    override fun queueEndOfStream() {
        inputEnded = true
    }

    @Deprecated("Media3 AudioProcessor now prefers flush(StreamMetadata); kept for interface compatibility")
    @Suppress("DEPRECATION")
    override fun flush() {
        outputBuffer = AudioProcessor.EMPTY_BUFFER
        inputEnded = false
        accumulatedSamples = 0
        ringWritePos = 0
        sampleRing.fill(0f)
    }

    override fun reset() {
        flush()
        audioFormat = AudioFormat.NOT_SET
    }
}
