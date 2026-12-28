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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.unshoo.pixelmusic.data.kalin.KalinVisualPreferences
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * High-definition AGSL liquid holographic silk shader (Android 13+ / API 33+).
 * Dynamically parameterized with the active Kalin theme palette and optional
 * smooth album-art dominant colors.
 */
private const val KALIN_LIQUID_HOLO_AGSL = """
uniform float2 iResolution;
uniform float iTime;
uniform float iIntensity;
uniform float3 iBaseCol;
uniform float3 iMidCol;
uniform float3 iSecCol;
uniform float3 iPrimaryGlow;
uniform float3 iAccentGlow;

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
    float3 n = normalize(float3(-f.y * 1.15, -f.z * 1.15, 1.0));

    float ridge = clamp(0.5 + 0.5 * h0, 0.0, 1.0);
    float holoBand = 0.5 + 0.5 * sin(h0 * 3.8 + n.x * 2.6 + t * 0.22);
    float secondBand = 0.5 + 0.5 * cos(h0 * 2.6 - normUv.y * 2.8 + t * 0.16);

    float3 icePearl = float3(0.920, 0.968, 1.000);
    float3 col = mix(iBaseCol, iMidCol, smoothstep(0.12, 0.72, ridge));
    col = mix(col, iSecCol, smoothstep(0.28, 0.92, holoBand) * 0.72);
    col = mix(col, iAccentGlow * 0.72, smoothstep(0.45, 0.98, secondBand) * 0.62);

    float3 lPrimary = float3(-0.54, -0.63, 0.56);
    float3 lAccent = float3(0.62, 0.56, 0.54);

    float ndlP = max(dot(n, lPrimary), 0.0);
    float ndlA = max(dot(n, lAccent), 0.0);
    float specP = pow(max(ndlP, 0.0001), 10.0);
    float specA = pow(max(ndlA, 0.0001), 8.0);
    float fresnel = pow(max(1.0 - max(n.z, 0.0), 0.0001), 2.2);

    col += iPrimaryGlow * (ndlP * 0.20 + specP * 0.52);
    col += iAccentGlow * (ndlA * 0.22 + specA * 0.48);

    float3 irid = mix(iPrimaryGlow, iAccentGlow, holoBand);
    col += irid * fresnel * (0.34 + 0.22 * secondBand);
    col += icePearl * (specP * 0.28 + specA * 0.22);

    float centerDist = length((normUv - float2(0.5, 0.5)) * float2(1.0, 0.85));
    float readVeil = mix(0.38, 0.16, smoothstep(0.18, 0.92, centerDist));
    col = mix(col, iBaseCol, readVeil);
    col = mix(iBaseCol, col, clamp(iIntensity, 0.35, 1.15));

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
    val isPrimary: Boolean,
    val alpha: Float
)

private val DefaultNeonOrbitOrbs = listOf(
    NeonOrbitOrb(0.18f, 0.20f, 0.42f, 0.07f, 0.06f, 0.31f, 0.23f, 0.2f, isPrimary = false, alpha = 0.24f),
    NeonOrbitOrb(0.84f, 0.28f, 0.36f, 0.06f, 0.07f, 0.25f, 0.34f, 1.6f, isPrimary = true, alpha = 0.22f),
    NeonOrbitOrb(0.24f, 0.72f, 0.44f, 0.08f, 0.05f, 0.22f, 0.29f, 3.1f, isPrimary = true, alpha = 0.20f),
    NeonOrbitOrb(0.82f, 0.78f, 0.48f, 0.07f, 0.06f, 0.28f, 0.19f, 4.4f, isPrimary = false, alpha = 0.26f),
    NeonOrbitOrb(0.54f, 0.46f, 0.24f, 0.11f, 0.09f, 0.39f, 0.27f, 0.9f, isPrimary = true, alpha = 0.16f),
    NeonOrbitOrb(0.46f, 0.14f, 0.20f, 0.09f, 0.06f, 0.34f, 0.41f, 2.4f, isPrimary = false, alpha = 0.18f)
)

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class LiquidHoloShaderHolder {
    val shader = RuntimeShader(KALIN_LIQUID_HOLO_AGSL)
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
    val palette = visualState.palette
    val useDynamic = visualState.dynamicArtworkColorsEnabled

    // Smoothly blend album art dominant colors into the selected theme palette (no flicker)
    val targetBase = palette.baseDark
    val targetMid = if (useDynamic && dynamicPrimary != null) {
        lerp(palette.deepMid, dynamicPrimary, 0.30f)
    } else {
        palette.deepMid
    }
    val targetSec = if (useDynamic && dynamicAccent != null) {
        lerp(palette.secondaryTone, dynamicAccent, 0.34f)
    } else {
        palette.secondaryTone
    }
    val targetPrimaryGlow = if (useDynamic && dynamicPrimary != null) {
        lerp(palette.primaryGlow, dynamicPrimary, 0.48f)
    } else {
        palette.primaryGlow
    }
    val targetAccentGlow = if (useDynamic && dynamicAccent != null) {
        lerp(palette.accentGlow, dynamicAccent, 0.45f)
    } else {
        palette.accentGlow
    }

    val colorAnimSpec = tween<Color>(durationMillis = if (visualState.reduceAnimationsEnabled) 120 else 750)
    val animBase by animateColorAsState(targetBase, colorAnimSpec, label = "kalinBgBase")
    val animMid by animateColorAsState(targetMid, colorAnimSpec, label = "kalinBgMid")
    val animSec by animateColorAsState(targetSec, colorAnimSpec, label = "kalinBgSec")
    val animPrimary by animateColorAsState(targetPrimaryGlow, colorAnimSpec, label = "kalinBgPrimary")
    val animAccent by animateColorAsState(targetAccentGlow, colorAnimSpec, label = "kalinBgAccent")

    val sharedClock = LocalKalinFrameMillis.current
    val fallbackClock = remember { mutableLongStateOf(0L) }
    if (sharedClock == null && !visualState.reduceAnimationsEnabled) {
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

            val timeSec = if (visualState.reduceAnimationsEnabled) {
                4.2f // Crisp static aesthetic frame for battery saver
            } else {
                (clockState.value % 600_000L) / 1000f
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shaderHolder != null) {
                drawLiquidHoloShader(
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
                drawLiquidHoloFallback(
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

            drawFloatingNeonOrbs(
                width = w,
                height = h,
                timeSec = timeSec,
                intensity = if (visualState.reduceAnimationsEnabled) intensity * 0.7f else intensity,
                primaryGlow = animPrimary,
                accentGlow = animAccent,
                midCol = animMid,
                secCol = animSec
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
    intensity: Float,
    baseCol: Color,
    midCol: Color,
    secCol: Color,
    primaryGlow: Color,
    accentGlow: Color
) {
    holder.shader.setFloatUniform("iResolution", width, height)
    holder.shader.setFloatUniform("iTime", timeSec * 0.58f)
    holder.shader.setFloatUniform("iIntensity", intensity)
    holder.shader.setFloatUniform("iBaseCol", baseCol.red, baseCol.green, baseCol.blue)
    holder.shader.setFloatUniform("iMidCol", midCol.red, midCol.green, midCol.blue)
    holder.shader.setFloatUniform("iSecCol", secCol.red, secCol.green, secCol.blue)
    holder.shader.setFloatUniform("iPrimaryGlow", primaryGlow.red, primaryGlow.green, primaryGlow.blue)
    holder.shader.setFloatUniform("iAccentGlow", accentGlow.red, accentGlow.green, accentGlow.blue)
    drawRect(brush = holder.brush)
}

private fun DrawScope.drawLiquidHoloFallback(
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
    val t = timeSec * 0.42f
    drawRect(
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to baseCol,
                0.36f to midCol,
                0.70f to lerp(baseCol, secCol, 0.35f),
                1.0f to baseCol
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
                accentGlow.copy(alpha = 0.38f * intensity),
                secCol.copy(alpha = 0.46f * intensity),
                primaryGlow.copy(alpha = 0.34f * intensity)
            )
        ),
        style = Stroke(width = width * 0.34f, cap = StrokeCap.Round)
    )
    drawPath(
        path = silkA,
        brush = Brush.linearGradient(
            colors = listOf(
                accentGlow.copy(alpha = 0.42f * intensity),
                Color(0xFFF0F6FF).copy(alpha = 0.24f * intensity),
                primaryGlow.copy(alpha = 0.44f * intensity)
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
                secCol.copy(alpha = 0.42f * intensity),
                midCol.copy(alpha = 0.48f * intensity),
                accentGlow.copy(alpha = 0.36f * intensity)
            )
        ),
        style = Stroke(width = width * 0.38f, cap = StrokeCap.Round)
    )
    drawPath(
        path = silkB,
        brush = Brush.linearGradient(
            colors = listOf(
                primaryGlow.copy(alpha = 0.36f * intensity),
                Color(0xFFF0F6FF).copy(alpha = 0.22f * intensity),
                accentGlow.copy(alpha = 0.40f * intensity)
            )
        ),
        style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawFloatingNeonOrbs(
    width: Float,
    height: Float,
    timeSec: Float,
    intensity: Float,
    primaryGlow: Color,
    accentGlow: Color,
    midCol: Color,
    secCol: Color
) {
    val minDim = minOf(width, height)
    DefaultNeonOrbitOrbs.forEach { orb ->
        val cx = width * (orb.baseX + orb.ampX * sin((timeSec * orb.speedX + orb.phaseOffset).toDouble()).toFloat())
        val cy = height * (orb.baseY + orb.ampY * cos((timeSec * orb.speedY + orb.phaseOffset * 1.3f).toDouble()).toFloat())
        val r = minDim * orb.radiusFactor
        val coreColor = if (orb.isPrimary) primaryGlow else accentGlow
        val outerColor = if (orb.isPrimary) secCol else midCol
        val a = (orb.alpha * intensity).coerceIn(0f, 0.42f)

        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to coreColor.copy(alpha = a),
                    0.42f to outerColor.copy(alpha = a * 0.52f),
                    1.0f to Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = r
            ),
            radius = r,
            center = Offset(cx, cy)
        )

        val angle = (timeSec * (if (orb.isPrimary) 0.28f else -0.22f) + orb.phaseOffset) * PI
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
