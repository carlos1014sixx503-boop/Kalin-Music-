package com.unshoo.pixelmusic.presentation.components.player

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.unshoo.pixelmusic.data.model.Song
import com.unshoo.pixelmusic.presentation.components.LyricsSyncControls
import com.unshoo.pixelmusic.presentation.components.SmartImage
import com.unshoo.pixelmusic.presentation.viewmodel.KalinDownloadUiState
import com.unshoo.pixelmusic.presentation.viewmodel.KalinPlayerOptionsViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.unshoo.pixelmusic.ui.theme.KalinDisplayFontFamily
import com.unshoo.pixelmusic.ui.theme.KalinGlassColors
import com.unshoo.pixelmusic.ui.theme.kalinFrostedGlassPanel
import com.unshoo.pixelmusic.utils.AudioMetaUtils
import com.unshoo.pixelmusic.utils.formatDuration
import java.util.Locale
import kotlin.math.abs

/**
 * Dialog displaying full live metadata, format details, source, and cache/download status.
 */
@Composable
fun KalinSongInfoDialog(
    song: Song,
    queueSourceName: String,
    sampleRate: Int?,
    bitrate: Int?,
    mimeType: String?,
    downloadState: KalinDownloadUiState,
    youTubeVideoId: String?,
    onDismiss: () -> Unit
) {
    val effectiveMime = mimeType ?: song.mimeType
    val format = effectiveMime?.let { AudioMetaUtils.mimeTypeToFormat(it) }
        ?.takeIf { it != "-" }
        ?.uppercase(Locale.getDefault()) ?: "Desconocido"
    val effectiveBitrate = bitrate ?: song.bitrate
    val effectiveSampleRate = sampleRate ?: song.sampleRate

    val downloadLabel = when (downloadState) {
        KalinDownloadUiState.Idle -> "En línea (sin descargar)"
        KalinDownloadUiState.LocalDevice -> "Archivo local en dispositivo"
        is KalinDownloadUiState.Downloading -> {
            val pct = downloadState.progress?.let { "${(it * 100).toInt()}%" } ?: ""
            "Descargando $pct".trim()
        }
        is KalinDownloadUiState.Downloaded -> "Descargada (${KalinPlayerOptionsViewModel.formatBytes(downloadState.sizeBytes)})"
        is KalinDownloadUiState.Failed -> "Error de descarga"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E1733),
        titleContentColor = KalinGlassColors.PearlText,
        textContentColor = Color(0xFFD7ECFF),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SmartImage(
                    model = song.albumArtUriString,
                    contentDescription = song.title,
                    shape = RoundedCornerShape(12.dp),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(52.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = KalinDisplayFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = KalinGlassColors.PearlText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = song.displayArtist,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = KalinDisplayFontFamily),
                        color = KalinGlassColors.IceBlueGlint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InfoField("Álbum", song.album.ifBlank { "Desconocido" })
                InfoField("Duración", formatDuration(song.duration))
                if (!song.genre.isNullOrBlank()) InfoField("Género", song.genre)
                if (song.year > 0) InfoField("Año", song.year.toString())
                InfoField("Formato", format)
                effectiveBitrate?.takeIf { it > 0 }?.let {
                    InfoField("Bitrate", "${it / 1000} kbps")
                }
                effectiveSampleRate?.takeIf { it > 0 }?.let {
                    InfoField("Frecuencia", String.format(Locale.US, "%.1f kHz", it / 1000.0))
                }
                InfoField("Origen", when {
                    youTubeVideoId != null -> "YouTube Music ($youTubeVideoId)"
                    queueSourceName.isNotBlank() -> queueSourceName
                    else -> "Biblioteca local"
                })
                InfoField("Estado sin conexión", downloadLabel)
                if (song.path.isNotBlank()) {
                    InfoField("Ubicación", song.path)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Cerrar",
                    color = KalinGlassColors.IceBlueGlint,
                    fontFamily = KalinDisplayFontFamily,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    )
}

@Composable
private fun InfoField(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = KalinDisplayFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp
            ),
            color = Color(0xFFA5D8F0).copy(alpha = 0.72f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = KalinDisplayFontFamily,
                fontSize = 13.5.sp
            ),
            color = KalinGlassColors.PearlText
        )
    }
}

/**
 * Dialog embedding the existing LyricsSyncControls so users can calibrate synced lyrics live.
 */
@Composable
fun KalinLyricsOffsetDialog(
    songTitle: String,
    offsetMillis: Int,
    onOffsetChange: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E1733),
        titleContentColor = KalinGlassColors.PearlText,
        textContentColor = Color(0xFFD7ECFF),
        title = {
            Text(
                text = "Lyrics offset",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = KalinDisplayFontFamily,
                    fontWeight = FontWeight.Bold
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Ajusta la sincronización de la letra para «$songTitle».",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = KalinDisplayFontFamily),
                    color = Color(0xFFA5D8F0)
                )
                LyricsSyncControls(
                    offsetMillis = offsetMillis,
                    onOffsetChange = onOffsetChange,
                    backgroundColor = Color(0xFF1A254B),
                    accentColor = KalinGlassColors.IceBlueGlint,
                    onAccentColor = Color(0xFF040A1E),
                    onBackgroundColor = KalinGlassColors.PearlText
                )
                Text(
                    text = "Valores negativos adelantan la letra; positivos la retrasan.",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = KalinDisplayFontFamily),
                    color = Color.White.copy(alpha = 0.65f)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Listo",
                    color = KalinGlassColors.IceBlueGlint,
                    fontFamily = KalinDisplayFontFamily,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    )
}

