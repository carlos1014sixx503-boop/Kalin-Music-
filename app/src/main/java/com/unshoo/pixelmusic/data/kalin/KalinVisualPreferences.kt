package com.unshoo.pixelmusic.data.kalin

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Immutable
data class KalinThemePalette(
    val displayName: String,
    val subtitle: String,
    val baseDark: Color,
    val deepMid: Color,
    val secondaryTone: Color,
    val primaryGlow: Color,
    val accentGlow: Color,
    val prismHighlight: Color,
    val pearlText: Color = Color(0xFFF0F6FF),
    val mutedText: Color = Color(0xFFA5B4CF)
)

enum class KalinThemeId(val storageKey: String, val palette: KalinThemePalette) {
    NEON_PULSE(
        storageKey = "neon_pulse",
        palette = KalinThemePalette(
            displayName = "Aqua Nova",
            subtitle = "Midnight #000C3B · Nova Violet · Aqua Cyan",
            baseDark = Color(0xFF000C3B),
            deepMid = Color(0xFF1A074E),
            secondaryTone = Color(0xFF004E66),
            primaryGlow = Color(0xFF00C9C9),
            accentGlow = Color(0xFFB000D8),
            prismHighlight = Color(0xFFD26CE8),
            pearlText = Color(0xFFF3F7FF),
            mutedText = Color(0xFFB0BED9)
        )
    ),
    PURPLE_GALAXY(
        storageKey = "purple_galaxy",
        palette = KalinThemePalette(
            displayName = "Purple Galaxy",
            subtitle = "Púrpura · Índigo · Magenta",
            baseDark = Color(0xFF09041E),
            deepMid = Color(0xFF230B52),
            secondaryTone = Color(0xFF421576),
            primaryGlow = Color(0xFFC084FC),
            accentGlow = Color(0xFFF43F9E),
            prismHighlight = Color(0xFF818CF8)
        )
    ),
    CYBER_PINK(
        storageKey = "cyber_pink",
        palette = KalinThemePalette(
            displayName = "Cyber Pink",
            subtitle = "Rosa coral · Fucsia · Obsidiana",
            baseDark = Color(0xFF11051A),
            deepMid = Color(0xFF330C36),
            secondaryTone = Color(0xFF6B1248),
            primaryGlow = Color(0xFFFF5C8D),
            accentGlow = Color(0xFFD946EF),
            prismHighlight = Color(0xFF38BDF8)
        )
    ),
    LIQUID_CRYSTAL(
        storageKey = "liquid_crystal",
        palette = KalinThemePalette(
            displayName = "Liquid Crystal",
            subtitle = "Turquesa hielo · Plata · Glaciar",
            baseDark = Color(0xFF04101F),
            deepMid = Color(0xFF0B2942),
            secondaryTone = Color(0xFF0E5E73),
            primaryGlow = Color(0xFF5EF2FF),
            accentGlow = Color(0xFF93C5FD),
            prismHighlight = Color(0xFFE0F2FE)
        )
    ),
    ABYSS_PULSE(
        storageKey = "abyss_pulse",
        palette = KalinThemePalette(
            displayName = "Abyss Pulse",
            subtitle = "Abyss · Nebula · Pulse",
            baseDark = Color(0xFF011B27),
            deepMid = Color(0xFF014E6A),
            secondaryTone = Color(0xFF02384D),
            primaryGlow = Color(0xFF28AFCB),
            accentGlow = Color(0xFFFF3D8E),
            prismHighlight = Color(0xFF8BE4F4),
            pearlText = Color(0xFFF0F9FC),
            mutedText = Color(0xFF9AC5D2)
        )
    ),
    CRIMSON_SLATE(
        storageKey = "crimson_slate",
        palette = KalinThemePalette(
            displayName = "Crimson Slate",
            subtitle = "Greige · Slate · Crimson",
            baseDark = Color(0xFF1A1919),
            deepMid = Color(0xFF3A1B1D),
            secondaryTone = Color(0xFF6B6B6B),
            primaryGlow = Color(0xFFB3242A),
            accentGlow = Color(0xFFC6B9AE),
            prismHighlight = Color(0xFFDCD2C9),
            pearlText = Color(0xFFF4EFEA),
            mutedText = Color(0xFFC6B9AE)
        )
    );

