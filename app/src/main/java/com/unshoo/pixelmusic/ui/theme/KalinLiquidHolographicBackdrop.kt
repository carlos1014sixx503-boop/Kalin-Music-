package com.unshoo.pixelmusic.ui.theme

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.unshoo.pixelmusic.data.kalin.KalinVisualPreferences
import kotlinx.coroutines.isActive
import kotlin.math.cos
import kotlin.math.sin

/**
 * Organic liquid-prism silk AGSL shader (Android 13+ / API 33+).
 * Renders smooth, flowing, sculpted liquid folds without any hard drawn lines —
 * blending strictly within the active theme palette (default AQUA NOVA – MIDNIGHT:
 * #000C3B Midnight Blue, #B000D8 Nova Violet, #00C9C9 Aqua Cyan).
 */
private const val KALIN_LIQUID_PRISM_AGSL = """
uniform float2 iResolution;
uniform float iTime;
uniform float iIntensity;
uniform float3 iBaseCol;
uniform float3 iMidCol;
uniform float3 iSecCol;
uniform float3 iPrimaryGlow;
uniform float3 iAccentGlow;

// Smooth multi-layered domain-warped liquid surface for plush, organic silk folds
float liquidHeight(float2 p, float t) {
    // Pass 1: graceful clearly visible fluid drift
    float2 q = float2(
        p.x + 0.42 * sin(p.y * 1.95 + t * 0.56) + 0.18 * cos((p.x + p.y) * 1.45 - t * 0.42),
        p.y + 0.40 * cos(p.x * 1.85 - t * 0.50) + 0.17 * sin((p.x - p.y) * 1.55 + t * 0.38)
    );
    // Pass 2: creamy secondary swirl mimicking liquid mercury / satin folds
    float2 r = float2(
        q.x + 0.28 * sin(q.y * 2.75 - q.x * 1.15 + t * 0.46),
        q.y + 0.26 * cos(q.x * 2.60 + q.y * 1.05 - t * 0.40)
    );

    float s1 = sin(r.x * 2.20 + r.y * 1.70 + t * 0.38);
    float s2 = sin(r.y * 2.75 - r.x * 1.45 - t * 0.32);
    float s3 = cos((r.x + r.y) * 2.05 - t * 0.28);
    float s4 = sin((r.x - r.y) * 3.15 + q.x * 0.92 + t * 0.34);

    return s1 * 0.42 + s2 * 0.30 + s3 * 0.18 + s4 * 0.14;
}

half4 main(float2 fragCoord) {
    float minDim = max(min(iResolution.x, iResolution.y), 1.0);
    float2 uv = (fragCoord - 0.5 * iResolution) / minDim;
    float2 normUv = fragCoord / max(iResolution, float2(1.0));
    float t = iTime;

    float h0 = liquidHeight(uv, t);
    float eps = 0.020;
    float hx = liquidHeight(uv + float2(eps, 0.0), t);
    float hy = liquidHeight(uv + float2(0.0, eps), t);

    // Smooth surface normal for velvety glossy liquid reflections
    float3 n = normalize(float3(-(hx - h0) * 13.5, -(hy - h0) * 13.5, 1.0));

    // Organic chromatic blending across folds (Midnight -> Violet -> Aqua Cyan)
    float ridge = clamp(0.5 + 0.5 * h0, 0.0, 1.0);
    float swirlA = 0.5 + 0.5 * sin(h0 * 3.2 + n.x * 2.4 + t * 0.34);
    float swirlB = 0.5 + 0.5 * cos(h0 * 2.5 - n.y * 2.1 - normUv.y * 1.4 + t * 0.28);

    // Base deep Midnight Blue + moody Dark Ambient velvet folds
    float3 deepBase = iBaseCol * 0.42;
    float3 col = mix(deepBase, iMidCol * 0.54, smoothstep(0.10, 0.74, ridge));
    col = mix(col, iSecCol * 0.62, smoothstep(0.24, 0.90, swirlA) * 0.64);
    col = mix(col, iAccentGlow * 0.34, smoothstep(0.40, 0.95, swirlB) * 0.56);

    // Two soft opposing lights tuned for rich Dark Ambient satin (no harsh neon glare)
    float3 lCyan = normalize(float3(-0.56, -0.58, 0.60));
    float3 lViolet = normalize(float3(0.60, 0.52, 0.60));

    float ndlC = max(dot(n, lCyan), 0.0);
    float ndlV = max(dot(n, lViolet), 0.0);
    float specC = pow(max(ndlC, 0.0001), 10.0);
    float specV = pow(max(ndlV, 0.0001), 9.0);
    float broadGlow = pow(max(ndlC * 0.55 + ndlV * 0.45, 0.0001), 3.0);
    float fresnel = pow(max(1.0 - max(n.z, 0.0), 0.0001), 2.4);

    // Dark Ambient chromatic silk reflections anchored to #000C3B, #B000D8, #00C9C9
    col += iPrimaryGlow * (ndlC * 0.13 + specC * 0.28);
    col += iAccentGlow * (ndlV * 0.14 + specV * 0.26);

    float3 prismMix = mix(iPrimaryGlow, iAccentGlow, swirlA);
    col += prismMix * (fresnel * (0.24 + 0.14 * swirlB) + broadGlow * 0.06);

    // Whisper-soft pale highlight only on the smoothest peaks
    float3 pearlSheen = float3(0.86, 0.93, 1.0);
    col += pearlSheen * (specC * 0.07 + specV * 0.05);

    // Dark atmospheric vignette & readability veil for effortless contrast
    float centerDist = length((normUv - float2(0.5, 0.5)) * float2(1.0, 0.86));
    float readVeil = mix(0.32, 0.18, smoothstep(0.16, 0.94, centerDist));
    col = mix(col, deepBase, readVeil);

    col = mix(deepBase, col, clamp(iIntensity, 0.40, 1.05));
    return half4(clamp(col, 0.0, 1.0), 1.0);
}
"""

