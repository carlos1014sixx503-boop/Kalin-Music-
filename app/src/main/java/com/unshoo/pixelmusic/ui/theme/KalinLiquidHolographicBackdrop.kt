package com.unshoo.pixelmusic.ui.theme

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * High-definition AGSL liquid holographic silk shader (Android 13+ / API 33+).
 * Runs directly on the GPU in native screen resolution using the app's dominant
 * midnight navy, electric turquoise, deep teal, and neon orchid purple palette.
 */
private const val KALIN_LIQUID_HOLO_AGSL = """
uniform float2 iResolution;
uniform float iTime;
uniform float iIntensity;

// Fast single-warp liquid silk field with analytical-style sheen (~60% fewer GPU trig ops per pixel)
float3 liquidField(float2 p, float t) {
    float wx = p.x + 0.34 * sin(p.y * 2.15 + t * 0.40);
    float wy = p.y + 0.32 * cos(p.x * 1.95 - t * 0.34);

    float s1 = sin(wx * 2.35 + wy * 1.80 + t * 0.22);
    float c1 = cos(wx * 2.35 + wy * 1.80 + t * 0.22);
    float s2 = sin(wy * 2.95 - wx * 1.50 - t * 0.18);
    float c2 = cos(wy * 2.95 - wx * 1.50 - t * 0.18);
    float s3 = sin((wx - wy) * 3.45 + t * 0.25);

    float h = s1 * 0.48 + s2 * 0.34 + s3 * 0.22;
    float dx = c1 * 1.12 - c2 * 0.51;
    float dy = c1 * 0.86 + c2 * 1.00;
    return float3(h, dx, dy);
}

half4 main(float2 fragCoord) {
    float minDim = max(min(iResolution.x, iResolution.y), 1.0);
    float2 uv = (fragCoord - 0.5 * iResolution) / minDim;
    float2 normUv = fragCoord / max(iResolution, float2(1.0));
    float t = iTime;

    float3 f = liquidField(uv, t);
    float h0 = f.x;

    // Glossy 3D silk fold normal derived in one pass (no extra heightfield samples!)
    float3 n = normalize(float3(-f.y * 1.15, -f.z * 1.15, 1.0));

    float ridge = clamp(0.5 + 0.5 * h0, 0.0, 1.0);
    float holoBand = 0.5 + 0.5 * sin(h0 * 3.8 + n.x * 2.6 + t * 0.22);
    float secondBand = 0.5 + 0.5 * cos(h0 * 2.6 - normUv.y * 2.8 + t * 0.16);

    // Dominant Kalin Music palette: midnight navy, deep indigo, teal, turquoise & neon orchid purple
    float3 midnightNavy = float3(0.018, 0.032, 0.128);
    float3 deepIndigo   = float3(0.080, 0.060, 0.295);
    float3 deepTeal     = float3(0.035, 0.315, 0.425);
    float3 turquoise    = float3(0.133, 0.890, 0.933);
    float3 neonPurple   = float3(0.690, 0.294, 1.000);
    float3 prismViolet  = float3(0.840, 0.420, 0.980);
    float3 icePearl     = float3(0.910, 0.968, 1.000);

    float3 col = mix(midnightNavy, deepIndigo, smoothstep(0.12, 0.72, ridge));
    col = mix(col, deepTeal, smoothstep(0.28, 0.92, holoBand) * 0.72);
    col = mix(col, neonPurple * 0.72, smoothstep(0.45, 0.98, secondBand) * 0.62);

    float3 lCyan = float3(-0.54, -0.63, 0.56);
    float3 lOrchid = float3(0.62, 0.56, 0.54);

    float ndlCyan = max(dot(n, lCyan), 0.0);
    float ndlOrchid = max(dot(n, lOrchid), 0.0);
    float specCyan = pow(max(ndlCyan, 0.0001), 10.0);
    float specOrchid = pow(max(ndlOrchid, 0.0001), 8.0);
    float fresnel = pow(max(1.0 - max(n.z, 0.0), 0.0001), 2.2);

    col += turquoise * (ndlCyan * 0.20 + specCyan * 0.52);
    col += neonPurple * (ndlOrchid * 0.22 + specOrchid * 0.48);

    float3 irid = mix(turquoise, prismViolet, holoBand);
    col += irid * fresnel * (0.34 + 0.22 * secondBand);
    col += icePearl * (specCyan * 0.30 + specOrchid * 0.24);

    // Keep text and player controls crisp and readable on top
    float centerDist = length((normUv - float2(0.5, 0.5)) * float2(1.0, 0.85));
    float readVeil = mix(0.38, 0.16, smoothstep(0.18, 0.92, centerDist));
    col = mix(col, midnightNavy, readVeil);
    col = mix(midnightNavy, col, clamp(iIntensity, 0.35, 1.15));

    return half4(clamp(col, 0.0, 1.0), 1.0);
}
"""

