package com.unshoo.pixelmusic.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.sin

/**
 * Deep midnight navy + electric turquoise + neon orchid purple liquid-glass palette
 * matched to the Kalin Music Now Playing reference aesthetic.
 */
object KalinGlassColors {
    val VoidBlack = Color(0xFF04071D)
    val MidnightBase = Color(0xFF050922)
    val DeepIndigo = Color(0xFF070B2A)
    val CosmosSlate = Color(0xFF10193A)

    val ElectricViolet = Color(0xFF6B21A8)
    val NeonPurple = Color(0xFFB04BFF)
    val NeonOrchid = Color(0xFFC04BFF)
    val GlowMagenta = Color(0xFFD946EF)
    val RoyalIndigo = Color(0xFF3B1270)
    val IceBlueGlint = Color(0xFF22E3EE)
    val DeepTealNebula = Color(0xFF0C6F82)

    val GlassFillDark = Color(0xFF162344).copy(alpha = 0.62f)
    val GlassFillElevated = Color(0xFF1A284C).copy(alpha = 0.72f)
    val GlassFillDock = Color(0xFF09102C).copy(alpha = 0.82f)
    val GlassFillCard = Color(0xFF0E1736).copy(alpha = 0.66f)

    val RimBrightSilver = Color(0xFFDCEBFF).copy(alpha = 0.36f)
    val RimMidViolet = Color(0xFF5B1EA6).copy(alpha = 0.24f)
    val RimGlowPurple = Color(0xFFB04BFF).copy(alpha = 0.56f)
    val RimIceCyan = Color(0xFF22E3EE).copy(alpha = 0.42f)

    val PearlText = Color(0xFFF0F6FF)
    val LavenderMuted = Color(0xFFA5B4CF)
    val InactiveIcon = Color(0xFFB8C7E0)
}

fun kalinGlassBorderBrush(
    brightAlpha: Float = 0.34f,
    violetAlpha: Float = 0.44f,
    cyanAlpha: Float = 0.34f
): Brush = Brush.linearGradient(
    colorStops = arrayOf(
        0.0f to Color(0xFFDCEBFF).copy(alpha = brightAlpha),
        0.34f to Color(0xFF22E3EE).copy(alpha = cyanAlpha * 0.68f),
        0.68f to KalinGlassColors.NeonPurple.copy(alpha = violetAlpha),
        1.0f to KalinGlassColors.IceBlueGlint.copy(alpha = cyanAlpha)
    )
)

fun kalinActivePillBrush(): Brush = Brush.radialGradient(
    colors = listOf(
        KalinGlassColors.NeonPurple.copy(alpha = 0.84f),
        KalinGlassColors.RoyalIndigo.copy(alpha = 0.86f),
        KalinGlassColors.DeepTealNebula.copy(alpha = 0.82f),
        Color(0xFF10193A)
    )
)

fun kalinPlayOrbBrush(): Brush = Brush.radialGradient(
    colors = listOf(
        KalinGlassColors.IceBlueGlint.copy(alpha = 0.88f),
        KalinGlassColors.NeonPurple.copy(alpha = 0.92f),
        KalinGlassColors.RoyalIndigo.copy(alpha = 0.94f),
        Color(0xFF070B2A)
    )
)

/**
 * Applies smoked liquid-glass translucency + specular silver-violet bevel rim.
 */
fun Modifier.kalinGlassSurface(
    shape: Shape = RoundedCornerShape(22.dp),
    containerColor: Color = KalinGlassColors.GlassFillCard,
    borderWidth: Dp = 1.dp,
    highlightGlow: Boolean = false
): Modifier = this
    .clip(shape)
    .background(
        brush = Brush.verticalGradient(
            colors = if (highlightGlow) {
                listOf(
                    KalinGlassColors.IceBlueGlint.copy(alpha = 0.16f),
                    containerColor,
                    Color(0xFF1A0D3D).copy(alpha = 0.80f)
                )
            } else {
                listOf(
                    Color(0xFF233560).copy(alpha = 0.34f),
                    containerColor,
                    Color(0xFF070C28).copy(alpha = 0.78f)
                )
            }
        ),
        shape = shape
    )
    .border(
        width = borderWidth,
        brush = if (highlightGlow) {
            kalinGlassBorderBrush(brightAlpha = 0.56f, violetAlpha = 0.72f, cyanAlpha = 0.34f)
        } else {
            kalinGlassBorderBrush()
        },
        shape = shape
    )

/**
 * Renders an outer neon purple/magenta aura glow behind a selected orb or floating button.
 */
fun Modifier.kalinNeonAura(
    color: Color = KalinGlassColors.NeonOrchid,
    alpha: Float = 0.55f,
    radiusScale: Float = 1.65f
): Modifier = this.drawBehind {
    val maxDim = maxOf(size.width, size.height)
    val radius = (maxDim / 2f) * radiusScale
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to color.copy(alpha = alpha),
                0.45f to KalinGlassColors.ElectricViolet.copy(alpha = alpha * 0.42f),
                1.0f to Color.Transparent
            ),
            center = center,
            radius = radius
        ),
        radius = radius,
        center = center
    )
}

