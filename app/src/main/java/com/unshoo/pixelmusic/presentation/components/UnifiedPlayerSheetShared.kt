@file:kotlin.OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.unshoo.pixelmusic.presentation.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.size.Size
import com.unshoo.pixelmusic.R
import com.unshoo.pixelmusic.data.model.Song
import com.unshoo.pixelmusic.ui.theme.RoundedSans
import com.unshoo.pixelmusic.ui.theme.KalinLiquidGlass
import com.unshoo.pixelmusic.ui.theme.KalinLiquidGlassStyle
import com.unshoo.pixelmusic.ui.theme.KalinLiquidGlassTier
import androidx.compose.foundation.shape.CircleShape
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.unshoo.pixelmusic.data.kalin.KalinVisualPreferences

internal val LocalMaterialTheme = staticCompositionLocalOf<ColorScheme> { error("No ColorScheme provided") }

val MiniPlayerHeight = 64.dp
const val ANIMATION_DURATION_MS = 255
val MiniPlayerBottomSpacer = 10.dp

@Composable
fun getNavigationBarHeight(): Dp {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    return sanitizeNavigationBarBottomInset(insets.calculateBottomPadding())
}

@Composable
internal fun MiniPlayerContentInternal(
    song: Song,
    isPlaying: Boolean,
    isOutputConnecting: Boolean,
    isPreparingPlayback: Boolean,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    canScroll: Boolean = true
) {
    val hapticFeedback = LocalHapticFeedback.current
    val controlsEnabled = !isOutputConnecting && !isPreparingPlayback
    val ambientArtworkTint = LocalMaterialTheme.current.primary
    val visualPalette = KalinVisualPreferences.state.collectAsStateWithLifecycle().value.palette
    val artShape = remember { RoundedCornerShape(11.dp) }
    val glassStyle = remember(ambientArtworkTint, visualPalette) {
        KalinLiquidGlassStyle(
            tintColor = Color(0xFF1E222E),
            tintAlpha = 0.24f,
            milkyVeilAlpha = 0.13f,
            blurRadius = 14.dp,
            saturation = 1.80f,
            refractionScaleDp = 6.0f,
            cyanEdgeColor = visualPalette.primaryGlow,
            violetEdgeColor = visualPalette.accentGlow,
            magentaEdgeColor = visualPalette.prismHighlight,
            lateralGlowAlpha = 0.44f,
            ambientShadowElevation = 12.dp,
            grainAlpha = 0.18f,
            dynamicAccent = ambientArtworkTint
        )
    }

    KalinLiquidGlass(
        modifier = modifier
            .fillMaxWidth()
            .height(MiniPlayerHeight),
        shape = CircleShape,
        tier = KalinLiquidGlassTier.HERO_LIVE,
        style = glassStyle
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(MiniPlayerHeight)
                .padding(start = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val albumArtModel = song.albumArtUriString?.takeIf { it.isNotBlank() }
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(artShape)
                    .border(
                        width = 0.6.dp,
                        color = Color.White.copy(alpha = 0.22f),
                        shape = artShape
                    ),
                contentAlignment = Alignment.Center
            ) {
            key(song.id) {
                SmartImage(
                    model = albumArtModel,
                    contentDescription = stringResource(R.string.cd_album_art_for_title, song.title),
                    shape = artShape,
                    targetSize = Size(160, 160),
                    modifier = Modifier.size(42.dp)
                )
            }
            if (isOutputConnecting) {
                LoadingIndicator(
                    modifier = Modifier.size(22.dp),
                    color = Color.White
                )
            } else if (isPreparingPlayback) {
                CircularWavyProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = Color.White
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            val titleStyle = MaterialTheme.typography.titleSmall.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.2).sp,
                fontFamily = RoundedSans,
                color = Color.White
            )
            val artistStyle = MaterialTheme.typography.bodySmall.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = 0.sp,
                fontFamily = RoundedSans,
                color = Color.White.copy(alpha = 0.66f)
            )

            AutoScrollingText(
                text = when {
                    isOutputConnecting -> "Conectando..."
                    isPreparingPlayback -> "Cargando audio..."
                    else -> song.title
                },
                style = titleStyle,
                gradientEdgeColor = Color.Transparent,
                canScroll = canScroll
            )
            AutoScrollingText(
                text = if (isPreparingPlayback) "Preparando..." else song.displayArtist,
                style = artistStyle,
                gradientEdgeColor = Color.Transparent,
                canScroll = canScroll
            )
        }

        Spacer(modifier = Modifier.width(4.dp))

        IconButton(
            onClick = {
                if (controlsEnabled) {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onPlayPause()
                }
            },
            enabled = controlsEnabled
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = stringResource(
                    if (isPlaying) R.string.cd_pause else R.string.cd_play
                ),
                tint = Color.White,
                modifier = Modifier.size(30.dp)
            )
        }

        IconButton(
            onClick = {
                if (controlsEnabled) {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onNext()
                }
            },
            enabled = controlsEnabled
        ) {
            Icon(
                imageVector = Icons.Rounded.FastForward,
                contentDescription = stringResource(R.string.next_track),
                tint = Color.White,
                modifier = Modifier.size(28.dp)
            )
        }
        }
    }
}