/**
 * Darker organic liquid-prism silk shader exclusively for the Lyrics screen (Modo Midnight).
 * Same smooth undulating liquid-silk aesthetic with zero hard lines, anchored to #000519
 * so white/light-gray lyrics and Aqua Cyan (#00C9C9) active line remain crystal clear.
 */
private const val KALIN_MIDNIGHT_LYRICS_PRISM_AGSL = """
uniform float2 iResolution;
uniform float iTime;

float midnightLiquid(float2 p, float t) {
    float2 q = float2(
        p.x + 0.40 * sin(p.y * 1.85 + t * 0.46) + 0.16 * cos((p.x + p.y) * 1.35 - t * 0.34),
        p.y + 0.38 * cos(p.x * 1.75 - t * 0.40) + 0.15 * sin((p.x - p.y) * 1.45 + t * 0.30)
    );
    float2 r = float2(
        q.x + 0.24 * sin(q.y * 2.5 - q.x * 1.05 + t * 0.36),
        q.y + 0.22 * cos(q.x * 2.3 + q.y * 0.95 - t * 0.30)
    );
    float s1 = sin(r.x * 2.0 + r.y * 1.55 + t * 0.30);
    float s2 = sin(r.y * 2.5 - r.x * 1.35 - t * 0.26);
    float s3 = cos((r.x + r.y) * 1.9 - t * 0.22);
    return s1 * 0.45 + s2 * 0.33 + s3 * 0.22;
}

half4 main(float2 fragCoord) {
    float minDim = max(min(iResolution.x, iResolution.y), 1.0);
    float2 uv = (fragCoord - 0.5 * iResolution) / minDim;
    float2 normUv = fragCoord / max(iResolution, float2(1.0));
    float t = iTime;

    float h0 = midnightLiquid(uv, t);
    float eps = 0.022;
    float hx = midnightLiquid(uv + float2(eps, 0.0), t);
    float hy = midnightLiquid(uv + float2(0.0, eps), t);
    float3 n = normalize(float3(-(hx - h0) * 11.5, -(hy - h0) * 11.5, 1.0));

    float3 abyssBase = float3(0.0, 0.0196, 0.0980);   // #000519
    float3 midnight  = float3(0.0, 0.0471, 0.2314);   // #000C3B
    float3 novaViolet = float3(0.6902, 0.0, 0.8471);  // #B000D8
    float3 aquaCyan  = float3(0.0, 0.7882, 0.7882);   // #00C9C9

    float ridge = clamp(0.5 + 0.5 * h0, 0.0, 1.0);
    float swirlA = 0.5 + 0.5 * sin(h0 * 2.9 + n.x * 2.3 + t * 0.30);
    float swirlB = 0.5 + 0.5 * cos(h0 * 2.4 - n.y * 2.1 + t * 0.25);

    // Dark Ambient abyss (#000519) with CLEARLY VISIBLE deep Nova Violet & Aqua Cyan liquid waves
    float3 col = mix(abyssBase, midnight * 1.15, smoothstep(0.12, 0.80, ridge));
    col = mix(col, mix(midnight, aquaCyan, 0.44), smoothstep(0.28, 0.90, swirlA) * 0.54);
    col = mix(col, mix(abyssBase, novaViolet, 0.42), smoothstep(0.32, 0.92, swirlB) * 0.58);

    float3 lCyan = normalize(float3(-0.55, -0.58, 0.60));
    float3 lViolet = normalize(float3(0.58, 0.50, 0.62));
    float ndlC = max(dot(n, lCyan), 0.0);
    float ndlV = max(dot(n, lViolet), 0.0);
    float specC = pow(max(ndlC, 0.0001), 8.5);
    float specV = pow(max(ndlV, 0.0001), 8.0);
    float fresnel = pow(max(1.0 - max(n.z, 0.0), 0.0001), 2.3);

    // Moody Dark Ambient colored silk sheen — visibly flowing behind crisp white/cyan lyrics
    float3 prismTint = mix(aquaCyan, novaViolet, swirlB);
    col += aquaCyan * (ndlC * 0.08 + specC * 0.26);
    col += novaViolet * (ndlV * 0.09 + specV * 0.25);
    col += prismTint * fresnel * 0.24;

    // Slight gentle vignette keeping the whole screen atmospheric and easy on the eyes
    float centerDist = length((normUv - float2(0.5, 0.5)) * float2(0.95, 0.85));
    col = mix(col, abyssBase, smoothstep(0.35, 1.05, centerDist) * 0.26);

    return half4(clamp(col, 0.0, 1.0), 1.0);
}
"""

