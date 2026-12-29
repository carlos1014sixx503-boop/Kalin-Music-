package com.unshoo.pixelmusic.presentation.navigation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.unshoo.pixelmusic.data.kalin.KalinTransitionStyle
import com.unshoo.pixelmusic.data.kalin.KalinVisualPreferences
import com.unshoo.pixelmusic.ui.theme.KalinGlassColors
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

private const val TRANSITION_STAGE_DURATION_MS = 560L

/**
 * Smooth cubic ease-out curve for crisp, unmistakable screen transitions.
 */
private fun easeOutCubic(t: Float): Float = 1f - (1f - t.coerceIn(0f, 1f)).pow(3)

/**
 * Smooth bell envelope (0 -> 1 -> 0) peaking near mid-transition for FX overlays.
 */
private fun bellCurve(t: Float): Float = sin((t.coerceIn(0f, 1f) * PI).toFloat())

/**
 * Battery-Saver-immune screen transition stage wrapping [NavHost].
 *
 * Drives real 3D perspective transforms (Carrusel), interlocking dual-curtain splits (Zipper),
 * and dramatic camera pullbacks (Zoom out) directly via [withFrameNanos], guaranteeing smooth
 * visible transitions even when Android Battery Saver sets ANIMATOR_DURATION_SCALE to 0.
 * Respects the user's in-app battery-saver toggle (reduceAnimationsEnabled).
 */
