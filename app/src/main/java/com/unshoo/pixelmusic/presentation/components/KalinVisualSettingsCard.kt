package com.unshoo.pixelmusic.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.unshoo.pixelmusic.data.kalin.KalinBackdropStyle
import com.unshoo.pixelmusic.data.kalin.KalinThemeId
import com.unshoo.pixelmusic.data.kalin.KalinTransitionStyle
import com.unshoo.pixelmusic.data.kalin.KalinVisualPreferences
import com.unshoo.pixelmusic.data.kalin.KalinVisualizerStyle
import com.unshoo.pixelmusic.ui.theme.KalinDisplayFontFamily
import com.unshoo.pixelmusic.ui.theme.KalinGlassColors
import com.unshoo.pixelmusic.ui.theme.KalinLiquidGlassStyle
import com.unshoo.pixelmusic.ui.theme.KalinLiquidGlassTier
import com.unshoo.pixelmusic.ui.theme.kalinFrostedGrainOverlay
import com.unshoo.pixelmusic.ui.theme.kalinLiquidGlass
import com.unshoo.pixelmusic.ui.theme.rememberKalinGlassRuntimeCaps

/**
 * Liquid Glass settings card allowing instant customization of:
 * 1) 6 selectable Liquid Glass Neon themes
 * 2) Native RenderEffect blur (14dp + 180% saturation) & AGSL refraction toggles
 * 3) Dynamic album-art dominant colors
 * 4) Battery-saving reduced animations mode
 * 5) Real-audio HD visualizer toggle + 5 styles
 */
