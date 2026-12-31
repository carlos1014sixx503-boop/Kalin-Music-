package com.unshoo.pixelmusic.presentation.components.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ArrowCircleDown
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.HeartBroken
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.unshoo.pixelmusic.data.model.Song
import com.unshoo.pixelmusic.presentation.viewmodel.KalinDownloadUiState
import com.unshoo.pixelmusic.presentation.viewmodel.KalinPlayerOptionsViewModel
import com.unshoo.pixelmusic.ui.theme.KalinDisplayFontFamily
import com.unshoo.pixelmusic.ui.theme.KalinGlassColors
import com.unshoo.pixelmusic.ui.theme.KalinLiquidGlass
import com.unshoo.pixelmusic.ui.theme.KalinLiquidGlassStyle
import com.unshoo.pixelmusic.ui.theme.KalinLiquidGlassTier
import com.unshoo.pixelmusic.data.kalin.KalinVisualPreferences
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * Floating Liquid Glass options menu anchored to the top-right of the Full Player
 * for audio-only playback controls and track actions.
 */
@Composable
fun KalinPlayerOptionsMenuOverlay(
    visible: Boolean,
    song: Song,
    isFavorite: Boolean,
    isDisliked: Boolean,
    isLoadingRadio: Boolean,
    downloadState: KalinDownloadUiState,
    activeTimerLabel: String?,
    lyricsOffsetMs: Int,
    onDismiss: () -> Unit,
    onLikeClick: () -> Unit,
    onDislikeClick: () -> Unit,
    onShareClick: () -> Unit,
    onRevertOriginalClick: () -> Unit,
    onAddToPlaylistClick: () -> Unit,
    onStartRadioClick: () -> Unit,
    onPlayNextClick: () -> Unit,
    onAddToQueueClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onRemoveFromCacheClick: () -> Unit,
    onOpenAlbumClick: () -> Unit,
    onOpenArtistClick: () -> Unit,
    onSongInfoClick: () -> Unit,
    onSleepTimerClick: () -> Unit,
    onLyricsOffsetClick: () -> Unit,
    onCopyLogClick: () -> Unit,
    onOpenLyricsClick: () -> Unit = {},
    isLiquidGlassNotificationEnabled: Boolean = false,
    onToggleNotificationStyle: () -> Unit = {},
    playbackSpeed: Float = 1.0f,
    pitchFollowsSpeed: Boolean = false,
    onSpeedClick: () -> Unit = {}
) {
    val palette = KalinVisualPreferences.state.collectAsStateWithLifecycle().value.palette
    AnimatedVisibility(
        visible = visible,
        modifier = Modifier
            .fillMaxSize()
            .zIndex(25f),
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(140))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.24f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        ) {
            AnimatedVisibility(
                visible = visible,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(top = 60.dp, end = 16.dp, bottom = 16.dp),
                enter = scaleIn(
                    initialScale = 0.88f,
                    transformOrigin = TransformOrigin(0.92f, 0.04f),
                    animationSpec = tween(220, easing = FastOutSlowInEasing)
                ) + fadeIn(tween(180)),
                exit = scaleOut(
                    targetScale = 0.90f,
                    transformOrigin = TransformOrigin(0.92f, 0.04f),
                    animationSpec = tween(150, easing = FastOutSlowInEasing)
                ) + fadeOut(tween(130))
            ) {
                val panelShape = RoundedCornerShape(28.dp)
                val panelGlassStyle = remember(palette) {
                    KalinLiquidGlassStyle(
                        tintColor = Color(0xFF1E2230),
                        tintAlpha = 0.26f,
                        milkyVeilAlpha = 0.13f,
                        blurRadius = 14.dp,
                        saturation = 1.80f,
                        refractionScaleDp = 6.5f,
                        cyanEdgeColor = palette.primaryGlow,
                        violetEdgeColor = palette.accentGlow,
                        magentaEdgeColor = palette.prismHighlight,
                        lateralGlowAlpha = 0.48f,
                        ambientShadowElevation = 14.dp,
                        grainAlpha = 0.18f
                    )
                }

                KalinLiquidGlass(
                    modifier = Modifier
                        .widthIn(min = 276.dp, max = 324.dp)
                        .testTag("kalin_player_options_menu"),
                    shape = panelShape,
                    tier = KalinLiquidGlassTier.HERO_LIVE,
                    style = panelGlassStyle
                ) {
                    Column(
                        modifier = Modifier
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 10.dp)
                    ) {
                    // Top Quick Action Bar: Me gusta | No me gusta | Compartir
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        QuickOptionButton(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("option_like"),
                            icon = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            label = "Me gusta",
                            tint = if (isFavorite) KalinGlassColors.IceBlueGlint else KalinGlassColors.PearlText,
                            onClick = onLikeClick
                        )
                        QuickOptionButton(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("option_dislike"),
                            icon = Icons.Rounded.HeartBroken,
                            label = "No me gusta",
                            tint = if (isDisliked) Color(0xFFFF6B9D) else KalinGlassColors.PearlText,
                            onClick = onDislikeClick
                        )
                        QuickOptionButton(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("option_share"),
                            icon = Icons.Rounded.Share,
                            label = "Compartir",
                            tint = KalinGlassColors.PearlText,
                            onClick = onShareClick
                        )
                    }

                    MenuSectionDivider()

                    // Revertir al original
                    MenuOptionRow(
                        icon = Icons.AutoMirrored.Rounded.Undo,
                        title = "Revertir al original",
                        tag = "option_revert_original",
                        onClick = onRevertOriginalClick
                    )

                    MenuSectionDivider()

                    // Playlist / Radio / Queue / Download / Cache
                    MenuOptionRow(
                        icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        title = "Añadir a la lista",
                        tag = "option_add_playlist",
                        onClick = onAddToPlaylistClick
                    )
                    MenuOptionRow(
                        icon = Icons.Rounded.Sensors,
                        title = if (isLoadingRadio) "Iniciando radio…" else "Iniciar radio",
                        tag = "option_start_radio",
                        trailingContent = if (isLoadingRadio) {
                            {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = KalinGlassColors.IceBlueGlint
                                )
                            }
                        } else null,
                        onClick = onStartRadioClick
                    )
                    MenuOptionRow(
                        icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                        title = "Reproducir después",
                        tag = "option_play_next",
                        onClick = onPlayNextClick
                    )
                    MenuOptionRow(
                        icon = Icons.AutoMirrored.Rounded.QueueMusic,
                        title = "Agregar a la cola",
                        tag = "option_add_queue",
                        onClick = onAddToQueueClick
                    )

                    val downloadTitle: String
                    val downloadSubtitle: String?
                    val downloadIcon: ImageVector
                    val downloadTint: Color
                    var showDownloadProgress = false
                    var downloadProgress: Float? = null

                    when (downloadState) {
                        KalinDownloadUiState.Idle -> {
                            downloadTitle = "Descargar"
                            downloadSubtitle = null
                            downloadIcon = Icons.Rounded.ArrowCircleDown
                            downloadTint = KalinGlassColors.PearlText
                        }
                        KalinDownloadUiState.LocalDevice -> {
                            downloadTitle = "En tu dispositivo"
                            downloadSubtitle = "Disponible sin conexión"
                            downloadIcon = Icons.Rounded.CheckCircle
                            downloadTint = KalinGlassColors.IceBlueGlint
                        }
                        is KalinDownloadUiState.Downloading -> {
                            val pct = downloadState.progress?.let { "${(it * 100).toInt()}%" } ?: "…"
                            downloadTitle = "Descargando $pct"
                            downloadSubtitle = if (downloadState.speedBytesPerSec > 0L) {
                                "${KalinPlayerOptionsViewModel.formatBytes(downloadState.speedBytesPerSec)}/s"
                            } else {
                                null
                            }
                            downloadIcon = Icons.Rounded.ArrowCircleDown
                            downloadTint = KalinGlassColors.IceBlueGlint
                            showDownloadProgress = true
                            downloadProgress = downloadState.progress
                        }
                        is KalinDownloadUiState.Downloaded -> {
                            downloadTitle = "Descargada"
                            downloadSubtitle = if (downloadState.sizeBytes > 0L) {
                                KalinPlayerOptionsViewModel.formatBytes(downloadState.sizeBytes)
                            } else {
                                "Disponible sin conexión"
                            }
                            downloadIcon = Icons.Rounded.CheckCircle
                            downloadTint = KalinGlassColors.IceBlueGlint
                        }
                        is KalinDownloadUiState.Failed -> {
                            downloadTitle = "Reintentar descarga"
                            downloadSubtitle = downloadState.message
                            downloadIcon = Icons.Rounded.ArrowCircleDown
                            downloadTint = Color(0xFFFF8AA6)
                        }
                    }

                    MenuOptionRow(
                        icon = downloadIcon,
                        title = downloadTitle,
                        subtitle = downloadSubtitle,
                        iconTint = downloadTint,
                        tag = "option_download",
                        trailingContent = if (showDownloadProgress) {
                            {
                                if (downloadProgress != null) {
                                    CircularProgressIndicator(
                                        progress = { downloadProgress },
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = KalinGlassColors.IceBlueGlint
                                    )
                                } else {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = KalinGlassColors.IceBlueGlint
                                    )
                                }
                            }
                        } else null,
                        onClick = onDownloadClick
                    )

                    MenuOptionRow(
                        icon = Icons.Rounded.DeleteOutline,
                        title = "Quitar de la caché",
                        tag = "option_remove_cache",
                        onClick = onRemoveFromCacheClick
                    )

                    MenuSectionDivider()

                    // Navigation & Song Info
                    MenuOptionRow(
                        icon = Icons.Rounded.Album,
                        title = "Abrir álbum",
                        subtitle = song.album.takeIf { it.isNotBlank() } ?: "Desconocido",
                        tag = "option_open_album",
                        onClick = onOpenAlbumClick
                    )
                    MenuOptionRow(
                        icon = Icons.Rounded.Mic,
                        title = "Abrir artista",
                        subtitle = song.displayArtist.takeIf { it.isNotBlank() } ?: "Desconocido",
                        tag = "option_open_artist",
                        onClick = onOpenArtistClick
                    )
                    MenuOptionRow(
                        icon = Icons.Rounded.Info,
                        title = "Información de la canción",
                        tag = "option_song_info",
                        onClick = onSongInfoClick
                    )

                    MenuSectionDivider()

                    // Tools: Sleep timer, Lyrics offset, Copy log
                    val offsetSubtitle = if (lyricsOffsetMs != 0) {
                        val sign = if (lyricsOffsetMs > 0) "+" else ""
                        String.format(java.util.Locale.US, "%s%.1f s", sign, lyricsOffsetMs / 1000f)
                    } else null

                    val speedLabel = buildString {
                        append(String.format(java.util.Locale.US, "%.2fx", playbackSpeed).replace(".00x", ".0x"))
                        if (pitchFollowsSpeed && kotlin.math.abs(playbackSpeed - 1.0f) > 0.01f) {
                            append(if (playbackSpeed < 1.0f) " · Slowed" else " · Nightcore")
                        }
                    }

                    MenuOptionRow(
                        icon = Icons.Rounded.Speed,
                        title = "Velocidad",
                        subtitle = speedLabel,
                        iconTint = if (kotlin.math.abs(playbackSpeed - 1.0f) > 0.01f) {
                            KalinGlassColors.IceBlueGlint
                        } else {
                            KalinGlassColors.PearlText
                        },
                        tag = "option_playback_speed",
                        onClick = onSpeedClick
                    )
                    MenuOptionRow(
                        icon = Icons.Rounded.Bedtime,
                        title = "Temporizador",
                        subtitle = activeTimerLabel,
                        iconTint = if (activeTimerLabel != null) KalinGlassColors.IceBlueGlint else KalinGlassColors.PearlText,
                        tag = "option_sleep_timer",
                        onClick = onSleepTimerClick
                    )
                    MenuOptionRow(
                        icon = Icons.Rounded.Lyrics,
                        title = "Ver letras",
                        subtitle = "Letra sincronizada en vivo",
                        iconTint = KalinGlassColors.IceBlueGlint,
                        tag = "option_view_lyrics",
                        onClick = onOpenLyricsClick
                    )
                    MenuOptionRow(
                        icon = Icons.Rounded.Tune,
                        title = "Lyrics offset",
                        subtitle = offsetSubtitle,
                        iconTint = if (lyricsOffsetMs != 0) KalinGlassColors.IceBlueGlint else KalinGlassColors.PearlText,
                        tag = "option_lyrics_offset",
                        onClick = onLyricsOffsetClick
                    )
                    MenuOptionRow(
                        icon = Icons.Rounded.BugReport,
                        title = "Copiar registro",
                        tag = "option_copy_log",
                        onClick = onCopyLogClick
                    )
                    MenuOptionRow(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "Notificación Liquid Glass",
                        subtitle = if (isLiquidGlassNotificationEnabled) "Activa (fondo neón)" else "Estándar (sistema)",
                        iconTint = if (isLiquidGlassNotificationEnabled) KalinGlassColors.IceBlueGlint else KalinGlassColors.PearlText,
                        tag = "option_liquid_glass_notification",
                        onClick = onToggleNotificationStyle
                    )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickOptionButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .heightIn(min = 60.dp)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = KalinDisplayFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 11.5.sp
            ),
            color = tint.copy(alpha = 0.94f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MenuOptionRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    tag: String,
    subtitle: String? = null,
    iconTint: Color = KalinGlassColors.PearlText,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = KalinDisplayFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp
                ),
                color = KalinGlassColors.PearlText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = KalinDisplayFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 12.5.sp
                    ),
                    color = Color(0xFFA5D8F0).copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailingContent != null) {
            Spacer(modifier = Modifier.width(10.dp))
            trailingContent()
        }
    }
}

@Composable
private fun MenuSectionDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        thickness = 0.7.dp,
        color = Color.White.copy(alpha = 0.12f)
    )
}
