package com.unshoo.pixelmusic.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object KalinExactTokens {
    val DeepObsidian = Color(0xFF04071D)
    val MidnightNavy = Color(0xFF050922)
    val ElectricCyan = Color(0xFF22E3EE)
    val IceWhite = Color(0xFFF0F6FF)
    val RoyalBlue = Color(0xFF1D4ED8)
    val ElectricIndigo = Color(0xFF6366F1)
    val NeonViolet = Color(0xFF9333EA)
    val HotMagenta = Color(0xFFB04BFF)
    val VividFuchsia = Color(0xFFD946EF)
    val CoolSilver = Color(0xFFCBD5E1)
    val DockBodyDark = Color(0xFF080E2A)
    val DockInnerSheen = Color(0xFF18254A)
}

@Composable
fun rememberVortexPhase(durationMillis: Int = 5400): Float {
    val crispDuration = (durationMillis * 0.55f).toInt().coerceIn(2000, 4800)
    return rememberKalinFrameAngle(durationMillis = crispDuration)
}

/**
 * Transparent frosted Liquid Glass stadium capsule matching the user's clear glass reference:
 * lets background colors, album art, and gradients shine clearly through the glass with zero
 * opaque black fill, subtle milky frosting, fine grain texture, and a crisp specular white rim.
 */
fun Modifier.kalinSmokedDockCapsule(): Modifier = this.drawBehind {
    val w = size.width
    val h = size.height
    val radius = h / 2f
    val corner = CornerRadius(radius, radius)

    // Clear transparent frosted glass base (no opaque black under-rect!)
    drawRoundRect(
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color(0xFF32343A).copy(alpha = 0.28f),
                0.30f to Color(0xFF1F2126).copy(alpha = 0.22f),
                0.75f to Color(0xFF1C1E23).copy(alpha = 0.24f),
                1.0f to Color(0xFF2B2D33).copy(alpha = 0.30f)
            )
        ),
        cornerRadius = corner
    )

    // Delicate milky frosted-glass light veil (gives clear glass visibility without turning black)
    drawRoundRect(
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = 0.16f),
                0.28f to Color.White.copy(alpha = 0.06f),
                0.72f to Color.White.copy(alpha = 0.04f),
                1.0f to Color.White.copy(alpha = 0.10f)
            )
        ),
        cornerRadius = corner
    )

    // Subtle frosted micro-grain texture for tactile glass finish
    drawRoundRect(
        brush = KalinGrainTileCache.getBrush(),
        cornerRadius = corner,
        alpha = 0.20f
    )

    // Soft upper-left refraction highlight
    drawRoundRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.14f),
                Color.Transparent
            ),
            center = Offset(w * 0.16f, 0f),
            radius = h * 1.45f
        ),
        cornerRadius = corner
    )

    // Crisp single 1dp translucent white specular glass rim
    drawRoundRect(
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = 0.46f),
                0.26f to Color.White.copy(alpha = 0.20f),
                0.55f to Color.White.copy(alpha = 0.10f),
                0.82f to Color.White.copy(alpha = 0.20f),
                1.0f to Color.White.copy(alpha = 0.36f)
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        ),
        cornerRadius = corner,
        style = Stroke(width = 1.05.dp.toPx())
    )
}

/**
 * Matching clear transparent frosted Liquid Glass stadium capsule for the floating Mini-Player,
 * letting the background shine through with a soft translucent tint from the active album art.
 */
fun Modifier.kalinLiquidGlassMiniPlayerCapsule(ambientTint: Color): Modifier = this.drawBehind {
    val w = size.width
    val h = size.height
    val radius = h / 2f
    val corner = CornerRadius(radius, radius)

    // Clear transparent frosted glass base (no opaque black under-rect!)
    drawRoundRect(
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color(0xFF34363C).copy(alpha = 0.28f),
                0.30f to Color(0xFF202227).copy(alpha = 0.22f),
                0.76f to Color(0xFF1D1F24).copy(alpha = 0.24f),
                1.0f to Color(0xFF2C2E34).copy(alpha = 0.30f)
            )
        ),
        cornerRadius = corner
    )

    // Delicate milky frosted-glass light veil
    drawRoundRect(
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = 0.16f),
                0.30f to Color.White.copy(alpha = 0.06f),
                0.74f to Color.White.copy(alpha = 0.04f),
                1.0f to Color.White.copy(alpha = 0.10f)
            )
        ),
        cornerRadius = corner
    )

    // Soft translucent artwork tint wash behind the left thumbnail
    drawRoundRect(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to ambientTint.copy(alpha = 0.26f),
                0.48f to ambientTint.copy(alpha = 0.11f),
                1.0f to Color.Transparent
            ),
            center = Offset(h * 0.90f, h * 0.50f),
            radius = h * 2.05f
        ),
        cornerRadius = corner
    )

    // Subtle frosted micro-grain texture
    drawRoundRect(
        brush = KalinGrainTileCache.getBrush(),
        cornerRadius = corner,
        alpha = 0.20f
    )

    // Soft upper-left refraction highlight
    drawRoundRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.14f),
                Color.Transparent
            ),
            center = Offset(w * 0.14f, 0f),
            radius = h * 1.4f
        ),
        cornerRadius = corner
    )

    // Crisp single 1dp translucent white specular glass rim
    drawRoundRect(
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = 0.44f),
                0.26f to Color.White.copy(alpha = 0.18f),
                0.56f to Color.White.copy(alpha = 0.10f),
                0.84f to Color.White.copy(alpha = 0.18f),
                1.0f to Color.White.copy(alpha = 0.34f)
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        ),
        cornerRadius = corner,
        style = Stroke(width = 1.05.dp.toPx())
    )
}

/**
 * Reusable clear translucent frosted Liquid Glass rounded-rect panel matching the floating dock
 * and mini-player so menus and dialogs share the exact transparent glass aesthetic.
 */
