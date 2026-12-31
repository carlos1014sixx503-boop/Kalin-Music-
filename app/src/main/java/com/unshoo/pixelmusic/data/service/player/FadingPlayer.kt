package com.unshoo.pixelmusic.data.service.player

import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import com.unshoo.pixelmusic.data.kalin.KalinFunctionalPreferences
import kotlin.math.pow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Wraps the session-facing player so play/pause (via [play], [pause], or [setPlayWhenReady]
 * from UI, lockscreen, notification, or Bluetooth controls) smoothly ramp the volume using a
 * perceptual ease curve instead of cutting the audio abruptly.
 *
 * The target volume is captured from [innerPlayer] only when no fade is active so ReplayGain /
 * loudness normalization are preserved and rapid play/pause taps never leave volume stuck low.
 */
class FadingPlayer(
    val innerPlayer: Player,
    private val scope: CoroutineScope,
    private val onSkipRequested: (() -> Unit)? = null,
    private val onPlayRequested: (() -> Unit)? = null,
) : ForwardingPlayer(innerPlayer) {

    private var fadeJob: Job? = null
    // Logical steady-state volume when no fade ramp is currently running.
    private var logicalVolume = innerPlayer.volume.coerceIn(0f, 1f)

    private fun prepareForImmediateSkip() {
        fadeJob?.cancel()
        fadeJob = null
        // Never leave the incoming skipped track stuck at 0f if a fade was interrupted.
        val restored = logicalVolume.coerceIn(0.01f, 1f)
        if (innerPlayer.volume <= 0.001f) {
            super.setVolume(restored)
        }
        onSkipRequested?.invoke()
    }

    override fun seekToNext() {
        prepareForImmediateSkip()
        super.seekToNext()
        if (playbackState == Player.STATE_IDLE || playbackState == Player.STATE_ENDED) {
            super.prepare()
        }
    }

    override fun seekToNextMediaItem() {
        prepareForImmediateSkip()
        super.seekToNextMediaItem()
        if (playbackState == Player.STATE_IDLE || playbackState == Player.STATE_ENDED) {
            super.prepare()
        }
    }

    override fun seekToPrevious() {
        prepareForImmediateSkip()
        super.seekToPrevious()
        if (playbackState == Player.STATE_IDLE || playbackState == Player.STATE_ENDED) {
            super.prepare()
        }
    }

    override fun seekToPreviousMediaItem() {
        prepareForImmediateSkip()
        super.seekToPreviousMediaItem()
        if (playbackState == Player.STATE_IDLE || playbackState == Player.STATE_ENDED) {
            super.prepare()
        }
    }

    override fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        logicalVolume = clamped
        if (fadeJob?.isActive != true) {
            super.setVolume(clamped)
        }
    }

    override fun getVolume(): Float {
        return if (fadeJob?.isActive == true) logicalVolume else super.getVolume()
    }

    override fun setPlayWhenReady(playWhenReady: Boolean) {
        if (playWhenReady) {
            if (innerPlayer.playWhenReady && fadeJob?.isActive != true) {
                super.setPlayWhenReady(true)
            } else {
                fadeInAndPlay(usePlayCall = false)
            }
        } else {
            if (!innerPlayer.playWhenReady && fadeJob?.isActive != true) {
                super.setPlayWhenReady(false)
            } else {
                fadeOutAndPause(usePauseCall = false)
            }
        }
    }

    override fun play() {
        fadeInAndPlay(usePlayCall = true)
    }

    override fun pause() {
        fadeOutAndPause(usePauseCall = true)
    }

    private fun fadeInAndPlay(usePlayCall: Boolean) {
        val wasFading = fadeJob?.isActive == true
        fadeJob?.cancel()
        fadeJob = null
        onPlayRequested?.invoke()

        val fadeEnabled = KalinFunctionalPreferences.state.value.smoothPlayPauseFade
        // Capture fresh steady-state volume only when NOT interrupting an active fade.
        if (!wasFading && innerPlayer.volume > 0.01f) {
            logicalVolume = innerPlayer.volume.coerceIn(0f, 1f)
        }
        val targetVolume = logicalVolume.coerceAtLeast(0.01f).coerceAtMost(1f)

        if (!fadeEnabled || (isPlaying && !wasFading)) {
            super.setVolume(targetVolume)
            if (usePlayCall) super.play() else super.setPlayWhenReady(true)
            return
        }

        // When waking from lockscreen to buffer a remote stream, avoid holding audio at 0f
        // until the stream is actually ready so the user hears sound right away.
        if (playbackState != Player.STATE_READY) {
            super.setVolume(targetVolume)
            if (usePlayCall) super.play() else super.setPlayWhenReady(true)
            return
        }

        val startVolume = if (wasFading) innerPlayer.volume.coerceIn(0f, targetVolume) else 0f
        super.setVolume(startVolume)
        if (usePlayCall) super.play() else super.setPlayWhenReady(true)

        val delta = (targetVolume - startVolume).coerceAtLeast(0f)
        val steps = ((FADE_IN_DURATION_MS * (delta / targetVolume).coerceIn(0.25f, 1f)) / STEP_DELAY_MS)
            .toInt()
            .coerceAtLeast(6)

        fadeJob = scope.launch(Dispatchers.Main) {
            for (i in 1..steps) {
                if (!isActive) break
                val t = i.toFloat() / steps.toFloat()
                // Perceptual ease-in curve so volume rises gently and naturally
                val eased = t.pow(1.65f)
                super.setVolume((startVolume + delta * eased).coerceIn(0f, targetVolume))
                delay(STEP_DELAY_MS)
            }
            super.setVolume(targetVolume)
            fadeJob = null
        }
    }

    private fun fadeOutAndPause(usePauseCall: Boolean) {
        val wasFading = fadeJob?.isActive == true
        fadeJob?.cancel()
        fadeJob = null

        val fadeEnabled = KalinFunctionalPreferences.state.value.smoothPlayPauseFade
        // Preserve original target volume if pausing mid-fade so next resume restores full level.
        if (!wasFading && innerPlayer.volume > 0.01f) {
            logicalVolume = innerPlayer.volume.coerceIn(0f, 1f)
        }
        val restoreVolume = logicalVolume.coerceAtLeast(0.01f).coerceAtMost(1f)

        if (!fadeEnabled || (!isPlaying && !wasFading)) {
            if (usePauseCall) super.pause() else super.setPlayWhenReady(false)
            super.setVolume(restoreVolume)
            return
        }

        val startVolume = innerPlayer.volume.coerceIn(0f, 1f)
        if (startVolume <= 0.005f) {
            if (usePauseCall) super.pause() else super.setPlayWhenReady(false)
            super.setVolume(restoreVolume)
            return
        }

        val steps = ((FADE_OUT_DURATION_MS * (startVolume / restoreVolume).coerceIn(0.25f, 1f)) / STEP_DELAY_MS)
            .toInt()
            .coerceAtLeast(6)

        fadeJob = scope.launch(Dispatchers.Main) {
            for (i in 1..steps) {
                if (!isActive) break
                val remaining = (1f - i.toFloat() / steps.toFloat()).coerceIn(0f, 1f)
                // Perceptual curve drops gracefully down to silence instead of feeling abrupt
                val eased = remaining.pow(1.75f)
                super.setVolume((startVolume * eased).coerceIn(0f, 1f))
                delay(STEP_DELAY_MS)
            }
            super.setVolume(0f)
            if (usePauseCall) super.pause() else super.setPlayWhenReady(false)
            // Restore the logical volume so the next track or resume starts at the right level.
            super.setVolume(restoreVolume)
            fadeJob = null
        }
    }

    private companion object {
        const val FADE_IN_DURATION_MS = 900L
        const val FADE_OUT_DURATION_MS = 850L
        const val STEP_DELAY_MS = 25L
    }
}
