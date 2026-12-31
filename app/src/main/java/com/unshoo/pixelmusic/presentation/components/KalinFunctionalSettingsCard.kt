package com.unshoo.pixelmusic.presentation.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.unshoo.pixelmusic.data.kalin.KalinAudioQuality
import com.unshoo.pixelmusic.data.kalin.KalinFunctionalPreferences
import com.unshoo.pixelmusic.data.kalin.KalinStorageHelper
import com.unshoo.pixelmusic.data.kalin.KalinVisualPreferences
import com.unshoo.pixelmusic.presentation.viewmodel.KalinPlayerOptionsViewModel
import com.unshoo.pixelmusic.ui.theme.KalinDisplayFontFamily
import com.unshoo.pixelmusic.ui.theme.KalinGlassColors
import com.unshoo.pixelmusic.ui.theme.KalinLiquidGlassStyle
import com.unshoo.pixelmusic.ui.theme.KalinLiquidGlassTier
import com.unshoo.pixelmusic.ui.theme.kalinLiquidGlass
import com.unshoo.pixelmusic.ui.theme.rememberKalinGlassRuntimeCaps
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Clear frosted Liquid Glass card inside Settings exposing:
 * 1) Data saver audio quality (mobile vs Wi-Fi) & Wi-Fi-only downloads
 * 2) Bluetooth auto-resume, offline lyrics auto-save, favorites Wi-Fi sync & playback speed
 * 3) Real disk storage breakdown & 1-tap temp cache cleanup
 * 4) Self-contained JSON backup & restore of playlists/favorites (SAF)
 */