fun Modifier.kalinFrostedGlassPanel(
    cornerRadius: Dp = 28.dp
): Modifier = this.drawBehind {
    val w = size.width
    val h = size.height
    val rPx = cornerRadius.toPx()
    val corner = CornerRadius(rPx, rPx)

    // Clear transparent frosted glass base (no opaque dark fill!)
    drawRoundRect(
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color(0xFF34363E).copy(alpha = 0.30f),
                0.35f to Color(0xFF1F2127).copy(alpha = 0.24f),
                0.78f to Color(0xFF1B1D23).copy(alpha = 0.26f),
                1.0f to Color(0xFF2B2D35).copy(alpha = 0.32f)
            )
        ),
        cornerRadius = corner
    )

    // Delicate milky frosted-glass veil for crisp text readability on vibrant backgrounds
    drawRoundRect(
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = 0.16f),
                0.26f to Color.White.copy(alpha = 0.06f),
                0.76f to Color.White.copy(alpha = 0.04f),
                1.0f to Color.White.copy(alpha = 0.10f)
            )
        ),
        cornerRadius = corner
    )

    // Subtle frosted micro-grain texture
    drawRoundRect(
        brush = KalinGrainTileCache.getBrush(),
        cornerRadius = corner,
        alpha = 0.20f
    )

    // Soft upper-left refraction highlight
    drawRoundRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.14f),
                Color.Transparent
            ),
            center = Offset(w * 0.18f, 0f),
            radius = maxOf(w, h) * 0.72f
        ),
        cornerRadius = corner
    )

    // Crisp single 1dp translucent white specular glass rim
    drawRoundRect(
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = 0.46f),
                0.28f to Color.White.copy(alpha = 0.20f),
                0.56f to Color.White.copy(alpha = 0.10f),
                0.82f to Color.White.copy(alpha = 0.20f),
                1.0f to Color.White.copy(alpha = 0.36f)
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        ),
        cornerRadius = corner,
        style = Stroke(width = 1.05.dp.toPx())
    )
}


/**
 * Exact Reference Image 1: Active bottom dock tab indicator — animated swirling neon magenta/violet
 * vortex energy ring around a dark cosmic core with bright pink-white filaments and outer bloom.
 */
@Composable
fun KalinVortexNavRing(
    modifier: Modifier = Modifier
) {
    val clockState = LocalKalinFrameMillis.current
    val fallbackPhase = if (clockState == null) rememberVortexPhase(durationMillis = 4800) else 0f

    Canvas(modifier = modifier) {
        val phase = if (clockState != null) {
            computeKalinAngle(clockState.value, 2640)
        } else {
            fallbackPhase
        }
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = minOf(size.width, size.height) * 0.44f

        // Outer neon magenta/violet bloom spilling onto the smoked dock
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to KalinExactTokens.HotMagenta.copy(alpha = 0.48f),
                    0.50f to KalinExactTokens.NeonViolet.copy(alpha = 0.42f),
                    0.78f to KalinExactTokens.ElectricIndigo.copy(alpha = 0.18f),
                    1.0f to Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = r * 1.95f
            ),
            radius = r * 1.95f,
            center = Offset(cx, cy)
        )

        // Deep cosmic dark core
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF28083B).copy(alpha = 0.90f),
                    Color(0xFF0A0318).copy(alpha = 0.94f),
                    Color(0xFF030109)
                ),
                center = Offset(cx, cy),
                radius = r * 0.96f
            ),
            radius = r * 0.96f,
            center = Offset(cx, cy)
        )

        // Outer glass containment rim
        drawCircle(
            brush = Brush.sweepGradient(
                colors = listOf(
                    KalinExactTokens.VividFuchsia.copy(alpha = 0.85f),
                    KalinExactTokens.NeonViolet.copy(alpha = 0.50f),
                    Color.White.copy(alpha = 0.72f),
                    KalinExactTokens.HotMagenta.copy(alpha = 0.92f),
                    KalinExactTokens.VividFuchsia.copy(alpha = 0.85f)
                ),
                center = Offset(cx, cy)
            ),
            radius = r * 1.04f,
            center = Offset(cx, cy),
            style = Stroke(width = 1.6.dp.toPx())
        )

        // Swirling plasma vortex ribbons
        rotate(degrees = phase, pivot = Offset(cx, cy)) {
            drawVortexFilament(cx, cy, r * 0.92f, 0f, 155f, 3.8.dp.toPx(), KalinExactTokens.HotMagenta.copy(alpha = 0.95f))
            drawVortexFilament(cx, cy, r * 0.86f, 180f, 150f, 3.2.dp.toPx(), KalinExactTokens.NeonViolet.copy(alpha = 0.95f))
            drawVortexFilament(cx, cy, r * 0.78f, 35f, 110f, 2.0.dp.toPx(), Color(0xFFFFD6FC).copy(alpha = 0.96f))
            drawVortexFilament(cx, cy, r * 0.82f, 215f, 95f, 1.8.dp.toPx(), Color.White.copy(alpha = 0.86f))
        }
        rotate(degrees = -phase * 0.75f, pivot = Offset(cx, cy)) {
            drawVortexFilament(cx, cy, r * 0.72f, 90f, 130f, 2.2.dp.toPx(), KalinExactTokens.VividFuchsia.copy(alpha = 0.88f))
            drawVortexFilament(cx, cy, r * 0.68f, 270f, 115f, 1.5.dp.toPx(), KalinExactTokens.ElectricCyan.copy(alpha = 0.45f))
        }
    }
}

/**
 * Exact Reference Image 1: Center Play/Pause crystal sphere with thick translucent ice-blue/violet
 * glass bezel, bright white specular arcs, animated swirling cyan/blue/violet/magenta plasma vortex,
 * and crisp hollow white outlined Pause bars (||) or Play triangle.
 */
