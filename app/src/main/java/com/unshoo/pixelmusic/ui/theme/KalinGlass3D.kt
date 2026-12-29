package com.unshoo.pixelmusic.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.isActive
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Chromatic iridescence tokens aligned with AQUA NOVA – MIDNIGHT (#000C3B, #B000D8, #00C9C9).
 */
object KalinIridescentColors {
    val Cyan = Color(0xFF00C9C9)
    val ElectricBlue = Color(0xFF0096B4)
    val Violet = Color(0xFF8C00B8)
    val Orchid = Color(0xFFB000D8)
    val WarmAmber = Color(0xFF00C9C9)
    val WarmPeach = Color(0xFFB000D8)
    val SpecularWhite = Color(0xFFF3F7FF)
    val RefractionCore = Color(0xFF000C3B)
    val ExtrusionDark = Color(0xFF000519)
}

private const val KALIN_FRAME_INTERVAL_MS = 33L // ~30 fps: calm, fluid, battery-friendly motion

/**
 * Shared frame clock in elapsed milliseconds driven directly by Choreographer (withFrameNanos)
 * and throttled to ~30 fps. Respects both the in-app battery-saver toggle and the system's
 * reduce-motion setting (ANIMATOR_DURATION_SCALE == 0f).
 */
val LocalKalinFrameMillis = compositionLocalOf<State<Long>?> { null }

/**
 * CompositionLocal indicating whether motion should remain static due to either
 * system reduce-motion settings or the in-app battery saver toggle.
 */
val LocalKalinReduceMotion = compositionLocalOf { false }

internal fun isSystemReduceMotionEnabled(context: android.content.Context): Boolean {
    return try {
        val scale = android.provider.Settings.Global.getFloat(
            context.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        scale == 0f
    } catch (_: Throwable) {
        false
    }
}

internal fun computeKalinAngle(elapsedMs: Long, durationMillis: Int): Float {
    val safeDuration = durationMillis.coerceIn(1200, 12000).toLong()
    return ((elapsedMs % safeDuration).toFloat() / safeDuration.toFloat()) * 360f
}

@Composable
fun ProvideKalinAnimationClock(content: @Composable () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val systemReduceMotionState = remember(context) {
        androidx.compose.runtime.mutableStateOf(isSystemReduceMotionEnabled(context))
    }

    // Re-check system reduce-motion whenever the app returns to foreground
    androidx.compose.runtime.DisposableEffect(lifecycleOwner, context) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                systemReduceMotionState.value = isSystemReduceMotionEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    androidx.compose.runtime.LaunchedEffect(context) {
        com.unshoo.pixelmusic.data.kalin.KalinVisualPreferences.init(context)
    }
    val visualStateState = androidx.compose.runtime.remember {
        com.unshoo.pixelmusic.data.kalin.KalinVisualPreferences.state
    }
    val visualState = visualStateState.collectAsStateWithLifecycle().value
    val reduceMotion = visualState.reduceAnimationsEnabled || systemReduceMotionState.value
    val elapsedMsState = remember { mutableLongStateOf(0L) }

    LaunchedEffect(reduceMotion) {
        if (reduceMotion) return@LaunchedEffect
        var lastFrameNanos = -1L
        var pendingMs = 0L
        while (isActive) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos >= 0L) {
                    val deltaMs = ((frameNanos - lastFrameNanos) / 1_000_000L).coerceIn(0L, 64L)
                    pendingMs += deltaMs
                    if (pendingMs >= KALIN_FRAME_INTERVAL_MS) {
                        elapsedMsState.longValue += pendingMs
                        pendingMs = 0L
                    }
                }
                lastFrameNanos = frameNanos
            }
        }
    }
    CompositionLocalProvider(
        LocalKalinFrameMillis provides elapsedMsState,
        LocalKalinReduceMotion provides reduceMotion
    ) {
        content()
    }
}