private data class SoftFluidOrb(
    val baseX: Float,
    val baseY: Float,
    val radiusFactor: Float,
    val ampX: Float,
    val ampY: Float,
    val speedX: Float,
    val speedY: Float,
    val phaseOffset: Float,
    val isCyan: Boolean,
    val alpha: Float
)

private data class SoftAmbientParticle(
    val baseX: Float,
    val baseY: Float,
    val radiusDp: Float,
    val driftX: Float,
    val driftY: Float,
    val speed: Float,
    val phase: Float,
    val isCyan: Boolean,
    val alpha: Float
)

// Restrained Dark Ambient blurred orbs with smooth living drift
private val SoftAquaNovaOrbs = listOf(
    SoftFluidOrb(0.18f, 0.22f, 0.44f, 0.08f, 0.07f, 0.30f, 0.24f, 0.3f, isCyan = false, alpha = 0.14f),
    SoftFluidOrb(0.84f, 0.28f, 0.40f, 0.08f, 0.08f, 0.25f, 0.32f, 1.7f, isCyan = true, alpha = 0.13f),
    SoftFluidOrb(0.24f, 0.74f, 0.46f, 0.09f, 0.06f, 0.22f, 0.28f, 3.0f, isCyan = true, alpha = 0.12f),
    SoftFluidOrb(0.80f, 0.78f, 0.44f, 0.08f, 0.07f, 0.27f, 0.21f, 4.4f, isCyan = false, alpha = 0.14f),
    SoftFluidOrb(0.52f, 0.48f, 0.28f, 0.11f, 0.09f, 0.34f, 0.26f, 2.2f, isCyan = true, alpha = 0.09f)
)

