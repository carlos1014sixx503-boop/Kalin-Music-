package com.unshoo.pixelmusic.ui.theme

import android.app.ActivityManager
import android.content.Context
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.os.PowerManager
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.unshoo.pixelmusic.data.kalin.KalinVisualPreferences
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Rendering tiers for [KalinLiquidGlass] so mid-range Android devices maintain silky 60fps:
 * - [HERO_LIVE]: Full native GPU RenderEffect backdrop blur (14dp) + 180% saturation +
 *   animated AGSL turbulence/displacement refraction over the live backdrop GraphicsLayer.
 *   Use for floating dock, mini-player, floating ⋮ menus, dialogs, and search bar.
 * - [ELEVATED_REFRACTION]: Single-pass AGSL liquid caustic glass refraction sheen + multi-rim
 *   holographic highlights + soft ambient shadow (no heavy offscreen blur chain).
 *   Use for Equalizer panels, Settings panels, modal bottom sheets, and player controls deck.
 * - [CARD_POLISHED]: Lightweight translucent glass fill + inset white borders + cyan/violet/magenta
 *   lateral glow + diagonal reflection + micro-grain. Zero RenderEffect blur overhead for
 *   smooth scrolling in LazyColumn / LazyVerticalGrid album & playlist lists.
 */
enum class KalinLiquidGlassTier {
    HERO_LIVE,
    ELEVATED_REFRACTION,
    CARD_POLISHED
}

/**
 * Immutable palette + lighting tokens for [KalinLiquidGlass].
 */
@Immutable
data class KalinLiquidGlassStyle(
    val tintColor: Color = Color(0xFF1A2238),
    val tintAlpha: Float = 0.24f,
    val milkyVeilAlpha: Float = 0.12f,
    val blurRadius: Dp = 14.dp,
    val saturation: Float = 1.80f,
    val refractionScaleDp: Float = 6.5f,
    val borderWidth: Dp = 1.15.dp,
    val topWhiteRimAlpha: Float = 0.56f,
    val bottomRimAlpha: Float = 0.30f,
    val cyanEdgeColor: Color = KalinExactTokens.ElectricCyan,
    val violetEdgeColor: Color = KalinExactTokens.NeonViolet,
    val magentaEdgeColor: Color = KalinExactTokens.VividFuchsia,
    val lateralGlowAlpha: Float = 0.42f,
    val ambientShadowElevation: Dp = 10.dp,
    val grainAlpha: Float = 0.18f,
    val animateShimmer: Boolean = true,
    val dynamicAccent: Color? = null
)

/**
 * Native runtime capability + device load snapshot guiding graceful degradation on API 30-32,
 * battery-saver mode, low-memory devices, paused screens, and user Settings toggles.
 */
@Immutable
data class KalinGlassRuntimeCaps(
    val supportsRenderEffectBlur: Boolean,
    val supportsAgslRefraction: Boolean,
    val blurEnabled: Boolean,
    val refractionEnabled: Boolean,
    val animationsEnabled: Boolean,
    val isLowPowerOrLowMemory: Boolean
)

/**
 * Holds a live [GraphicsLayer] of the screen background behind floating glass overlays.
 * Sibling layers sample this layer with zero self-recursion so foreground text stays razor sharp.
 */
@Stable
class KalinBackdropCaptureState(
    val layer: GraphicsLayer
) {
    var rootOffset: Offset by mutableStateOf(Offset.Zero)
        internal set
    var hasRecordedContent: Boolean by mutableStateOf(false)
        internal set
}

val LocalKalinBackdropCapture = compositionLocalOf<KalinBackdropCaptureState?> { null }

@Composable
fun rememberKalinBackdropCaptureState(): KalinBackdropCaptureState {
    val graphicsLayer = rememberGraphicsLayer()
    return remember(graphicsLayer) { KalinBackdropCaptureState(graphicsLayer) }
}

@Composable
fun ProvideKalinBackdropCapture(
    captureState: KalinBackdropCaptureState = rememberKalinBackdropCaptureState(),
    content: @Composable (KalinBackdropCaptureState) -> Unit
) {
    CompositionLocalProvider(LocalKalinBackdropCapture provides captureState) {
        content(captureState)
    }
}

/**
 * Records the decorated background content into [captureState] without modifying visual output.
 * Attach ONLY to sibling background/content layers behind floating [KalinLiquidGlass] widgets.
 */