@Composable
fun KalinVortexPlayPauseOrb(
    isPlaying: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clockState = LocalKalinFrameMillis.current
    val fallbackPhase = if (clockState == null) {
        rememberVortexPhase(durationMillis = if (isPlaying) 4200 else 7800)
    } else {
        0f
    }
    val orbDurationMs = if (isPlaying) 2310 else 4290
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .semantics { this.contentDescription = contentDescription }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = false, color = KalinExactTokens.VividFuchsia),
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val phase = if (clockState != null) {
                computeKalinAngle(clockState.value, orbDurationMs)
            } else {
                fallbackPhase
            }
            val cx = size.width / 2f
            val cy = size.height / 2f
            val r = minOf(size.width, size.height) * 0.46f

            // Outer ambient neon orchid purple + electric turquoise halo matching reference orb
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to KalinExactTokens.HotMagenta.copy(alpha = if (isPlaying) 0.50f else 0.34f),
                        0.52f to KalinExactTokens.NeonViolet.copy(alpha = if (isPlaying) 0.38f else 0.24f),
                        0.80f to KalinExactTokens.ElectricCyan.copy(alpha = 0.22f),
                        1.0f to Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = r * 1.54f
                ),
                radius = r * 1.54f,
                center = Offset(cx, cy)
            )

            // Outer translucent midnight-navy glass shell
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFF050922),
                        0.70f to Color(0xFF090E30),
                        0.88f to Color(0xFF3B1270).copy(alpha = 0.62f),
                        0.96f to KalinExactTokens.HotMagenta.copy(alpha = 0.52f),
                        1.0f to KalinExactTokens.HotMagenta.copy(alpha = 0.85f)
                    ),
                    center = Offset(cx, cy),
                    radius = r
                ),
                radius = r,
                center = Offset(cx, cy)
            )

            // Deep midnight vortex core inside inner turquoise ring
            val coreR = r * 0.82f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF141046),
                        Color(0xFF070B28),
                        Color(0xFF04071D)
                    ),
                    center = Offset(cx, cy),
                    radius = coreR
                ),
                radius = coreR,
                center = Offset(cx, cy)
            )

            // Swirling multi-color plasma nebula vortex (turquoise, electric blue, neon orchid purple)
            rotate(degrees = phase, pivot = Offset(cx, cy)) {
                drawVortexFilament(cx, cy, coreR * 0.88f, 10f, 165f, 4.0.dp.toPx(), KalinExactTokens.HotMagenta.copy(alpha = 0.90f))
                drawVortexFilament(cx, cy, coreR * 0.84f, 185f, 155f, 3.8.dp.toPx(), KalinExactTokens.ElectricCyan.copy(alpha = 0.92f))
                drawVortexFilament(cx, cy, coreR * 0.72f, 45f, 130f, 2.6.dp.toPx(), KalinExactTokens.NeonViolet.copy(alpha = 0.90f))
                drawVortexFilament(cx, cy, coreR * 0.70f, 225f, 135f, 2.6.dp.toPx(), KalinExactTokens.ElectricCyan.copy(alpha = 0.95f))
                drawVortexFilament(cx, cy, coreR * 0.62f, 62f, 92f, 1.4.dp.toPx(), Color(0xFFF3D5FF).copy(alpha = 0.92f))
                drawVortexFilament(cx, cy, coreR * 0.60f, 240f, 88f, 1.4.dp.toPx(), KalinExactTokens.IceWhite.copy(alpha = 0.92f))
            }
            rotate(degrees = -phase * 0.65f, pivot = Offset(cx, cy)) {
                drawVortexFilament(cx, cy, coreR * 0.56f, 120f, 140f, 2.0.dp.toPx(), KalinExactTokens.ElectricCyan.copy(alpha = 0.78f))
                drawVortexFilament(cx, cy, coreR * 0.54f, 300f, 135f, 2.0.dp.toPx(), KalinExactTokens.HotMagenta.copy(alpha = 0.78f))
            }

            // Inner dark vignette to keep center outlined icon ultra-crisp
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFF04071D).copy(alpha = 0.84f),
                        0.60f to Color(0xFF060A24).copy(alpha = 0.44f),
                        1.0f to Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = coreR * 0.72f
                ),
                radius = coreR * 0.72f,
                center = Offset(cx, cy)
            )

            // Concentric OUTER glowing neon orchid purple ring (spins subtly!)
            drawCircle(
                color = KalinExactTokens.HotMagenta.copy(alpha = 0.34f),
                radius = r,
                center = Offset(cx, cy),
                style = Stroke(width = 6.dp.toPx())
            )
            rotate(degrees = phase * 0.85f, pivot = Offset(cx, cy)) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            KalinExactTokens.HotMagenta.copy(alpha = 0.96f),
                            KalinExactTokens.VividFuchsia.copy(alpha = 0.90f),
                            KalinExactTokens.NeonViolet.copy(alpha = 0.78f),
                            Color(0xFFE9C4FF).copy(alpha = 0.96f),
                            KalinExactTokens.HotMagenta.copy(alpha = 0.96f)
                        ),
                        center = Offset(cx, cy)
                    ),
                    radius = r,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.4.dp.toPx())
                )
            }

            // Concentric INNER glowing electric turquoise ring (counter-rotates!)
            val innerRingR = r * 0.82f
            drawCircle(
                color = KalinExactTokens.ElectricCyan.copy(alpha = 0.30f),
                radius = innerRingR,
                center = Offset(cx, cy),
                style = Stroke(width = 5.dp.toPx())
            )
            rotate(degrees = -phase, pivot = Offset(cx, cy)) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            KalinExactTokens.ElectricCyan.copy(alpha = 0.98f),
                            Color(0xFFB8FCFF).copy(alpha = 0.96f),
                            Color(0xFF0EA5E9).copy(alpha = 0.76f),
                            KalinExactTokens.ElectricCyan.copy(alpha = 0.98f)
                        ),
                        center = Offset(cx, cy)
                    ),
                    radius = innerRingR,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.1.dp.toPx())
                )
            }

            // Crisp bright specular orbiting glint arcs
            rotate(degrees = phase, pivot = Offset(cx, cy)) {
                drawArc(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFFFFD8FF).copy(alpha = 0.96f),
                            Color.Transparent
                        )
                    ),
                    startAngle = 198f,
                    sweepAngle = 72f,
                    useCenter = false,
                    topLeft = Offset(cx - r * 0.99f, cy - r * 0.99f),
                    size = Size(r * 1.98f, r * 1.98f),
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            rotate(degrees = -phase * 1.1f, pivot = Offset(cx, cy)) {
                drawArc(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            KalinExactTokens.ElectricCyan.copy(alpha = 0.92f),
                            KalinExactTokens.IceWhite.copy(alpha = 0.88f),
                            Color.Transparent
                        )
                    ),
                    startAngle = 22f,
                    sweepAngle = 68f,
                    useCenter = false,
                    topLeft = Offset(cx - innerRingR, cy - innerRingR),
                    size = Size(innerRingR * 2f, innerRingR * 2f),
                    style = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Center glyph: crisp HOLLOW OUTLINED white Pause bars (||) or Play triangle matching Ref Image 1
            val glyphGlow = Stroke(width = 4.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val glyphStroke = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            if (isPlaying) {
                val barW = r * 0.22f
                val barH = r * 0.56f
                val gap = r * 0.14f
                val cr = CornerRadius(barW / 2f, barW / 2f)
                val leftPos = Offset(cx - gap / 2f - barW, cy - barH / 2f)
                val rightPos = Offset(cx + gap / 2f, cy - barH / 2f)
                val barSize = Size(barW, barH)

                drawRoundRect(KalinExactTokens.ElectricCyan.copy(alpha = 0.45f), leftPos, barSize, cr, style = glyphGlow)
                drawRoundRect(KalinExactTokens.VividFuchsia.copy(alpha = 0.40f), rightPos, barSize, cr, style = glyphGlow)
                drawRoundRect(KalinExactTokens.IceWhite, leftPos, barSize, cr, style = glyphStroke)
                drawRoundRect(KalinExactTokens.IceWhite, rightPos, barSize, cr, style = glyphStroke)
            } else {
                val halfH = r * 0.30f
                val wTri = r * 0.48f
                val shiftX = r * 0.06f
                val triPath = Path().apply {
                    moveTo(cx - wTri * 0.46f + shiftX, cy - halfH)
                    lineTo(cx + wTri * 0.54f + shiftX, cy)
                    lineTo(cx - wTri * 0.46f + shiftX, cy + halfH)
                    close()
                }
                drawPath(triPath, color = KalinExactTokens.ElectricCyan.copy(alpha = 0.46f), style = glyphGlow)
                drawPath(triPath, color = KalinExactTokens.IceWhite, style = glyphStroke)
            }
        }
    }
}

