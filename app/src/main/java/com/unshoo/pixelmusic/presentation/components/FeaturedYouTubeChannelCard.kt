package com.unshoo.pixelmusic.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.unshoo.pixelmusic.data.kalin.KalinVisualPreferences
import com.unshoo.pixelmusic.data.model.Song
import com.unshoo.pixelmusic.presentation.components.subcomps.PlayingEqIcon
import com.unshoo.pixelmusic.presentation.viewmodel.FeaturedChannelUiState
import com.unshoo.pixelmusic.ui.theme.KalinDisplayFontFamily
import com.unshoo.pixelmusic.ui.theme.KalinGlassColors
import com.unshoo.pixelmusic.ui.theme.kalinFrostedGrainOverlay
import com.unshoo.pixelmusic.ui.theme.kalinGlassBorderBrush
import java.util.Locale

/**
 * AQUA NOVA – MIDNIGHT liquid-glass featured YouTube creator card for the Home screen.
 * Highlights the owner's channel (DISTRITO MUSIC 37) with live avatar, subscriber count,
 * playable uploaded songs, and a direct button to open/subscribe on YouTube.
 */
@Composable
fun FeaturedYouTubeChannelCard(
    uiState: FeaturedChannelUiState,
    currentSongId: String?,
    isPlaying: Boolean,
    onSongClick: (Song, List<Song>) -> Unit,
    onPlayAllClick: (List<Song>) -> Unit,
    onOpenChannelClick: (String) -> Unit,
    onRefreshClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val showcase = uiState.showcase
    val songs = showcase?.songs.orEmpty()
    val isMeshGrain = KalinVisualPreferences.state.collectAsStateWithLifecycle().value.isMeshGrainActive
    val cardShape = remember { RoundedCornerShape(24.dp) }
    val subscriberLabel = remember(showcase?.subscriberCount) {
        formatSubscriberCount(showcase?.subscriberCount ?: -1L)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(cardShape)
            .background(
                Brush.linearGradient(
                    colors = if (isMeshGrain) {
                        listOf(
                            Color.White.copy(alpha = 0.09f),
                            KalinGlassColors.GlassFillCard.copy(alpha = 0.44f),
                            KalinGlassColors.NovaViolet.copy(alpha = 0.12f)
                        )
                    } else {
                        listOf(
                            KalinGlassColors.AquaCyan.copy(alpha = 0.14f),
                            KalinGlassColors.GlassFillCard.copy(alpha = 0.80f),
                            KalinGlassColors.NovaViolet.copy(alpha = 0.12f)
                        )
                    }
                )
            )
            .kalinFrostedGrainOverlay(enabled = isMeshGrain, alpha = 0.36f)
            .drawBehind {
                // Soft ambient dark-glow accents echoing DISTRITO MUSIC's cyan crown + AQUA NOVA
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            KalinGlassColors.AquaCyan.copy(alpha = 0.20f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.12f, size.height * 0.14f),
                        radius = size.width * 0.45f
                    ),
                    center = Offset(size.width * 0.12f, size.height * 0.14f),
                    radius = size.width * 0.45f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            KalinGlassColors.NovaViolet.copy(alpha = 0.18f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.90f, size.height * 0.85f),
                        radius = size.width * 0.42f
                    ),
                    center = Offset(size.width * 0.90f, size.height * 0.85f),
                    radius = size.width * 0.42f
                )
            }
            .border(
                width = 1.dp,
                brush = kalinGlassBorderBrush(
                    brightAlpha = 0.34f,
                    violetAlpha = 0.42f,
                    cyanAlpha = 0.50f
                ),
                shape = cardShape
            )
            .padding(vertical = 14.dp)
            .testTag("home_featured_youtube_channel_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header row: Avatar, channel identity, and open-on-YouTube CTA
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChannelAvatarBadge(
                    avatarUrl = showcase?.avatarUrl,
                    displayName = uiState.displayName
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(KalinGlassColors.AquaCyan.copy(alpha = 0.16f))
                                .border(
                                    0.8.dp,
                                    KalinGlassColors.AquaCyan.copy(alpha = 0.45f),
                                    RoundedCornerShape(6.dp)
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "CANAL DE YOUTUBE",
                                color = KalinGlassColors.AquaCyan,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp
                            )
                        }
                        if (showcase?.isVerified == true) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = "Canal verificado",
                                tint = KalinGlassColors.AquaCyan,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    Text(
                        text = uiState.displayName,
                        color = KalinGlassColors.PearlText,
                        fontFamily = KalinDisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    val subtitle = buildString {
                        append(uiState.handle)
                        if (subscriberLabel != null) {
                            append(" · ")
                            append(subscriberLabel)
                        }
                    }
                    Text(
                        text = subtitle,
                        color = KalinGlassColors.LavenderMuted,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Compact open-in-YouTube pill preserving >= 48dp touch target height
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .clickable { onOpenChannelClick(uiState.channelUrl) }
                        .padding(vertical = 6.dp)
                        .testTag("featured_channel_open_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        KalinGlassColors.AquaCyan.copy(alpha = 0.24f),
                                        KalinGlassColors.NovaViolet.copy(alpha = 0.26f)
                                    )
                                )
                            )
                            .border(
                                width = 1.dp,
                                color = KalinGlassColors.AquaCyan.copy(alpha = 0.58f),
                                shape = RoundedCornerShape(50)
                            )
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Canal",
                            color = KalinGlassColors.PearlText,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Abrir canal en YouTube",
                            tint = KalinGlassColors.AquaCyan,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            when {
                uiState.isLoading && songs.isEmpty() -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = KalinGlassColors.AquaCyan,
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "Cargando canciones subidas al canal...",
                            color = KalinGlassColors.LavenderMuted,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                songs.isNotEmpty() -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onPlayAllClick(songs) }
                                    .testTag("featured_channel_play_all_button"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    KalinGlassColors.AquaCyan,
                                                    Color(0xFF4267E6)
                                                )
                                            )
                                        )
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Reproducir canciones del canal",
                                        tint = KalinGlassColors.MidnightLyricsBase,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Reproducir",
                                        color = KalinGlassColors.MidnightLyricsBase,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp
                                    )
                                }
                            }

                            Text(
                                text = "${songs.size} ${if (songs.size == 1) "canción" else "canciones"}",
                                color = KalinGlassColors.LavenderMuted,
                                fontSize = 12.sp
                            )
                        }

                        IconButton(
                            onClick = onRefreshClick,
                            modifier = Modifier.testTag("featured_channel_refresh_button")
                        ) {
                            if (uiState.isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = KalinGlassColors.AquaCyan,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Actualizar canciones del canal",
                                    tint = KalinGlassColors.LavenderMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(
                            items = songs,
                            key = { _, song -> "yt_channel_${song.id}" }
                        ) { _, song ->
                            FeaturedChannelTrackTile(
                                song = song,
                                isCurrentSong = song.id == currentSongId,
                                isPlaying = isPlaying && song.id == currentSongId,
                                onClick = { onSongClick(song, songs) }
                            )
                        }
                    }
                }

                else -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (uiState.hasError) {
                                "Sin conexión ahora. Abre el canal o reintenta."
                            } else {
                                "Aún no se encontraron canciones públicas en el canal."
                            },
                            color = KalinGlassColors.LavenderMuted,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        IconButton(
                            onClick = onRefreshClick,
                            modifier = Modifier.testTag("featured_channel_retry_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Reintentar cargar canal",
                                tint = KalinGlassColors.AquaCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelAvatarBadge(
    avatarUrl: String?,
    displayName: String
) {
    Box(
        modifier = Modifier
            .size(54.dp)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        KalinGlassColors.AquaCyan.copy(alpha = 0.28f),
                        KalinGlassColors.MidnightBlue
                    )
                )
            )
            .border(
                width = 1.6.dp,
                brush = Brush.sweepGradient(
                    colors = listOf(
                        KalinGlassColors.AquaCyan,
                        KalinGlassColors.NovaViolet,
                        KalinGlassColors.AquaCyan
                    )
                ),
                shape = CircleShape
            )
            .padding(2.dp)
            .clip(CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (!avatarUrl.isNullOrBlank()) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = "Logo del canal $displayName",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(KalinGlassColors.DeepIndigo),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = "Logo de $displayName",
                    tint = KalinGlassColors.AquaCyan,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun FeaturedChannelTrackTile(
    song: Song,
    isCurrentSong: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    val tileShape = remember { RoundedCornerShape(16.dp) }
    val durationLabel = remember(song.duration) {
        formatTrackDuration(song.duration)
    }

    Column(
        modifier = Modifier
            .width(146.dp)
            .clip(tileShape)
            .background(
                if (isCurrentSong) {
                    KalinGlassColors.AquaCyan.copy(alpha = 0.14f)
                } else {
                    KalinGlassColors.MidnightBlue.copy(alpha = 0.48f)
                }
            )
            .border(
                width = if (isCurrentSong) 1.2.dp else 0.8.dp,
                color = if (isCurrentSong) {
                    KalinGlassColors.AquaCyan.copy(alpha = 0.72f)
                } else {
                    KalinGlassColors.RimBrightSilver.copy(alpha = 0.20f)
                },
                shape = tileShape
            )
            .clickable(onClick = onClick)
            .padding(8.dp)
            .testTag("featured_channel_song_tile")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .clip(RoundedCornerShape(11.dp))
                .background(KalinGlassColors.DeepIndigo)
        ) {
            SmartImage(
                model = song.albumArtUriString,
                contentDescription = "Portada de ${song.title}",
                contentScale = ContentScale.Crop,
                shape = RoundedCornerShape(11.dp),
                modifier = Modifier.fillMaxSize()
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.42f)
                            )
                        )
                    )
            )

            if (isCurrentSong) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(KalinGlassColors.MidnightLyricsBase.copy(alpha = 0.76f))
                        .padding(horizontal = 5.dp, vertical = 3.dp)
                ) {
                    PlayingEqIcon(
                        modifier = Modifier.size(width = 14.dp, height = 12.dp),
                        color = KalinGlassColors.AquaCyan,
                        isPlaying = isPlaying
                    )
                }
            }

            if (durationLabel != null) {
                Text(
                    text = durationLabel,
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(KalinGlassColors.MidnightLyricsBase.copy(alpha = 0.78f))
                        .padding(horizontal = 5.dp, vertical = 1.5.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(7.dp))

        Text(
            text = song.title,
            style = MaterialTheme.typography.bodySmall,
            color = if (isCurrentSong) KalinGlassColors.AquaCyan else KalinGlassColors.PearlText,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            lineHeight = 15.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.height(30.dp)
        )
    }
}

private fun formatTrackDuration(durationMs: Long): String? {
    if (durationMs <= 0L) return null
    val totalSeconds = durationMs / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

private fun formatSubscriberCount(count: Long): String? {
    if (count <= 0L) return null
    return when {
        count >= 1_000_000L -> String.format(Locale.getDefault(), "%.1f M subs", count / 1_000_000.0)
        count >= 1_000L -> String.format(Locale.getDefault(), "%.1f K subs", count / 1_000.0)
        else -> "$count ${if (count == 1L) "sub" else "subs"}"
    }
}
