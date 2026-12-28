package com.unshoo.pixelmusic.ui.glancewidget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.util.LruCache
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

enum class KalinWidgetIcon {
    PREV,
    NEXT,
    PLAY,
    PAUSE,
    SHUFFLE,
    REPEAT_OFF,
    REPEAT_ALL,
    REPEAT_ONE,
    HEART_OUTLINE,
    HEART_FILLED,
    LYRICS,
    CLOSE
}

/**
 * Offscreen HD Canvas renderer that produces luminous neon-glass Bitmaps
 * matching Kalin Music's in-app icons, vortex Play/Pause orb, liquid holographic
 * backdrop, and mini waveform progress bar for Glance widgets and RemoteViews.
 */
object KalinWidgetArtworkRenderer {

    private const val COLOR_DEEP_OBSIDIAN = 0xFF04071D.toInt()
    private const val COLOR_MIDNIGHT = 0xFF050922.toInt()
    private const val COLOR_ELECTRIC_CYAN = 0xFF22E3EE.toInt()
    private const val COLOR_DEEP_TEAL = 0xFF0C6F82.toInt()
    private const val COLOR_ICE_WHITE = 0xFFF0F6FF.toInt()
    private const val COLOR_ROYAL_BLUE = 0xFF1D4ED8.toInt()
    private const val COLOR_INDIGO = 0xFF4F46E5.toInt()
    private const val COLOR_NEON_VIOLET = 0xFF9333EA.toInt()
    private const val COLOR_HOT_MAGENTA = 0xFFB04BFF.toInt()
    private const val COLOR_VIVID_FUCHSIA = 0xFFD946EF.toInt()
    private const val COLOR_HEART_PINK = 0xFFFF4D94.toInt()
    private const val COLOR_HEART_SOFT = 0xFFF3B8FF.toInt()
    private const val COLOR_COOL_SLATE = 0xFF94A3B8.toInt()