fun Modifier.kalinBackdropSource(
    captureState: KalinBackdropCaptureState
): Modifier = this
    .onGloballyPositioned { coords ->
        captureState.rootOffset = coords.positionInRoot()
    }
    .drawWithContent {
        captureState.layer.record {
            this@drawWithContent.drawContent()
        }
        if (!captureState.hasRecordedContent) {
            captureState.hasRecordedContent = true
        }
        drawLayer(captureState.layer)
    }

/**
 * Computes active native glass rendering capabilities considering:
 * - Android SDK level (API 31+ RenderEffect, API 33+ AGSL RuntimeShader)
 * - In-app Settings toggles (blur, refraction, reduce animations)
 * - System Power Save mode & Low-RAM / memory pressure
 * - Current Lifecycle visibility (pauses shimmer when screen is not started)
 */
@Composable
fun rememberKalinGlassRuntimeCaps(): KalinGlassRuntimeCaps {
    val context = LocalContext.current
    val visualState by KalinVisualPreferences.state.collectAsStateWithLifecycle()
    val localReduceMotion = LocalKalinReduceMotion.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateFlow.collectAsStateWithLifecycle()

    val isLowPowerOrLowMemory = remember(context) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val powerSave = pm?.isPowerSaveMode == true
        val lowRam = am?.isLowRamDevice == true
        val memInfo = ActivityManager.MemoryInfo()
        val lowMemory = runCatching {
            am?.getMemoryInfo(memInfo)
            memInfo.lowMemory
        }.getOrDefault(false)
        powerSave || lowRam || lowMemory
    }

    val isVisible = lifecycleState.isAtLeast(Lifecycle.State.STARTED)
    val supportsBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val supportsAgsl = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val reduced = localReduceMotion || visualState.reduceAnimationsEnabled

    return remember(
        supportsBlur,
        supportsAgsl,
        visualState.liquidGlassBlurEnabled,
        visualState.liquidGlassRefractionEnabled,
        reduced,
        isVisible,
        isLowPowerOrLowMemory
    ) {
        KalinGlassRuntimeCaps(
            supportsRenderEffectBlur = supportsBlur,
            supportsAgslRefraction = supportsAgsl,
            blurEnabled = supportsBlur && visualState.liquidGlassBlurEnabled && !isLowPowerOrLowMemory,
            refractionEnabled = supportsAgsl && visualState.liquidGlassRefractionEnabled && !isLowPowerOrLowMemory && !reduced,
            animationsEnabled = isVisible && !reduced && !isLowPowerOrLowMemory,
            isLowPowerOrLowMemory = isLowPowerOrLowMemory
        )
    }
}

/**
 * AGSL shader simulating smooth animated turbulence + displacement refraction
 * inspired by SVG `feTurbulence` + `feDisplacementMap` (adapted cleanly to Android pixels/density).
 * Clamps sample coordinates so glass edges remain crystal-clear with zero dark seams.
 */
private const val KALIN_LIQUID_REFRACTION_AGSL = """
uniform shader content;
uniform float2 iResolution;
uniform float iTime;
uniform float iScale;

float hash21(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float smoothNoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + float2(1.0, 0.0));
    float c = hash21(i + float2(0.0, 1.0));
    float d = hash21(i + float2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

half4 main(float2 fragCoord) {
    float2 safeRes = max(iResolution, float2(2.0, 2.0));
    float2 uv = fragCoord / safeRes;

    // Gentle animated 2-octave turbulence field (inspired by feTurbulence)
    float t = iTime * 0.38;
    float2 nCoord1 = uv * float2(4.2, 2.6) + float2(t * 0.45, -t * 0.25);
    float2 nCoord2 = uv * float2(8.5, 5.2) + float2(-t * 0.32, t * 0.40);
    float nX = (smoothNoise(nCoord1) * 0.65 + smoothNoise(nCoord2) * 0.35) - 0.5;
    float nY = (smoothNoise(nCoord1 + float2(7.3, 3.1)) * 0.65 + smoothNoise(nCoord2 + float2(2.7, 9.4)) * 0.35) - 0.5;

    // Subtle lens curvature bias stronger near outer bevel edges (authentic liquid glass edge bend)
    float2 centered = (uv - 0.5) * 2.0;
    float edgeFactor = clamp(dot(centered, centered) * 0.65, 0.15, 1.0);
    float2 edgeLens = centered * (0.28 * edgeFactor);

    // Final pixel displacement adapted cleanly to screen density (never distorts harshly)
    float2 disp = (float2(nX, nY) * 1.45 + edgeLens * 0.35) * iScale;
    float2 samplePos = clamp(fragCoord + disp, float2(1.0, 1.0), safeRes - float2(1.0, 1.0));

    // Subtle micro chromatic dispersion at the curved liquid rim for authentic prism feel
    float2 caOffset = float2(nX * 0.42, nY * 0.22) * (iScale * 0.18 * edgeFactor);
    half4 colR = content.eval(clamp(samplePos + caOffset, float2(1.0, 1.0), safeRes - float2(1.0, 1.0)));
    half4 colG = content.eval(samplePos);
    half4 colB = content.eval(clamp(samplePos - caOffset, float2(1.0, 1.0), safeRes - float2(1.0, 1.0)));

    return half4(colR.r, colG.g, colB.b, colG.a);
}
"""