@Composable
fun KalinVisualSettingsCard(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val visualState by KalinVisualPreferences.state.collectAsStateWithLifecycle()
    val palette = visualState.palette
    val glassCaps = rememberKalinGlassRuntimeCaps()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .kalinLiquidGlass(
                shape = RoundedCornerShape(26.dp),
                tier = KalinLiquidGlassTier.ELEVATED_REFRACTION,
                style = KalinLiquidGlassStyle(
                    tintColor = palette.deepMid,
                    tintAlpha = if (visualState.isMeshGrainActive) 0.34f else 0.48f,
                    milkyVeilAlpha = 0.11f,
                    cyanEdgeColor = palette.primaryGlow,
                    violetEdgeColor = palette.accentGlow,
                    magentaEdgeColor = palette.prismHighlight,
                    lateralGlowAlpha = 0.44f,
                    ambientShadowElevation = 8.dp,
                    grainAlpha = if (visualState.isMeshGrainActive) 0.22f else 0.08f
                ),
                dynamicGlow = palette.primaryGlow,
                animate = glassCaps.animationsEnabled
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Palette,
                contentDescription = null,
                tint = palette.primaryGlow,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Temas y Visualizador Kalin",
                fontFamily = KalinDisplayFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = KalinGlassColors.PearlText
            )
        }

        // Glassmorphism Gradient Mesh Grain vs current Liquid Silk selector
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Layers,
                contentDescription = null,
                tint = palette.primaryGlow,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Estilo de interfaz",
                fontFamily = KalinDisplayFontFamily,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = KalinGlassColors.PearlText
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            KalinBackdropStyle.entries.forEach { style ->
                val selected = visualState.backdropStyle == style
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (selected) {
                                Brush.linearGradient(
                                    colors = listOf(
                                        palette.primaryGlow.copy(alpha = 0.30f),
                                        palette.accentGlow.copy(alpha = 0.26f)
                                    )
                                )
                            } else {
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.06f),
                                        Color.White.copy(alpha = 0.04f)
                                    )
                                )
                            }
                        )
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) palette.primaryGlow else Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable { KalinVisualPreferences.setBackdropStyle(context, style) }
                        .padding(horizontal = 10.dp, vertical = 10.dp)
                        .testTag("backdrop_style_${style.storageKey}"),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = style.label,
                            fontFamily = KalinDisplayFontFamily,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = KalinGlassColors.PearlText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Activo",
                                tint = palette.primaryGlow,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = style.subtitle,
                        fontSize = 10.sp,
                        color = KalinGlassColors.LavenderMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (visualState.isMeshGrainActive) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(14.dp)
                    )
                    .clickable {
                        KalinVisualPreferences.setBackdropStyle(context, KalinBackdropStyle.LIQUID_SILK)
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("restore_previous_backdrop_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Restore,
                    contentDescription = "Volver al estilo anterior",
                    tint = palette.primaryGlow,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Volver al estilo anterior (Silk)",
                    fontFamily = KalinDisplayFontFamily,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KalinGlassColors.PearlText
                )
            }
        }

        // All selectable theme swatch cards in a clean 2-column grid
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            KalinThemeId.entries.chunked(2).forEach { rowThemes ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowThemes.forEach { theme ->
                        ThemeSwatchTile(
                            themeId = theme,
                            selected = visualState.themeId == theme,
                            onClick = { KalinVisualPreferences.setTheme(context, theme) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (rowThemes.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        VisualToggleRow(
            icon = Icons.Rounded.Layers,
            title = "Desenfoque Liquid Glass (14dp)",
            subtitle = when {
                glassCaps.isLowPowerOrLowMemory -> "Reducido automáticamente (ahorro/memoria)"
                !glassCaps.supportsRenderEffectBlur -> "Modo cristal ligero en Android 11"
                else -> "Blur nativo + saturación 180% en tiempo real"
            },
            checked = visualState.liquidGlassBlurEnabled,
            accent = palette.primaryGlow,
            testTag = "toggle_liquid_glass_blur",
            onCheckedChange = { KalinVisualPreferences.setLiquidGlassBlurEnabled(context, it) }
        )

        VisualToggleRow(
            icon = Icons.Rounded.AutoAwesome,
            title = "Refracción líquida (AGSL)",
            subtitle = when {
                glassCaps.isLowPowerOrLowMemory -> "Pausada automáticamente por ahorro del sistema"
                !glassCaps.supportsAgslRefraction -> "Requiere Android 13+; usando reflejo cristalino"
                else -> "Distorsión óptica suave inspirada en cristal líquido"
            },
            checked = visualState.liquidGlassRefractionEnabled,
            accent = palette.accentGlow,
            testTag = "toggle_liquid_glass_refraction",
            onCheckedChange = { KalinVisualPreferences.setLiquidGlassRefractionEnabled(context, it) }
        )

        VisualToggleRow(
            icon = Icons.Rounded.AutoAwesome,
            title = "Colores dinámicos de portada",
            subtitle = "Adapta el reproductor a cada canción sin parpadeos",
            checked = visualState.dynamicArtworkColorsEnabled,
            accent = palette.primaryGlow,
            testTag = "toggle_dynamic_art_colors",
            onCheckedChange = { KalinVisualPreferences.setDynamicArtworkColorsEnabled(context, it) }
        )

        VisualToggleRow(
            icon = Icons.Rounded.BatterySaver,
            title = "Ahorrar batería (menos efectos)",
            subtitle = "Reduce animaciones y congela el fondo animado",
            checked = visualState.reduceAnimationsEnabled,
            accent = palette.accentGlow,
            testTag = "toggle_reduce_animations",
            onCheckedChange = { KalinVisualPreferences.setReduceAnimationsEnabled(context, it) }
        )

        VisualToggleRow(
            icon = Icons.Rounded.GraphicEq,
            title = "Visualizador de audio HD",
            subtitle = "Reacciona al audio real sin usar el micrófono",
            checked = visualState.visualizerEnabled,
            accent = palette.primaryGlow,
            testTag = "toggle_audio_visualizer",
            onCheckedChange = { KalinVisualPreferences.setVisualizerEnabled(context, it) }
        )

        if (visualState.visualizerEnabled) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KalinVisualizerStyle.entries.forEach { style ->
                    val selected = visualState.visualizerStyle == style
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (selected) palette.primaryGlow.copy(alpha = 0.28f)
                                else Color.White.copy(alpha = 0.08f)
                            )
                            .border(
                                width = 1.dp,
                                color = if (selected) palette.primaryGlow else Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { KalinVisualPreferences.setVisualizerStyle(context, style) }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("visualizer_style_${style.storageKey}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = style.label,
                            fontFamily = KalinDisplayFontFamily,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) palette.primaryGlow else KalinGlassColors.PearlText.copy(alpha = 0.85f),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.SwapHoriz,
                contentDescription = null,
                tint = palette.accentGlow,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = "Transición entre pantallas",
                    fontFamily = KalinDisplayFontFamily,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KalinGlassColors.PearlText
                )
                Text(
                    text = "Elige el efecto al cambiar de vista",
                    fontSize = 11.sp,
                    color = KalinGlassColors.LavenderMuted
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            KalinTransitionStyle.entries.forEach { style ->
                val selected = visualState.transitionStyle == style
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (selected) {
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        palette.accentGlow.copy(alpha = 0.34f),
                                        palette.primaryGlow.copy(alpha = 0.30f)
                                    )
                                )
                            } else {
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.06f),
                                        Color.White.copy(alpha = 0.06f)
                                    )
                                )
                            }
                        )
                        .border(
                            width = if (selected) 1.4.dp else 1.dp,
                            color = if (selected) palette.primaryGlow else Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { KalinVisualPreferences.setTransitionStyle(context, style) }
                        .padding(horizontal = 8.dp, vertical = 12.dp)
                        .testTag("transition_style_${style.storageKey}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = style.label,
                        fontFamily = KalinDisplayFontFamily,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) KalinGlassColors.PearlText else KalinGlassColors.LavenderMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeSwatchTile(
    themeId: KalinThemeId,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = themeId.palette
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(p.baseDark, p.deepMid)
                )
            )
            .border(
                width = if (selected) 1.6.dp else 1.dp,
                color = if (selected) p.primaryGlow else Color.White.copy(alpha = 0.18f),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .testTag("theme_swatch_${themeId.storageKey}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(p.primaryGlow, p.accentGlow)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Activo",
                    tint = Color(0xFF04071D),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = p.displayName,
                fontFamily = KalinDisplayFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = KalinGlassColors.PearlText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = p.subtitle,
                fontSize = 9.5.sp,
                color = KalinGlassColors.LavenderMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun VisualToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = KalinDisplayFontFamily,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = KalinGlassColors.PearlText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = KalinGlassColors.LavenderMuted,
                lineHeight = 14.sp
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF04071D),
                checkedTrackColor = accent
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