    companion object {
        fun fromKey(key: String?): KalinThemeId =
            entries.firstOrNull { it.storageKey == key } ?: NEON_PULSE
    }
}

enum class KalinVisualizerStyle(val storageKey: String, val label: String) {
    BARS("bars", "Barras"),
    WAVE("wave", "Ondas"),
    CIRCULAR("circular", "Circular"),
    ORBS("orbs", "Orbes"),
    HOLO_WAVES("holo_waves", "Holográfico");

    companion object {
        fun fromKey(key: String?): KalinVisualizerStyle =
            entries.firstOrNull { it.storageKey == key } ?: BARS
    }
}

enum class KalinTransitionStyle(val storageKey: String, val label: String) {
    CAROUSEL("carousel", "Carrusel"),
    ZIPPER("zipper", "Zipper"),
    ZOOM_OUT("zoom_out", "Zoom out");

    companion object {
        fun fromKey(key: String?): KalinTransitionStyle =
            entries.firstOrNull { it.storageKey == key } ?: CAROUSEL
    }
}

enum class KalinBackdropStyle(
    val storageKey: String,
    val label: String,
    val subtitle: String
) {
    LIQUID_SILK(
        storageKey = "liquid_silk",
        label = "Silk actual",
        subtitle = "Ondas líquidas suaves"
    ),
    GLASS_MESH_GRAIN(
        storageKey = "glass_mesh_grain",
        label = "Mesh · Grain",
        subtitle = "Glassmorphism + grano fino"
    );

    companion object {
        fun fromKey(key: String?): KalinBackdropStyle =
            entries.firstOrNull { it.storageKey == key } ?: GLASS_MESH_GRAIN
    }
}

@Immutable
data class KalinVisualState(
    val themeId: KalinThemeId = KalinThemeId.NEON_PULSE,
    val backdropStyle: KalinBackdropStyle = KalinBackdropStyle.GLASS_MESH_GRAIN,
    val visualizerEnabled: Boolean = true,
    val visualizerStyle: KalinVisualizerStyle = KalinVisualizerStyle.BARS,
    val transitionStyle: KalinTransitionStyle = KalinTransitionStyle.CAROUSEL,
    val dynamicArtworkColorsEnabled: Boolean = true,
    val reduceAnimationsEnabled: Boolean = false,
    val liquidGlassBlurEnabled: Boolean = true,
    val liquidGlassRefractionEnabled: Boolean = true
) {
    val palette: KalinThemePalette
        get() = themeId.palette
    val isMeshGrainActive: Boolean
        get() = backdropStyle == KalinBackdropStyle.GLASS_MESH_GRAIN
}

/**
 * Lightweight SharedPreferences + StateFlow store for Kalin Music visual themes,
 * battery-saving animation toggle, dynamic album-art color adaptation, Liquid Glass controls,
 * and HD audio visualizer.
 *
 * Uses zero Room schema changes so existing songs, favorites, downloads, and playlists
 * remain 100% untouched.
 */
object KalinVisualPreferences {
    private const val PREFS_NAME = "kalin_visual_preferences"
    private const val KEY_THEME_ID = "theme_id"
    private const val KEY_BACKDROP_STYLE = "backdrop_style"
    private const val KEY_VISUALIZER_ENABLED = "visualizer_enabled"
    private const val KEY_VISUALIZER_STYLE = "visualizer_style"
    private const val KEY_TRANSITION_STYLE = "transition_style"
    private const val KEY_DYNAMIC_ART_COLORS = "dynamic_art_colors_enabled"
    private const val KEY_REDUCE_ANIMATIONS = "reduce_animations_enabled"
    private const val KEY_LIQUID_GLASS_BLUR = "liquid_glass_blur_enabled"
    private const val KEY_LIQUID_GLASS_REFRACTION = "liquid_glass_refraction_enabled"

    @Volatile
    private var prefs: SharedPreferences? = null

    private val _state = MutableStateFlow(KalinVisualState())
    val state: StateFlow<KalinVisualState> = _state.asStateFlow()