private fun DrawScope.drawVortexFilament(
    cx: Float,
    cy: Float,
    radius: Float,
    startAngle: Float,
    sweepAngle: Float,
    strokeWidth: Float,
    color: Color
) {
    val path = Path()
    val steps = 28
    for (i in 0..steps) {
        val t = i.toFloat() / steps
        val angleDeg = startAngle + sweepAngle * t
        val rad = angleDeg * (PI / 180.0)
        // Spiral inward subtly so it genuinely swirls like a plasma vortex
        val spiralR = radius * (1.0f - t * 0.24f)
        val x = cx + cos(rad).toFloat() * spiralR
        val y = cy + sin(rad).toFloat() * spiralR
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(
        path = path,
        brush = Brush.linearGradient(
            colors = listOf(Color.Transparent, color, color.copy(alpha = 0.28f)),
            start = Offset(cx - radius, cy - radius),
            end = Offset(cx + radius, cy + radius)
        ),
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
    )
}

/**
 * Exact Reference Image 1: Molded 3D translucent beveled crystal glass skip triangle (|< / >|).
 * NO circular container behind it — only the sculpted beveled crystal arrowhead + bar!
 */
@Composable
fun KalinGlassSkipButton(
    isNext: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    glyphSize: Dp = 32.dp
) {
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .semantics { this.contentDescription = contentDescription }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = false, radius = 32.dp, color = KalinExactTokens.ElectricCyan),
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(glyphSize + 10.dp)) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            val dir = if (isNext) 1f else -1f

            val triSpan = w * 0.44f
            val halfH = h * 0.34f
            val triOffset = -dir * w * 0.06f

            // Outer sculpted rounded glass triangle path
            val triPath = Path().apply {
                moveTo(cx - dir * triSpan * 0.55f + triOffset, cy - halfH)
                lineTo(cx + dir * triSpan * 0.62f + triOffset, cy)
                lineTo(cx - dir * triSpan * 0.55f + triOffset, cy + halfH)
                close()
            }

            // Inner beveled facet path
            val innerScale = 0.60f
            val innerPath = Path().apply {
                moveTo(cx - dir * triSpan * 0.55f * innerScale + triOffset, cy - halfH * innerScale)
                lineTo(cx + dir * triSpan * 0.62f * innerScale + triOffset, cy)
                lineTo(cx - dir * triSpan * 0.55f * innerScale + triOffset, cy + halfH * innerScale)
                close()
            }

            // Vertical crystal skip bar at the tip
            val barW = w * 0.105f
            val barH = h * 0.64f
            val barX = if (isNext) cx + w * 0.21f else cx - w * 0.21f - barW
            val barTop = cy - barH / 2f
            val barCorner = CornerRadius(barW / 2f, barW / 2f)

            // Soft cyan/blue outer edge glow behind crystal
            drawPath(
                path = triPath,
                color = KalinExactTokens.ElectricCyan.copy(alpha = 0.28f),
                style = Stroke(width = 7.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round)
            )
            drawRoundRect(
                color = KalinExactTokens.ElectricCyan.copy(alpha = 0.26f),
                topLeft = Offset(barX, barTop),
                size = Size(barW, barH),
                cornerRadius = barCorner,
                style = Stroke(width = 5.dp.toPx())
            )

            // Smoky dark translucent crystal body fill
            val glassFill = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFBBD7F8).copy(alpha = 0.34f),
                    Color(0xFF1E2949).copy(alpha = 0.72f),
                    Color(0xFF0A0D1F).copy(alpha = 0.88f),
                    KalinExactTokens.ElectricCyan.copy(alpha = 0.28f)
                ),
                start = Offset(cx - w * 0.3f, cy - h * 0.35f),
                end = Offset(cx + w * 0.3f, cy + h * 0.35f)
            )
            drawPath(path = triPath, brush = glassFill)
            drawRoundRect(
                brush = glassFill,
                topLeft = Offset(barX, barTop),
                size = Size(barW, barH),
                cornerRadius = barCorner
            )

            // Outer thick rounded beveled rim
            val rimBrush = Brush.linearGradient(
                colors = listOf(
                    KalinExactTokens.IceWhite.copy(alpha = 0.94f),
                    Color(0xFF94A3B8).copy(alpha = 0.48f),
                    KalinExactTokens.ElectricCyan.copy(alpha = 0.76f)
                ),
                start = Offset(cx - w * 0.35f, cy - h * 0.4f),
                end = Offset(cx + w * 0.35f, cy + h * 0.4f)
            )
            drawPath(
                path = triPath,
                brush = rimBrush,
                style = Stroke(width = 2.6.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round)
            )
            drawRoundRect(
                brush = rimBrush,
                topLeft = Offset(barX, barTop),
                size = Size(barW, barH),
                cornerRadius = barCorner,
                style = Stroke(width = 2.0.dp.toPx())
            )

            // Inner refracted glass bevel facet
            drawPath(
                path = innerPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.56f),
                        KalinExactTokens.ElectricCyan.copy(alpha = 0.26f)
                    )
                ),
                style = Stroke(width = 1.1.dp.toPx(), join = StrokeJoin.Round)
            )
        }
    }
}

