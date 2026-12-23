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
 * Liquid obsidian glass + cosmic neon violet palette matching the Kalin Music reference aesthetic.
 */
object KalinGlassColors {
    val VoidBlack = Color(0xFF030208)
    val MidnightBase = Color(0xFF080515)
    val DeepIndigo = Color(0xFF0D0A22)
    val CosmosSlate = Color(0xFF14112C)

    val ElectricViolet = Color(0xFF9D4EDD)
    val NeonPurple = Color(0xFFA855F7)
    val NeonOrchid = Color(0xFFC026D3)
    val GlowMagenta = Color(0xFFE879F9)
    val RoyalIndigo = Color(0xFF4F46E5)
    val IceBlueGlint = Color(0xFF7DD3FC)

    val GlassFillDark = Color(0xFF090616).copy(alpha = 0.72f)
    val GlassFillElevated = Color(0xFF120C27).copy(alpha = 0.76f)
    val GlassFillDock = Color(0xFF080514).copy(alpha = 0.84f)
    val GlassFillCard = Color(0xFF0C081C).copy(alpha = 0.64f)

    val RimBrightSilver = Color(0xFFE4DEFA).copy(alpha = 0.38f)
    val RimMidViolet = Color(0xFF6D54A8).copy(alpha = 0.18f)
    val RimGlowPurple = Color(0xFFB55EFF).copy(alpha = 0.52f)
    val RimIceCyan = Color(0xFF7DD3FC).copy(alpha = 0.28f)

    val PearlText = Color(0xFFF5F2FF)
    val LavenderMuted = Color(0xFF9B92B8)
    val InactiveIcon = Color(0xFFC9C1E3)
}

fun kalinGlassBorderBrush(
    brightAlpha: Float = 0.36f,
    violetAlpha: Float = 0.38f,
    cyanAlpha: Float = 0.22f
): Brush = Brush.linearGradient(
    colorStops = arrayOf(
        0.0f to Color(0xFFE7E2FF).copy(alpha = brightAlpha),
        0.35f to Color(0xFF5D4C8A).copy(alpha = 0.16f),
        0.70f to KalinGlassColors.NeonPurple.copy(alpha = violetAlpha),
        1.0f to KalinGlassColors.IceBlueGlint.copy(alpha = cyanAlpha)
    )
)

fun kalinActivePillBrush(): Brush = Brush.radialGradient(
    colors = listOf(
        KalinGlassColors.GlowMagenta.copy(alpha = 0.82f),
        KalinGlassColors.NeonOrchid.copy(alpha = 0.78f),
        KalinGlassColors.ElectricViolet.copy(alpha = 0.88f),
        Color(0xFF280B52)
    )
)

