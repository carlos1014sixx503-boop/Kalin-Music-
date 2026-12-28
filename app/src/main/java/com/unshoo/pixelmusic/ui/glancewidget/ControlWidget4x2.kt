package com.unshoo.pixelmusic.ui.glancewidget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.media3.common.Player
import com.unshoo.pixelmusic.MainActivity
import com.unshoo.pixelmusic.R
import com.unshoo.pixelmusic.data.model.PlayerInfo
import kotlin.text.ifEmpty

class ControlWidget4x2 : GlanceAppWidget() {

    override val sizeMode = SizeMode.Exact
    override val stateDefinition = PlayerInfoStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val playerInfo = currentState<PlayerInfo>()
            GlanceTheme {
                ControlWidget4x2Content(playerInfo = playerInfo, context = context)
            }
        }
    }

    @Composable
    private fun ControlWidget4x2Content(
        playerInfo: PlayerInfo,
        context: Context
    ) {
        val title = playerInfo.songTitle.ifEmpty { context.getString(R.string.app_name) }
        val artist = playerInfo.artistName.ifEmpty { context.getString(R.string.widget_tap_to_open) }
        val isPlaying = playerInfo.isPlaying
        val isFavorite = playerInfo.isFavorite
        val isShuffleEnabled = playerInfo.isShuffleEnabled
        val repeatMode = playerInfo.repeatMode
        val albumArtBitmapData = playerInfo.albumArtBitmapData
        val albumArtUri = playerInfo.albumArtUri

        val colors = playerInfo.getWidgetColors()
        val activeIconColor = androidx.glance.color.ColorProvider(
            day = KalinWidgetPalette.ActiveIcon,
            night = KalinWidgetPalette.ActiveIcon
        )
        val heartIconColor = androidx.glance.color.ColorProvider(
            day = if (isFavorite) KalinWidgetPalette.HeartActive else KalinWidgetPalette.HeartInactive,
            night = if (isFavorite) KalinWidgetPalette.HeartActive else KalinWidgetPalette.HeartInactive
        )

        val widgetCornerRadius = 28.dp
        val albumArtCornerRadius = 16.dp
        val controlButtonCornerRadius = 20.dp
        val surfaceBitmap = KalinWidgetArtworkRenderer.getHolographicSurface(
            context = context,
            widthDp = 320f,
            heightDp = 166f,
            cornerRadiusDp = 28f
        )
        val durationMs = playerInfo.totalDurationMs.coerceAtLeast(0L)
        val positionMs = playerInfo.currentPositionMs.coerceIn(0L, durationMs.coerceAtLeast(1L))
        val progress = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
        val waveformBitmap = KalinWidgetArtworkRenderer.renderWaveformBar(
            context = context,
            widthDp = 260f,
            heightDp = 24f,
            progress = progress,
            seed = title.hashCode()
        )
        val qualityText = playerInfo.qualityLabel.ifBlank { "" }

        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(androidx.glance.ImageProvider(surfaceBitmap))
                .cornerRadius(widgetCornerRadius)
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .clickable(actionStartActivity<MainActivity>())
        ) {
            Column(
                modifier = GlanceModifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AlbumArtImage(
                        modifier = GlanceModifier.size(62.dp),
                        bitmapData = albumArtBitmapData,
                        albumArtUri = albumArtUri,
                        size = 62.dp,
                        context = context,
                        cornerRadius = albumArtCornerRadius
                    )

                    Spacer(GlanceModifier.width(11.dp))

                    Column(
                        modifier = GlanceModifier.defaultWeight(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = title,
                            style = TextStyle(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface
                            ),
                            maxLines = 1
                        )
                        Spacer(GlanceModifier.height(2.dp))
                        Text(
                            text = artist,
                            style = TextStyle(
                                fontSize = 12.sp,
                                color = colors.artist
                            ),
                            maxLines = 1
                        )
                        if (qualityText.isNotEmpty()) {
                            Spacer(GlanceModifier.height(3.dp))
                            Text(
                                text = qualityText,
                                style = TextStyle(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = androidx.glance.color.ColorProvider(
                                        day = KalinWidgetPalette.CyanIcon,
                                        night = KalinWidgetPalette.CyanIcon
                                    )
                                ),
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(GlanceModifier.width(6.dp))

                    FavoriteButton(
                        modifier = GlanceModifier.size(40.dp),
                        isFavorite = isFavorite,
                        iconColor = heartIconColor,
                        cornerRadius = 20.dp,
                        iconSize = 21.dp
                    )
                }

                Spacer(GlanceModifier.height(6.dp))

                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatWidgetTime(positionMs),
                        style = TextStyle(fontSize = 10.sp, color = colors.artist),
                        maxLines = 1
                    )
                    Spacer(GlanceModifier.width(6.dp))
                    androidx.glance.Image(
                        provider = androidx.glance.ImageProvider(waveformBitmap),
                        contentDescription = null,
                        modifier = GlanceModifier
                            .defaultWeight()
                            .height(22.dp),
                        contentScale = androidx.glance.layout.ContentScale.FillBounds
                    )
                    Spacer(GlanceModifier.width(6.dp))
                    Text(
                        text = formatWidgetTime(durationMs),
                        style = TextStyle(fontSize = 10.sp, color = colors.artist),
                        maxLines = 1
                    )
                }

                Spacer(GlanceModifier.defaultWeight())

                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ShuffleButton(
                        modifier = GlanceModifier.size(42.dp),
                        backgroundColor = colors.prevNextBackground,
                        iconColor = if (isShuffleEnabled) activeIconColor else colors.prevNextIcon,
                        cornerRadius = controlButtonCornerRadius,
                        isShuffleEnabled = isShuffleEnabled,
                        iconSize = 21.dp
                    )

                    Spacer(GlanceModifier.defaultWeight())

                    PreviousButton(
                        modifier = GlanceModifier.size(44.dp),
                        backgroundColor = colors.prevNextBackground,
                        iconColor = colors.prevNextIcon,
                        cornerRadius = 22.dp,
                        iconSize = 23.dp
                    )

                    Spacer(GlanceModifier.defaultWeight())

                    PlayPauseButton(
                        modifier = GlanceModifier.size(60.dp),
                        isPlaying = isPlaying,
                        backgroundColor = colors.playPauseBackground,
                        iconColor = colors.playPauseIcon,
                        cornerRadius = 30.dp,
                        iconSize = 60.dp
                    )

                    Spacer(GlanceModifier.defaultWeight())

                    NextButton(
                        modifier = GlanceModifier.size(44.dp),
                        backgroundColor = colors.prevNextBackground,
                        iconColor = colors.prevNextIcon,
                        cornerRadius = 22.dp,
                        iconSize = 23.dp
                    )

                    Spacer(GlanceModifier.defaultWeight())

                    val repeatActive = repeatMode != Player.REPEAT_MODE_OFF
                    val iconRes = when (repeatMode) {
                        Player.REPEAT_MODE_ONE -> R.drawable.ic_kalin_repeat_one
                        Player.REPEAT_MODE_ALL -> R.drawable.ic_kalin_repeat_all
                        else -> R.drawable.ic_kalin_repeat_off
                    }
                    RepeatButton(
                        modifier = GlanceModifier.size(42.dp),
                        backgroundColor = colors.prevNextBackground,
                        iconRes = iconRes,
                        iconColor = if (repeatActive) activeIconColor else colors.prevNextIcon,
                        cornerRadius = controlButtonCornerRadius,
                        iconSize = 21.dp
                    )
                }
            }
        }
    }

    private fun formatWidgetTime(millis: Long): String {
        val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return String.format(java.util.Locale.US, "%d:%02d", minutes, seconds)
    }
}