/**
 * Bottom sheet displaying live YouTube results for "Abrir álbum" or "Abrir artista"
 * when the current track does not have a local MediaStore albumId/artistId.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KalinRelatedTracksSheet(
    headerLabel: String,
    subtitle: String,
    songs: List<Song>,
    isLoading: Boolean,
    errorMessage: String?,
    onSongSelected: (Song, List<Song>) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF0B132B),
        contentColor = KalinGlassColors.PearlText
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = headerLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = KalinDisplayFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = KalinGlassColors.IceBlueGlint
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = KalinDisplayFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = KalinGlassColors.PearlText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Cerrar",
                        tint = KalinGlassColors.PearlText
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = KalinGlassColors.IceBlueGlint)
                    }
                }
                !errorMessage.isNullOrBlank() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = KalinDisplayFontFamily),
                            color = Color(0xFFA5D8F0)
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(songs, key = { it.id }) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                Color(0xFF14224A).copy(alpha = 0.72f),
                                                Color(0xFF1F1240).copy(alpha = 0.56f)
                                            )
                                        )
                                    )
                                    .border(
                                        width = 0.8.dp,
                                        color = KalinGlassColors.IceBlueGlint.copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .clickable { onSongSelected(item, songs) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SmartImage(
                                    model = item.albumArtUriString,
                                    contentDescription = item.title,
                                    shape = RoundedCornerShape(10.dp),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = KalinDisplayFontFamily,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = KalinGlassColors.PearlText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${item.displayArtist} · ${formatDuration(item.duration)}",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = KalinDisplayFontFamily
                                        ),
                                        color = Color(0xFFA5D8F0).copy(alpha = 0.82f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Reproducir",
                                    tint = KalinGlassColors.IceBlueGlint,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Clear frosted glass dialog for adjusting playback speed (0.75x - 1.5x)
 * with optional linked pitch for Slowed / Nightcore listening.
 */
@Composable
fun KalinSpeedDialog(
    currentSpeed: Float,
    pitchFollowsSpeed: Boolean,
    onSpeedSelected: (Float) -> Unit,
    onPitchFollowsChange: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val presets = listOf(0.75f, 0.85f, 1.0f, 1.15f, 1.25f, 1.5f)
    val palette = com.unshoo.pixelmusic.data.kalin.KalinVisualPreferences.state.collectAsStateWithLifecycle().value.palette
    Dialog(onDismissRequest = onDismiss) {
        val shape = RoundedCornerShape(28.dp)
        com.unshoo.pixelmusic.ui.theme.KalinLiquidGlass(
            modifier = Modifier.fillMaxWidth(),
            shape = shape,
            tier = com.unshoo.pixelmusic.ui.theme.KalinLiquidGlassTier.HERO_LIVE,
            style = com.unshoo.pixelmusic.ui.theme.KalinLiquidGlassStyle(
                tintColor = Color(0xFF1E2230),
                tintAlpha = 0.28f,
                milkyVeilAlpha = 0.13f,
                blurRadius = 14.dp,
                saturation = 1.80f,
                refractionScaleDp = 6.0f,
                cyanEdgeColor = palette.primaryGlow,
                violetEdgeColor = palette.accentGlow,
                magentaEdgeColor = palette.prismHighlight,
                lateralGlowAlpha = 0.46f,
                ambientShadowElevation = 14.dp
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Velocidad de reproducción",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = KalinDisplayFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = KalinGlassColors.PearlText
                )

            // 2 rows x 3 preset pills
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                presets.chunked(3).forEach { rowPresets ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowPresets.forEach { preset ->
                            val selected = abs(currentSpeed - preset) < 0.02f
                            val label = String.format(Locale.US, "%.2fx", preset).replace(".00x", ".0x")
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selected) Color.White.copy(alpha = 0.28f)
                                        else Color.White.copy(alpha = 0.08f)
                                    )
                                    .border(
                                        width = if (selected) 1.2.dp else 0.8.dp,
                                        color = if (selected) Color.White.copy(alpha = 0.68f)
                                        else Color.White.copy(alpha = 0.20f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { onSpeedSelected(preset) }
                                    .padding(vertical = 12.dp)
                                    .testTag("speed_preset_$label"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    color = KalinGlassColors.PearlText,
                                    fontFamily = KalinDisplayFontFamily,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 13.5.sp
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onPitchFollowsChange(!pitchFollowsSpeed) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tono ligado (Slowed / Nightcore)",
                        color = KalinGlassColors.PearlText,
                        fontFamily = KalinDisplayFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp
                    )
                    Text(
                        text = "Cambia el tono junto con la velocidad",
                        color = KalinGlassColors.PearlText.copy(alpha = 0.72f),
                        fontSize = 11.5.sp
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = pitchFollowsSpeed,
                    onCheckedChange = onPitchFollowsChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF04071D),
                        checkedTrackColor = KalinGlassColors.IceBlueGlint
                    ),
                    modifier = Modifier.testTag("toggle_pitch_follows_speed")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        onSpeedSelected(1.0f)
                        onPitchFollowsChange(false)
                    }
                ) {
                    Text(
                        text = "Restablecer",
                        color = KalinGlassColors.PearlText.copy(alpha = 0.80f),
                        fontFamily = KalinDisplayFontFamily
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text(
                        text = "Listo",
                        color = KalinGlassColors.IceBlueGlint,
                        fontFamily = KalinDisplayFontFamily,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            }
        }
    }
}

