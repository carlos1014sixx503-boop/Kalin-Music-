package com.unshoo.pixelmusic.presentation.screens.search.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unshoo.pixelmusic.R
import com.unshoo.pixelmusic.data.model.Song
import com.unshoo.pixelmusic.data.youtube.YouTubeSearchMode
import com.unshoo.pixelmusic.presentation.components.SmartImage
import com.unshoo.pixelmusic.presentation.components.subcomps.PlayingEqIcon
import com.unshoo.pixelmusic.presentation.viewmodel.SearchSourceTab
import com.unshoo.pixelmusic.presentation.viewmodel.YouTubeSearchUiState
import com.unshoo.pixelmusic.ui.theme.KalinChromaticIcon
import com.unshoo.pixelmusic.ui.theme.KalinGlassColors
import com.unshoo.pixelmusic.ui.theme.KalinIridescentColors
import com.unshoo.pixelmusic.ui.theme.RoundedSans
import com.unshoo.pixelmusic.ui.theme.KalinSongPlayOrb
import com.unshoo.pixelmusic.ui.theme.kalinElectricChip
import com.unshoo.pixelmusic.ui.theme.kalinGlass3DSurface
import com.unshoo.pixelmusic.ui.theme.kalinGlassSurface
import com.unshoo.pixelmusic.ui.theme.kalinIridescentRimBrush
import com.unshoo.pixelmusic.ui.theme.kalinNeonDoubleBezel
import com.unshoo.pixelmusic.ui.theme.rememberIridescentSweepAngle
import java.util.Locale

private val QUICK_SEARCH_CHIPS = listOf(
    "Top Global",
    "Reggaeton",
    "Electrónica",
    "Pop Latino",
    "Lo-Fi Beats",
    "Rock"
)

@Composable
fun SearchSourceToggleRow(
    activeSource: SearchSourceTab,
    onSelectSource: (SearchSourceTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val sweepAngle = rememberIridescentSweepAngle(durationMillis = 10000)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SourcePill(
            label = stringResource(R.string.yt_tab_youtube),
            selected = activeSource == SearchSourceTab.YOUTUBE,
            sweepAngle = sweepAngle,
            accentColor = KalinIridescentColors.Orchid,
            modifier = Modifier
                .weight(1f)
                .testTag("yt_source_tab"),
            onClick = { onSelectSource(SearchSourceTab.YOUTUBE) }
        )
        SourcePill(
            label = stringResource(R.string.yt_tab_local),
            selected = activeSource == SearchSourceTab.LOCAL,
            sweepAngle = sweepAngle + 90f,
            accentColor = KalinIridescentColors.Cyan,
            modifier = Modifier
                .weight(1f)
                .testTag("local_source_tab"),
            onClick = { onSelectSource(SearchSourceTab.LOCAL) }
        )
    }
}