/**
 * Single-pass AGSL liquid glass caustic sheen shader for [KalinLiquidGlassTier.ELEVATED_REFRACTION].
 * Produces soft moving internal iridescent reflections without requiring an offscreen backdrop blur.
 */
private const val KALIN_LIQUID_CAUSTIC_SHEEN_AGSL = """
uniform float2 iResolution;
uniform float iTime;
uniform float3 iCyan;
uniform float3 iViolet;
uniform float3 iMagenta;
uniform float iStrength;

half4 main(float2 fragCoord) {
    float2 safeRes = max(iResolution, float2(2.0, 2.0));
    float2 uv = fragCoord / safeRes;
    float t = iTime * 0.32;

    // Diagonal traveling pearlescent reflection wave
    float diag = uv.x * 0.72 + uv.y * 0.58 - (0.5 + 0.46 * sin(t));
    float streak = exp(-(diag * diag) / 0.055);

    // Slow organic corner caustic pools (cyan left, violet/magenta right)
    float2 pCyan = float2(0.14 + 0.08 * sin(t * 0.8), 0.18 + 0.08 * cos(t * 0.6));
    float2 pViolet = float2(0.86 + 0.07 * cos(t * 0.7), 0.82 + 0.08 * sin(t * 0.5));
    float2 pMag = float2(0.76 + 0.09 * sin(t * 0.55), 0.16 + 0.07 * cos(t * 0.75));

    float wCyan = exp(-dot(uv - pCyan, uv - pCyan) / 0.22);
    float wViolet = exp(-dot(uv - pViolet, uv - pViolet) / 0.26);
    float wMag = exp(-dot(uv - pMag, uv - pMag) / 0.18);

    float3 col = iCyan * (wCyan * 0.20)
               + iViolet * (wViolet * 0.22)
               + iMagenta * (wMag * 0.14)
               + float3(0.92, 0.97, 1.0) * (streak * 0.16);

    float alpha = clamp((wCyan * 0.22 + wViolet * 0.22 + wMag * 0.16 + streak * 0.20) * iStrength, 0.0, 0.40);
    return half4(col * alpha, alpha);
}
"""

/**
 * Shared shader/filter cache so RuntimeShader compilation and ColorMatrix construction happen
 * ONCE per process rather than on every recomposition or draw frame.
 */
object KalinLiquidGlassShaderCache {
    @Volatile
    private var saturationFilter180: ColorMatrixColorFilter? = null

    @Volatile
    private var cachedRefractionShader: Any? = null

    @Volatile
    private var cachedCausticShader: Any? = null