/**
 * Full-screen HD liquid holographic silk + floating NEON ORBIT backdrop shared across
 * Home, Search, Library, and the Full Player.
 */
@Composable
fun KalinLiquidBackdrop(
    modifier: Modifier = Modifier,
    intensity: Float = 1f,
    dynamicPrimary: Color? = null,
    dynamicAccent: Color? = null
) {
    KalinLiquidHolographicBackdrop(
        modifier = modifier,
        intensity = intensity,
        dynamicPrimary = dynamicPrimary,
        dynamicAccent = dynamicAccent
    )
}

/**
 * Interactive vertical audio-waveform seek bar matching the Now Playing screen in the reference image.
 */
@Composable
fun KalinWaveformSeekBar(
    valueProvider: () -> Float,
    onValueChange: (Float) -> Unit,
    onValueCommit: (Float) -> Unit,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    barCount: Int = 58,
    playedColor: Color = KalinGlassColors.IceBlueGlint,
    unplayedColor: Color = Color(0xFF4E5D83).copy(alpha = 0.58f),
    glowColor: Color = KalinGlassColors.IceBlueGlint,
    semanticsLabel: String = "Playback position"
) {
    val haptics = LocalHapticFeedback.current
    val currentOnValueChange = rememberUpdatedState(onValueChange)
    val currentOnValueCommit = rememberUpdatedState(onValueCommit)
    val lastHapticStep = remember { intArrayOf(-1) }

    val barHeights = remember(barCount) {
        FloatArray(barCount) { i ->
            val t = i.toFloat() / (barCount - 1).coerceAtLeast(1)
            val wave1 = abs(sin(i * 0.58 + 0.4)).toFloat()
            val wave2 = abs(sin(i * 1.27 + 1.1)).toFloat()
            val envelope = (0.35f + 0.65f * sin(t * Math.PI).toFloat())
            ((wave1 * 0.55f + wave2 * 0.45f) * envelope).coerceIn(0.14f, 1.0f)
        }
    }

    val currentProgress = valueProvider().coerceIn(0f, 1f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .clearAndSetSemantics {
                contentDescription = semanticsLabel
                progressBarRangeInfo = ProgressBarRangeInfo(currentProgress, 0f..1f)
                setProgress { target ->
                    val clamped = target.coerceIn(0f, 1f)
                    currentOnValueChange.value(clamped)
                    currentOnValueCommit.value(clamped)
                    true
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var latest = (down.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    currentOnValueChange.value(latest)
                    val downStep = (latest * 20f).toInt()
                    lastHapticStep[0] = downStep
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            currentOnValueCommit.value(latest)
                            break
                        }
                        change.consume()
                        latest = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val step = (latest * 20f).toInt()
                        if (step != lastHapticStep[0]) {
                            lastHapticStep[0] = step
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        currentOnValueChange.value(latest)
                    }
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val centerY = h / 2f
        val progress = valueProvider().coerceIn(0f, 1f)
        val playheadX = w * progress
        val slot = w / barCount.toFloat()
        val barWidth = (slot * 0.48f).coerceIn(2.dp.toPx(), 4.dp.toPx())
        val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

        // Soft radiant electric turquoise + ice-white flare around the active playhead
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color(0xFFE6FEFF).copy(alpha = if (isPlaying) 0.56f else 0.36f),
                    0.28f to glowColor.copy(alpha = if (isPlaying) 0.44f else 0.28f),
                    0.64f to KalinGlassColors.NeonPurple.copy(alpha = 0.14f),
                    1.0f to Color.Transparent
                ),
                center = Offset(playheadX, centerY),
                radius = 34.dp.toPx()
            ),
            radius = 34.dp.toPx(),
            center = Offset(playheadX, centerY)
        )

        for (i in 0 until barCount) {
            val bx = i * slot + (slot - barWidth) / 2f
            val frac = (i.toFloat() + 0.5f) / barCount.toFloat()
            val dist = abs(frac - progress)
            val nearBoost = if (dist < 0.06f) 1f + (1f - dist / 0.06f) * 0.24f else 1f
            val barH = (barHeights[i] * (h * 0.74f) * nearBoost).coerceIn(4.dp.toPx(), h * 0.90f)
            val isPlayed = frac <= progress
            val nearPlayhead = dist < 0.042f

            val color = when {
                nearPlayhead -> Color(0xFFE6FEFF)
                isPlayed -> playedColor.copy(alpha = 0.94f)
                else -> unplayedColor
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(bx, centerY - barH / 2f),
                size = Size(barWidth, barH),
                cornerRadius = corner
            )
        }

        // Crisp glowing turquoise-white playhead vertical needle matching reference
        drawRoundRect(
            color = KalinGlassColors.IceBlueGlint.copy(alpha = 0.52f),
            topLeft = Offset(playheadX - 4.dp.toPx(), centerY - h * 0.47f),
            size = Size(8.dp.toPx(), h * 0.94f),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        )
        drawRoundRect(
            color = Color(0xFFF4FFFF),
            topLeft = Offset(playheadX - 1.75.dp.toPx(), centerY - h * 0.46f),
            size = Size(3.5.dp.toPx(), h * 0.92f),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )
    }
}