// 12 subtle Dark Ambient floating particles
private val SoftAquaNovaParticles = listOf(
    SoftAmbientParticle(0.14f, 0.78f, 2.0f, 0.05f, 0.08f, 0.34f, 0.3f, isCyan = false, alpha = 0.28f),
    SoftAmbientParticle(0.30f, 0.62f, 1.6f, 0.045f, 0.07f, 0.28f, 1.2f, isCyan = true, alpha = 0.24f),
    SoftAmbientParticle(0.46f, 0.80f, 2.2f, 0.055f, 0.07f, 0.24f, 2.1f, isCyan = false, alpha = 0.22f),
    SoftAmbientParticle(0.64f, 0.50f, 1.8f, 0.048f, 0.068f, 0.32f, 2.9f, isCyan = true, alpha = 0.26f),
    SoftAmbientParticle(0.78f, 0.30f, 2.1f, 0.048f, 0.075f, 0.26f, 3.8f, isCyan = true, alpha = 0.28f),
    SoftAmbientParticle(0.86f, 0.62f, 1.5f, 0.04f, 0.065f, 0.36f, 4.6f, isCyan = false, alpha = 0.20f),
    SoftAmbientParticle(0.22f, 0.34f, 1.9f, 0.046f, 0.068f, 0.30f, 5.2f, isCyan = false, alpha = 0.24f),
    SoftAmbientParticle(0.54f, 0.20f, 1.4f, 0.042f, 0.06f, 0.34f, 0.8f, isCyan = true, alpha = 0.26f),
    SoftAmbientParticle(0.68f, 0.18f, 2.0f, 0.05f, 0.07f, 0.24f, 1.8f, isCyan = false, alpha = 0.22f),
    SoftAmbientParticle(0.38f, 0.42f, 1.5f, 0.042f, 0.065f, 0.29f, 3.2f, isCyan = true, alpha = 0.24f),
    SoftAmbientParticle(0.90f, 0.22f, 1.7f, 0.04f, 0.068f, 0.31f, 4.9f, isCyan = true, alpha = 0.26f),
    SoftAmbientParticle(0.12f, 0.54f, 1.7f, 0.044f, 0.066f, 0.26f, 5.7f, isCyan = false, alpha = 0.22f)
)

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class LiquidPrismShaderHolder {
    val shader = RuntimeShader(KALIN_LIQUID_PRISM_AGSL)
    val brush = ShaderBrush(shader)
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class MidnightLyricsPrismShaderHolder {
    val shader = RuntimeShader(KALIN_MIDNIGHT_LYRICS_PRISM_AGSL)
    val brush = ShaderBrush(shader)
}

@Composable
internal fun KalinLiquidHolographicBackdrop(
    modifier: Modifier = Modifier,
    intensity: Float = 1f,
    dynamicPrimary: Color? = null,
    dynamicAccent: Color? = null
) {
    val visualState by KalinVisualPreferences.state.collectAsStateWithLifecycle()
    val localReduceMotion = LocalKalinReduceMotion.current
    val reduceMotion = localReduceMotion || visualState.reduceAnimationsEnabled
    val palette = visualState.palette
    val useDynamic = visualState.dynamicArtworkColorsEnabled

    val targetBase = palette.baseDark
    val targetMid = if (useDynamic && dynamicPrimary != null) {
        lerp(palette.deepMid, dynamicPrimary, 0.26f)
    } else {
        palette.deepMid
    }
    val targetSec = if (useDynamic && dynamicAccent != null) {
        lerp(palette.secondaryTone, dynamicAccent, 0.28f)
    } else {
        palette.secondaryTone
    }
    val targetPrimaryGlow = if (useDynamic && dynamicPrimary != null) {
        lerp(palette.primaryGlow, dynamicPrimary, 0.40f)
    } else {
        palette.primaryGlow
    }
    val targetAccentGlow = if (useDynamic && dynamicAccent != null) {
        lerp(palette.accentGlow, dynamicAccent, 0.38f)
    } else {
        palette.accentGlow
    }

    val colorAnimSpec = tween<Color>(durationMillis = if (reduceMotion) 120 else 850)
    val animBase by animateColorAsState(targetBase, colorAnimSpec, label = "prismBgBase")
    val animMid by animateColorAsState(targetMid, colorAnimSpec, label = "prismBgMid")
    val animSec by animateColorAsState(targetSec, colorAnimSpec, label = "prismBgSec")
    val animPrimary by animateColorAsState(targetPrimaryGlow, colorAnimSpec, label = "prismBgPrimary")
    val animAccent by animateColorAsState(targetAccentGlow, colorAnimSpec, label = "prismBgAccent")

    val sharedClock = LocalKalinFrameMillis.current
    val fallbackClock = remember { mutableLongStateOf(0L) }
    if (sharedClock == null && !reduceMotion) {
        LaunchedEffect(Unit) {
            var lastNanos = -1L
            var pendingMs = 0L
            while (isActive) {
                withFrameNanos { frameNanos ->
                    if (lastNanos >= 0L) {
                        val deltaMs = ((frameNanos - lastNanos) / 1_000_000L).coerceIn(0L, 64L)
                        pendingMs += deltaMs
                        if (pendingMs >= 33L) {
                            fallbackClock.longValue += pendingMs
                            pendingMs = 0L
                        }
                    }
                    lastNanos = frameNanos
                }
            }
        }
    }
    val clockState = sharedClock ?: fallbackClock

    val shaderHolder = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                LiquidPrismShaderHolder()
            } catch (_: Throwable) {
                null
            }
        } else {
            null
        }
    }

    val isMeshGrain = visualState.isMeshGrainActive
    val meshShaderHolder = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                MeshGrainShaderHolder()
            } catch (_: Throwable) {
                null
            }
        } else {
            null
        }
    }
    val grainBrush = remember { KalinGrainTileCache.getBrush() }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 1f || h <= 1f) return@Canvas

            val timeSec = if (reduceMotion) 4.2f else (clockState.value % 600_000L) / 1000f

            if (isMeshGrain) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && meshShaderHolder != null) {
                    drawMeshGrainShader(
                        holder = meshShaderHolder,
                        width = w,
                        height = h,
                        timeSec = timeSec,
                        intensity = intensity,
                        baseCol = animBase,
                        midCol = animMid,
                        secCol = animSec,
                        primaryGlow = animPrimary,
                        accentGlow = animAccent
                    )
                } else {
                    drawMeshGrainFallback(
                        width = w,
                        height = h,
                        timeSec = timeSec,
                        intensity = intensity,
                        baseCol = animBase,
                        midCol = animMid,
                        secCol = animSec,
                        primaryGlow = animPrimary,
                        accentGlow = animAccent,
                        grainBrush = grainBrush
                    )
                }
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shaderHolder != null) {
                    drawLiquidPrismShader(
                        holder = shaderHolder,
                        width = w,
                        height = h,
                        timeSec = timeSec,
                        intensity = intensity,
                        baseCol = animBase,
                        midCol = animMid,
                        secCol = animSec,
                        primaryGlow = animPrimary,
                        accentGlow = animAccent
                    )
                } else {
                    drawSoftLiquidFallback(
                        width = w,
                        height = h,
                        timeSec = timeSec,
                        intensity = intensity,
                        baseCol = animBase,
                        midCol = animMid,
                        secCol = animSec,
                        primaryGlow = animPrimary,
                        accentGlow = animAccent
                    )
                }

                // Soft blurred orbs only — zero sharp ribbon lines
                drawSoftFluidOrbs(
                    width = w,
                    height = h,
                    timeSec = timeSec,
                    intensity = if (reduceMotion) intensity * 0.70f else intensity,
                    primaryGlow = animPrimary,
                    accentGlow = animAccent
                )

                // Delicate floating particles
                drawSoftAmbientParticles(
                    width = w,
                    height = h,
                    timeSec = timeSec,
                    intensity = if (reduceMotion) intensity * 0.50f else intensity,
                    primaryGlow = animPrimary,
                    accentGlow = animAccent
                )
            }
        }
    }
}