    @RequiresApi(Build.VERSION_CODES.S)
    fun getSaturationEffect(saturation: Float = 1.80f): RenderEffect {
        val filter = if (kotlin.math.abs(saturation - 1.80f) < 0.01f) {
            saturationFilter180 ?: synchronized(this) {
                saturationFilter180 ?: ColorMatrixColorFilter(
                    ColorMatrix().apply { setSaturation(1.80f) }
                ).also { saturationFilter180 = it }
            }
        } else {
            ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(saturation) })
        }
        return RenderEffect.createColorFilterEffect(filter)
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun createRefractionShaderInstance(): RuntimeShader? {
        return runCatching { RuntimeShader(KALIN_LIQUID_REFRACTION_AGSL) }.getOrNull()
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun getRefractionShader(): RuntimeShader? {
        (cachedRefractionShader as? RuntimeShader)?.let { return it }
        return synchronized(this) {
            (cachedRefractionShader as? RuntimeShader)?.let { return@synchronized it }
            createRefractionShaderInstance()?.also { cachedRefractionShader = it }
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun getCausticShader(): RuntimeShader? {
        (cachedCausticShader as? RuntimeShader)?.let { return it }
        return synchronized(this) {
            (cachedCausticShader as? RuntimeShader)?.let { return@synchronized it }
            runCatching { RuntimeShader(KALIN_LIQUID_CAUSTIC_SHEEN_AGSL) }
                .getOrNull()
                ?.also { cachedCausticShader = it }
        }
    }

    /**
     * Builds the native Android RenderEffect chain matching:
     * `backdrop-filter: blur(14px) saturate(180%)` + subtle animated `feTurbulence` / `feDisplacementMap`.
     */
    @RequiresApi(Build.VERSION_CODES.S)
    fun buildBackdropRenderEffect(
        blurRadiusPx: Float,
        saturation: Float,
        widthPx: Float,
        heightPx: Float,
        timeSec: Float,
        refractionScalePx: Float,
        enableBlur: Boolean,
        enableRefraction: Boolean,
        refractionShaderOverride: Any? = null
    ): RenderEffect? {
        if (!enableBlur && !enableRefraction) return null
        var chain: RenderEffect? = null

        if (enableBlur && blurRadiusPx > 0.5f) {
            val blur = RenderEffect.createBlurEffect(
                blurRadiusPx,
                blurRadiusPx,
                Shader.TileMode.CLAMP
            )
            val sat = getSaturationEffect(saturation)
            chain = RenderEffect.createChainEffect(sat, blur)
        }

        if (enableRefraction && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            refractionScalePx > 0.25f && widthPx > 2f && heightPx > 2f
        ) {
            val shader = (refractionShaderOverride as? RuntimeShader) ?: getRefractionShader()
            if (shader != null) {
                shader.setFloatUniform("iResolution", widthPx, heightPx)
                shader.setFloatUniform("iTime", timeSec)
                shader.setFloatUniform("iScale", refractionScalePx)
                val refract = RenderEffect.createRuntimeShaderEffect(shader, "content")
                chain = if (chain != null) {
                    RenderEffect.createChainEffect(refract, chain)
                } else {
                    refract
                }
            }
        }
        return chain
    }
}

/**
 * Reusable native Android **KalinLiquidGlass** container composable implementing:
 * - Dynamic transparency + real RenderEffect backdrop blur (14dp) + 180% saturation (API 31+)
 * - Real animated AGSL turbulence/displacement refraction (API 33+)
 * - Clean translucent multi-layer glass fallback (API 30 or when disabled in Settings)
 * - Inset white top/bottom specular bevels, cyan/violet/magenta lateral illumination,
 *   diagonal frosted reflections, subtle micro-grain, soft ambient depth shadow
 * - Subtle spring press response & adaptive dominant artwork glow
 */
@Composable
fun KalinLiquidGlass(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    tier: KalinLiquidGlassTier = KalinLiquidGlassTier.ELEVATED_REFRACTION,
    style: KalinLiquidGlassStyle = KalinLiquidGlassStyle(),
    interactive: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    val caps = rememberKalinGlassRuntimeCaps()
    val backdropCapture = LocalKalinBackdropCapture.current
    val density = LocalDensity.current
    val clockState = LocalKalinFrameMillis.current
    val visualState by KalinVisualPreferences.state.collectAsStateWithLifecycle()

    var isPressed by remember { mutableStateOf(false) }
    var glassOffsetInRoot by remember { mutableStateOf(Offset.Zero) }
    var glassSizePx by remember { mutableStateOf(IntSize.Zero) }

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.972f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "kalinGlassPressScale"
    )

    val effectiveCyan = style.cyanEdgeColor
    val effectiveViolet = style.violetEdgeColor
    val effectiveMagenta = style.magentaEdgeColor
    val targetDynamicGlow = style.dynamicAccent ?: visualState.palette.primaryGlow
    val smoothDynamicGlow by animateColorAsState(
        targetValue = targetDynamicGlow,
        animationSpec = tween(durationMillis = if (caps.animationsEnabled) 720 else 120),
        label = "kalinGlassDynamicGlow"
    )

    val blurRadiusPx = remember(style.blurRadius, density) {
        with(density) { style.blurRadius.toPx() }
    }
    // Scale equivalent to SVG scale=40 gently damped to ~6.5dp max so crystal stays legible
    val refractionScalePx = remember(style.refractionScaleDp, density) {
        with(density) { style.refractionScaleDp.dp.toPx() }.coerceIn(0f, 18f)
    }

    val grainBrush = remember { KalinGrainTileCache.getBrush() }
    val refractionShader = remember {
        if (tier == KalinLiquidGlassTier.HERO_LIVE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            KalinLiquidGlassShaderCache.createRefractionShaderInstance()
        } else {
            null
        }
    }
    val causticBrush = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            KalinLiquidGlassShaderCache.getCausticShader()?.let { ShaderBrush(it) }
        } else {
            null
        }
    }

    val timeSecProvider: () -> Float = {
        if (caps.animationsEnabled && style.animateShimmer && clockState != null) {
            (clockState.value % 600_000L) / 1000f
        } else {
            2.4f
        }
    }

    val tapMod = if (interactive || onClick != null) {
        Modifier.pointerInput(onClick) {
            detectTapGestures(
                onPress = {
                    isPressed = true
                    try {
                        tryAwaitRelease()
                    } finally {
                        isPressed = false
                    }
                },
                onTap = { onClick?.invoke() }
            )
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .shadow(
                elevation = style.ambientShadowElevation,
                shape = shape,
                clip = false,
                ambientColor = effectiveViolet.copy(alpha = 0.24f),
                spotColor = Color.Black.copy(alpha = 0.42f)
            )
            .clip(shape)
            .onGloballyPositioned { coords ->
                glassOffsetInRoot = coords.positionInRoot()
                glassSizePx = coords.size
            }
            .then(tapMod),
        contentAlignment = contentAlignment
    ) {
        // Layer 1: Live GPU-blurred, 180% saturated & AGSL-refracted backdrop pixels (HERO_LIVE only)
        if (tier == KalinLiquidGlassTier.HERO_LIVE &&
            backdropCapture != null &&
            (caps.blurEnabled || caps.refractionEnabled) &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        clip = true
                        this.shape = shape
                        val w = glassSizePx.width.toFloat()
                        val h = glassSizePx.height.toFloat()
                        renderEffect = KalinLiquidGlassShaderCache.buildBackdropRenderEffect(
                            blurRadiusPx = blurRadiusPx,
                            saturation = style.saturation,
                            widthPx = w,
                            heightPx = h,
                            timeSec = timeSecProvider(),
                            refractionScalePx = refractionScalePx,
                            enableBlur = caps.blurEnabled,
                            enableRefraction = caps.refractionEnabled,
                            refractionShaderOverride = refractionShader
                        )?.asComposeRenderEffect()
                    }
                    .drawBehind {
                        if (!backdropCapture.hasRecordedContent) return@drawBehind
                        val dx = backdropCapture.rootOffset.x - glassOffsetInRoot.x
                        val dy = backdropCapture.rootOffset.y - glassOffsetInRoot.y
                        translate(left = dx, top = dy) {
                            drawLayer(backdropCapture.layer)
                        }
                    }
            )
        }

        // Layer 2: Polished Liquid Glass material surface (tint, caustic sheen, micro-grain,
        // lateral cyan/violet/magenta lighting, top/bottom inset white specular bevels)
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawBehind {
                    val w = size.width
                    val h = size.height
                    if (w <= 1f || h <= 1f) return@drawBehind

                    val timeSec = timeSecProvider()
                    val outline = shape.createOutline(size, layoutDirection, this)
                    val cornerR = resolveCornerRadiusPx(outline, h)
                    val pressBoost = if (isPressed) 1.32f else 1f

                    // Base crystal translucent body tint
                    drawLiquidGlassBody(
                        outline = outline,
                        cornerRadiusPx = cornerR,
                        style = style,
                        tintBoost = if (tier == KalinLiquidGlassTier.HERO_LIVE && caps.blurEnabled) 0.72f else 1.0f,
                        dynamicGlow = smoothDynamicGlow,
                        cyan = effectiveCyan,
                        violet = effectiveViolet,
                        magenta = effectiveMagenta,
                        timeSec = timeSec,
                        pressBoost = pressBoost,
                        useAgslCaustic = tier != KalinLiquidGlassTier.CARD_POLISHED &&
                            caps.supportsAgslRefraction &&
                            causticBrush != null &&
                            !caps.isLowPowerOrLowMemory,
                        causticBrush = causticBrush,
                        grainBrush = grainBrush,
                        animate = caps.animationsEnabled && style.animateShimmer
                    )
                }
        )

        // Layer 3: Razor-sharp foreground content (never blurred!)
        content()
    }
}