@Composable
fun KalinFunctionalSettingsCard(
    modifier: Modifier = Modifier,
    optionsViewModel: KalinPlayerOptionsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val funcState by KalinFunctionalPreferences.state.collectAsStateWithLifecycle()
    val visualState by KalinVisualPreferences.state.collectAsStateWithLifecycle()
    val storageStats by optionsViewModel.storageStats.collectAsStateWithLifecycle()
    val playbackSpeed by optionsViewModel.playbackSpeed.collectAsStateWithLifecycle()
    val isBusyBackup by optionsViewModel.isBusyBackup.collectAsStateWithLifecycle()
    val accent = visualState.palette.primaryGlow
    val glassCaps = rememberKalinGlassRuntimeCaps()

    LaunchedEffect(Unit) {
        KalinFunctionalPreferences.init(context)
        optionsViewModel.refreshStorageStats()
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) optionsViewModel.exportBackup(uri)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) optionsViewModel.importBackup(uri)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .kalinLiquidGlass(
                shape = RoundedCornerShape(26.dp),
                tier = KalinLiquidGlassTier.ELEVATED_REFRACTION,
                style = KalinLiquidGlassStyle(
                    tintColor = visualState.palette.deepMid,
                    tintAlpha = 0.28f,
                    milkyVeilAlpha = 0.11f,
                    cyanEdgeColor = visualState.palette.primaryGlow,
                    violetEdgeColor = visualState.palette.accentGlow,
                    magentaEdgeColor = visualState.palette.prismHighlight,
                    lateralGlowAlpha = 0.40f,
                    ambientShadowElevation = 8.dp,
                    grainAlpha = 0.18f
                ),
                dynamicGlow = accent,
                animate = glassCaps.animationsEnabled
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Section 1: Data saver & Wi-Fi-only downloads
        SectionHeader(
            icon = Icons.Rounded.DataSaverOn,
            title = "Ahorro de datos y descargas",
            accent = accent
        )

        Text(
            text = "Calidad con datos móviles",
            fontFamily = KalinDisplayFontFamily,
            fontSize = 12.sp,
            color = KalinGlassColors.LavenderMuted
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            KalinAudioQuality.entries.forEach { quality ->
                val selected = funcState.mobileAudioQuality == quality
                GlassChoicePill(
                    label = quality.label,
                    selected = selected,
                    accent = accent,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mobile_quality_${quality.storageKey}"),
                    onClick = { KalinFunctionalPreferences.setMobileAudioQuality(context, quality) }
                )
            }
        }

        Text(
            text = "Calidad con Wi-Fi",
            fontFamily = KalinDisplayFontFamily,
            fontSize = 12.sp,
            color = KalinGlassColors.LavenderMuted
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(KalinAudioQuality.MEDIUM, KalinAudioQuality.HIGH).forEach { quality ->
                val selected = funcState.wifiAudioQuality == quality
                GlassChoicePill(
                    label = quality.label,
                    selected = selected,
                    accent = accent,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("wifi_quality_${quality.storageKey}"),
                    onClick = { KalinFunctionalPreferences.setWifiAudioQuality(context, quality) }
                )
            }
        }

        FunctionalToggleRow(
            icon = Icons.Rounded.Wifi,
            title = "Descargar solo con Wi-Fi",
            subtitle = "Evita gastar datos al bajar canciones o playlists",
            checked = funcState.wifiOnlyDownloads,
            accent = accent,
            testTag = "toggle_wifi_only_downloads",
            onCheckedChange = { KalinFunctionalPreferences.setWifiOnlyDownloads(context, it) }
        )

        FunctionalToggleRow(
            icon = Icons.Rounded.CloudDownload,
            title = "Auto-descargar Favoritos en Wi-Fi",
            subtitle = "Sincroniza tus favoritos nuevos al abrir con Wi-Fi",
            checked = funcState.autoDownloadFavoritesOnWifi,
            accent = accent,
            testTag = "toggle_auto_dl_favorites",
            onCheckedChange = { KalinFunctionalPreferences.setAutoDownloadFavoritesOnWifi(context, it) }
        )

        HorizontalDivider(thickness = 0.7.dp, color = Color.White.copy(alpha = 0.14f))

        // Section 2: Bluetooth, offline lyrics & playback speed
        SectionHeader(
            icon = Icons.Rounded.BluetoothAudio,
            title = "Reproducción y Bluetooth",
            accent = accent
        )

        FunctionalToggleRow(
            icon = Icons.Rounded.BluetoothAudio,
            title = "Reanudar al conectar Bluetooth",
            subtitle = "Continúa la música al conectar audífonos o el carro",
            checked = funcState.autoResumeBluetooth,
            accent = accent,
            testTag = "toggle_auto_resume_bluetooth",
            onCheckedChange = { KalinFunctionalPreferences.setAutoResumeBluetooth(context, it) }
        )

        FunctionalToggleRow(
            icon = Icons.Rounded.Speed,
            title = "Fundido suave al pausar / reproducir",
            subtitle = "Baja el volumen suavemente al pausar y sube al dar play",
            checked = funcState.smoothPlayPauseFade,
            accent = accent,
            testTag = "toggle_smooth_play_pause_fade",
            onCheckedChange = { KalinFunctionalPreferences.setSmoothPlayPauseFade(context, it) }
        )

        FunctionalToggleRow(
            icon = Icons.Rounded.Lyrics,
            title = "Guardar letras offline al descargar",
            subtitle = "Baja la letra sincronizada junto con cada canción",
            checked = funcState.autoDownloadLyrics,
            accent = accent,
            testTag = "toggle_auto_dl_lyrics",
            onCheckedChange = { KalinFunctionalPreferences.setAutoDownloadLyrics(context, it) }
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Speed,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Velocidad rápida",
                fontFamily = KalinDisplayFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = KalinGlassColors.PearlText
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(0.85f, 1.0f, 1.25f, 1.5f).forEach { speed ->
                val selected = abs(playbackSpeed - speed) < 0.02f
                val label = String.format(Locale.US, "%.2fx", speed).replace(".00x", ".0x")
                GlassChoicePill(
                    label = label,
                    selected = selected,
                    accent = accent,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_speed_$label"),
                    onClick = { optionsViewModel.setPlaybackSpeed(speed) }
                )
            }
        }

        FunctionalToggleRow(
            icon = Icons.Rounded.Speed,
            title = "Tono ligado (Slowed / Nightcore)",
            subtitle = "Modifica el tono junto con la velocidad",
            checked = funcState.pitchFollowsSpeed,
            accent = accent,
            testTag = "settings_toggle_pitch_follows",
            onCheckedChange = { KalinFunctionalPreferences.setPitchFollowsSpeed(context, it) }
        )

        HorizontalDivider(thickness = 0.7.dp, color = Color.White.copy(alpha = 0.14f))

        // Section 3: Storage manager
        SectionHeader(
            icon = Icons.Rounded.Storage,
            title = "Espacio y caché",
            accent = accent
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StorageStatTile("Descargas", KalinStorageHelper.formatBytes(storageStats.downloadsBytes), Modifier.weight(1f))
            StorageStatTile("Letras", KalinStorageHelper.formatBytes(storageStats.lyricsBytes), Modifier.weight(1f))
            StorageStatTile("Caché", KalinStorageHelper.formatBytes(storageStats.cacheBytes), Modifier.weight(1f))
        }

        GlassActionButton(
            icon = Icons.Rounded.CleaningServices,
            label = "Limpiar caché (${KalinStorageHelper.formatBytes(storageStats.cacheBytes)})",
            accent = accent,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_clear_cache_button"),
            onClick = { optionsViewModel.clearTempCache() }
        )

        HorizontalDivider(thickness = 0.7.dp, color = Color.White.copy(alpha = 0.14f))

        // Section 4: Playlist Backup & Restore
        SectionHeader(
            icon = Icons.Rounded.FolderZip,
            title = "Respaldo de listas y favoritos",
            accent = accent
        )

        Text(
            text = "Guarda tus playlists y favoritos en un archivo para recuperarlos en otro teléfono.",
            fontSize = 11.5.sp,
            color = KalinGlassColors.LavenderMuted,
            lineHeight = 15.sp
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassActionButton(
                icon = Icons.Rounded.Save,
                label = if (isBusyBackup) "Guardando…" else "Exportar",
                accent = accent,
                modifier = Modifier
                    .weight(1f)
                    .testTag("settings_export_backup_button"),
                onClick = {
                    val dateStamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                    exportLauncher.launch("kalin_music_respaldo_$dateStamp.json")
                }
            )
            GlassActionButton(
                icon = Icons.Rounded.Restore,
                label = if (isBusyBackup) "Cargando…" else "Restaurar",
                accent = accent,
                modifier = Modifier
                    .weight(1f)
                    .testTag("settings_import_backup_button"),
                onClick = {
                    importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                }
            )
        }
    }
}

@Composable
private fun SectionHeader(
    icon: ImageVector,
    title: String,
    accent: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            fontFamily = KalinDisplayFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = KalinGlassColors.PearlText
        )
    }
}

@Composable
private fun GlassChoicePill(
    label: String,
    selected: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) accent.copy(alpha = 0.28f)
                else Color.White.copy(alpha = 0.08f)
            )
            .border(
                width = if (selected) 1.2.dp else 0.8.dp,
                color = if (selected) Color.White.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.18f),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = KalinDisplayFontFamily,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = KalinGlassColors.PearlText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StorageStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(0.8.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            fontFamily = KalinDisplayFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = KalinGlassColors.PearlText,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 10.5.sp,
            color = KalinGlassColors.LavenderMuted,
            maxLines = 1
        )
    }
}

@Composable
private fun GlassActionButton(
    icon: ImageVector,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .border(0.9.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = accent,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            fontFamily = KalinDisplayFontFamily,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = KalinGlassColors.PearlText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FunctionalToggleRow(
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