/**
 * Exact Reference Image 1 & Image 2: Song list row circular smoked-glass Play orb
 * with crisp white-blue top-left crescent rim, soft cyan bottom glow, and solid crisp white triangle.
 */
@Composable
fun KalinSongPlayOrb(
    contentDescription: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    orbSize: Dp = 40.dp
) {
    val clockState = LocalKalinFrameMillis.current
    val fallbackPhase = if (clockState == null) rememberVortexPhase(durationMillis = 5200) else 0f
    val clickMod = if (onClick != null) {
        Modifier.clickable(
            role = Role.Button,
            onClick = onClick
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .size(48.dp)
            .then(clickMod)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(orbSize)) {
            val phase = if (clockState != null) {
                computeKalinAngle(clockState.value, 2860)
            } else {
                fallbackPhase
            }
            val cx = size.width / 2f
            val cy = size.height / 2f
            val r = minOf(size.width, size.height) * 0.46f

            // Subtle outer electric blue/violet glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        KalinExactTokens.ElectricCyan.copy(alpha = 0.28f),
                        KalinExactTokens.NeonViolet.copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = r * 1.44f
                ),
                radius = r * 1.44f,
                center = Offset(cx, cy)
            )

            // Smoked midnight-blue glass sphere fill
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFF1A214A).copy(alpha = 0.90f),
                        0.68f to Color(0xFF0A0D22).copy(alpha = 0.93f),
                        1.0f to Color(0xFF040511).copy(alpha = 0.97f)
                    ),
                    center = Offset(cx - r * 0.18f, cy - r * 0.22f),
                    radius = r * 1.1f
                ),
                radius = r,
                center = Offset(cx, cy)
            )

            // Spinning neon cyan-violet-fuchsia rim energy ring
            rotate(degrees = phase, pivot = Offset(cx, cy)) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            KalinExactTokens.IceWhite.copy(alpha = 0.90f),
                            KalinExactTokens.ElectricCyan.copy(alpha = 0.85f),
                            KalinExactTokens.RoyalBlue.copy(alpha = 0.25f),
                            KalinExactTokens.NeonViolet.copy(alpha = 0.72f),
                            KalinExactTokens.VividFuchsia.copy(alpha = 0.65f),
                            KalinExactTokens.IceWhite.copy(alpha = 0.90f)
                        ),
                        center = Offset(cx, cy)
                    ),
                    radius = r,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.6.dp.toPx())
                )
            }

            // Orbiting bright cyan/white energy arc comet
            rotate(degrees = phase, pivot = Offset(cx, cy)) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            KalinExactTokens.ElectricCyan.copy(alpha = 0.92f),
                            KalinExactTokens.IceWhite.copy(alpha = 0.98f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy)
                    ),
                    startAngle = 0f,
                    sweepAngle = 82f,
                    useCenter = false,
                    topLeft = Offset(cx - r * 0.94f, cy - r * 0.94f),
                    size = Size(r * 1.88f, r * 1.88f),
                    style = Stroke(width = 2.1.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Counter-rotating soft magenta inner shimmer arc
            rotate(degrees = -phase * 0.7f, pivot = Offset(cx, cy)) {
                drawArc(
                    color = KalinExactTokens.VividFuchsia.copy(alpha = 0.58f),
                    startAngle = 120f,
                    sweepAngle = 56f,
                    useCenter = false,
                    topLeft = Offset(cx - r * 0.78f, cy - r * 0.78f),
                    size = Size(r * 1.56f, r * 1.56f),
                    style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Solid crisp white right-facing play triangle
            val halfH = r * 0.36f
            val wTri = r * 0.56f
            val shiftX = r * 0.07f
            val triPath = Path().apply {
                moveTo(cx - wTri * 0.45f + shiftX, cy - halfH)
                lineTo(cx + wTri * 0.55f + shiftX, cy)
                lineTo(cx - wTri * 0.45f + shiftX, cy + halfH)
                close()
            }
            drawPath(path = triPath, color = KalinExactTokens.IceWhite)
        }
    }
}

/**
 * Exact Reference Image 2: Top bar circular glass orb (Search / Bell / Cloud / Settings / Back / Queue)
 * — dark midnight-blue sphere with thick glowing electric indigo/cyan-white outer ring
 * and bright icy-white crescent highlights top-left & bottom-right.
 */