@Composable
fun rememberKalinFrameAngle(durationMillis: Int): Float {
    val sharedClock = LocalKalinFrameMillis.current
    if (sharedClock != null) {
        return computeKalinAngle(sharedClock.value, durationMillis)
    }
    val localElapsedMs = remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        var lastFrameNanos = -1L
        var pendingMs = 0L
        while (isActive) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos >= 0L) {
                    val deltaMs = ((frameNanos - lastFrameNanos) / 1_000_000L).coerceIn(0L, 64L)
                    pendingMs += deltaMs
                    if (pendingMs >= KALIN_FRAME_INTERVAL_MS) {
                        localElapsedMs.longValue += pendingMs
                        pendingMs = 0L
                    }
                }
                lastFrameNanos = frameNanos
            }
        }
    }
    return computeKalinAngle(localElapsedMs.longValue, durationMillis)
}

/**
 * Continuous angle for sweeping prismatic rim lights around 3D glass orbs, icons, chips, and cards.
 * Uses the throttled Choreographer frame clock so animations stay smooth and never freeze when scale is 0.
 */
@Composable
fun rememberIridescentSweepAngle(durationMillis: Int = 9000): Float {
    val crispDuration = (durationMillis * 0.45f).toInt().coerceIn(2600, 5200)
    return rememberKalinFrameAngle(durationMillis = crispDuration)
}

/**
 * Rotating iridescent linear brush blending cyan, electric blue, violet, orchid, and warm gold highlights.
 */
fun kalinIridescentRimBrush(
    angleDegrees: Float = 35f,
    alphaScale: Float = 1f,
    includeWarmHighlight: Boolean = true
): Brush {
    val rad = angleDegrees * (PI / 180.0)
    val dx = cos(rad).toFloat()
    val dy = sin(rad).toFloat()
    val colors = if (includeWarmHighlight) {
        listOf(
            KalinIridescentColors.SpecularWhite.copy(alpha = (0.78f * alphaScale).coerceIn(0f, 1f)),
            KalinIridescentColors.Cyan.copy(alpha = (0.68f * alphaScale).coerceIn(0f, 1f)),
            KalinIridescentColors.ElectricBlue.copy(alpha = (0.58f * alphaScale).coerceIn(0f, 1f)),
            KalinIridescentColors.Violet.copy(alpha = (0.72f * alphaScale).coerceIn(0f, 1f)),
            KalinIridescentColors.Orchid.copy(alpha = (0.62f * alphaScale).coerceIn(0f, 1f)),
            KalinIridescentColors.WarmAmber.copy(alpha = (0.48f * alphaScale).coerceIn(0f, 1f)),
            KalinIridescentColors.Cyan.copy(alpha = (0.62f * alphaScale).coerceIn(0f, 1f))
        )
    } else {
        listOf(
            KalinIridescentColors.SpecularWhite.copy(alpha = (0.70f * alphaScale).coerceIn(0f, 1f)),
            KalinIridescentColors.Cyan.copy(alpha = (0.60f * alphaScale).coerceIn(0f, 1f)),
            KalinIridescentColors.Violet.copy(alpha = (0.68f * alphaScale).coerceIn(0f, 1f)),
            KalinIridescentColors.ElectricBlue.copy(alpha = (0.54f * alphaScale).coerceIn(0f, 1f))
        )
    }
    return Brush.linearGradient(
        colors = colors,
        start = Offset(if (dx >= 0f) 0f else 1000f, if (dy >= 0f) 0f else 1000f),
        end = Offset(if (dx >= 0f) 1000f else 0f, if (dy >= 0f) 1000f else 0f)
    )
}

/**
 * Thick, inflated 3D liquid-glass surface with:
 *  - Soft bottom extrusion & shadow depth
 *  - Dark internal refraction core with low-opacity iridescent caustics
 *  - Crisp white top-left curved specular dome highlight & bottom-right bounce glint
 *  - Iridescent prismatic rim light border
 */