    private val cache = object : LruCache<String, Bitmap>(10 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    private fun dpToPx(context: Context, dp: Float): Int =
        (dp * context.resources.displayMetrics.density).toInt().coerceAtLeast(1)

    private fun withAlpha(color: Int, alpha: Float): Int {
        val a = (alpha.coerceIn(0f, 1f) * 255f).toInt()
        return (color and 0x00FFFFFF) or (a shl 24)
    }

    fun getVortexPlayPauseOrb(
        context: Context,
        isPlaying: Boolean,
        sizeDp: Float = 56f
    ): Bitmap {
        val sizePx = dpToPx(context, sizeDp).coerceIn(64, 240)
        val key = "vortex_${if (isPlaying) "pause" else "play"}_$sizePx"
        cache.get(key)?.let { if (!it.isRecycled) return it }

        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = sizePx / 2f
        val cy = sizePx / 2f
        val r = sizePx * 0.40f

        // 1. Soft outer ambient bloom (magenta -> violet -> cyan)
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, r * 1.32f,
                intArrayOf(
                    withAlpha(COLOR_HOT_MAGENTA, if (isPlaying) 0.56f else 0.40f),
                    withAlpha(COLOR_NEON_VIOLET, if (isPlaying) 0.40f else 0.28f),
                    withAlpha(COLOR_ELECTRIC_CYAN, 0.24f),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.48f, 0.78f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, r * 1.32f, haloPaint)

        // 2. Outer dark cosmic glass shell
        val shellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, r,
                intArrayOf(
                    COLOR_MIDNIGHT,
                    0xFF0A1136.toInt(),
                    withAlpha(0xFF3B1270.toInt(), 0.78f),
                    withAlpha(COLOR_HOT_MAGENTA, 0.85f)
                ),
                floatArrayOf(0f, 0.68f, 0.88f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, r, shellPaint)

        // 3. Outer neon orchid/magenta containment ring with soft glow
        val outerGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = sizePx * 0.045f
            color = withAlpha(COLOR_HOT_MAGENTA, 0.72f)
            maskFilter = BlurMaskFilter(sizePx * 0.04f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawCircle(cx, cy, r, outerGlowPaint)

        val outerRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = sizePx * 0.032f
            shader = SweepGradient(
                cx, cy,
                intArrayOf(
                    COLOR_VIVID_FUCHSIA,
                    COLOR_NEON_VIOLET,
                    COLOR_ELECTRIC_CYAN,
                    COLOR_HOT_MAGENTA,
                    COLOR_VIVID_FUCHSIA
                ),
                null
            )
        }
        canvas.drawCircle(cx, cy, r, outerRingPaint)

        // 4. Deep midnight core
        val coreR = r * 0.82f
        val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, coreR,
                intArrayOf(0xFF18114E.toInt(), 0xFF070B28.toInt(), COLOR_DEEP_OBSIDIAN),
                floatArrayOf(0f, 0.6f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, coreR, corePaint)

        // 5. Swirling multi-color plasma vortex arcs (frozen at dramatic dynamic phase)
        val basePhase = if (isPlaying) 32f else -18f
        drawVortexArc(canvas, cx, cy, coreR * 0.88f, basePhase + 10f, 155f, sizePx * 0.055f, withAlpha(COLOR_HOT_MAGENTA, 0.90f), sizePx * 0.03f)
        drawVortexArc(canvas, cx, cy, coreR * 0.84f, basePhase + 188f, 152f, sizePx * 0.052f, withAlpha(COLOR_ELECTRIC_CYAN, 0.94f), sizePx * 0.03f)
        drawVortexArc(canvas, cx, cy, coreR * 0.72f, basePhase + 48f, 125f, sizePx * 0.032f, withAlpha(COLOR_NEON_VIOLET, 0.92f), sizePx * 0.015f)
        drawVortexArc(canvas, cx, cy, coreR * 0.70f, basePhase + 225f, 128f, sizePx * 0.032f, withAlpha(COLOR_ICE_WHITE, 0.88f), sizePx * 0.015f)
        drawVortexArc(canvas, cx, cy, coreR * 0.56f, -basePhase + 120f, 130f, sizePx * 0.024f, withAlpha(COLOR_ELECTRIC_CYAN, 0.78f), 0f)
        drawVortexArc(canvas, cx, cy, coreR * 0.54f, -basePhase + 300f, 125f, sizePx * 0.024f, withAlpha(0xFFF3D5FF.toInt(), 0.80f), 0f)

        // 6. Dark center vignette for crisp glyph contrast
        val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, coreR * 0.70f,
                intArrayOf(
                    withAlpha(COLOR_DEEP_OBSIDIAN, 0.88f),
                    withAlpha(0xFF060A24.toInt(), 0.50f),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.6f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, coreR * 0.70f, vignettePaint)

        // 7. Inner razor electric-turquoise ring
        val innerRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = sizePx * 0.026f
            shader = LinearGradient(
                cx - coreR, cy - coreR, cx + coreR, cy + coreR,
                intArrayOf(COLOR_ICE_WHITE, COLOR_ELECTRIC_CYAN, COLOR_HOT_MAGENTA),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, coreR, innerRingPaint)

        // 8. Center Play triangle / Pause bars matching app style
        val glyphSize = sizePx * 0.36f
        val offset = (sizePx - glyphSize) / 2f
        canvas.save()
        canvas.translate(offset, offset)
        if (isPlaying) {
            drawPauseGlyph(canvas, glyphSize)
        } else {
            drawPlayGlyph(canvas, glyphSize)
        }
        canvas.restore()

        cache.put(key, bmp)
        return bmp
    }

    private fun drawVortexArc(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        startDeg: Float,
        sweepDeg: Float,
        strokeW: Float,
        color: Int,
        blurRadius: Float
    ) {
        val rect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokeW
            strokeCap = Paint.Cap.ROUND
            this.color = color
            if (blurRadius > 0f) {
                maskFilter = BlurMaskFilter(blurRadius, BlurMaskFilter.Blur.NORMAL)
            }
        }
        canvas.drawArc(rect, startDeg, sweepDeg, false, paint)
    }