/**
 * Darker organic liquid-prism silk backdrop dedicated to the Lyrics screen (Modo Midnight).
 * Uses the exact same soft undulating liquid waves (zero hard lines) darkened around #000519
 * with zero bright orbs or particles behind lyric text.
 */
@Composable
internal fun KalinMidnightLyricsSurface(
    modifier: Modifier = Modifier
) {
    val visualState by KalinVisualPreferences.state.collectAsStateWithLifecycle()
    val localReduceMotion = LocalKalinReduceMotion.current
    val reduceMotion = localReduceMotion || visualState.reduceAnimationsEnabled
    val sharedClock = LocalKalinFrameMillis.current
    val fallbackClock = remember { mutableLongStateOf(0L) }
    if (sharedClock == null && !reduceMotion) {
        LaunchedEffect(Unit) {
            var lastNanos = -1L
            var pendingMs = 0L
            while (isActive) {
                withFrameNanos { frameNanos ->
                    if (lastNanos >= 0L) {
                        val deltaMs = ((frameNanos - lastNanos) / 1_000_000L).coerceIn(0L, 64L)
                        pendingMs += deltaMs
                        if (pendingMs >= 33L) {
                            fallbackClock.longValue += pendingMs
                            pendingMs = 0L
                        }
                    }
                    lastNanos = frameNanos
                }
            }
        }
    }
    val clockState = sharedClock ?: fallbackClock

    val shaderHolder = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                MidnightLyricsPrismShaderHolder()
            } catch (_: Throwable) {
                null
            }
        } else {
            null
        }
    }

    val isMeshGrain = visualState.isMeshGrainActive
    val meshShaderHolder = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                MidnightLyricsMeshGrainShaderHolder()
            } catch (_: Throwable) {
                null
            }
        } else {
            null
        }
    }
    val grainBrush = remember { KalinGrainTileCache.getBrush() }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 1f || h <= 1f) return@Canvas

            val timeSec = if (reduceMotion) 3.4f else (clockState.value % 600_000L) / 1000f

            if (isMeshGrain) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && meshShaderHolder != null) {
                    meshShaderHolder.shader.setFloatUniform("iResolution", w, h)
                    meshShaderHolder.shader.setFloatUniform("iTime", timeSec * 0.44f)
                    drawRect(brush = meshShaderHolder.brush)
                } else {
                    drawMidnightLyricsMeshGrainFallback(
                        width = w,
                        height = h,
                        timeSec = timeSec,
                        grainBrush = grainBrush
                    )
                }
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shaderHolder != null) {
                    shaderHolder.shader.setFloatUniform("iResolution", w, h)
                    shaderHolder.shader.setFloatUniform("iTime", timeSec * 0.44f)
                    drawRect(brush = shaderHolder.brush)
                } else {
                    drawSoftMidnightLyricsFallback(width = w, height = h, timeSec = timeSec)
                }
            }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun DrawScope.drawLiquidPrismShader(
    holder: LiquidPrismShaderHolder,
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
    holder.shader.setFloatUniform("iTime", timeSec * 0.56f)
    holder.shader.setFloatUniform("iIntensity", intensity)
    holder.shader.setFloatUniform("iBaseCol", baseCol.red, baseCol.green, baseCol.blue)
    holder.shader.setFloatUniform("iMidCol", midCol.red, midCol.green, midCol.blue)
    holder.shader.setFloatUniform("iSecCol", secCol.red, secCol.green, secCol.blue)
    holder.shader.setFloatUniform("iPrimaryGlow", primaryGlow.red, primaryGlow.green, primaryGlow.blue)
    holder.shader.setFloatUniform("iAccentGlow", accentGlow.red, accentGlow.green, accentGlow.blue)
    drawRect(brush = holder.brush)
}

