package com.unshoo.pixelmusic.presentation.components.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.unshoo.pixelmusic.data.kalin.KalinAudioSpectrumBus
import com.unshoo.pixelmusic.data.kalin.KalinVisualizerStyle
import com.unshoo.pixelmusic.ui.theme.LocalKalinFrameMillis
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Battery-friendly real-audio HD visualizer driven strictly by [KalinAudioSpectrumBus]
 * (real ExoPlayer PCM FFT bands, zero microphone permissions needed).
 *
 * Reads the shared Choreographer clock strictly inside the DrawScope so parent UI screens
 * never recompose while the visualizer animates.
 */
@Composable
fun KalinAudioVisualizer(
    style: KalinVisualizerStyle,
    isPlaying: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    highlightColor: Color,
    reduceAnimations: Boolean,
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .height(54.dp)
) {
    DisposableEffect(isPlaying, reduceAnimations) {
        if (isPlaying && !reduceAnimations) {
            KalinAudioSpectrumBus.registerConsumer()
        }
        onDispose {
            if (isPlaying && !reduceAnimations) {
                KalinAudioSpectrumBus.unregisterConsumer()
            }
        }
    }

    val sharedClock = LocalKalinFrameMillis.current
    val bandsBuffer = remember { FloatArray(KalinAudioSpectrumBus.BAND_COUNT) }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        // Trigger redraw strictly in draw phase when clock advances and not in battery-saver mode
        val timeSec = if (reduceAnimations) {
            0f
        } else {
            ((sharedClock?.value ?: 0L) % 600_000L) / 1000f
        }

        val rms = if (reduceAnimations) {
            0.18f
        } else {
            KalinAudioSpectrumBus.readBandsInto(bandsBuffer)
        }
        val bass = if (reduceAnimations) 0.22f else KalinAudioSpectrumBus.bassPeak

        if (reduceAnimations) {
            for (i in bandsBuffer.indices) {
                val t = i.toFloat() / (bandsBuffer.size - 1).coerceAtLeast(1)
                bandsBuffer[i] = (0.18f + 0.35f * sin(t * PI).toFloat()).coerceIn(0.08f, 0.6f)
            }
        }

        when (style) {
            KalinVisualizerStyle.BARS -> drawFrequencyBars(
                bands = bandsBuffer,
                rms = rms,
                primary = primaryColor,
                secondary = secondaryColor,
                highlight = highlightColor
            )
            KalinVisualizerStyle.WAVE -> drawAudioWaves(
                bands = bandsBuffer,
                timeSec = timeSec,
                rms = rms,
                primary = primaryColor,
                secondary = secondaryColor,
                highlight = highlightColor
            )
            KalinVisualizerStyle.CIRCULAR -> drawCircularSpectrum(
                bands = bandsBuffer,
                timeSec = timeSec,
                bass = bass,
                primary = primaryColor,
                secondary = secondaryColor,
                highlight = highlightColor
            )
            KalinVisualizerStyle.ORBS -> drawLuminousOrbs(
                bands = bandsBuffer,
                timeSec = timeSec,
                rms = rms,
                primary = primaryColor,
                secondary = secondaryColor,
                highlight = highlightColor
            )
            KalinVisualizerStyle.HOLO_WAVES -> drawHoloWaves(
                bands = bandsBuffer,
                timeSec = timeSec,
                bass = bass,
                primary = primaryColor,
                secondary = secondaryColor,
                highlight = highlightColor
            )
        }
    }
}

private fun DrawScope.drawFrequencyBars(
    bands: FloatArray,
    rms: Float,
    primary: Color,
    secondary: Color,
    highlight: Color
) {
    val w = size.width
    val h = size.height
    val count = bands.size
    val slot = w / count.toFloat()
    val barW = (slot * 0.56f).coerceIn(2.5.dp.toPx(), 6.dp.toPx())
    val cr = CornerRadius(barW / 2f, barW / 2f)
    val baseY = h * 0.92f
    val maxBarH = h * 0.84f

    // Subtle ambient glow under bars
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, primary.copy(alpha = (0.10f + rms * 0.16f).coerceAtMost(0.28f)))
        ),
        topLeft = Offset(0f, h * 0.45f),
        size = Size(w, h * 0.55f)
    )

    for (i in 0 until count) {
        // Symmetrical mirror spectrum from center feels extra balanced & musical
        val mirroredIdx = kotlin.math.abs(i - count / 2).coerceIn(0, count - 1)
        val amp = (bands[mirroredIdx] * 0.88f + bands[i] * 0.12f).coerceIn(0.06f, 1f)
        val barH = (amp * maxBarH).coerceAtLeast(3.dp.toPx())
        val x = i * slot + (slot - barW) / 2f
        val y = baseY - barH

        drawRoundRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to highlight.copy(alpha = 0.94f),
                    0.35f to primary.copy(alpha = 0.90f),
                    1.0f to secondary.copy(alpha = 0.65f)
                ),
                startY = y,
                endY = baseY
            ),
            topLeft = Offset(x, y),
            size = Size(barW, barH),
            cornerRadius = cr
        )
    }
}