    fun getGlassOrbBackground(
        context: Context,
        sizeDp: Float = 44f,
        active: Boolean = false,
        cornerRadiusDp: Float = 22f
    ): Bitmap {
        val sizePx = dpToPx(context, sizeDp).coerceIn(48, 192)
        val radiusPx = (cornerRadiusDp / sizeDp.coerceAtLeast(1f)) * sizePx
        val key = "glass_bg_${sizePx}_${radiusPx.toInt()}_$active"
        cache.get(key)?.let { if (!it.isRecycled) return it }

        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val inset = sizePx * 0.08f
        val rect = RectF(inset, inset, sizePx - inset, sizePx - inset)

        // Outer neon bloom
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = sizePx * 0.055f
            color = withAlpha(
                if (active) COLOR_HOT_MAGENTA else COLOR_ELECTRIC_CYAN,
                if (active) 0.56f else 0.30f
            )
            maskFilter = BlurMaskFilter(sizePx * 0.06f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawRoundRect(rect, radiusPx, radiusPx, glowPaint)

        // Smoked obsidian glass body
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, rect.top, 0f, rect.bottom,
                if (active) {
                    intArrayOf(
                        withAlpha(0xFF1F4E78.toInt(), 0.90f),
                        withAlpha(0xFF0E1D46.toInt(), 0.92f),
                        withAlpha(0xFF471574.toInt(), 0.92f)
                    )
                } else {
                    intArrayOf(
                        withAlpha(0xFF212B54.toInt(), 0.86f),
                        withAlpha(0xFF0A102B.toInt(), 0.90f),
                        withAlpha(0xFF122346.toInt(), 0.90f)
                    )
                },
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radiusPx, radiusPx, fillPaint)

        // Specular top-to-bottom glass rim
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = sizePx * 0.032f
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                if (active) {
                    intArrayOf(
                        withAlpha(COLOR_ICE_WHITE, 0.92f),
                        withAlpha(COLOR_ELECTRIC_CYAN, 0.95f),
                        withAlpha(COLOR_HOT_MAGENTA, 0.95f)
                    )
                } else {
                    intArrayOf(
                        withAlpha(COLOR_ICE_WHITE, 0.72f),
                        withAlpha(COLOR_COOL_SLATE, 0.25f),
                        withAlpha(COLOR_ELECTRIC_CYAN, 0.68f)
                    )
                },
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radiusPx, radiusPx, rimPaint)