fun Modifier.kalinGlass3DSurface(
    shape: Shape = CircleShape,
    angleDegrees: Float = 38f,
    isActive: Boolean = false,
    borderWidth: Dp = if (isActive) 1.6.dp else 1.25.dp,
    glossIntensity: Float = if (isActive) 1f else 0.72f
): Modifier = this
    .clip(shape)
    .background(
        brush = Brush.verticalGradient(
            colors = if (isActive) {
                listOf(
                    KalinIridescentColors.Violet.copy(alpha = 0.56f),
                    Color(0xFF1A0D3D).copy(alpha = 0.88f),
                    KalinIridescentColors.RefractionCore.copy(alpha = 0.94f),
                    Color(0xFF121C42).copy(alpha = 0.88f)
                )
            } else {
                listOf(
                    Color(0xFF282046).copy(alpha = 0.54f),
                    Color(0xFF0E0A1D).copy(alpha = 0.78f),
                    KalinIridescentColors.RefractionCore.copy(alpha = 0.90f),
                    Color(0xFF16132B).copy(alpha = 0.82f)
                )
            }
        ),
        shape = shape
    )
    .drawWithContent {
        val w = size.width
        val h = size.height
        val minDim = minOf(w, h)

        // Internal dark-refraction chromatic caustic pools (low opacity, rich glass depth)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    KalinIridescentColors.Cyan.copy(alpha = (if (isActive) 0.34f else 0.16f) * glossIntensity),
                    Color.Transparent
                ),
                center = Offset(w * 0.22f, h * 0.20f),
                radius = minDim * 0.65f
            ),
            radius = minDim * 0.65f,
            center = Offset(w * 0.22f, h * 0.20f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    KalinIridescentColors.Orchid.copy(alpha = (if (isActive) 0.36f else 0.14f) * glossIntensity),
                    Color.Transparent
                ),
                center = Offset(w * 0.80f, h * 0.76f),
                radius = minDim * 0.62f
            ),
            radius = minDim * 0.62f,
            center = Offset(w * 0.80f, h * 0.76f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    KalinIridescentColors.WarmAmber.copy(alpha = (if (isActive) 0.20f else 0.08f) * glossIntensity),
                    Color.Transparent
                ),
                center = Offset(w * 0.74f, h * 0.18f),
                radius = minDim * 0.42f
            ),
            radius = minDim * 0.42f,
            center = Offset(w * 0.74f, h * 0.18f)
        )

        // Inner bottom extrusion shadow (inflated 3D thickness illusion)
        drawRoundRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    0.58f to Color.Transparent,
                    1.0f to KalinIridescentColors.ExtrusionDark.copy(alpha = 0.68f)
                )
            ),
            cornerRadius = CornerRadius(minDim / 2f, minDim / 2f)
        )

        // Crisp white top specular dome highlight (strong liquid-glass sheen)
        val specPath = Path().apply {
            moveTo(w * 0.18f, h * 0.34f)
            quadraticTo(w * 0.50f, h * 0.03f, w * 0.82f, h * 0.34f)
        }
        drawPath(
            path = specPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    KalinIridescentColors.SpecularWhite.copy(alpha = 0.58f * glossIntensity),
                    KalinIridescentColors.SpecularWhite.copy(alpha = 0.04f)
                )
            ),
            style = Stroke(width = (minDim * 0.11f).coerceIn(2.dp.toPx(), 7.dp.toPx()), cap = StrokeCap.Round)
        )

        // Sharp pinpoint specular highlight top-left
        drawOval(
            color = KalinIridescentColors.SpecularWhite.copy(alpha = 0.68f * glossIntensity),
            topLeft = Offset(w * 0.20f, h * 0.11f),
            size = Size(w * 0.24f, (minDim * 0.10f).coerceAtLeast(2.dp.toPx()))
        )

        // Subtle bottom-right reflected cyan/warm rim bounce
        drawArc(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    KalinIridescentColors.Cyan.copy(alpha = 0.38f * glossIntensity),
                    KalinIridescentColors.WarmAmber.copy(alpha = 0.26f * glossIntensity)
                )
            ),
            startAngle = 15f,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(w * 0.08f, h * 0.08f),
            size = Size(w * 0.84f, h * 0.84f),
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        )

        drawContent()
    }
    .border(
        width = borderWidth,
        brush = kalinIridescentRimBrush(
            angleDegrees = angleDegrees,
            alphaScale = if (isActive) 1.0f else 0.64f
        ),
        shape = shape
    )

/**
 * Animated iridescent liquid-glass bezel frame for hero cards, album artwork, and floating dock.
 */
