package com.unshoo.pixelmusic.ui.theme

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Editorial Glassmorphism + 6-point Organic Gradient Mesh + Fine Analog Film Grain shader (API 33+).
 * Uses strictly the active theme palette (default AQUA NOVA – MIDNIGHT:
 * #000C3B Midnight Blue, #B000D8 Nova Violet, #00C9C9 Aqua Cyan).
 */
private const val KALIN_MESH_GRAIN_AGSL = """
uniform float2 iResolution;
uniform float iTime;
uniform float iIntensity;
uniform float3 iBaseCol;
uniform float3 iMidCol;
uniform float3 iSecCol;
uniform float3 iPrimaryGlow;
uniform float3 iAccentGlow;

// Smooth screen-space analog film grain (anti-banding & tactile frosted texture)
float filmGrain(float2 p, float t) {
    float2 q = floor(p * 0.85) + float2(fract(t * 0.13) * 17.0, fract(t * 0.09) * 29.0);
    float h = sin(dot(q, float2(127.1, 311.7))) * 43758.5453123;
    float h2 = sin(dot(q + 19.19, float2(269.5, 183.3))) * 24634.6345;
    return (fract(h) * 0.65 + fract(h2) * 0.35) - 0.5;
}

float meshWeight(float2 uv, float2 center, float spread) {
    float2 d = uv - center;
    float dist2 = dot(d, d);
    return exp(-dist2 / max(spread, 0.001));
}

half4 main(float2 fragCoord) {
    float2 res = max(iResolution, float2(1.0));
    float2 uv = fragCoord / res;
    float aspect = res.x / res.y;
    float2 p = float2((uv.x - 0.5) * aspect, uv.y - 0.5);
    float t = iTime * 0.42;

    // 6 organic drifting Gradient Mesh control anchors
    float2 c0 = float2((-0.34 + 0.12 * sin(t * 0.82)) * aspect, -0.34 + 0.09 * cos(t * 0.67));
    float2 c1 = float2(( 0.32 + 0.11 * cos(t * 0.74)) * aspect, -0.24 + 0.10 * sin(t * 0.61));
    float2 c2 = float2((-0.26 + 0.14 * cos(t * 0.58)) * aspect,  0.14 + 0.12 * sin(t * 0.78));
    float2 c3 = float2(( 0.28 + 0.13 * sin(t * 0.64)) * aspect,  0.26 + 0.11 * cos(t * 0.72));
    float2 c4 = float2(( 0.02 + 0.16 * sin(t * 0.49)) * aspect, -0.02 + 0.14 * cos(t * 0.53));
    float2 c5 = float2((-0.06 + 0.14 * cos(t * 0.52)) * aspect,  0.42 + 0.07 * sin(t * 0.69));

    float3 deepAbyss = iBaseCol * 0.46;
    float3 velvetMid = mix(iBaseCol, iMidCol, 0.72) * 0.78;
    float3 aquaPool  = mix(iSecCol, iPrimaryGlow, 0.68) * 0.82;
    float3 violetPool = mix(iMidCol, iAccentGlow, 0.64) * 0.76;
    float3 prismGlow = mix(iPrimaryGlow, iAccentGlow, 0.50 + 0.50 * sin(t * 0.45)) * 0.62;
    float3 coolMist  = mix(iPrimaryGlow, float3(0.88, 0.96, 1.0), 0.32) * 0.34;

    float w0 = meshWeight(p, c0, 0.34);
    float w1 = meshWeight(p, c1, 0.30);
    float w2 = meshWeight(p, c2, 0.32);
    float w3 = meshWeight(p, c3, 0.36);
    float w4 = meshWeight(p, c4, 0.26);
    float w5 = meshWeight(p, c5, 0.30);
    float wBase = 0.28;

    float wSum = wBase + w0 + w1 + w2 + w3 + w4 + w5;
    float3 col = (
        deepAbyss * wBase +
        violetPool * w0 +
        aquaPool * w1 +
        velvetMid * w2 +
        violetPool * 0.92 * w3 +
        prismGlow * w4 +
        coolMist * w5 * 0.58
    ) / max(wSum, 0.001);

    // Subtle frosted glassmorphism diagonal light pane
    float glassDiag = smoothstep(0.08, 0.92, 1.0 - (uv.x * 0.52 + uv.y * 0.68));
    float rd = (uv.x * 0.62 + uv.y * 0.48) - 0.36;
    float glassRim = exp(-(rd * rd) / 0.045);
    col += mix(iPrimaryGlow, float3(0.92, 0.97, 1.0), 0.55) * (glassDiag * 0.055 + glassRim * 0.05);

    // Moody Dark Ambient vignette so translucent glass cards & typography stay ultra legible
    float edgeDist = length((uv - float2(0.5, 0.5)) * float2(1.05, 0.88));
    float vignette = smoothstep(0.32, 0.98, edgeDist);
    col = mix(col, deepAbyss * 0.56, vignette * 0.58);

    // Apply intensity cleanly
    col = mix(deepAbyss * 0.65, col, clamp(iIntensity, 0.42, 1.05));

    // Tactile frosted film grain overlay (stronger slightly on midtones, subtle in abyss)
    float luma = dot(col, float3(0.299, 0.587, 0.114));
    float grainMask = mix(0.68, 1.12, smoothstep(0.04, 0.42, luma));
    float g = filmGrain(fragCoord, iTime) * 0.062 * grainMask;
    col += float3(g, g * 1.02, g * 1.08);

    return half4(clamp(col, 0.0, 1.0), 1.0);
}
"""

/**
 * Darker Midnight Glass Mesh + Fine Grain shader exclusively for the Lyrics screen.
 * Anchored around #000519 so AQUA NOVA – LYRIC FLOW CINEMATIC stays razor crisp.
 */
private const val KALIN_MIDNIGHT_MESH_GRAIN_LYRICS_AGSL = """
uniform float2 iResolution;
uniform float iTime;

float lyricsGrain(float2 p, float t) {
    float2 q = floor(p * 0.90) + float2(fract(t * 0.11) * 13.0, fract(t * 0.07) * 23.0);
    return fract(sin(dot(q, float2(127.1, 311.7))) * 43758.5453123) - 0.5;
}

float meshWeight(float2 uv, float2 center, float spread) {
    float2 d = uv - center;
    return exp(-dot(d, d) / max(spread, 0.001));
}

half4 main(float2 fragCoord) {
    float2 res = max(iResolution, float2(1.0));
    float2 uv = fragCoord / res;
    float aspect = res.x / res.y;
    float2 p = float2((uv.x - 0.5) * aspect, uv.y - 0.5);
    float t = iTime * 0.34;

    float3 abyss = float3(0.0, 0.0196, 0.0980);      // #000519
    float3 midnight = float3(0.0, 0.0471, 0.2314);   // #000C3B
    float3 violet = float3(0.6902, 0.0, 0.8471);     // #B000D8
    float3 cyan = float3(0.0, 0.7882, 0.7882);       // #00C9C9

    float2 cCyan = float2((0.30 + 0.12 * cos(t * 0.72)) * aspect, -0.22 + 0.14 * sin(t * 0.58));
    float2 cViolet = float2((-0.30 + 0.12 * sin(t * 0.65)) * aspect, 0.28 + 0.12 * cos(t * 0.60));
    float2 cDeep = float2((0.02 + 0.10 * sin(t * 0.44)) * aspect, 0.04 + 0.08 * cos(t * 0.50));
    float2 cCorner = float2((-0.32 + 0.08 * cos(t * 0.50)) * aspect, -0.34 + 0.08 * sin(t * 0.54));

    float wC = meshWeight(p, cCyan, 0.28);
    float wV = meshWeight(p, cViolet, 0.30);
    float wD = meshWeight(p, cDeep, 0.34);
    float wK = meshWeight(p, cCorner, 0.22);

    float3 col = abyss;
    col = mix(col, midnight * 1.12, clamp(wD * 0.62, 0.0, 1.0));
    col = mix(col, mix(midnight, cyan, 0.52), clamp(wC * 0.40, 0.0, 0.44));
    col = mix(col, mix(abyss, violet, 0.48), clamp(wV * 0.44, 0.0, 0.46));
    col = mix(col, mix(midnight, cyan, 0.34), clamp(wK * 0.30, 0.0, 0.30));

    // Whisper-soft frosted top sheen
    float frostBand = smoothstep(0.62, 0.0, uv.y) * 0.032;
    col += float3(0.84, 0.94, 1.0) * frostBand;

    // Tactile subtle film grain
    float g = lyricsGrain(fragCoord, iTime) * 0.044;
    col += float3(g, g * 1.02, g * 1.06);

    return half4(clamp(col, 0.0, 1.0), 1.0);
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class MeshGrainShaderHolder {
    val shader = RuntimeShader(KALIN_MESH_GRAIN_AGSL)
    val brush = ShaderBrush(shader)
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class MidnightLyricsMeshGrainShaderHolder {
    val shader = RuntimeShader(KALIN_MIDNIGHT_MESH_GRAIN_LYRICS_AGSL)
    val brush = ShaderBrush(shader)
}

/**
 * Shared 256×256 procedural monochrome grain tile cached once for API 30–32 fallback and
 * frosted glass card overlays.
 */
internal object KalinGrainTileCache {
    @Volatile
    private var cachedBrush: ShaderBrush? = null

    fun getBrush(): ShaderBrush {
        cachedBrush?.let { return it }
        synchronized(this) {
            cachedBrush?.let { return it }
            val size = 256
            val pixels = IntArray(size * size)
            val rng = Random(370503L)
            for (i in pixels.indices) {
                // Fine neutral monochrome speckle varying between dark and pearl white
                val luma = rng.nextInt(256)
                val alpha = rng.nextInt(6, 20)
                pixels[i] = (alpha shl 24) or (luma shl 16) or (luma shl 8) or luma
            }
            val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
            val shader = BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
            val brush = ShaderBrush(shader)
            cachedBrush = brush
            return brush
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun DrawScope.drawMeshGrainShader(
    holder: MeshGrainShaderHolder,
    width: Float,
    height: Float,
    timeSec: Float,
    intensity: Float,
    baseCol: Color,
    midCol: Color,
    secCol: Color,
    primaryGlow: Color,
    accentGlow: Color
) {
    holder.shader.setFloatUniform("iResolution", width, height)
    holder.shader.setFloatUniform("iTime", timeSec)
    holder.shader.setFloatUniform("iIntensity", intensity)
    holder.shader.setFloatUniform("iBaseCol", baseCol.red, baseCol.green, baseCol.blue)
    holder.shader.setFloatUniform("iMidCol", midCol.red, midCol.green, midCol.blue)
    holder.shader.setFloatUniform("iSecCol", secCol.red, secCol.green, secCol.blue)
    holder.shader.setFloatUniform("iPrimaryGlow", primaryGlow.red, primaryGlow.green, primaryGlow.blue)
    holder.shader.setFloatUniform("iAccentGlow", accentGlow.red, accentGlow.green, accentGlow.blue)
    drawRect(brush = holder.brush)
}

/**
 * Rich Glassmorphism + Gradient Mesh + Grain fallback for Android 11–12 (API 30–32).
 */
internal fun DrawScope.drawMeshGrainFallback(
    width: Float,
    height: Float,
    timeSec: Float,
    intensity: Float,
    baseCol: Color,
    midCol: Color,
    secCol: Color,
    primaryGlow: Color,
    accentGlow: Color,
    grainBrush: ShaderBrush
) {
    val t = timeSec * 0.42f
    val maxDim = maxOf(width, height)

    // Deep Midnight foundation
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                lerp(Color(0xFF000519), baseCol, 0.72f),
                lerp(Color(0xFF000519), midCol, 0.45f),
                lerp(Color(0xFF000519), baseCol, 0.80f)
            )
        )
    )

    // 5 wide soft Gradient Mesh anchors
    val nodes = listOf(
        Triple(0.18f + 0.08f * sin(t.toDouble()).toFloat(), 0.20f + 0.07f * cos((t * 0.82f).toDouble()).toFloat(), accentGlow to 0.34f),
        Triple(0.82f + 0.07f * cos((t * 0.78f).toDouble()).toFloat(), 0.28f + 0.08f * sin((t * 0.68f).toDouble()).toFloat(), primaryGlow to 0.32f),
        Triple(0.24f + 0.09f * cos((t * 0.64f).toDouble()).toFloat(), 0.66f + 0.08f * sin((t * 0.74f).toDouble()).toFloat(), secCol to 0.38f),
        Triple(0.76f + 0.08f * sin((t * 0.72f).toDouble()).toFloat(), 0.74f + 0.07f * cos((t * 0.62f).toDouble()).toFloat(), accentGlow to 0.32f),
        Triple(0.50f + 0.09f * sin((t * 0.56f).toDouble()).toFloat(), 0.46f + 0.08f * cos((t * 0.52f).toDouble()).toFloat(), lerp(primaryGlow, accentGlow, 0.5f) to 0.22f)
    )

    nodes.forEach { (fx, fy, colorAlpha) ->
        val center = Offset(width * fx, height * fy)
        val radius = maxDim * 0.56f
        val a = (colorAlpha.second * intensity).coerceIn(0f, 0.46f)
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to colorAlpha.first.copy(alpha = a),
                    0.46f to lerp(colorAlpha.first, baseCol, 0.45f).copy(alpha = a * 0.44f),
                    1.0f to Color.Transparent
                ),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center
        )
    }

    // Soft frosted diagonal glass sheen
    drawRect(
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.0f to Color(0xFFEAF6FF).copy(alpha = 0.07f * intensity),
                0.35f to primaryGlow.copy(alpha = 0.03f * intensity),
                0.70f to Color.Transparent,
                1.0f to Color(0xFF000519).copy(alpha = 0.24f)
            )
        )
    )

    // Tiled procedural film grain
    drawRect(brush = grainBrush, alpha = 0.85f)
}

/**
 * Darker Midnight Glass Mesh + Grain fallback for the Lyrics screen on API 30–32.
 */
internal fun DrawScope.drawMidnightLyricsMeshGrainFallback(
    width: Float,
    height: Float,
    timeSec: Float,
    grainBrush: ShaderBrush
) {
    val t = timeSec * 0.34f
    val maxDim = maxOf(width, height)

    drawRect(color = KalinGlassColors.MidnightLyricsBase)

    val nodes = listOf(
        Triple(0.78f + 0.08f * cos(t.toDouble()).toFloat(), 0.28f + 0.08f * sin((t * 0.72f).toDouble()).toFloat(), KalinGlassColors.AquaCyan to 0.24f),
        Triple(0.22f + 0.08f * sin((t * 0.78f).toDouble()).toFloat(), 0.72f + 0.07f * cos((t * 0.66f).toDouble()).toFloat(), KalinGlassColors.NovaViolet to 0.26f),
        Triple(0.50f + 0.06f * sin((t * 0.56f).toDouble()).toFloat(), 0.50f + 0.06f * cos((t * 0.60f).toDouble()).toFloat(), KalinGlassColors.MidnightBlue to 0.52f)
    )
    nodes.forEach { (fx, fy, colorAlpha) ->
        val center = Offset(width * fx, height * fy)
        val radius = maxDim * 0.54f
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to colorAlpha.first.copy(alpha = colorAlpha.second),
                    0.52f to colorAlpha.first.copy(alpha = colorAlpha.second * 0.30f),
                    1.0f to Color.Transparent
                ),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center
        )
    }

    drawRect(brush = grainBrush, alpha = 0.62f)
}

/**
 * Adds a delicate frosted grain sheen over translucent glass surfaces when Mesh · Grain mode is active.
 */
@Composable
fun Modifier.kalinFrostedGrainOverlay(
    enabled: Boolean,
    alpha: Float = 0.42f
): Modifier {
    if (!enabled) return this
    val grainBrush = remember { KalinGrainTileCache.getBrush() }
    return this.drawWithContent {
        drawContent()
        drawRect(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to Color.White.copy(alpha = 0.08f),
                    0.28f to Color.Transparent,
                    1.0f to KalinGlassColors.AquaCyan.copy(alpha = 0.03f)
                )
            )
        )
        drawRect(brush = grainBrush, alpha = alpha)
    }
}