fun Modifier.kalinNeonGlassOrb(
    angleDegrees: Float = 0f
): Modifier = this
    .clip(CircleShape)
    .drawBehind {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = minOf(size.width, size.height) * 0.48f

        // Outer electric indigo/cyan bloom
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.55f to KalinExactTokens.ElectricIndigo.copy(alpha = 0.34f),
                    0.82f to KalinExactTokens.ElectricCyan.copy(alpha = 0.16f),
                    1.0f to Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = r * 1.32f
            ),
            radius = r * 1.32f,
            center = Offset(cx, cy)
        )

        // Midnight-blue smoked glass fill
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color(0xFF141538).copy(alpha = 0.90f),
                    0.65f to Color(0xFF090A1F).copy(alpha = 0.94f),
                    1.0f to Color(0xFF040512).copy(alpha = 0.98f)
                ),
                center = Offset(cx - r * 0.16f, cy - r * 0.16f),
                radius = r * 1.1f
            ),
            radius = r,
            center = Offset(cx, cy)
        )

        // Electric indigo-cyan-white glass rim spinning smoothly 360°
        rotate(degrees = angleDegrees, pivot = Offset(cx, cy)) {
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        KalinExactTokens.IceWhite.copy(alpha = 0.92f),
                        KalinExactTokens.ElectricCyan.copy(alpha = 0.78f),
                        KalinExactTokens.ElectricIndigo.copy(alpha = 0.50f),
                        KalinExactTokens.NeonViolet.copy(alpha = 0.68f),
                        KalinExactTokens.VividFuchsia.copy(alpha = 0.64f),
                        KalinExactTokens.IceWhite.copy(alpha = 0.92f)
                    ),
                    center = Offset(cx, cy)
                ),
                radius = r - 0.8.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(width = 1.75.dp.toPx())
            )
        }

        // Orbiting icy-white & cyan energy comet glints
        rotate(degrees = angleDegrees, pivot = Offset(cx, cy)) {
            drawArc(
                color = KalinExactTokens.IceWhite.copy(alpha = 0.96f),
                startAngle = 196f,
                sweepAngle = 64f,
                useCenter = false,
                topLeft = Offset(cx - r + 1.2.dp.toPx(), cy - r + 1.2.dp.toPx()),
                size = Size((r - 1.2.dp.toPx()) * 2f, (r - 1.2.dp.toPx()) * 2f),
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        rotate(degrees = -angleDegrees * 0.75f, pivot = Offset(cx, cy)) {
            drawArc(
                color = KalinExactTokens.ElectricCyan.copy(alpha = 0.82f),
                startAngle = 18f,
                sweepAngle = 56f,
                useCenter = false,
                topLeft = Offset(cx - r + 1.2.dp.toPx(), cy - r + 1.2.dp.toPx()),
                size = Size((r - 1.2.dp.toPx()) * 2f, (r - 1.2.dp.toPx()) * 2f),
                style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }

/**
 * Exact Reference Image 2: Category / Filter chips.
 * - Selected ("All"): luminous electric violet-blue-magenta glowing pill + outer bloom + white-cyan rim.
 * - Unselected: dark navy-obsidian glass pill + crisp glowing cyan-blue glass rim + white specular glints.
 */
fun Modifier.kalinElectricChip(
    selected: Boolean,
    angleDegrees: Float = 0f
): Modifier = this.drawBehind {
    val w = size.width
    val h = size.height
    val corner = CornerRadius(h / 2f, h / 2f)

    if (selected) {
        // Outer luminous electric violet/blue bloom halo
        drawRoundRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to KalinExactTokens.ElectricIndigo.copy(alpha = 0.60f),
                    0.55f to KalinExactTokens.NeonViolet.copy(alpha = 0.42f),
                    1.0f to Color.Transparent
                ),
                center = Offset(w / 2f, h / 2f),
                radius = maxOf(w, h) * 0.82f
            ),
            topLeft = Offset(-5.dp.toPx(), -5.dp.toPx()),
            size = Size(w + 10.dp.toPx(), h + 10.dp.toPx()),
            cornerRadius = CornerRadius(h / 2f + 5.dp.toPx(), h / 2f + 5.dp.toPx())
        )
        // Vivid glowing violet-indigo-magenta fill
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF4338CA).copy(alpha = 0.94f),
                    Color(0xFF6D28D9).copy(alpha = 0.94f),
                    Color(0xFF9333EA).copy(alpha = 0.92f),
                    Color(0xFF3B82F6).copy(alpha = 0.90f)
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            ),
            cornerRadius = corner
        )
        // Crisp bright top specular gloss streak
        drawRoundRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to KalinExactTokens.IceWhite.copy(alpha = 0.44f),
                    0.42f to Color.Transparent
                )
            ),
            topLeft = Offset(3.dp.toPx(), 1.5.dp.toPx()),
            size = Size((w - 6.dp.toPx()).coerceAtLeast(1f), h * 0.48f),
            cornerRadius = CornerRadius(h * 0.24f, h * 0.24f)
        )
        // Orbiting radiant white-cyan-magenta rim locked to the pill shape
        val rad = angleDegrees * (PI / 180.0)
        val cx = w / 2f
        val cy = h / 2f
        val rx = maxOf(w, h) * 0.52f
        val ry = maxOf(h * 0.85f, 18.dp.toPx())
        val dx = cos(rad).toFloat() * rx
        val dy = sin(rad).toFloat() * ry
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    KalinExactTokens.IceWhite.copy(alpha = 0.98f),
                    KalinExactTokens.ElectricCyan.copy(alpha = 0.92f),
                    KalinExactTokens.NeonViolet.copy(alpha = 0.65f),
                    KalinExactTokens.VividFuchsia.copy(alpha = 0.94f),
                    KalinExactTokens.ElectricCyan.copy(alpha = 0.82f),
                    KalinExactTokens.IceWhite.copy(alpha = 0.98f)
                ),
                start = Offset(cx - dx, cy - dy),
                end = Offset(cx + dx, cy + dy)
            ),
            cornerRadius = corner,
            style = Stroke(width = 1.9.dp.toPx())
        )
        // Secondary travelling bright specular glint along top/bottom rim
        val glintX = (cx + cos(rad).toFloat() * (w * 0.42f))
            .coerceIn(h * 0.45f, (w - h * 0.45f).coerceAtLeast(h * 0.45f))
        val glintHalf = (w * 0.18f).coerceAtMost(38.dp.toPx())
        val minX = h * 0.35f
        val maxX = (w - h * 0.35f).coerceAtLeast(minX)
        val glintStart = (glintX - glintHalf).coerceIn(minX, maxX)
        val glintEnd = (glintX + glintHalf).coerceIn(minX, maxX)
        if (glintEnd - glintStart > 2f) {
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        KalinExactTokens.IceWhite.copy(alpha = 0.95f),
                        Color.Transparent
                    ),
                    startX = glintStart,
                    endX = glintEnd
                ),
                start = Offset(glintStart, 1.4.dp.toPx()),
                end = Offset(glintEnd, 1.4.dp.toPx()),
                strokeWidth = 2.0.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    } else {
        // Dark navy-obsidian translucent glass pill
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF101534).copy(alpha = 0.82f),
                    Color(0xFF06071A).copy(alpha = 0.90f),
                    Color(0xFF0A102A).copy(alpha = 0.86f)
                )
            ),
            cornerRadius = corner
        )
        // Crisp glowing cyan-blue glass rim
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    KalinExactTokens.IceWhite.copy(alpha = 0.62f),
                    KalinExactTokens.ElectricCyan.copy(alpha = 0.72f),
                    KalinExactTokens.RoyalBlue.copy(alpha = 0.68f),
                    KalinExactTokens.ElectricCyan.copy(alpha = 0.66f),
                    KalinExactTokens.IceWhite.copy(alpha = 0.56f)
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            ),
            cornerRadius = corner,
            style = Stroke(width = 1.25.dp.toPx())
        )
        // Top faint white specular arc
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    KalinExactTokens.IceWhite.copy(alpha = 0.50f),
                    Color.Transparent
                )
            ),
            start = Offset(h * 0.45f, 1.2.dp.toPx()),
            end = Offset(w - h * 0.45f, 1.2.dp.toPx()),
            strokeWidth = 1.2.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