private fun DrawScope.drawAudioWaves(
    bands: FloatArray,
    timeSec: Float,
    rms: Float,
    primary: Color,
    secondary: Color,
    highlight: Color
) {
    val w = size.width
    val h = size.height
    val midY = h * 0.5f
    val steps = bands.size
    val ampScale = h * (0.14f + rms * 0.28f)

    val pathPrimary = Path()
    val pathSecondary = Path()

    for (i in 0 until steps) {
        val t = i.toFloat() / (steps - 1).coerceAtLeast(1)
        val x = t * w
        val env = sin(t * PI).toFloat()
        val live = bands[i]
        val y1 = midY + sin(t * 10.0 + timeSec * 4.2).toFloat() * (ampScale * (0.4f + live * 0.9f)) * env
        val y2 = midY + cos(t * 8.5 - timeSec * 3.4).toFloat() * (ampScale * (0.35f + live * 0.8f)) * env
        if (i == 0) {
            pathPrimary.moveTo(x, y1)
            pathSecondary.moveTo(x, y2)
        } else {
            pathPrimary.lineTo(x, y1)
            pathSecondary.lineTo(x, y2)
        }
    }

    drawPath(
        path = pathSecondary,
        brush = Brush.horizontalGradient(listOf(secondary.copy(alpha = 0.35f), primary.copy(alpha = 0.72f), secondary.copy(alpha = 0.35f))),
        style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
    )
    drawPath(
        path = pathPrimary,
        brush = Brush.horizontalGradient(listOf(primary.copy(alpha = 0.45f), highlight.copy(alpha = 0.96f), secondary.copy(alpha = 0.65f))),
        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawCircularSpectrum(
    bands: FloatArray,
    timeSec: Float,
    bass: Float,
    primary: Color,
    secondary: Color,
    highlight: Color
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val baseR = (minOf(size.width, size.height) * 0.28f) * (1f + bass * 0.16f)
    val maxSpike = minOf(size.width, size.height) * 0.22f
    val count = bands.size
    val spinRad = timeSec * 0.45

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(primary.copy(alpha = 0.24f + bass * 0.22f), secondary.copy(alpha = 0.10f), Color.Transparent),
            center = Offset(cx, cy),
            radius = baseR + maxSpike * 1.1f
        ),
        radius = baseR + maxSpike * 1.1f,
        center = Offset(cx, cy)
    )

    for (i in 0 until count) {
        val angle = (i.toDouble() / count.toDouble()) * 2.0 * PI + spinRad
        val spikeLen = (bands[i].coerceIn(0.06f, 1f)) * maxSpike + 2.dp.toPx()
        val start = Offset(cx + cos(angle).toFloat() * baseR, cy + sin(angle).toFloat() * baseR)
        val end = Offset(cx + cos(angle).toFloat() * (baseR + spikeLen), cy + sin(angle).toFloat() * (baseR + spikeLen))
        val col = if (i % 2 == 0) primary else secondary
        drawLine(
            brush = Brush.linearGradient(listOf(col.copy(alpha = 0.85f), highlight.copy(alpha = 0.95f)), start, end),
            start = start,
            end = end,
            strokeWidth = 2.6.dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    drawCircle(
        color = highlight.copy(alpha = 0.65f),
        radius = baseR,
        center = Offset(cx, cy),
        style = Stroke(width = 1.4.dp.toPx())
    )
}

private fun DrawScope.drawLuminousOrbs(
    bands: FloatArray,
    timeSec: Float,
    rms: Float,
    primary: Color,
    secondary: Color,
    highlight: Color
) {
    val w = size.width
    val h = size.height
    val orbCount = 9
    val slot = w / orbCount.toFloat()
    val midY = h * 0.5f

    for (i in 0 until orbCount) {
        val bandIdx = (i * bands.size / orbCount).coerceIn(0, bands.lastIndex)
        val energy = bands[bandIdx].coerceIn(0.08f, 1f)
        val cx = i * slot + slot / 2f
        val driftY = sin(timeSec * (1.8 + i * 0.27) + i).toFloat() * (h * 0.18f * (0.4f + rms))
        val cy = midY + driftY
        val radius = (h * (0.14f + energy * 0.26f)).coerceIn(6.dp.toPx(), h * 0.44f)
        val tint = if (i % 2 == 0) primary else secondary

        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to highlight.copy(alpha = 0.85f * (0.5f + energy * 0.5f)),
                    0.38f to tint.copy(alpha = 0.62f * (0.45f + energy * 0.55f)),
                    1.0f to Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = radius * 1.4f
            ),
            radius = radius * 1.4f,
            center = Offset(cx, cy)
        )
    }
}

private fun DrawScope.drawHoloWaves(
    bands: FloatArray,
    timeSec: Float,
    bass: Float,
    primary: Color,
    secondary: Color,
    highlight: Color
) {
    val w = size.width
    val h = size.height
    val layers = 3
    val steps = 28

    for (layer in 0 until layers) {
        val phase = timeSec * (1.9f + layer * 0.55f) + layer * 1.7f
        val baseOffset = h * (0.38f + layer * 0.14f)
        val path = Path()
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val bandIdx = (t * (bands.size - 1)).toInt().coerceIn(0, bands.lastIndex)
            val env = sin(t * PI).toFloat()
            val amp = h * (0.10f + bands[bandIdx] * 0.24f + bass * 0.08f) * env
            val x = t * w
            val y = baseOffset + sin(t * (6.0 + layer * 2.0) + phase).toFloat() * amp
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val colorA = if (layer % 2 == 0) primary else secondary
        val colorB = if (layer == 1) highlight else secondary
        drawPath(
            path = path,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    colorA.copy(alpha = 0.72f - layer * 0.14f),
                    colorB.copy(alpha = 0.85f - layer * 0.16f),
                    colorA.copy(alpha = 0.58f - layer * 0.12f),
                    Color.Transparent
                )
            ),
            style = Stroke(width = (3.4f - layer * 0.6f).dp.toPx(), cap = StrokeCap.Round)
        )
    }
}