@Composable
fun KalinTransitionStage(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val visualState by KalinVisualPreferences.state.collectAsStateWithLifecycle()
    val previewPulse by KalinVisualPreferences.transitionPreviewPulse.collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    var lastRoute by remember { mutableStateOf<String?>(null) }
    var lastPulse by remember { mutableStateOf(previewPulse) }
    var transitionTrigger by remember { mutableStateOf(0) }
    var directionSign by remember { mutableFloatStateOf(1f) } // +1 forward, -1 backward
    var progress by remember { mutableFloatStateOf(1f) } // 0f start -> 1f settled
    var activeStyle by remember { mutableStateOf(visualState.transitionStyle) }

    // Detect real route changes or instant Settings preview taps
    LaunchedEffect(currentRoute, previewPulse, visualState.reduceAnimationsEnabled) {
        if (lastRoute == null && currentRoute != null) {
            lastRoute = currentRoute
            return@LaunchedEffect
        }
        val isPreviewTap = previewPulse != lastPulse
        val isRouteChange = currentRoute != null && currentRoute != lastRoute

        if (isPreviewTap) {
            lastPulse = previewPulse
        }
        if (isRouteChange) {
            val fromIdx = mainRootRouteIndex(lastRoute)
            val toIdx = mainRootRouteIndex(currentRoute)
            directionSign = when {
                fromIdx != null && toIdx != null && fromIdx != toIdx -> if (toIdx > fromIdx) 1f else -1f
                else -> 1f
            }
            lastRoute = currentRoute
        }

        if ((isRouteChange || isPreviewTap) && !visualState.reduceAnimationsEnabled) {
            activeStyle = visualState.transitionStyle
            transitionTrigger++
        } else if (visualState.reduceAnimationsEnabled) {
            progress = 1f
        }
    }

    // Drive transition progress directly with Choreographer frames (immune to ANIMATOR_DURATION_SCALE = 0)
    LaunchedEffect(transitionTrigger) {
        if (transitionTrigger == 0) return@LaunchedEffect
        progress = 0f
        var startNanos = -1L
        val durationNanos = TRANSITION_STAGE_DURATION_MS * 1_000_000L
        while (isActive) {
            var finished = false
            withFrameNanos { frameNanos ->
                if (startNanos < 0L) startNanos = frameNanos
                val elapsed = (frameNanos - startNanos).coerceAtLeast(0L)
                val raw = (elapsed.toFloat() / durationNanos.toFloat()).coerceIn(0f, 1f)
                progress = raw
                if (raw >= 1f) finished = true
            }
            if (finished) break
        }
        progress = 1f
    }

    val density = LocalDensity.current.density
    val palette = visualState.palette
    val eased = easeOutCubic(progress)
    val inv = 1f - eased
    val fxEnvelope = bellCurve(progress)

    Box(modifier = modifier.fillMaxSize()) {
        // Real active screen transform layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (progress >= 0.999f || visualState.reduceAnimationsEnabled) {
                        alpha = 1f
                        scaleX = 1f
                        scaleY = 1f
                        translationX = 0f
                        rotationY = 0f
                        return@graphicsLayer
                    }
                    when (activeStyle) {
                        KalinTransitionStyle.CAROUSEL -> {
                            // Unmistakable 3D rotating Carousel sweep
                            cameraDistance = 11.5f * density
                            rotationY = -directionSign * inv * 30f
                            translationX = directionSign * inv * size.width * 0.42f
                            val sc = 0.78f + 0.22f * eased
                            scaleX = sc
                            scaleY = sc
                            alpha = 0.45f + 0.55f * eased
                        }
                        KalinTransitionStyle.ZIPPER -> {
                            // Subtle crisp emergence behind the parting interlocking zipper curtains
                            val sc = 0.88f + 0.12f * eased
                            scaleX = sc
                            scaleY = sc
                            alpha = 0.35f + 0.65f * eased
                        }
                        KalinTransitionStyle.ZOOM_OUT -> {
                            // Dramatic cinematic Zoom Out pullback
                            val startScale = if (directionSign >= 0f) 1.44f else 0.58f
                            val sc = startScale + (1f - startScale) * eased
                            scaleX = sc
                            scaleY = sc
                            alpha = 0.25f + 0.75f * eased
                        }
                    }
                }
        ) {
            content()
        }

        // Dedicated transition FX overlay (always non-interactive, disappears completely once settled)
        if (progress < 0.998f && !visualState.reduceAnimationsEnabled) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (w <= 1f || h <= 1f) return@Canvas

                when (activeStyle) {
                    KalinTransitionStyle.CAROUSEL -> {
                        // Sweeping vertical holographic specular sheen across the turning carousel edge
                        val edgeX = if (directionSign >= 0f) {
                            w * (1f - eased * 1.15f)
                        } else {
                            w * (eased * 1.15f - 0.15f)
                        }
                        val bandW = w * 0.28f
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    palette.accentGlow.copy(alpha = 0.22f * fxEnvelope),
                                    palette.primaryGlow.copy(alpha = 0.30f * fxEnvelope),
                                    Color.Transparent
                                ),
                                startX = edgeX - bandW,
                                endX = edgeX + bandW
                            )
                        )
                    }

                    KalinTransitionStyle.ZIPPER -> {
                        // Iconic interlocking Aqua Cyan & Nova Violet Zipper unzipping vertically!
                        val teethCount = 16
                        val toothH = h / teethCount.toFloat()
                        val toothW = 22.dp.toPx()
                        val zipHeadY = h * (0.06f + 0.96f * progress).coerceIn(0f, 1.05f)
                        val centerX = w * 0.5f

                        for (i in 0 until teethCount) {
                            val topY = i * toothH
                            val midY = topY + toothH * 0.5f
                            // Teeth above the zip head unzip apart left/right; below stay interlocked
                            val localOpen = ((zipHeadY - midY) / (h * 0.24f)).coerceIn(0f, 1f)
                            val openEased = easeOutCubic(localOpen)
                            val gap = (w * 0.56f) * openEased

                            val leftPanelRightEdge = (centerX - gap).coerceAtLeast(0f)
                            val rightPanelLeftEdge = (centerX + gap).coerceAtMost(w)
                            val panelAlpha = (1f - openEased * 0.85f).coerceIn(0f, 0.96f)

                            if (leftPanelRightEdge > 1f) {
                                drawRect(
                                    color = KalinGlassColors.MidnightLyricsBase.copy(alpha = panelAlpha),
                                    topLeft = Offset(0f, topY),
                                    size = Size(leftPanelRightEdge, toothH + 1f)
                                )
                            }
                            if (rightPanelLeftEdge < w - 1f) {
                                drawRect(
                                    color = KalinGlassColors.MidnightLyricsBase.copy(alpha = panelAlpha),
                                    topLeft = Offset(rightPanelLeftEdge, topY),
                                    size = Size(w - rightPanelLeftEdge, toothH + 1f)
                                )
                            }

                            // Interlocking glowing metallic teeth along both edges
                            val isLeftTooth = i % 2 == 0
                            val toothColor = if (isLeftTooth) palette.primaryGlow else palette.accentGlow
                            val toothAlpha = (0.92f * (1f - openEased * 0.55f)).coerceIn(0f, 0.95f)
                            if (isLeftTooth && leftPanelRightEdge > 0f) {
                                drawRoundRect(
                                    color = toothColor.copy(alpha = toothAlpha),
                                    topLeft = Offset(leftPanelRightEdge - toothW * 0.2f, topY + toothH * 0.16f),
                                    size = Size(toothW, toothH * 0.68f),
                                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                                )
                            } else if (!isLeftTooth && rightPanelLeftEdge < w) {
                                drawRoundRect(
                                    color = toothColor.copy(alpha = toothAlpha),
                                    topLeft = Offset(rightPanelLeftEdge - toothW * 0.8f, topY + toothH * 0.16f),
                                    size = Size(toothW, toothH * 0.68f),
                                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                                )
                            }
                        }

                        // Glowing zipper slider / pull-tab racing down the seam
                        if (progress < 0.92f) {
                            val glowR = 54.dp.toPx()
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFFF3F7FF).copy(alpha = 0.88f * fxEnvelope),
                                        palette.primaryGlow.copy(alpha = 0.62f * fxEnvelope),
                                        palette.accentGlow.copy(alpha = 0.30f * fxEnvelope),
                                        Color.Transparent
                                    ),
                                    center = Offset(centerX, zipHeadY),
                                    radius = glowR
                                ),
                                radius = glowR,
                                center = Offset(centerX, zipHeadY)
                            )
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(palette.primaryGlow, lerp(palette.primaryGlow, Color.White, 0.5f), palette.accentGlow)
                                ),
                                topLeft = Offset(centerX - 10.dp.toPx(), zipHeadY - 18.dp.toPx()),
                                size = Size(20.dp.toPx(), 36.dp.toPx()),
                                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                            )
                        }
                    }

                    KalinTransitionStyle.ZOOM_OUT -> {
                        // Atmospheric radial depth pulse zooming around the frame perimeter
                        val ringRadius = (maxOf(w, h) * (0.42f + 0.55f * eased)).coerceAtLeast(1f)
                        drawRect(
                            brush = Brush.radialGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Transparent,
                                    0.58f to Color.Transparent,
                                    0.85f to palette.accentGlow.copy(alpha = 0.24f * fxEnvelope),
                                    1.0f to palette.primaryGlow.copy(alpha = 0.32f * fxEnvelope)
                                ),
                                center = Offset(w * 0.5f, h * 0.5f),
                                radius = ringRadius
                            )
                        )
                    }
                }
            }
        }
    }
}