@Composable
private fun SourcePill(
    label: String,
    selected: Boolean,
    sweepAngle: Float,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = CircleShape
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 48.dp)
            .kalinElectricChip(selected = selected, angleDegrees = sweepAngle)
            .clip(shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
            }
            Text(
                text = label,
                fontFamily = RoundedSans,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 14.sp,
                color = if (selected) KalinIridescentColors.SpecularWhite else KalinGlassColors.LavenderMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun YouTubeSearchPanel(
    uiState: YouTubeSearchUiState,
    currentQuery: String,
    currentPlayingSongId: String?,
    isPlaying: Boolean,
    bottomPadding: PaddingValues,
    onModeSelected: (YouTubeSearchMode) -> Unit,
    onSuggestionClick: (String) -> Unit,
    onSongClick: (Song, List<Song>) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sweepAngle = rememberIridescentSweepAngle(durationMillis = 10500)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        // Songs / Videos filter pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ModeFilterChip(
                label = stringResource(R.string.yt_mode_songs),
                selected = uiState.mode == YouTubeSearchMode.SONGS,
                icon = Icons.Rounded.MusicNote,
                sweepAngle = sweepAngle,
                modifier = Modifier.testTag("yt_mode_songs"),
                onClick = { onModeSelected(YouTubeSearchMode.SONGS) }
            )
            ModeFilterChip(
                label = stringResource(R.string.yt_mode_videos),
                selected = uiState.mode == YouTubeSearchMode.VIDEOS,
                icon = Icons.Rounded.Videocam,
                sweepAngle = sweepAngle + 60f,
                modifier = Modifier.testTag("yt_mode_videos"),
                onClick = { onModeSelected(YouTubeSearchMode.VIDEOS) }
            )
        }

        // Live suggestions row when typing before final submit
        if (uiState.suggestions.isNotEmpty() && !uiState.isLoading) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 180.dp)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(uiState.suggestions.take(4), key = { "sug_$it" }) { suggestion ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(KalinGlassColors.GlassFillDark.copy(alpha = 0.65f))
                            .clickable { onSuggestionClick(suggestion) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = KalinIridescentColors.Cyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = suggestion,
                            style = MaterialTheme.typography.bodyMedium,
                            color = KalinGlassColors.PearlText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(
                            color = KalinIridescentColors.Orchid,
                            trackColor = KalinGlassColors.GlassFillElevated,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = stringResource(R.string.yt_search_placeholder),
                            style = MaterialTheme.typography.bodyMedium,
                            color = KalinGlassColors.LavenderMuted
                        )
                    }
                }
            }

            currentQuery.isBlank() && !uiState.hasSearched -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = bottomPadding,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 20.dp)
                                .kalinNeonDoubleBezel(
                                    cornerRadius = 24.dp,
                                    angleDegrees = sweepAngle,
                                    channelWidth = 3.5.dp,
                                    outerGlowAlpha = 0.62f,
                                    showHotspots = true,
                                    fillNeonWash = true
                                )
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .kalinGlass3DSurface(
                                        shape = CircleShape,
                                        angleDegrees = sweepAngle,
                                        isActive = true,
                                        borderWidth = 1.5.dp,
                                        glossIntensity = 1.0f
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                KalinChromaticIcon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    size = 28.dp
                                )
                            }
                            Text(
                                text = stringResource(R.string.yt_discover_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = RoundedSans,
                                fontWeight = FontWeight.Bold,
                                color = KalinGlassColors.PearlText,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = stringResource(R.string.yt_discover_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = KalinGlassColors.LavenderMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    item {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QUICK_SEARCH_CHIPS.forEach { chip ->
                                Surface(
                                    onClick = { onSuggestionClick(chip) },
                                    shape = CircleShape,
                                    color = Color.Transparent,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .kalinGlassSurface(
                                            shape = CircleShape,
                                            containerColor = KalinGlassColors.GlassFillCard,
                                            borderWidth = 1.dp
                                        )
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = chip,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontFamily = RoundedSans,
                                            color = KalinGlassColors.PearlText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            uiState.errorMessage != null && uiState.results.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WifiOff,
                            contentDescription = null,
                            tint = KalinIridescentColors.Orchid,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = uiState.errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = KalinGlassColors.PearlText,
                            textAlign = TextAlign.Center
                        )
                        FilledTonalButton(
                            onClick = onRetry,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("yt_retry_button"),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = KalinIridescentColors.Violet.copy(alpha = 0.35f),
                                contentColor = KalinIridescentColors.SpecularWhite
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = stringResource(R.string.yt_retry))
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = bottomPadding,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.results, key = { it.id }) { song ->
                        val isCurrent = currentPlayingSongId == song.id
                        YouTubeSongResultRow(
                            song = song,
                            isCurrentSong = isCurrent,
                            isPlaying = isCurrent && isPlaying,
                            sweepAngle = sweepAngle,
                            onClick = { onSongClick(song, uiState.results) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeFilterChip(
    label: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    sweepAngle: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.Transparent,
        modifier = modifier
            .heightIn(min = 48.dp)
            .kalinElectricChip(selected = selected, angleDegrees = sweepAngle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) KalinIridescentColors.SpecularWhite else KalinGlassColors.LavenderMuted,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontFamily = RoundedSans,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) KalinIridescentColors.SpecularWhite else KalinGlassColors.LavenderMuted
            )
        }
    }
}

@Composable
private fun YouTubeSongResultRow(
    song: Song,
    isCurrentSong: Boolean,
    isPlaying: Boolean,
    sweepAngle: Float,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("yt_song_row")
            .kalinGlassSurface(
                shape = shape,
                containerColor = if (isCurrentSong) {
                    KalinIridescentColors.Violet.copy(alpha = 0.24f)
                } else {
                    KalinGlassColors.GlassFillCard
                },
                borderWidth = 0.9.dp,
                highlightGlow = isCurrentSong
            )
            .then(
                if (isCurrentSong) {
                    Modifier.border(
                        width = 1.3.dp,
                        brush = kalinIridescentRimBrush(angleDegrees = sweepAngle, alphaScale = 0.88f),
                        shape = shape
                    )
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SmartImage(
            model = song.albumArtUriString,
            contentDescription = song.title,
            contentScale = ContentScale.Crop,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .size(54.dp)
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.35f),
                            KalinIridescentColors.Violet.copy(alpha = 0.35f)
                        )
                    ),
                    shape = RoundedCornerShape(12.dp)
                )
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyLarge,
                fontFamily = RoundedSans,
                fontWeight = if (isCurrentSong) FontWeight.Bold else FontWeight.SemiBold,
                color = KalinGlassColors.PearlText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = KalinGlassColors.LavenderMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (song.duration > 0L) {
                    Text(
                        text = "• ${formatDurationMs(song.duration)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = KalinIridescentColors.Cyan.copy(alpha = 0.85f),
                        maxLines = 1
                    )
                }
            }
        }

        if (isCurrentSong) {
            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center
            ) {
                PlayingEqIcon(
                    modifier = Modifier.size(width = 20.dp, height = 16.dp),
                    color = KalinIridescentColors.Orchid,
                    isPlaying = isPlaying
                )
            }
        } else {
            KalinSongPlayOrb(
                contentDescription = stringResource(R.string.yt_cd_play_track, song.title),
                orbSize = 40.dp
            )
        }
    }
}

private fun formatDurationMs(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.ROOT, "%d:%02d", minutes, seconds)
}