fun kalinPlayOrbBrush(): Brush = Brush.radialGradient(
    colors = listOf(
        Color(0xFFE9D5FF).copy(alpha = 0.90f),
        KalinGlassColors.NeonPurple.copy(alpha = 0.95f),
        KalinGlassColors.RoyalIndigo.copy(alpha = 0.95f),
        Color(0xFF140D33)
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
                    KalinGlassColors.NeonPurple.copy(alpha = 0.20f),
                    containerColor,
                    Color(0xFF060410).copy(alpha = 0.82f)
                )
            } else {
                listOf(
                    Color(0xFF241B42).copy(alpha = 0.30f),
                    containerColor,
                    Color(0xFF05030C).copy(alpha = 0.76f)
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
 * Full-screen liquid obsidian cosmic purple backdrop with glossy silk wave ribbons and subtle starlight.
 */
@Composable
fun KalinLiquidBackdrop(
    modifier: Modifier = Modifier,
    intensity: Float = 1f
) {
    val stars = remember {
        listOf(
            Triple(0.08f, 0.12f, 1.3f), Triple(0.22f, 0.06f, 0.9f), Triple(0.41f, 0.16f, 1.4f),
            Triple(0.67f, 0.09f, 1.0f), Triple(0.84f, 0.14f, 1.6f), Triple(0.93f, 0.28f, 0.8f),
            Triple(0.14f, 0.34f, 1.1f), Triple(0.32f, 0.29f, 0.8f), Triple(0.56f, 0.26f, 1.2f),
            Triple(0.76f, 0.39f, 1.0f), Triple(0.05f, 0.54f, 1.5f), Triple(0.27f, 0.48f, 0.9f),
            Triple(0.49f, 0.55f, 1.1f), Triple(0.88f, 0.52f, 1.3f), Triple(0.18f, 0.69f, 0.8f),
            Triple(0.63f, 0.64f, 1.5f), Triple(0.81f, 0.72f, 1.0f), Triple(0.36f, 0.78f, 1.2f),
            Triple(0.11f, 0.88f, 1.1f), Triple(0.54f, 0.91f, 1.4f), Triple(0.90f, 0.86f, 0.9f)
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // 1. Deep midnight obsidian base gradient
            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFF0A0619),
                        0.32f to Color(0xFF05030C),
                        0.68f to Color(0xFF070514),
                        1.0f to Color(0xFF0C0920)
                    )
                )
            )

            // 2. Cosmic violet & indigo atmospheric nebula pools
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        KalinGlassColors.ElectricViolet.copy(alpha = 0.24f * intensity),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.18f, h * 0.18f),
                    radius = w * 0.78f
                ),
                radius = w * 0.78f,
                center = Offset(w * 0.18f, h * 0.18f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        KalinGlassColors.RoyalIndigo.copy(alpha = 0.20f * intensity),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.86f, h * 0.44f),
                    radius = w * 0.72f
                ),
                radius = w * 0.72f,
                center = Offset(w * 0.86f, h * 0.44f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        KalinGlassColors.NeonOrchid.copy(alpha = 0.18f * intensity),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.50f, h * 0.90f),
                    radius = w * 0.80f
                ),
                radius = w * 0.80f,
                center = Offset(w * 0.50f, h * 0.90f)
            )

            // 3. Swirling dark liquid-silk ribbons with specular violet rim glints
            val ribbonA = Path().apply {
                moveTo(-w * 0.1f, h * 0.24f)
                cubicTo(w * 0.28f, h * 0.04f, w * 0.58f, h * 0.42f, w * 1.15f, h * 0.18f)
            }
            drawPath(
                path = ribbonA,
                brush = Brush.linearGradient(
                    colors = listOf(
                        KalinGlassColors.NeonOrchid.copy(alpha = 0.20f * intensity),
                        KalinGlassColors.ElectricViolet.copy(alpha = 0.10f * intensity),
                        KalinGlassColors.IceBlueGlint.copy(alpha = 0.14f * intensity)
                    )
                ),
                style = Stroke(width = w * 0.26f)
            )
            drawPath(
                path = ribbonA,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFE9D5FF).copy(alpha = 0.22f * intensity),
                        KalinGlassColors.NeonPurple.copy(alpha = 0.05f * intensity),
                        Color(0xFF93C5FD).copy(alpha = 0.16f * intensity)
                    )
                ),
                style = Stroke(width = 3.5f)
            )

            val ribbonB = Path().apply {
                moveTo(-w * 0.12f, h * 0.62f)
                cubicTo(w * 0.34f, h * 0.84f, w * 0.64f, h * 0.42f, w * 1.12f, h * 0.72f)
            }
            drawPath(
                path = ribbonB,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF1D1038).copy(alpha = 0.55f * intensity),
                        KalinGlassColors.NeonPurple.copy(alpha = 0.22f * intensity),
                        KalinGlassColors.RoyalIndigo.copy(alpha = 0.18f * intensity)
                    )
                ),
                style = Stroke(width = w * 0.34f)
            )
            drawPath(
                path = ribbonB,
                brush = Brush.linearGradient(
                    colors = listOf(
                        KalinGlassColors.GlowMagenta.copy(alpha = 0.14f * intensity),
                        Color(0xFFE9D5FF).copy(alpha = 0.24f * intensity),
                        Color.Transparent
                    )
                ),
                style = Stroke(width = 2.8f)
            )

            val ribbonC = Path().apply {
                moveTo(w * 0.1f, -h * 0.05f)
                cubicTo(w * 0.75f, h * 0.32f, w * 0.18f, h * 0.68f, w * 0.92f, h * 1.05f)
            }
            drawPath(
                path = ribbonC,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFF3B1A70).copy(alpha = 0.22f * intensity),
                        Color.Transparent
                    )
                ),
                style = Stroke(width = w * 0.22f)
            )

            // 4. Fine cosmic starlight dust
            stars.forEach { (fx, fy, r) ->
                drawCircle(
                    color = Color(0xFFECE7FF).copy(alpha = 0.28f * intensity),
                    radius = r * density,
                    center = Offset(w * fx, h * fy)
                )
            }
        }
    }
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
    playedColor: Color = KalinGlassColors.PearlText,
    unplayedColor: Color = Color(0xFF5D5678).copy(alpha = 0.55f),
    glowColor: Color = KalinGlassColors.NeonPurple,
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

        // Subtle aura glow around the active playhead
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    glowColor.copy(alpha = if (isPlaying) 0.42f else 0.22f),
                    KalinGlassColors.IceBlueGlint.copy(alpha = 0.14f),
                    Color.Transparent
                ),
                center = Offset(playheadX, centerY),
                radius = 28.dp.toPx()
            ),
            radius = 28.dp.toPx(),
            center = Offset(playheadX, centerY)
        )

        for (i in 0 until barCount) {
            val bx = i * slot + (slot - barWidth) / 2f
            val frac = (i.toFloat() + 0.5f) / barCount.toFloat()
            val barH = (barHeights[i] * (h * 0.78f)).coerceAtLeast(4.dp.toPx())
            val isPlayed = frac <= progress
            val nearPlayhead = abs(frac - progress) < 0.045f

            val color = when {
                nearPlayhead -> KalinGlassColors.PearlText
                isPlayed -> playedColor.copy(alpha = 0.90f)
                else -> unplayedColor
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(bx, centerY - barH / 2f),
                size = Size(barWidth, barH),
                cornerRadius = corner
            )
        }

        // Crisp glowing playhead vertical needle
        drawRoundRect(
            color = KalinGlassColors.PearlText,
            topLeft = Offset(playheadX - 1.5.dp.toPx(), centerY - h * 0.42f),
            size = Size(3.dp.toPx(), h * 0.84f),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )
    }
}