fun Modifier.kalinIridescentFrame(
    shape: Shape = RoundedCornerShape(22.dp),
    angleDegrees: Float,
    borderWidth: Dp = 1.6.dp,
    alphaScale: Float = 0.90f,
    showCornerSheen: Boolean = true
): Modifier = this
    .drawWithContent {
        drawContent()
        if (showCornerSheen) {
            // Subtle glossy glass reflection streak across top-left edge
            drawRect(
                brush = Brush.linearGradient(
                    colorStops = arrayOf(
                        0.0f to KalinIridescentColors.SpecularWhite.copy(alpha = 0.18f),
                        0.22f to Color.Transparent,
                        0.82f to Color.Transparent,
                        1.0f to KalinIridescentColors.Cyan.copy(alpha = 0.08f)
                    )
                )
            )
        }
    }
    .border(
        width = borderWidth,
        brush = kalinIridescentRimBrush(angleDegrees = angleDegrees, alphaScale = alphaScale),
        shape = shape
    )

/**
 * Renders a glossy thick foreground icon with subtle 3D drop shadow and chromatic aberration
 * (cyan left-offset ghost + magenta/violet right-offset ghost behind crisp white glyph).
 */
@Composable
fun KalinChromaticIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    tint: Color = KalinIridescentColors.SpecularWhite,
    aberrationOffset: Dp = 1.25.dp,
    aberrationAlpha: Float = 0.58f
) {
    Box(
        modifier = modifier.size(size + aberrationOffset * 2 + 2.dp),
        contentAlignment = Alignment.Center
    ) {
        // 3D drop extrusion shadow
        Icon(
            imageVector = imageVector,
            contentDescription = null,
            tint = KalinIridescentColors.ExtrusionDark.copy(alpha = 0.72f),
            modifier = Modifier
                .size(size)
                .offset(x = 0.dp, y = 1.6.dp)
        )
        // Cyan chromatic aberration ghost
        Icon(
            imageVector = imageVector,
            contentDescription = null,
            tint = KalinIridescentColors.Cyan.copy(alpha = aberrationAlpha),
            modifier = Modifier
                .size(size)
                .offset(x = -aberrationOffset, y = (-0.4).dp)
        )
        // Magenta/orchid chromatic aberration ghost
        Icon(
            imageVector = imageVector,
            contentDescription = null,
            tint = KalinIridescentColors.Orchid.copy(alpha = aberrationAlpha),
            modifier = Modifier
                .size(size)
                .offset(x = aberrationOffset, y = 0.5.dp)
        )
        // Crisp bright specular foreground glyph
        Icon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(size)
        )
    }
}

/**
 * Painter overload of [KalinChromaticIcon] for vector drawable resources.
 */
@Composable
fun KalinChromaticPainterIcon(
    painter: Painter,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    tint: Color = KalinIridescentColors.SpecularWhite,
    aberrationOffset: Dp = 1.25.dp,
    aberrationAlpha: Float = 0.58f
) {
    Box(
        modifier = modifier.size(size + aberrationOffset * 2 + 2.dp),
        contentAlignment = Alignment.Center
    ) {
        // 3D drop extrusion shadow
        Icon(
            painter = painter,
            contentDescription = null,
            tint = KalinIridescentColors.ExtrusionDark.copy(alpha = 0.72f),
            modifier = Modifier
                .size(size)
                .offset(x = 0.dp, y = 1.6.dp)
        )
        // Cyan chromatic aberration ghost
        Icon(
            painter = painter,
            contentDescription = null,
            tint = KalinIridescentColors.Cyan.copy(alpha = aberrationAlpha),
            modifier = Modifier
                .size(size)
                .offset(x = -aberrationOffset, y = (-0.4).dp)
        )
        // Magenta/orchid chromatic aberration ghost
        Icon(
            painter = painter,
            contentDescription = null,
            tint = KalinIridescentColors.Orchid.copy(alpha = aberrationAlpha),
            modifier = Modifier
                .size(size)
                .offset(x = aberrationOffset, y = 0.5.dp)
        )
        // Crisp bright specular foreground glyph
        Icon(
            painter = painter,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(size)
        )
    }
}