/**
 * Soft, diffused, line-free fluid fallback for Android 11–12 (API 30–32).
 * Uses overlapping wide radial washes so waves feel creamy and organic with zero crisp edges.
 */
private fun DrawScope.drawSoftLiquidFallback(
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
    val t = timeSec * 0.48f
    val minDim = minOf(width, height)

    drawRect(
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to lerp(Color(0xFF000519), baseCol, 0.55f),
                0.42f to lerp(Color(0xFF000519), midCol, 0.46f),
                0.76f to lerp(Color(0xFF000519), secCol, 0.38f),
                1.0f to lerp(Color(0xFF000519), baseCol, 0.52f)
            )
        )
    )

    val pools = listOf(
        Triple(0.22f + 0.08f * sin(t.toDouble()).toFloat(), 0.26f + 0.06f * cos((t * 0.8f).toDouble()).toFloat(), accentGlow to 0.20f),
        Triple(0.76f + 0.07f * cos((t * 0.9f).toDouble()).toFloat(), 0.34f + 0.07f * sin((t * 0.7f).toDouble()).toFloat(), primaryGlow to 0.19f),
        Triple(0.32f + 0.09f * cos((t * 0.7f).toDouble()).toFloat(), 0.70f + 0.06f * sin((t * 0.9f).toDouble()).toFloat(), secCol to 0.28f),
        Triple(0.78f + 0.06f * sin((t * 0.85f).toDouble()).toFloat(), 0.74f + 0.07f * cos((t * 0.65f).toDouble()).toFloat(), accentGlow to 0.18f),
        Triple(0.50f + 0.08f * sin((t * 1.1f).toDouble()).toFloat(), 0.50f + 0.06f * cos((t * 0.95f).toDouble()).toFloat(), primaryGlow to 0.14f)
    )
    pools.forEach { (fx, fy, colorAlpha) ->
        val center = Offset(width * fx, height * fy)
        val radius = minDim * 0.72f
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to colorAlpha.first.copy(alpha = colorAlpha.second * intensity),
                    0.48f to lerp(colorAlpha.first, baseCol, 0.55f).copy(alpha = colorAlpha.second * 0.46f * intensity),
                    1.0f to Color.Transparent
                ),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center
        )
    }
}