private data class NeonOrbitOrb(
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

private val DefaultNeonOrbitOrbs = listOf(
    NeonOrbitOrb(0.18f, 0.20f, 0.42f, 0.07f, 0.06f, 0.31f, 0.23f, 0.2f, isCyan = false, alpha = 0.24f),
    NeonOrbitOrb(0.84f, 0.28f, 0.36f, 0.06f, 0.07f, 0.25f, 0.34f, 1.6f, isCyan = true, alpha = 0.22f),
    NeonOrbitOrb(0.24f, 0.72f, 0.44f, 0.08f, 0.05f, 0.22f, 0.29f, 3.1f, isCyan = true, alpha = 0.20f),
    NeonOrbitOrb(0.82f, 0.78f, 0.48f, 0.07f, 0.06f, 0.28f, 0.19f, 4.4f, isCyan = false, alpha = 0.26f),
    NeonOrbitOrb(0.54f, 0.46f, 0.24f, 0.11f, 0.09f, 0.39f, 0.27f, 0.9f, isCyan = true, alpha = 0.16f),
    NeonOrbitOrb(0.46f, 0.14f, 0.20f, 0.09f, 0.06f, 0.34f, 0.41f, 2.4f, isCyan = false, alpha = 0.18f)
)

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class LiquidHoloShaderHolder {
    val shader = RuntimeShader(KALIN_LIQUID_HOLO_AGSL)
    val brush = ShaderBrush(shader)
}

@Composable
internal fun KalinLiquidHolographicBackdrop(
    modifier: Modifier = Modifier,
    intensity: Float = 1f
) {
    // Reuse the single app-wide Choreographer frame clock so the background never
    // creates extra coroutines and stays silky even when system ANIMATOR_DURATION_SCALE = 0.
    val sharedClock = LocalKalinFrameMillis.current
    val fallbackClock = remember { mutableLongStateOf(0L) }
    if (sharedClock == null) {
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
                LiquidHoloShaderHolder()
            } catch (_: Throwable) {
                null
            }
        } else {
            null
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 1f || h <= 1f) return@Canvas

            // Reading clockState.value strictly in the draw phase avoids recomposing parent UI screens.
            val timeSec = (clockState.value % 600_000L) / 1000f

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shaderHolder != null) {
                drawLiquidHoloShader(
                    holder = shaderHolder,
                    width = w,
                    height = h,
                    timeSec = timeSec,
                    intensity = intensity
                )
            } else {
                drawLiquidHoloFallback(
                    width = w,
                    height = h,
                    timeSec = timeSec,
                    intensity = intensity
                )
            }

            // Soft luminous NEON ORBIT floating orbs layered gently for depth and glow
            drawFloatingNeonOrbs(
                width = w,
                height = h,
                timeSec = timeSec,
                intensity = intensity
            )
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun DrawScope.drawLiquidHoloShader(
    holder: LiquidHoloShaderHolder,
    width: Float,
    height: Float,
    timeSec: Float,
    intensity: Float
) {
    holder.shader.setFloatUniform("iResolution", width, height)
    holder.shader.setFloatUniform("iTime", timeSec * 0.58f)
    holder.shader.setFloatUniform("iIntensity", intensity)
    drawRect(brush = holder.brush)
}

/**
 * Smooth, lightweight liquid-silk fallback for Android 11–12 (API 30–32).
 */