/**
 * Lightweight Modifier variant of [KalinLiquidGlass] for wrapping existing Cards, Rows, Docks,
 * Search Bars, Menus, and Dialogs with zero layout wrapper bloat.
 *
 * When used on HERO surfaces with live RenderEffect backdrop blur, prefer the composable
 * [KalinLiquidGlass] or [kalinLiveBackdropGlassLayer] so foreground text stays razor sharp.
 */
fun Modifier.kalinLiquidGlass(
    shape: Shape = RoundedCornerShape(24.dp),
    style: KalinLiquidGlassStyle = KalinLiquidGlassStyle(),
    tier: KalinLiquidGlassTier = KalinLiquidGlassTier.CARD_POLISHED,
    dynamicGlow: Color = KalinExactTokens.ElectricCyan,
    timeSec: Float = 2.4f,
    animate: Boolean = false
): Modifier {
    val grainBrush = KalinGrainTileCache.getBrush()
    val causticBrush = if (tier != KalinLiquidGlassTier.CARD_POLISHED &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    ) {
        KalinLiquidGlassShaderCache.getCausticShader()?.let { ShaderBrush(it) }
    } else {
        null
    }
    return this
        .shadow(
            elevation = style.ambientShadowElevation,
            shape = shape,
            clip = false,
            ambientColor = style.violetEdgeColor.copy(alpha = 0.20f),
            spotColor = Color.Black.copy(alpha = 0.38f)
        )
        .clip(shape)
        .drawBehind {
            val outline = shape.createOutline(size, layoutDirection, this)
            val cornerR = resolveCornerRadiusPx(outline, size.height)
            drawLiquidGlassBody(
                outline = outline,
                cornerRadiusPx = cornerR,
                style = style,
                tintBoost = 1f,
                dynamicGlow = dynamicGlow,
                cyan = style.cyanEdgeColor,
                violet = style.violetEdgeColor,
                magenta = style.magentaEdgeColor,
                timeSec = timeSec,
                pressBoost = 1f,
                useAgslCaustic = tier != KalinLiquidGlassTier.CARD_POLISHED &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    causticBrush != null,
                causticBrush = causticBrush,
                grainBrush = grainBrush,
                animate = animate
            )
        }
}