        cache.put(key, bmp)
        return bmp
    }

    fun getNeonIcon(
        context: Context,
        icon: KalinWidgetIcon,
        sizeDp: Float = 26f,
        active: Boolean = false
    ): Bitmap {
        val sizePx = dpToPx(context, sizeDp).coerceIn(48, 160)
        val key = "icon_${icon.name}_${sizePx}_$active"
        cache.get(key)?.let { if (!it.isRecycled) return it }

        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val s = sizePx.toFloat()

        when (icon) {
            KalinWidgetIcon.NEXT -> drawSkipGlyph(canvas, s, isNext = true)
            KalinWidgetIcon.PREV -> drawSkipGlyph(canvas, s, isNext = false)
            KalinWidgetIcon.PLAY -> drawPlayGlyph(canvas, s)
            KalinWidgetIcon.PAUSE -> drawPauseGlyph(canvas, s)
            KalinWidgetIcon.SHUFFLE -> drawShuffleGlyph(canvas, s, active)
            KalinWidgetIcon.REPEAT_OFF -> drawRepeatGlyph(canvas, s, active = false, showOne = false)
            KalinWidgetIcon.REPEAT_ALL -> drawRepeatGlyph(canvas, s, active = true, showOne = false)
            KalinWidgetIcon.REPEAT_ONE -> drawRepeatGlyph(canvas, s, active = true, showOne = true)
            KalinWidgetIcon.HEART_OUTLINE -> drawHeartGlyph(canvas, s, filled = false)
            KalinWidgetIcon.HEART_FILLED -> drawHeartGlyph(canvas, s, filled = true)
            KalinWidgetIcon.LYRICS -> drawLyricsGlyph(canvas, s)
            KalinWidgetIcon.CLOSE -> drawCloseGlyph(canvas, s)
        }

        cache.put(key, bmp)
        return bmp
    }

    private fun drawPlayGlyph(canvas: Canvas, s: Float) {
        val path = Path().apply {
            moveTo(s * 0.31f, s * 0.19f)
            lineTo(s * 0.79f, s * 0.50f)
            lineTo(s * 0.31f, s * 0.81f)
            close()
        }
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = s * 0.14f
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            color = withAlpha(COLOR_ELECTRIC_CYAN, 0.72f)
            maskFilter = BlurMaskFilter(s * 0.08f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawPath(path, glow)

        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                s * 0.3f, s * 0.2f, s * 0.78f, s * 0.8f,
                intArrayOf(
                    withAlpha(COLOR_ICE_WHITE, 0.24f),
                    withAlpha(COLOR_ELECTRIC_CYAN, 0.18f)
                ),
                null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(path, fill)

        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = s * 0.082f
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            shader = LinearGradient(
                s * 0.28f, s * 0.18f, s * 0.80f, s * 0.82f,
                intArrayOf(COLOR_ICE_WHITE, COLOR_ELECTRIC_CYAN, COLOR_ICE_WHITE),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(path, stroke)
    }

    private fun drawPauseGlyph(canvas: Canvas, s: Float) {
        val barW = s * 0.16f
        val barH = s * 0.58f
        val top = (s - barH) / 2f
        val leftBar = RectF(s * 0.26f, top, s * 0.26f + barW, top + barH)
        val rightBar = RectF(s * 0.74f - barW, top, s * 0.74f, top + barH)
        val rx = barW / 2f

        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = s * 0.12f
            color = withAlpha(COLOR_ELECTRIC_CYAN, 0.68f)
            maskFilter = BlurMaskFilter(s * 0.075f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawRoundRect(leftBar, rx, rx, glow)
        canvas.drawRoundRect(rightBar, rx, rx, glow)

        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(COLOR_ELECTRIC_CYAN, 0.20f)
        }
        canvas.drawRoundRect(leftBar, rx, rx, fill)
        canvas.drawRoundRect(rightBar, rx, rx, fill)

        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = s * 0.078f
            shader = LinearGradient(
                0f, top, 0f, top + barH,
                intArrayOf(COLOR_ICE_WHITE, COLOR_ELECTRIC_CYAN),
                null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(leftBar, rx, rx, stroke)
        canvas.drawRoundRect(rightBar, rx, rx, stroke)
    }

    private fun drawSkipGlyph(canvas: Canvas, s: Float, isNext: Boolean) {
        val cx = s / 2f
        val cy = s / 2f
        val dir = if (isNext) 1f else -1f
        val triSpan = s * 0.42f
        val halfH = s * 0.30f
        val triOffset = -dir * s * 0.06f

        val triPath = Path().apply {
            moveTo(cx - dir * triSpan * 0.56f + triOffset, cy - halfH)
            lineTo(cx + dir * triSpan * 0.62f + triOffset, cy)
            lineTo(cx - dir * triSpan * 0.56f + triOffset, cy + halfH)
            close()
        }

        val innerScale = 0.56f
        val innerPath = Path().apply {
            moveTo(cx - dir * triSpan * 0.56f * innerScale + triOffset, cy - halfH * innerScale)
            lineTo(cx + dir * triSpan * 0.62f * innerScale + triOffset, cy)
            lineTo(cx - dir * triSpan * 0.56f * innerScale + triOffset, cy + halfH * innerScale)
            close()
        }

        val barW = s * 0.115f
        val barH = s * 0.58f
        val barX = if (isNext) cx + s * 0.21f else cx - s * 0.21f - barW
        val barRect = RectF(barX, cy - barH / 2f, barX + barW, cy + barH / 2f)
        val rx = barW / 2f

        // Soft neon cyan bloom
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = s * 0.12f
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            color = withAlpha(COLOR_ELECTRIC_CYAN, 0.55f)
            maskFilter = BlurMaskFilter(s * 0.08f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawPath(triPath, glow)
        canvas.drawRoundRect(barRect, rx, rx, glow)

        // Translucent dark crystal body fill
        val bodyFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cx - s * 0.3f, cy - s * 0.35f, cx + s * 0.3f, cy + s * 0.35f,
                intArrayOf(
                    withAlpha(0xFFBBD7F8.toInt(), 0.38f),
                    withAlpha(0xFF142146.toInt(), 0.76f),
                    withAlpha(COLOR_ELECTRIC_CYAN, 0.32f)
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(triPath, bodyFill)
        canvas.drawRoundRect(barRect, rx, rx, bodyFill)

        // Crisp beveled rim
        val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = s * 0.068f
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            shader = LinearGradient(
                cx - s * 0.35f, cy - s * 0.35f, cx + s * 0.35f, cy + s * 0.35f,
                intArrayOf(COLOR_ICE_WHITE, COLOR_ELECTRIC_CYAN, COLOR_ICE_WHITE),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(triPath, rim)
        canvas.drawRoundRect(barRect, rx, rx, rim)

        // Inner bevel facet highlight
        val inner = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = s * 0.032f
            strokeJoin = Paint.Join.ROUND
            color = withAlpha(COLOR_ICE_WHITE, 0.65f)
        }
        canvas.drawPath(innerPath, inner)
    }

    private fun drawShuffleGlyph(canvas: Canvas, s: Float, active: Boolean) {
        val pathA = Path().apply {
            moveTo(s * 0.16f, s * 0.31f)
            lineTo(s * 0.30f, s * 0.31f)
            cubicTo(s * 0.44f, s * 0.31f, s * 0.56f, s * 0.69f, s * 0.70f, s * 0.69f)
            lineTo(s * 0.83f, s * 0.69f)
            moveTo(s * 0.73f, s * 0.58f)
            lineTo(s * 0.84f, s * 0.69f)
            lineTo(s * 0.73f, s * 0.80f)
        }
        val pathB = Path().apply {
            moveTo(s * 0.16f, s * 0.69f)
            lineTo(s * 0.30f, s * 0.69f)
            cubicTo(s * 0.44f, s * 0.69f, s * 0.56f, s * 0.31f, s * 0.70f, s * 0.31f)
            lineTo(s * 0.83f, s * 0.31f)
            moveTo(s * 0.73f, s * 0.20f)
            lineTo(s * 0.84f, s * 0.31f)
            lineTo(s * 0.73f, s * 0.42f)
        }

        if (active) {
            val glowA = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = s * 0.13f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = withAlpha(COLOR_ELECTRIC_CYAN, 0.58f)
                maskFilter = BlurMaskFilter(s * 0.075f, BlurMaskFilter.Blur.NORMAL)
            }
            val glowB = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = s * 0.13f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = withAlpha(COLOR_HOT_MAGENTA, 0.56f)
                maskFilter = BlurMaskFilter(s * 0.075f, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.drawPath(pathA, glowA)
            canvas.drawPath(pathB, glowB)
        }

        val strokeA = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = s * 0.074f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = if (active) COLOR_ELECTRIC_CYAN else withAlpha(COLOR_ICE_WHITE, 0.74f)
        }
        val strokeB = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = s * 0.074f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = if (active) COLOR_ICE_WHITE else withAlpha(0xFFA5D8F0.toInt(), 0.74f)
        }
        canvas.drawPath(pathA, strokeA)
        canvas.drawPath(pathB, strokeB)
    }

    private fun drawRepeatGlyph(canvas: Canvas, s: Float, active: Boolean, showOne: Boolean) {
        val topPath = Path().apply {
            moveTo(s * 0.22f, s * 0.44f)
            lineTo(s * 0.22f, s * 0.34f)
            quadTo(s * 0.22f, s * 0.26f, s * 0.31f, s * 0.26f)
            lineTo(s * 0.76f, s * 0.26f)
            moveTo(s * 0.66f, s * 0.17f)
            lineTo(s * 0.77f, s * 0.26f)
            lineTo(s * 0.66f, s * 0.35f)
        }
        val bottomPath = Path().apply {
            moveTo(s * 0.78f, s * 0.56f)
            lineTo(s * 0.78f, s * 0.66f)
            quadTo(s * 0.78f, s * 0.74f, s * 0.69f, s * 0.74f)
            lineTo(s * 0.24f, s * 0.74f)
            moveTo(s * 0.34f, s * 0.65f)
            lineTo(s * 0.23f, s * 0.74f)
            lineTo(s * 0.34f, s * 0.83f)
        }

        if (active) {
            val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = s * 0.13f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = withAlpha(if (showOne) COLOR_HOT_MAGENTA else COLOR_ELECTRIC_CYAN, 0.60f)
                maskFilter = BlurMaskFilter(s * 0.075f, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.drawPath(topPath, glow)
            canvas.drawPath(bottomPath, glow)
        }

        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = s * 0.074f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = when {
                showOne -> COLOR_ICE_WHITE
                active -> COLOR_ELECTRIC_CYAN
                else -> withAlpha(COLOR_ICE_WHITE, 0.74f)
            }
        }
        canvas.drawPath(topPath, stroke)
        canvas.drawPath(bottomPath, stroke)

        if (showOne) {
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_ELECTRIC_CYAN
                textSize = s * 0.34f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val fm = textPaint.fontMetrics
            val baseline = s * 0.5f - (fm.ascent + fm.descent) / 2f
            canvas.drawText("1", s * 0.5f, baseline, textPaint)
        }
    }

    private fun drawHeartGlyph(canvas: Canvas, s: Float, filled: Boolean) {
        val path = Path().apply {
            moveTo(s * 0.50f, s * 0.82f)
            cubicTo(s * 0.16f, s * 0.60f, s * 0.16f, s * 0.37f, s * 0.16f, s * 0.36f)
            cubicTo(s * 0.16f, s * 0.24f, s * 0.25f, s * 0.16f, s * 0.36f, s * 0.16f)
            cubicTo(s * 0.43f, s * 0.16f, s * 0.47f, s * 0.20f, s * 0.50f, s * 0.26f)
            cubicTo(s * 0.53f, s * 0.20f, s * 0.57f, s * 0.16f, s * 0.64f, s * 0.16f)
            cubicTo(s * 0.75f, s * 0.16f, s * 0.84f, s * 0.24f, s * 0.84f, s * 0.36f)
            cubicTo(s * 0.84f, s * 0.37f, s * 0.84f, s * 0.60f, s * 0.50f, s * 0.82f)
            close()
        }

        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = if (filled) Paint.Style.FILL_AND_STROKE else Paint.Style.STROKE
            strokeWidth = s * 0.13f
            strokeJoin = Paint.Join.ROUND
            color = withAlpha(
                if (filled) COLOR_HEART_PINK else COLOR_HOT_MAGENTA,
                if (filled) 0.68f else 0.50f
            )
            maskFilter = BlurMaskFilter(s * 0.085f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawPath(path, glow)

        if (filled) {
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    s * 0.38f, s * 0.32f, s * 0.58f,
                    intArrayOf(0xFFFFA8D5.toInt(), COLOR_HEART_PINK, COLOR_HOT_MAGENTA),
                    floatArrayOf(0f, 0.48f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawPath(path, fill)
        }

        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = s * 0.072f
            strokeJoin = Paint.Join.ROUND
            color = if (filled) withAlpha(COLOR_ICE_WHITE, 0.90f) else COLOR_HEART_SOFT
        }
        canvas.drawPath(path, stroke)
    }

    private fun drawLyricsGlyph(canvas: Canvas, s: Float) {
        val rect = RectF(s * 0.18f, s * 0.20f, s * 0.82f, s * 0.68f)
        val rx = s * 0.12f
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = s * 0.10f
            color = withAlpha(COLOR_ELECTRIC_CYAN, 0.50f)
            maskFilter = BlurMaskFilter(s * 0.06f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawRoundRect(rect, rx, rx, glow)

        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = s * 0.066f
            strokeCap = Paint.Cap.ROUND
            color = COLOR_ICE_WHITE
        }
        canvas.drawRoundRect(rect, rx, rx, stroke)
        canvas.drawLine(s * 0.32f, s * 0.37f, s * 0.68f, s * 0.37f, stroke)
        canvas.drawLine(s * 0.32f, s * 0.51f, s * 0.58f, s * 0.51f, stroke)
        canvas.drawLine(s * 0.36f, s * 0.68f, s * 0.26f, s * 0.82f, stroke)
        canvas.drawLine(s * 0.50f, s * 0.68f, s * 0.26f, s * 0.82f, stroke)
    }

    private fun drawCloseGlyph(canvas: Canvas, s: Float) {
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = s * 0.085f
            strokeCap = Paint.Cap.ROUND
            color = withAlpha(COLOR_ICE_WHITE, 0.88f)
        }
        canvas.drawLine(s * 0.28f, s * 0.28f, s * 0.72f, s * 0.72f, stroke)
        canvas.drawLine(s * 0.72f, s * 0.28f, s * 0.28f, s * 0.72f, stroke)
    }

    /**
     * Renders an HD liquid holographic glass card surface (midnight nebula with swirling
     * cyan, indigo, violet, and magenta prism ribbons plus a razor double glass rim).
     */
    fun getHolographicSurface(
        context: Context,
        widthDp: Float = 320f,
        heightDp: Float = 156f,
        cornerRadiusDp: Float = 28f
    ): Bitmap {
        val w = dpToPx(context, widthDp).coerceIn(240, 760)
        val h = dpToPx(context, heightDp).coerceIn(110, 460)
        val r = (cornerRadiusDp / heightDp.coerceAtLeast(1f)) * h
        val key = "holo_${w}x${h}_${r.toInt()}"
        cache.get(key)?.let { if (!it.isRecycled) return it }

        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val rect = RectF(1.5f, 1.5f, w - 1.5f, h - 1.5f)
        val clipPath = Path().apply { addRoundRect(rect, r, r, Path.Direction.CW) }

        canvas.save()
        canvas.clipPath(clipPath)

        // Base midnight gradient
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(0xFF04081E.toInt(), 0xFF081838.toInt(), 0xFF1A093E.toInt()),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, basePaint)

        // Liquid holographic radial orbs
        drawLiquidOrb(canvas, w * 0.12f, h * 0.18f, w * 0.44f, COLOR_ELECTRIC_CYAN, 0.42f)
        drawLiquidOrb(canvas, w * 0.86f, h * 0.82f, w * 0.48f, COLOR_HOT_MAGENTA, 0.46f)
        drawLiquidOrb(canvas, w * 0.56f, h * 0.12f, w * 0.38f, COLOR_INDIGO, 0.44f)
        drawLiquidOrb(canvas, w * 0.24f, h * 0.90f, w * 0.36f, COLOR_DEEP_TEAL, 0.48f)
        drawLiquidOrb(canvas, w * 0.78f, h * 0.24f, w * 0.30f, COLOR_NEON_VIOLET, 0.38f)

        // Flowing prism ribbons across the card
        val ribbonPathA = Path().apply {
            moveTo(-w * 0.1f, h * 0.72f)
            cubicTo(w * 0.22f, h * 0.15f, w * 0.58f, h * 1.10f, w * 1.1f, h * 0.26f)
        }
        val ribbonPaintA = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = h * 0.24f
            strokeCap = Paint.Cap.ROUND
            maskFilter = BlurMaskFilter(h * 0.16f, BlurMaskFilter.Blur.NORMAL)
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(
                    withAlpha(COLOR_ELECTRIC_CYAN, 0.30f),
                    withAlpha(COLOR_INDIGO, 0.24f),
                    withAlpha(COLOR_VIVID_FUCHSIA, 0.30f)
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(ribbonPathA, ribbonPaintA)

        // Specular liquid fold highlight
        val ridgePath = Path().apply {
            moveTo(-w * 0.05f, h * 0.30f)
            cubicTo(w * 0.28f, -h * 0.04f, w * 0.66f, h * 0.58f, w * 1.05f, h * 0.16f)
        }
        val ridgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = h * 0.045f
            maskFilter = BlurMaskFilter(h * 0.055f, BlurMaskFilter.Blur.NORMAL)
            shader = LinearGradient(
                0f, 0f, w.toFloat(), 0f,
                intArrayOf(
                    Color.TRANSPARENT,
                    withAlpha(COLOR_ICE_WHITE, 0.24f),
                    withAlpha(COLOR_ELECTRIC_CYAN, 0.28f),
                    withAlpha(COLOR_HEART_SOFT, 0.22f),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.25f, 0.52f, 0.78f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(ridgePath, ridgePaint)

        // Smoked glass scrim for high text legibility
        val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                intArrayOf(withAlpha(0xFF04071D.toInt(), 0.28f), withAlpha(0xFF04071D.toInt(), 0.56f)),
                null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, scrimPaint)
        canvas.restore()

        // Outer neon double glass rim
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(
                    withAlpha(COLOR_ICE_WHITE, 0.62f),
                    withAlpha(COLOR_ELECTRIC_CYAN, 0.72f),
                    withAlpha(COLOR_NEON_VIOLET, 0.62f),
                    withAlpha(COLOR_HOT_MAGENTA, 0.72f)
                ),
                floatArrayOf(0f, 0.35f, 0.70f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, r, r, rimPaint)

        val innerRect = RectF(4.5f, 4.5f, w - 4.5f, h - 4.5f)
        val innerRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.4f
            color = withAlpha(COLOR_ICE_WHITE, 0.16f)
        }
        canvas.drawRoundRect(innerRect, (r - 3f).coerceAtLeast(1f), (r - 3f).coerceAtLeast(1f), innerRim)

        cache.put(key, bmp)
        return bmp
    }

    private fun drawLiquidOrb(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        color: Int,
        alpha: Float
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, radius,
                intArrayOf(
                    withAlpha(color, alpha),
                    withAlpha(color, alpha * 0.38f),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, radius, paint)
    }

    /**
     * Renders a crisp Kalin-style glowing mini waveform progress bar for 4x2 widgets and notifications.
     */
    fun renderWaveformBar(
        context: Context,
        widthDp: Float = 260f,
        heightDp: Float = 26f,
        progress: Float,
        seed: Int,
        barCount: Int = 40
    ): Bitmap {
        val w = dpToPx(context, widthDp).coerceIn(180, 640)
        val h = dpToPx(context, heightDp).coerceIn(28, 84)
        val clampedProgress = progress.coerceIn(0f, 1f)
        val quantizedPct = (clampedProgress * 50f).toInt()
        val key = "wave_${w}x${h}_${barCount}_${seed}_$quantizedPct"
        cache.get(key)?.let { if (!it.isRecycled) return it }

        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val midY = h / 2f
        val step = w.toFloat() / barCount
        val barW = (step * 0.44f).coerceAtLeast(2.2f)
        val maxBarH = h * 0.72f
        val minBarH = h * 0.16f
        val playheadIndex = (clampedProgress * (barCount - 1)).toInt()

        val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w * clampedProgress.coerceAtLeast(0.15f), 0f,
                intArrayOf(COLOR_ELECTRIC_CYAN, COLOR_ICE_WHITE, COLOR_ELECTRIC_CYAN),
                floatArrayOf(0f, 0.7f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        val activeGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(COLOR_ELECTRIC_CYAN, 0.56f)
            maskFilter = BlurMaskFilter(h * 0.18f, BlurMaskFilter.Blur.NORMAL)
        }
        val playheadGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(COLOR_ICE_WHITE, 0.90f)
            maskFilter = BlurMaskFilter(h * 0.22f, BlurMaskFilter.Blur.NORMAL)
        }
        val inactivePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(COLOR_ICE_WHITE, 0.24f)
        }

        val phase = abs(seed % 97) * 0.19f
        for (i in 0 until barCount) {
            val t = i.toFloat() / barCount
            val wave1 = sin((t * 4.5f * PI + phase).toDouble()).toFloat()
            val wave2 = cos((t * 11.0f * PI + phase * 1.7f).toDouble()).toFloat()
            val amp = (0.28f + 0.44f * abs(wave1) + 0.28f * abs(wave2)).coerceIn(0.18f, 1f)
            val isPlayhead = i == playheadIndex && clampedProgress > 0.01f
            val barH = if (isPlayhead) maxBarH * 1.10f else minBarH + (maxBarH - minBarH) * amp
            val cx = i * step + step / 2f
            val rect = RectF(
                cx - barW / 2f,
                (midY - barH / 2f).coerceAtLeast(2f),
                cx + barW / 2f,
                (midY + barH / 2f).coerceAtMost(h - 2f)
            )
            val rx = barW / 2f

            when {
                isPlayhead -> {
                    canvas.drawRoundRect(rect, rx, rx, playheadGlowPaint)
                    canvas.drawRoundRect(rect, rx, rx, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_ICE_WHITE })
                }
                t <= clampedProgress && clampedProgress > 0.01f -> {
                    canvas.drawRoundRect(rect, rx, rx, activeGlowPaint)
                    canvas.drawRoundRect(rect, rx, rx, activePaint)
                }
                else -> {
                    canvas.drawRoundRect(rect, rx, rx, inactivePaint)
                }
            }
        }

        cache.put(key, bmp)
        return bmp
    }
}
