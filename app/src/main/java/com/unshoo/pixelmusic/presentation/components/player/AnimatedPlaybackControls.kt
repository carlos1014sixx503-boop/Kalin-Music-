package com.unshoo.pixelmusic.presentation.components.player

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.unshoo.pixelmusic.R
import com.unshoo.pixelmusic.presentation.components.LocalMaterialTheme
import com.unshoo.pixelmusic.ui.theme.KalinGlassColors
import com.unshoo.pixelmusic.ui.theme.KalinChromaticIcon
import com.unshoo.pixelmusic.ui.theme.KalinGlassSkipButton
import com.unshoo.pixelmusic.ui.theme.KalinLiquidGlass
import com.unshoo.pixelmusic.ui.theme.KalinLiquidGlassStyle
import com.unshoo.pixelmusic.ui.theme.KalinLiquidGlassTier
import com.unshoo.pixelmusic.ui.theme.KalinVortexPlayPauseOrb
import com.unshoo.pixelmusic.data.kalin.KalinVisualPreferences
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay

private enum class PlaybackButtonType { NONE, PREVIOUS, PLAY_PAUSE, NEXT }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AnimatedPlaybackControls(
    isPlayingProvider: () -> Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 90.dp,
    baseWeight: Float = 1f,
    expansionWeight: Float = 1.1f,
    compressionWeight: Float = 0.65f,
    pressAnimationSpec: AnimationSpec<Float>,
    releaseDelay: Long = 220L,
    playPauseCornerPlaying: Dp = 60.dp,
    playPauseCornerPaused: Dp = 26.dp,
    colorOtherButtons: Color = LocalMaterialTheme.current.secondaryContainer,
    colorPlayPause: Color = LocalMaterialTheme.current.primary,
    tintPlayPauseIcon: Color = LocalMaterialTheme.current.onPrimary,
    tintOtherIcons: Color = LocalMaterialTheme.current.onSecondaryContainer,
    colorPreviousButton: Color = colorOtherButtons,
    colorNextButton: Color = colorOtherButtons,
    tintPreviousIcon: Color = tintOtherIcons,
    tintNextIcon: Color = tintOtherIcons,
    playPauseIconSize: Dp = 36.dp,
    iconSize: Dp = 32.dp,
) {
    val isPlaying = isPlayingProvider()
    val palette = KalinVisualPreferences.state.collectAsStateWithLifecycle().value.palette
    val dynamicAccent = LocalMaterialTheme.current.primary
    var lastClicked by remember { mutableStateOf<PlaybackButtonType?>(null) }
    val latestIsPlayingProvider by rememberUpdatedState(newValue = isPlayingProvider)
    val latestLastClicked by rememberUpdatedState(newValue = lastClicked)
    val isPlayPauseLocked =
        lastClicked == PlaybackButtonType.NEXT || lastClicked == PlaybackButtonType.PREVIOUS
    var playPauseVisualState by remember { mutableStateOf(isPlaying) }
    var pendingPlayPauseState by remember { mutableStateOf<Boolean?>(null) }
    val hapticFeedback = LocalHapticFeedback.current

    LaunchedEffect(lastClicked) {
        if (lastClicked != null) {
            delay(releaseDelay)
            lastClicked = null
        }
    }

    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            pendingPlayPauseState = true
            return@LaunchedEffect
        }

        val shouldDelay = latestLastClicked != PlaybackButtonType.PLAY_PAUSE
        if (shouldDelay) {
            delay(releaseDelay)
        }
        if (!latestIsPlayingProvider()) {
            pendingPlayPauseState = false
        }
    }

    LaunchedEffect(isPlayPauseLocked, pendingPlayPauseState) {
        if (!isPlayPauseLocked) {
            pendingPlayPauseState?.let {
                playPauseVisualState = it
                pendingPlayPauseState = null
            }
        }
    }

    val controlsGlassStyle = remember(palette, dynamicAccent, isPlaying) {
        KalinLiquidGlassStyle(
            tintColor = Color(0xFF1A2034),
            tintAlpha = if (isPlaying) 0.22f else 0.16f,
            milkyVeilAlpha = 0.09f,
            blurRadius = 14.dp,
            saturation = 1.80f,
            refractionScaleDp = 5.5f,
            borderWidth = 1.05.dp,
            cyanEdgeColor = palette.primaryGlow,
            violetEdgeColor = palette.accentGlow,
            magentaEdgeColor = palette.prismHighlight,
            lateralGlowAlpha = if (isPlaying) 0.46f else 0.30f,
            ambientShadowElevation = 10.dp,
            grainAlpha = 0.14f,
            dynamicAccent = dynamicAccent
        )
    }

    KalinLiquidGlass(
        modifier = modifier
            .fillMaxWidth()
            .height(height.coerceAtLeast(86.dp)),
        shape = CircleShape,
        tier = KalinLiquidGlassTier.ELEVATED_REFRACTION,
        style = controlsGlassStyle,
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            fun scaleFor(button: PlaybackButtonType): Float = when (lastClicked) {
                button -> 1.12f
                null -> 1f
                else -> 0.94f
            }

            val prevScale by animateFloatAsState(
                targetValue = scaleFor(PlaybackButtonType.PREVIOUS),
                animationSpec = pressAnimationSpec,
                label = "prevScale"
            )
            KalinGlassSkipButton(
                isNext = false,
                contentDescription = stringResource(R.string.previous_track),
                glyphSize = iconSize.coerceAtLeast(34.dp),
                onClick = {
                    lastClicked = PlaybackButtonType.PREVIOUS
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onPrevious()
                },
                modifier = Modifier
                    .size(64.dp)
                    .graphicsLayer {
                        scaleX = prevScale
                        scaleY = prevScale
                    }
            )

            val playScale by animateFloatAsState(
                targetValue = scaleFor(PlaybackButtonType.PLAY_PAUSE),
                animationSpec = pressAnimationSpec,
                label = "playScale"
            )
            KalinVortexPlayPauseOrb(
                isPlaying = playPauseVisualState,
                contentDescription = stringResource(
                    if (playPauseVisualState) R.string.cd_pause else R.string.cd_play
                ),
                onClick = {
                    lastClicked = PlaybackButtonType.PLAY_PAUSE
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onPlayPause()
                },
                modifier = Modifier
                    .size(height.coerceIn(78.dp, 92.dp))
                    .graphicsLayer {
                        scaleX = playScale
                        scaleY = playScale
                    }
            )

            val nextScale by animateFloatAsState(
                targetValue = scaleFor(PlaybackButtonType.NEXT),
                animationSpec = pressAnimationSpec,
                label = "nextScale"
            )
            KalinGlassSkipButton(
                isNext = true,
                contentDescription = stringResource(R.string.next_track),
                glyphSize = iconSize.coerceAtLeast(34.dp),
                onClick = {
                    lastClicked = PlaybackButtonType.NEXT
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onNext()
                },
                modifier = Modifier
                    .size(64.dp)
                    .graphicsLayer {
                        scaleX = nextScale
                        scaleY = nextScale
                    }
            )
        }
    }
}