private fun DrawScope.drawLiquidHoloFallback(
    width: Float,
    height: Float,
    timeSec: Float,
    intensity: Float
) {
    val t = timeSec * 0.42f
    drawRect(
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color(0xFF050922),
                0.36f to Color(0xFF0B1038),
                0.70f to Color(0xFF070C2B),
                1.0f to Color(0xFF04081D)
            )
        )
    )

    val shiftA = sin(t.toDouble()).toFloat() * height * 0.055f
    val shiftB = cos((t * 0.85f).toDouble()).toFloat() * height * 0.06f

    val silkA = Path().apply {
        moveTo(-width * 0.14f, height * 0.24f + shiftA)
        cubicTo(
            width * 0.24f, height * 0.04f - shiftB,
            width * 0.62f, height * 0.44f + shiftB,
            width * 1.14f, height * 0.18f - shiftA
        )
    }
    drawPath(
        path = silkA,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF5B1EA6).copy(alpha = 0.44f * intensity),
                Color(0xFF0C6F82).copy(alpha = 0.46f * intensity),
                Color(0xFF22E3EE).copy(alpha = 0.34f * intensity)
            )
        ),
        style = Stroke(width = width * 0.34f, cap = StrokeCap.Round)
    )
    drawPath(
        path = silkA,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFFB04BFF).copy(alpha = 0.42f * intensity),
                Color(0xFFF0F6FF).copy(alpha = 0.26f * intensity),
                Color(0xFF22E3EE).copy(alpha = 0.44f * intensity)
            )
        ),
        style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
    )

    val silkB = Path().apply {
        moveTo(-width * 0.12f, height * 0.66f - shiftB)
        cubicTo(
            width * 0.34f, height * 0.86f + shiftA,
            width * 0.66f, height * 0.42f - shiftA,
            width * 1.14f, height * 0.72f + shiftB
        )
    }
    drawPath(
        path = silkB,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF0C6F82).copy(alpha = 0.42f * intensity),
                Color(0xFF3B1270).copy(alpha = 0.48f * intensity),
                Color(0xFFB04BFF).copy(alpha = 0.36f * intensity)
            )
        ),
        style = Stroke(width = width * 0.38f, cap = StrokeCap.Round)
    )
    drawPath(
        path = silkB,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF22E3EE).copy(alpha = 0.36f * intensity),
                Color(0xFFF0F6FF).copy(alpha = 0.24f * intensity),
                Color(0xFFB04BFF).copy(alpha = 0.40f * intensity)
            )
        ),
        style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawFloatingNeonOrbs(
    width: Float,
    height: Float,
    timeSec: Float,
    intensity: Float
) {
    val minDim = minOf(width, height)
    DefaultNeonOrbitOrbs.forEach { orb ->
        val cx = width * (orb.baseX + orb.ampX * sin((timeSec * orb.speedX + orb.phaseOffset).toDouble()).toFloat())
        val cy = height * (orb.baseY + orb.ampY * cos((timeSec * orb.speedY + orb.phaseOffset * 1.3f).toDouble()).toFloat())
        val r = minDim * orb.radiusFactor
        val coreColor = if (orb.isCyan) Color(0xFF22E3EE) else Color(0xFFB04BFF)
        val midColor = if (orb.isCyan) Color(0xFF0C6F82) else Color(0xFF5B1EA6)
        val a = (orb.alpha * intensity).coerceIn(0f, 0.42f)

        // Soft outer faux-blur halo (zero expensive RenderEffect pass)
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to coreColor.copy(alpha = a),
                    0.42f to midColor.copy(alpha = a * 0.52f),
                    1.0f to Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = r
            ),
            radius = r,
            center = Offset(cx, cy)
        )

        // Subtle delicate orbiting specular glint inside the orb for depth
        val angle = (timeSec * (if (orb.isCyan) 0.28f else -0.22f) + orb.phaseOffset) * PI
        val glintX = cx + cos(angle).toFloat() * r * 0.22f
        val glintY = cy + sin(angle).toFloat() * r * 0.22f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFF0F6FF).copy(alpha = a * 0.42f),
                    Color.Transparent
                ),
                center = Offset(glintX, glintY),
                radius = r * 0.36f
            ),
            radius = r * 0.36f,
            center = Offset(glintX, glintY)
        )
    }
}
