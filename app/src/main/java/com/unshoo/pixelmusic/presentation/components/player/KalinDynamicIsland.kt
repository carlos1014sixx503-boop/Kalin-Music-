package com.unshoo.pixelmusic.presentation.components.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unshoo.pixelmusic.R
import com.unshoo.pixelmusic.data.model.Song
import com.unshoo.pixelmusic.presentation.components.SmartImage
import com.unshoo.pixelmusic.presentation.components.subcomps.PlayingEqIcon
import com.unshoo.pixelmusic.ui.theme.KalinExactTokens
import com.unshoo.pixelmusic.ui.theme.KalinGlassColors
import com.unshoo.pixelmusic.ui.theme.KalinIridescentColors
import com.unshoo.pixelmusic.ui.theme.RoundedSans
import com.unshoo.pixelmusic.ui.theme.kalinIridescentRimBrush
import com.unshoo.pixelmusic.ui.theme.kalinNeonDoubleBezel
import com.unshoo.pixelmusic.ui.theme.rememberIridescentSweepAngle
import java.util.Locale

private val IslandRoseActive = Color(0xFFFF4D94)
private val IslandCyanActive = Color(0xFF4CF0FF)
private val IslandObsidianBg = Color(0xEE040512)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KalinDynamicIslandOverlay(
    visible: Boolean,
    song: Song?,
    isPlaying: Boolean,
    isFavorite: Boolean,
    isShuffleEnabled: Boolean,
    currentPositionProvider: () -> Long,
    totalDurationMs: Long,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onFavoriteToggle: () -> Unit,
    onShuffleToggle: () -> Unit,
    onOpenFullPlayer: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(visible, song?.id) {
        if (!visible || song == null) {
            isExpanded = false
        }
    }

    BackHandler(enabled = visible && isExpanded) {
        isExpanded = false
    }

    val haptic = LocalHapticFeedback.current
    val sweepAngle = rememberIridescentSweepAngle(durationMillis = 8500)

    Box(modifier = modifier.fillMaxSize()) {
        // Subtle tap-outside scrim only when expanded
        AnimatedVisibility(
            visible = visible && song != null && isExpanded,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(180))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.42f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        isExpanded = false
                    }
            )
        }

        AnimatedVisibility(
            visible = visible && song != null,
            enter = slideInVertically(
                initialOffsetY = { -it },
                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
            ) + fadeIn(tween(180)) + scaleIn(initialScale = 0.88f),
            exit = slideOutVertically(
                targetOffsetY = { -it },
                animationSpec = tween(180)
            ) + fadeOut(tween(140)) + scaleOut(targetScale = 0.9f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 8.dp, start = 14.dp, end = 14.dp)
        ) {
            if (song != null) {
                val cornerRadius = if (isExpanded) 28.dp else 26.dp
                val containerShape = RoundedCornerShape(cornerRadius)
                val expandDesc = stringResource(R.string.di_cd_expand)

                Box(
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .shadow(
                            elevation = if (isExpanded) 24.dp else 14.dp,
                            shape = containerShape,
                            spotColor = KalinExactTokens.ElectricCyan.copy(alpha = 0.48f),
                            ambientColor = KalinExactTokens.NeonViolet.copy(alpha = 0.42f)
                        )
                        .clip(containerShape)
                        .background(IslandObsidianBg)
                        .kalinNeonDoubleBezel(
                            cornerRadius = cornerRadius,
                            angleDegrees = sweepAngle,
                            channelWidth = if (isExpanded) 2.6.dp else 1.8.dp,
                            outerGlowAlpha = if (isExpanded) 0.72f else 0.56f,
                            showHotspots = true,
                            fillNeonWash = false
                        )
                        .animateContentSize(
                            animationSpec = spring(
                                dampingRatio = 0.80f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                        .testTag("kalin_dynamic_island")
                ) {
                    AnimatedContent(
                        targetState = isExpanded,
                        transitionSpec = {
                            (fadeIn(tween(200)) + scaleIn(initialScale = 0.94f)) togetherWith
                                (fadeOut(tween(120)) + scaleOut(targetScale = 0.96f))
                        },
                        label = "dynamic_island_state"
                    ) { expanded ->
                        if (!expanded) {
                            CompactDynamicIslandPill(
                                song = song,
                                isPlaying = isPlaying,
                                sweepAngle = sweepAngle,
                                onExpand = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    isExpanded = true
                                },
                                onPlayPause = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onPlayPause()
                                },
                                modifier = Modifier.semantics { contentDescription = expandDesc }
                            )
                        } else {
                            ExpandedDynamicIslandCard(
                                song = song,
                                isPlaying = isPlaying,
                                isFavorite = isFavorite,
                                isShuffleEnabled = isShuffleEnabled,
                                sweepAngle = sweepAngle,
                                currentPositionProvider = currentPositionProvider,
                                totalDurationMs = totalDurationMs,
                                onCollapse = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    isExpanded = false
                                },
                                onPlayPause = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onPlayPause()
                                },
                                onNext = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onNext()
                                },
                                onPrevious = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onPrevious()
                                },
                                onSeek = onSeek,
                                onFavoriteToggle = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onFavoriteToggle()
                                },
                                onShuffleToggle = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onShuffleToggle()
                                },
                                onOpenFullPlayer = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    isExpanded = false
                                    onOpenFullPlayer()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CompactDynamicIslandPill(
    song: Song,
    isPlaying: Boolean,
    sweepAngle: Float,
    onExpand: () -> Unit,
    onPlayPause: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(50.dp)
            .widthIn(min = 212.dp, max = 300.dp)
            .clickable(onClick = onExpand)
            .padding(start = 9.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .border(
                    width = 1.2.dp,
                    brush = kalinIridescentRimBrush(angleDegrees = sweepAngle, alphaScale = 0.9f),
                    shape = CircleShape
                )
                .padding(1.5.dp)
                .clip(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            SmartImage(
                model = song.albumArtUriString,
                contentDescription = song.title,
                contentScale = ContentScale.Crop,
                shape = CircleShape,
                modifier = Modifier.fillMaxSize()
            )
        }

        Column(
            modifier = Modifier.weight(1f, fill = true),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = song.title,
                color = KalinIridescentColors.SpecularWhite,
                fontFamily = RoundedSans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
            )
            Text(
                text = song.artist,
                color = KalinGlassColors.LavenderMuted.copy(alpha = 0.88f),
                fontFamily = RoundedSans,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        PlayingEqIcon(
            modifier = Modifier.size(width = 15.dp, height = 12.dp),
            color = if (isPlaying) IslandCyanActive else KalinGlassColors.LavenderMuted.copy(alpha = 0.45f),
            isPlaying = isPlaying
        )

        IconButton(
            onClick = onPlayPause,
            modifier = Modifier
                .size(48.dp)
                .testTag("di_compact_play_pause")
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                KalinExactTokens.ElectricCyan.copy(alpha = 0.28f),
                                KalinExactTokens.NeonViolet.copy(alpha = 0.34f)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.42f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(if (isPlaying) R.string.di_cd_pause else R.string.di_cd_play),
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExpandedDynamicIslandCard(
    song: Song,
    isPlaying: Boolean,
    isFavorite: Boolean,
    isShuffleEnabled: Boolean,
    sweepAngle: Float,
    currentPositionProvider: () -> Long,
    totalDurationMs: Long,
    onCollapse: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onFavoriteToggle: () -> Unit,
    onShuffleToggle: () -> Unit,
    onOpenFullPlayer: () -> Unit
) {
    val safeDuration = (if (totalDurationMs > 0L) totalDurationMs else song.duration).coerceAtLeast(1L)
    val currentPos = currentPositionProvider().coerceIn(0L, safeDuration)
    val progress = (currentPos.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val isYouTube = song.id.startsWith("yt_")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header row: HD art + track info + collapse button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .border(
                        width = 1.4.dp,
                        brush = kalinIridescentRimBrush(angleDegrees = sweepAngle, alphaScale = 0.92f),
                        shape = RoundedCornerShape(16.dp)
                    )
                    .padding(2.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenFullPlayer)
            ) {
                SmartImage(
                    model = song.albumArtUriString,
                    contentDescription = song.title,
                    contentScale = ContentScale.Crop,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxSize()
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenFullPlayer),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = song.title,
                    color = KalinIridescentColors.SpecularWhite,
                    fontFamily = RoundedSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                )
                Text(
                    text = song.artist,
                    color = KalinGlassColors.LavenderMuted,
                    fontFamily = RoundedSans,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PlayingEqIcon(
                        modifier = Modifier.size(width = 14.dp, height = 10.dp),
                        color = if (isPlaying) IslandCyanActive else KalinGlassColors.LavenderMuted,
                        isPlaying = isPlaying
                    )
                    Text(
                        text = stringResource(if (isYouTube) R.string.di_audio_youtube else R.string.di_audio_hd),
                        color = if (isYouTube) IslandCyanActive else KalinIridescentColors.Orchid,
                        fontFamily = RoundedSans,
                        fontWeight = FontWeight.Medium,
                        fontSize = 10.5.sp,
                        maxLines = 1
                    )
                }
            }

            IconButton(
                onClick = onCollapse,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("di_collapse_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = stringResource(R.string.di_cd_collapse),
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // Thin interactive neon progress bar
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(16.dp)
                    .pointerInput(safeDuration) {
                        detectTapGestures { offset ->
                            val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            onSeek((safeDuration * fraction).toLong())
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        KalinExactTokens.ElectricCyan,
                                        KalinExactTokens.NeonViolet,
                                        IslandRoseActive
                                    )
                                )
                            )
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatIslandTime(currentPos),
                    color = KalinGlassColors.LavenderMuted,
                    fontFamily = RoundedSans,
                    fontSize = 10.5.sp
                )
                Text(
                    text = formatIslandTime(safeDuration),
                    color = KalinGlassColors.LavenderMuted,
                    fontFamily = RoundedSans,
                    fontSize = 10.5.sp
                )
            }
        }

        // Interactive playback controls row (all 48dp+ touch targets)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onFavoriteToggle,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("di_favorite_button")
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = stringResource(R.string.di_cd_favorite),
                    tint = if (isFavorite) IslandRoseActive else Color.White.copy(alpha = 0.78f),
                    modifier = Modifier.size(22.dp)
                )
            }

            IconButton(
                onClick = onShuffleToggle,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("di_shuffle_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = stringResource(R.string.di_cd_shuffle),
                    tint = if (isShuffleEnabled) IslandCyanActive else Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.size(21.dp)
                )
            }

            IconButton(
                onClick = onPrevious,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("di_prev_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = stringResource(R.string.di_cd_previous),
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }

            IconButton(
                onClick = onPlayPause,
                modifier = Modifier
                    .size(52.dp)
                    .testTag("di_expanded_play_pause")
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF0EA5E9),
                                    Color(0xFF7C3AED),
                                    Color(0xFFEC4899)
                                )
                            )
                        )
                        .border(
                            width = 1.4.dp,
                            color = Color.White.copy(alpha = 0.8f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(if (isPlaying) R.string.di_cd_pause else R.string.di_cd_play),
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            IconButton(
                onClick = onNext,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("di_next_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = stringResource(R.string.di_cd_next),
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.width(2.dp))

            IconButton(
                onClick = onOpenFullPlayer,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("di_open_player_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.OpenInFull,
                    contentDescription = stringResource(R.string.di_cd_open_player),
                    tint = IslandCyanActive,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

private fun formatIslandTime(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.ROOT, "%d:%02d", minutes, seconds)
}