/**
 * Exact Reference Image 2: Molded electric double-bezel neon crystal window border
 * (used on Hero "Feel the Beat" floating card, "BLINDING LIGHTS" album art frame, and floating panels).
 *
 * Layers:
 * 1. Outer electric-blue / neon-violet ambient bloom halo
 * 2. Crisp thin white-cyan outer specular bezel rim
 * 3. Recessed glowing liquid channel (cyan -> royal blue -> neon violet -> hot magenta)
 * 4. Diagonal bright white flare hotspots at corners/edges
 * 5. Inner crisp dark bevel hugging content cleanly
 */
fun Modifier.kalinNeonDoubleBezel(
    cornerRadius: Dp = 24.dp,
    angleDegrees: Float = 0f,
    channelWidth: Dp = 3.5.dp,
    outerGlowAlpha: Float = 0.58f,
    showHotspots: Boolean = true,
    fillNeonWash: Boolean = false
): Modifier = this.drawWithContent {
    val w = size.width
    val h = size.height
    val rPx = cornerRadius.toPx()
    val chPx = channelWidth.toPx()
    val outerCr = CornerRadius(rPx, rPx)

    // 1. Optional internal neon indigo/violet wash for hero floating card
    if (fillNeonWash) {
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF1E3A8A).copy(alpha = 0.45f),
                    Color(0xFF0A0A28).copy(alpha = 0.88f),
                    Color(0xFF2E1065).copy(alpha = 0.55f)
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            ),
            cornerRadius = outerCr
        )
    }

    drawContent()

    // 2. Outer electric-blue / neon-violet soft glow halo
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                KalinExactTokens.ElectricCyan.copy(alpha = outerGlowAlpha * 0.62f),
                KalinExactTokens.RoyalBlue.copy(alpha = outerGlowAlpha * 0.48f),
                KalinExactTokens.NeonViolet.copy(alpha = outerGlowAlpha * 0.56f),
                KalinExactTokens.ElectricCyan.copy(alpha = outerGlowAlpha * 0.54f)
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        ),
        topLeft = Offset(-2.5.dp.toPx(), -2.5.dp.toPx()),
        size = Size(w + 5.dp.toPx(), h + 5.dp.toPx()),
        cornerRadius = CornerRadius(rPx + 2.5.dp.toPx(), rPx + 2.5.dp.toPx()),
        style = Stroke(width = 6.dp.toPx())
    )

    // 3. Recessed glowing liquid neon channel (thick cyan / royal blue / violet / magenta band)
    val rad = (angleDegrees * 0.35f) * (PI / 180.0)
    val sx = w * 0.5f + cos(rad).toFloat() * w * 0.6f
    val sy = h * 0.5f + sin(rad).toFloat() * h * 0.6f
    val channelBrush = Brush.linearGradient(
        colors = listOf(
            KalinExactTokens.IceWhite.copy(alpha = 0.88f),
            KalinExactTokens.ElectricCyan.copy(alpha = 0.92f),
            KalinExactTokens.RoyalBlue.copy(alpha = 0.88f),
            KalinExactTokens.ElectricIndigo.copy(alpha = 0.85f),
            KalinExactTokens.NeonViolet.copy(alpha = 0.92f),
            KalinExactTokens.VividFuchsia.copy(alpha = 0.86f),
            KalinExactTokens.ElectricCyan.copy(alpha = 0.90f)
        ),
        start = Offset(sx, sy),
        end = Offset(w - sx, h - sy)
    )
    val midInset = chPx / 2f
    drawRoundRect(
        brush = channelBrush,
        topLeft = Offset(midInset, midInset),
        size = Size((w - chPx).coerceAtLeast(1f), (h - chPx).coerceAtLeast(1f)),
        cornerRadius = CornerRadius((rPx - midInset).coerceAtLeast(2f), (rPx - midInset).coerceAtLeast(2f)),
        style = Stroke(width = chPx)
    )

    // 4. Inner dark crisp bevel separating neon channel from album art / card content
    drawRoundRect(
        color = Color(0xFF040310).copy(alpha = 0.86f),
        topLeft = Offset(chPx, chPx),
        size = Size((w - chPx * 2).coerceAtLeast(1f), (h - chPx * 2).coerceAtLeast(1f)),
        cornerRadius = CornerRadius((rPx - chPx).coerceAtLeast(2f), (rPx - chPx).coerceAtLeast(2f)),
        style = Stroke(width = 1.4.dp.toPx())
    )

    // 5. Crisp thin white-cyan outer specular bezel ring
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                KalinExactTokens.IceWhite.copy(alpha = 0.96f),
                KalinExactTokens.ElectricCyan.copy(alpha = 0.72f),
                Color.White.copy(alpha = 0.45f),
                KalinExactTokens.VividFuchsia.copy(alpha = 0.76f),
                KalinExactTokens.IceWhite.copy(alpha = 0.92f)
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        ),
        cornerRadius = outerCr,
        style = Stroke(width = 1.45.dp.toPx())
    )

    // 6. Bright white flare hotspots at diagonal corners/edges matching Reference Image 2
    if (showHotspots) {
        drawCornerFlare(Offset(rPx * 0.42f, rPx * 0.34f), 26.dp.toPx(), KalinExactTokens.IceWhite, KalinExactTokens.ElectricCyan)
        drawCornerFlare(Offset(w - rPx * 0.42f, h - rPx * 0.34f), 24.dp.toPx(), KalinExactTokens.IceWhite, KalinExactTokens.ElectricCyan)
        drawCornerFlare(Offset(rPx * 0.38f, h - rPx * 0.46f), 18.dp.toPx(), KalinExactTokens.IceWhite, KalinExactTokens.VividFuchsia)
        drawCornerFlare(Offset(w - rPx * 0.42f, rPx * 0.40f), 18.dp.toPx(), KalinExactTokens.IceWhite, KalinExactTokens.ElectricCyan)
    }
}