/**
 * Reusable live-backdrop GPU blur + 180% saturation + AGSL refraction underlay composable.
 * Place inside a clipped floating container BEHIND its sharp text/icon foreground.
 */
@Composable
fun KalinLiveGlassBackdropUnderlay(
    shape: Shape,
    modifier: Modifier = Modifier,
    blurRadius: Dp = 14.dp,
    saturation: Float = 1.80f,
    refractionScaleDp: Float = 6.5f
) {
    val caps = rememberKalinGlassRuntimeCaps()
    val capture = LocalKalinBackdropCapture.current ?: return
    if ((!caps.blurEnabled && !caps.refractionEnabled) || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return

    val density = LocalDensity.current
    val clockState = LocalKalinFrameMillis.current
    var myOffsetInRoot by remember { mutableStateOf(Offset.Zero) }
    var mySizePx by remember { mutableStateOf(IntSize.Zero) }
    val blurPx = remember(blurRadius, density) { with(density) { blurRadius.toPx() } }
    val refractPx = remember(refractionScaleDp, density) {
        with(density) { refractionScaleDp.dp.toPx() }.coerceIn(0f, 18f)
    }

    val refractionShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            KalinLiquidGlassShaderCache.createRefractionShaderInstance()
        } else {
            null
        }
    }

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                myOffsetInRoot = coords.positionInRoot()
                mySizePx = coords.size
            }
            .graphicsLayer {
                clip = true
                this.shape = shape
                val tSec = if (caps.animationsEnabled && clockState != null) {
                    (clockState.value % 600_000L) / 1000f
                } else {
                    2.4f
                }
                renderEffect = KalinLiquidGlassShaderCache.buildBackdropRenderEffect(
                    blurRadiusPx = blurPx,
                    saturation = saturation,
                    widthPx = mySizePx.width.toFloat(),
                    heightPx = mySizePx.height.toFloat(),
                    timeSec = tSec,
                    refractionScalePx = refractPx,
                    enableBlur = caps.blurEnabled,
                    enableRefraction = caps.refractionEnabled,
                    refractionShaderOverride = refractionShader
                )?.asComposeRenderEffect()
            }
            .drawBehind {
                if (!capture.hasRecordedContent) return@drawBehind
                val dx = capture.rootOffset.x - myOffsetInRoot.x
                val dy = capture.rootOffset.y - myOffsetInRoot.y
                translate(left = dx, top = dy) {
                    drawLayer(capture.layer)
                }
            }
    )
}

