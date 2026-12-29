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
 * Official AQUA NOVA – MIDNIGHT liquid-glass palette:
 * - Midnight Blue: #000C3B (base depth)
 * - Nova Violet: #B000D8 (primary silk reflection / orchid glow)
 * - Aqua Cyan: #00C9C9 (luminous cyan edge / active accents)
 * - Lyrics Modo Midnight Base: #000519
 */
object KalinGlassColors {
    val MidnightLyricsBase = Color(0xFF000519)
    val MidnightBlue = Color(0xFF000C3B)
    val NovaViolet = Color(0xFFB000D8)
    val AquaCyan = Color(0xFF00C9C9)

    val VoidBlack = Color(0xFF000519)
    val MidnightBase = Color(0xFF000C3B)
    val DeepIndigo = Color(0xFF040E42)
    val CosmosSlate = Color(0xFF0B184F)

    val ElectricViolet = Color(0xFF6B008C)
    val NeonPurple = Color(0xFFB000D8)
    val NeonOrchid = Color(0xFFC43BE8)
    val GlowMagenta = Color(0xFFB000D8)
    val RoyalIndigo = Color(0xFF2E075B)
    val IceBlueGlint = Color(0xFF00C9C9)
    val DeepTealNebula = Color(0xFF005B6C)

    val GlassFillDark = Color(0xFF051347).copy(alpha = 0.56f)
    val GlassFillElevated = Color(0xFF0B1B54).copy(alpha = 0.66f)
    val GlassFillDock = Color(0xFF000829).copy(alpha = 0.78f)
    val GlassFillCard = Color(0xFF041142).copy(alpha = 0.58f)

    val RimBrightSilver = Color(0xFFEAF6FF).copy(alpha = 0.30f)
    val RimMidViolet = Color(0xFFB000D8).copy(alpha = 0.24f)
    val RimGlowPurple = Color(0xFFB000D8).copy(alpha = 0.48f)
    val RimIceCyan = Color(0xFF00C9C9).copy(alpha = 0.38f)

    val PearlText = Color(0xFFF3F7FF)
    val LavenderMuted = Color(0xFFB0BED9)
    val InactiveIcon = Color(0xFFBAC8E3)
}

fun kalinGlassBorderBrush(
    brightAlpha: Float = 0.28f,
    violetAlpha: Float = 0.38f,
    cyanAlpha: Float = 0.32f
): Brush = Brush.linearGradient(
    colorStops = arrayOf(
        0.0f to Color(0xFFE8F4FF).copy(alpha = brightAlpha),
        0.34f to KalinGlassColors.AquaCyan.copy(alpha = cyanAlpha * 0.74f),
        0.68f to KalinGlassColors.NovaViolet.copy(alpha = violetAlpha),
        1.0f to KalinGlassColors.AquaCyan.copy(alpha = cyanAlpha)
    )
)

fun kalinActivePillBrush(): Brush = Brush.radialGradient(
    colors = listOf(
        KalinGlassColors.NovaViolet.copy(alpha = 0.76f),
        KalinGlassColors.RoyalIndigo.copy(alpha = 0.84f),
        KalinGlassColors.DeepTealNebula.copy(alpha = 0.80f),
        KalinGlassColors.MidnightBlue
    )
)

fun kalinPlayOrbBrush(): Brush = Brush.radialGradient(
    colors = listOf(
        KalinGlassColors.AquaCyan.copy(alpha = 0.86f),
        KalinGlassColors.NovaViolet.copy(alpha = 0.88f),
        KalinGlassColors.RoyalIndigo.copy(alpha = 0.92f),
        KalinGlassColors.MidnightBlue
    )
)

/**
 * Applies smoked liquid-glass translucency + subtle specular aqua-violet bevel rim.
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
                    KalinGlassColors.AquaCyan.copy(alpha = 0.14f),
                    containerColor,
                    Color(0xFF190642).copy(alpha = 0.76f)
                )
            } else {
                listOf(
                    Color(0xFF15296E).copy(alpha = 0.28f),
                    containerColor,
                    Color(0xFF00082B).copy(alpha = 0.72f)
                )
            }
        ),
        shape = shape
    )
    .border(
        width = borderWidth,
        brush = if (highlightGlow) {
            kalinGlassBorderBrush(brightAlpha = 0.46f, violetAlpha = 0.62f, cyanAlpha = 0.40f)
        } else {
            kalinGlassBorderBrush()
        },
        shape = shape
    )

/**
 * Renders a discreet outer Nova Violet / Aqua Cyan aura glow behind a selected orb or floating button.
 */
fun Modifier.kalinNeonAura(
    color: Color = KalinGlassColors.NovaViolet,
    alpha: Float = 0.44f,
    radiusScale: Float = 1.60f
): Modifier = this.drawBehind {
    val maxDim = maxOf(size.width, size.height)
    val radius = (maxDim / 2f) * radiusScale
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to color.copy(alpha = alpha),
                0.45f to KalinGlassColors.ElectricViolet.copy(alpha = alpha * 0.36f),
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
 * Full-screen AQUA NOVA – MIDNIGHT liquid holographic glass-silk ribbon backdrop shared
 * across Home, Search, Library, Playlists, Settings, and the Full Player.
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
 * Ultra-dark Modo Midnight backdrop dedicated to the Lyrics screen.
 * Uses #000519 base, whisper-quiet silky dark liquid waves, subtle edge ambiance,
 * and zero bright orbs behind lyric text for maximum legibility.
 */
@Composable
fun KalinMidnightLyricsBackdrop(
    modifier: Modifier = Modifier
) {
    KalinMidnightLyricsSurface(modifier = modifier)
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