/**
 * Exact Reference Image 2 floating bottom-sheet / modal window contour:
 * Glowing double-bezel neon cyan/royal-blue/violet border hugging the top rounded corners and sides.
 */
fun Modifier.kalinSheetNeonBorder(
    topCornerRadius: Dp = 28.dp,
    angleDegrees: Float = 0f
): Modifier = this.drawWithContent {
    val w = size.width
    val h = size.height
    val r = topCornerRadius.toPx()

    // Translucent frosted Liquid Glass fill inside floating bottom sheets
    val sheetPath = Path().apply {
        addRoundRect(
            RoundRect(
                rect = Rect(0f, 0f, w, h + r),
                topLeft = CornerRadius(r, r),
                topRight = CornerRadius(r, r)
            )
        )
    }
    drawPath(
        path = sheetPath,
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color(0xFF1A1E36).copy(alpha = 0.80f),
                0.28f to Color(0xFF0E1024).copy(alpha = 0.84f),
                1.0f to Color(0xFF070817).copy(alpha = 0.90f)
            )
        )
    )
    drawPath(
        path = sheetPath,
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = 0.14f),
                0.18f to Color.White.copy(alpha = 0.05f),
                0.70f to Color.Transparent,
                1.0f to Color.White.copy(alpha = 0.04f)
            )
        )
    )
    drawPath(
        path = sheetPath,
        brush = KalinGrainTileCache.getBrush(),
        alpha = 0.22f
    )

    drawContent()

    // Top + side glowing neon bezel stroke
    val borderPath = Path().apply {
        moveTo(1.dp.toPx(), h)
        lineTo(1.dp.toPx(), r)
        quadraticTo(1.dp.toPx(), 1.dp.toPx(), r, 1.dp.toPx())
        lineTo(w - r, 1.dp.toPx())
        quadraticTo(w - 1.dp.toPx(), 1.dp.toPx(), w - 1.dp.toPx(), r)
        lineTo(w - 1.dp.toPx(), h)
    }

    // Outer ambient bloom
    drawPath(
        path = borderPath,
        brush = Brush.horizontalGradient(
            colors = listOf(
                KalinExactTokens.NeonViolet.copy(alpha = 0.45f),
                KalinExactTokens.ElectricCyan.copy(alpha = 0.58f),
                KalinExactTokens.RoyalBlue.copy(alpha = 0.50f),
                KalinExactTokens.VividFuchsia.copy(alpha = 0.52f)
            )
        ),
        style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // Recessed liquid neon channel
    drawPath(
        path = borderPath,
        brush = Brush.horizontalGradient(
            colors = listOf(
                KalinExactTokens.VividFuchsia.copy(alpha = 0.85f),
                KalinExactTokens.ElectricCyan.copy(alpha = 0.95f),
                KalinExactTokens.RoyalBlue.copy(alpha = 0.88f),
                KalinExactTokens.NeonViolet.copy(alpha = 0.90f),
                KalinExactTokens.ElectricCyan.copy(alpha = 0.92f)
            )
        ),
        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // Crisp outer icy-white specular edge
    drawPath(
        path = borderPath,
        brush = Brush.horizontalGradient(
            colors = listOf(
                KalinExactTokens.IceWhite.copy(alpha = 0.72f),
                KalinExactTokens.IceWhite.copy(alpha = 0.96f),
                KalinExactTokens.ElectricCyan.copy(alpha = 0.80f),
                KalinExactTokens.IceWhite.copy(alpha = 0.92f)
            )
        ),
        style = Stroke(width = 1.25.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    drawCornerFlare(Offset(r * 0.44f, r * 0.36f), 24.dp.toPx(), KalinExactTokens.IceWhite, KalinExactTokens.ElectricCyan)
    drawCornerFlare(Offset(w - r * 0.44f, r * 0.36f), 22.dp.toPx(), KalinExactTokens.IceWhite, KalinExactTokens.VividFuchsia)
}

private fun DrawScope.drawCornerFlare(
    center: Offset,
    radius: Float,
    coreColor: Color,
    haloColor: Color
) {
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to coreColor.copy(alpha = 0.85f),
                0.24f to haloColor.copy(alpha = 0.46f),
                1.0f to Color.Transparent
            ),
            center = center,
            radius = radius
        ),
        radius = radius,
        center = center
    )
}