private fun resolveCornerRadiusPx(outline: Outline, heightPx: Float): Float = when (outline) {
    is Outline.Rounded -> outline.roundRect.topLeftCornerRadius.x.coerceAtLeast(0f)
    is Outline.Rectangle -> 0f
    is Outline.Generic -> heightPx / 2f
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLiquidGlassBody(
    outline: Outline,
    cornerRadiusPx: Float,
    style: KalinLiquidGlassStyle,
    tintBoost: Float,
    dynamicGlow: Color,
    cyan: Color,
    violet: Color,
    magenta: Color,
    timeSec: Float,
    pressBoost: Float,
    useAgslCaustic: Boolean,
    causticBrush: ShaderBrush?,
    grainBrush: ShaderBrush,
    animate: Boolean
) {
    val w = size.width
    val h = size.height
    val maxDim = maxOf(w, h)
    val cr = CornerRadius(cornerRadiusPx, cornerRadiusPx)

    // 1. Dynamic translucent glass foundation (never opaque black!)
    drawOutline(
        outline = outline,
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to lerpColor(style.tintColor, Color.White, 0.08f).copy(alpha = (style.tintAlpha * tintBoost * 1.08f).coerceIn(0f, 0.72f)),
                0.35f to style.tintColor.copy(alpha = (style.tintAlpha * tintBoost * 0.84f).coerceIn(0f, 0.68f)),
                0.76f to lerpColor(style.tintColor, Color(0xFF0A0D1C), 0.25f).copy(alpha = (style.tintAlpha * tintBoost * 0.92f).coerceIn(0f, 0.72f)),
                1.0f to lerpColor(style.tintColor, violet, 0.14f).copy(alpha = (style.tintAlpha * tintBoost * 1.05f).coerceIn(0f, 0.74f))
            )
        )
    )

    // 2. Milky frosted-glass light veil (gives authentic clear liquid glass density)
    drawOutline(
        outline = outline,
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = (style.milkyVeilAlpha * 1.35f * pressBoost).coerceIn(0f, 0.36f)),
                0.26f to Color.White.copy(alpha = (style.milkyVeilAlpha * 0.50f).coerceIn(0f, 0.22f)),
                0.74f to Color.White.copy(alpha = (style.milkyVeilAlpha * 0.32f).coerceIn(0f, 0.18f)),
                1.0f to Color.White.copy(alpha = (style.milkyVeilAlpha * 0.88f).coerceIn(0f, 0.28f))
            )
        )
    )

    // 3. Optional AGSL animated caustic sheen (ELEVATED_REFRACTION & HERO_LIVE on API 33+)
    if (useAgslCaustic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && causticBrush != null) {
        val shader = KalinLiquidGlassShaderCache.getCausticShader()
        if (shader != null) {
            shader.setFloatUniform("iResolution", w, h)
            shader.setFloatUniform("iTime", timeSec)
            shader.setFloatUniform("iCyan", cyan.red, cyan.green, cyan.blue)
            shader.setFloatUniform("iViolet", violet.red, violet.green, violet.blue)
            shader.setFloatUniform("iMagenta", magenta.red, magenta.green, magenta.blue)
            shader.setFloatUniform("iStrength", (0.72f * pressBoost).coerceIn(0f, 1.15f))
            drawOutline(outline = outline, brush = causticBrush)
        }
    } else {
        // Fallback diagonal translucent reflection & lateral cyan/violet/magenta pools
        val drift = if (animate) sin(timeSec * 0.42f) * 0.10f else 0f
        drawOutline(
            outline = outline,
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to cyan.copy(alpha = 0.10f * style.lateralGlowAlpha * pressBoost / 0.42f),
                    (0.32f + drift).coerceIn(0.12f, 0.55f) to Color.White.copy(alpha = 0.09f * pressBoost),
                    0.62f to Color.Transparent,
                    1.0f to violet.copy(alpha = 0.12f * style.lateralGlowAlpha * pressBoost / 0.42f)
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            )
        )
    }

    // 4. Lateral luminous cyan (left) & violet/magenta (right) edge illumination + adaptive album glow
    val latAlpha = style.lateralGlowAlpha * pressBoost
    drawOutline(
        outline = outline,
        brush = Brush.radialGradient(
            colors = listOf(
                cyan.copy(alpha = (latAlpha * 0.34f).coerceIn(0f, 0.30f)),
                Color.Transparent
            ),
            center = Offset(w * 0.06f, h * 0.36f),
            radius = maxDim * 0.55f
        )
    )
    drawOutline(
        outline = outline,
        brush = Brush.radialGradient(
            colors = listOf(
                lerpColor(violet, magenta, 0.42f).copy(alpha = (latAlpha * 0.32f).coerceIn(0f, 0.28f)),
                Color.Transparent
            ),
            center = Offset(w * 0.94f, h * 0.68f),
            radius = maxDim * 0.55f
        )
    )
    drawOutline(
        outline = outline,
        brush = Brush.radialGradient(
            colors = listOf(
                dynamicGlow.copy(alpha = (latAlpha * 0.22f).coerceIn(0f, 0.22f)),
                Color.Transparent
            ),
            center = Offset(w * 0.24f, h * 0.50f),
            radius = maxDim * 0.46f
        )
    )

    // 5. Fine frosted micro-grain texture (prevents gradient banding & adds tactile glass feel)
    if (style.grainAlpha > 0.01f) {
        drawOutline(outline = outline, brush = grainBrush, alpha = style.grainAlpha)
    }

    // 6. Slow drifting diagonal specular light streak across top edge
    if (animate || cornerRadiusPx > 12f) {
        val shimmerT = if (animate) (0.5f + 0.42f * sin(timeSec * 0.36f)) else 0.28f
        val glintX = w * shimmerT
        val glintHalf = (w * 0.24f).coerceIn(28.dp.toPx(), 110.dp.toPx())
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = (style.topWhiteRimAlpha * 0.72f * pressBoost).coerceIn(0f, 0.85f)),
                    cyan.copy(alpha = (style.topWhiteRimAlpha * 0.35f).coerceIn(0f, 0.50f)),
                    Color.Transparent
                ),
                startX = glintX - glintHalf,
                endX = glintX + glintHalf
            ),
            start = Offset((glintX - glintHalf).coerceAtLeast(cornerRadiusPx * 0.55f), 1.3.dp.toPx()),
            end = Offset((glintX + glintHalf).coerceAtMost((w - cornerRadiusPx * 0.55f).coerceAtLeast(cornerRadiusPx * 0.55f)), 1.3.dp.toPx()),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    // 7. Outer crisp translucent inset white-to-holographic rim border
    val strokeW = style.borderWidth.toPx()
    val angleRad = (if (animate) timeSec * 14f else 28f) * (PI / 180.0)
    val dx = cos(angleRad).toFloat() * w * 0.45f
    val dy = sin(angleRad).toFloat() * h * 0.45f
    drawOutline(
        outline = outline,
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = (style.topWhiteRimAlpha * pressBoost).coerceIn(0f, 0.90f)),
                0.24f to cyan.copy(alpha = (style.lateralGlowAlpha * 0.90f).coerceIn(0f, 0.72f)),
                0.52f to Color.White.copy(alpha = 0.14f),
                0.78f to violet.copy(alpha = (style.lateralGlowAlpha * 0.88f).coerceIn(0f, 0.70f)),
                1.0f to Color.White.copy(alpha = (style.bottomRimAlpha * pressBoost).coerceIn(0f, 0.72f))
            ),
            start = Offset(w * 0.5f - dx, h * 0.5f - dy),
            end = Offset(w * 0.5f + dx, h * 0.5f + dy)
        ),
        style = Stroke(width = strokeW)
    )

    // 8. Soft inset bottom specular reflection lip (emulates CSS inset white box-shadow)
    if (h > 20.dp.toPx()) {
        drawRoundRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color.White.copy(alpha = (style.topWhiteRimAlpha * 0.24f).coerceIn(0f, 0.26f)),
                    0.18f to Color.Transparent,
                    0.82f to Color.Transparent,
                    1.0f to Color.White.copy(alpha = (style.bottomRimAlpha * 0.34f).coerceIn(0f, 0.24f))
                )
            ),
            topLeft = Offset(strokeW, strokeW),
            size = Size((w - strokeW * 2f).coerceAtLeast(1f), (h - strokeW * 2f).coerceAtLeast(1f)),
            cornerRadius = CornerRadius((cornerRadiusPx - strokeW).coerceAtLeast(0f)),
            style = Stroke(width = 1.6.dp.toPx())
        )
    }
}

private fun lerpColor(a: Color, b: Color, t: Float): Color {
    val ct = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * ct,
        green = a.green + (b.green - a.green) * ct,
        blue = a.blue + (b.blue - a.blue) * ct,
        alpha = a.alpha + (b.alpha - a.alpha) * ct
    )
}