    private val _transitionPreviewPulse = MutableStateFlow(0)
    val transitionPreviewPulse: StateFlow<Int> = _transitionPreviewPulse.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        synchronized(this) {
            if (prefs != null) return
            val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs = sp
            _state.value = KalinVisualState(
                themeId = KalinThemeId.fromKey(sp.getString(KEY_THEME_ID, KalinThemeId.NEON_PULSE.storageKey)),
                backdropStyle = KalinBackdropStyle.fromKey(sp.getString(KEY_BACKDROP_STYLE, KalinBackdropStyle.GLASS_MESH_GRAIN.storageKey)),
                visualizerEnabled = sp.getBoolean(KEY_VISUALIZER_ENABLED, true),
                visualizerStyle = KalinVisualizerStyle.fromKey(sp.getString(KEY_VISUALIZER_STYLE, KalinVisualizerStyle.BARS.storageKey)),
                transitionStyle = KalinTransitionStyle.fromKey(sp.getString(KEY_TRANSITION_STYLE, KalinTransitionStyle.CAROUSEL.storageKey)),
                dynamicArtworkColorsEnabled = sp.getBoolean(KEY_DYNAMIC_ART_COLORS, true),
                reduceAnimationsEnabled = sp.getBoolean(KEY_REDUCE_ANIMATIONS, false),
                liquidGlassBlurEnabled = sp.getBoolean(KEY_LIQUID_GLASS_BLUR, true),
                liquidGlassRefractionEnabled = sp.getBoolean(KEY_LIQUID_GLASS_REFRACTION, true)
            )
        }
    }

    fun setTheme(context: Context, themeId: KalinThemeId) {
        init(context)
        prefs?.edit()?.putString(KEY_THEME_ID, themeId.storageKey)?.apply()
        _state.value = _state.value.copy(themeId = themeId)
    }

    fun setBackdropStyle(context: Context, style: KalinBackdropStyle) {
        init(context)
        prefs?.edit()?.putString(KEY_BACKDROP_STYLE, style.storageKey)?.apply()
        _state.value = _state.value.copy(backdropStyle = style)
    }

    fun toggleBackdropStyle(context: Context) {
        init(context)
        val next = if (_state.value.backdropStyle == KalinBackdropStyle.GLASS_MESH_GRAIN) {
            KalinBackdropStyle.LIQUID_SILK
        } else {
            KalinBackdropStyle.GLASS_MESH_GRAIN
        }
        setBackdropStyle(context, next)
    }

    fun setVisualizerEnabled(context: Context, enabled: Boolean) {
        init(context)
        prefs?.edit()?.putBoolean(KEY_VISUALIZER_ENABLED, enabled)?.apply()
        _state.value = _state.value.copy(visualizerEnabled = enabled)
    }

    fun setVisualizerStyle(context: Context, style: KalinVisualizerStyle) {
        init(context)
        prefs?.edit()?.putString(KEY_VISUALIZER_STYLE, style.storageKey)?.apply()
        _state.value = _state.value.copy(visualizerStyle = style)
    }

    fun setTransitionStyle(context: Context, style: KalinTransitionStyle) {
        init(context)
        prefs?.edit()?.putString(KEY_TRANSITION_STYLE, style.storageKey)?.apply()
        _state.value = _state.value.copy(transitionStyle = style)
        _transitionPreviewPulse.value += 1
    }

    fun setDynamicArtworkColorsEnabled(context: Context, enabled: Boolean) {
        init(context)
        prefs?.edit()?.putBoolean(KEY_DYNAMIC_ART_COLORS, enabled)?.apply()
        _state.value = _state.value.copy(dynamicArtworkColorsEnabled = enabled)
    }

    fun setReduceAnimationsEnabled(context: Context, enabled: Boolean) {
        init(context)
        prefs?.edit()?.putBoolean(KEY_REDUCE_ANIMATIONS, enabled)?.apply()
        _state.value = _state.value.copy(reduceAnimationsEnabled = enabled)
    }

    fun setLiquidGlassBlurEnabled(context: Context, enabled: Boolean) {
        init(context)
        prefs?.edit()?.putBoolean(KEY_LIQUID_GLASS_BLUR, enabled)?.apply()
        _state.value = _state.value.copy(liquidGlassBlurEnabled = enabled)
    }

    fun setLiquidGlassRefractionEnabled(context: Context, enabled: Boolean) {
        init(context)
        prefs?.edit()?.putBoolean(KEY_LIQUID_GLASS_REFRACTION, enabled)?.apply()
        _state.value = _state.value.copy(liquidGlassRefractionEnabled = enabled)
    }
}