/**
 * Darker line-free ambient liquid fallback for Lyrics screen on API 30–32.
 */
private fun DrawScope.drawSoftMidnightLyricsFallback(
    width: Float,
    height: Float,
    timeSec: Float
) {
    val t = timeSec * 0.36f
    val minDim = minOf(width, height)

    drawRect(color = KalinGlassColors.MidnightLyricsBase)

    val pools = listOf(
        Triple(0.20f + 0.08f * sin(t.toDouble()).toFloat(), 0.28f + 0.07f * cos(t.toDouble()).toFloat(), KalinGlassColors.NovaViolet to 0.24f),
        Triple(0.80f + 0.07f * cos((t * 0.8f).toDouble()).toFloat(), 0.68f + 0.08f * sin((t * 0.7f).toDouble()).toFloat(), KalinGlassColors.AquaCyan to 0.26f),
        Triple(0.46f + 0.09f * sin((t * 0.6f).toDouble()).toFloat(), 0.52f + 0.07f * cos((t * 0.9f).toDouble()).toFloat(), KalinGlassColors.MidnightBlue to 0.58f),
        Triple(0.72f + 0.06f * sin((t * 0.9f).toDouble()).toFloat(), 0.26f + 0.06f * cos((t * 0.7f).toDouble()).toFloat(), KalinGlassColors.AquaCyan to 0.18f),
        Triple(0.26f + 0.07f * cos((t * 0.75f).toDouble()).toFloat(), 0.76f + 0.06f * sin((t * 0.85f).toDouble()).toFloat(), KalinGlassColors.NovaViolet to 0.20f)
    )
    pools.forEach { (fx, fy, colorAlpha) ->
        val center = Offset(width * fx, height * fy)
        val radius = minDim * 0.82f
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to colorAlpha.first.copy(alpha = colorAlpha.second),
                    0.55f to colorAlpha.first.copy(alpha = colorAlpha.second * 0.28f),
                    1.0f to Color.Transparent
                ),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center
        )
    }
}

private fun DrawScope.drawSoftFluidOrbs(
    width: Float,
    height: Float,
    timeSec: Float,
    intensity: Float,
    primaryGlow: Color,
    accentGlow: Color
) {
    val minDim = minOf(width, height)
    SoftAquaNovaOrbs.forEach { orb ->
        val cx = width * (orb.baseX + orb.ampX * sin((timeSec * orb.speedX + orb.phaseOffset).toDouble()).toFloat())
        val cy = height * (orb.baseY + orb.ampY * cos((timeSec * orb.speedY + orb.phaseOffset * 1.25f).toDouble()).toFloat())
        val r = minDim * orb.radiusFactor
        val color = if (orb.isCyan) primaryGlow else accentGlow
        val a = (orb.alpha * intensity).coerceIn(0f, 0.36f)

        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to color.copy(alpha = a),
                    0.46f to color.copy(alpha = a * 0.30f),
                    1.0f to Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = r
            ),
            radius = r,
            center = Offset(cx, cy)
        )
    }
}

private fun DrawScope.drawSoftAmbientParticles(
    width: Float,
    height: Float,
    timeSec: Float,
    intensity: Float,
    primaryGlow: Color,
    accentGlow: Color
) {
    val alphaScale = intensity.coerceIn(0.25f, 1.0f)
    SoftAquaNovaParticles.forEach { p ->
        val px = width * (p.baseX + p.driftX * sin((timeSec * p.speed + p.phase).toDouble()).toFloat())
        val py = height * (p.baseY + p.driftY * cos((timeSec * p.speed * 0.8f + p.phase * 1.4f).toDouble()).toFloat())
        val coreR = p.radiusDp.dp.toPx()
        val haloR = coreR * 4.2f
        val color = if (p.isCyan) primaryGlow else accentGlow
        val twinkle = (0.68f + 0.32f * sin((timeSec * (p.speed * 2.2f) + p.phase).toDouble()).toFloat())
        val a = (p.alpha * alphaScale * twinkle).coerceIn(0f, 0.54f)

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(color.copy(alpha = a * 0.50f), Color.Transparent),
                center = Offset(px, py),
                radius = haloR
            ),
            radius = haloR,
            center = Offset(px, py)
        )
        drawCircle(
            color = lerp(color, Color(0xFFF3F7FF), 0.35f).copy(alpha = a),
            radius = coreR,
            center = Offset(px, py)
        )
    }
}
