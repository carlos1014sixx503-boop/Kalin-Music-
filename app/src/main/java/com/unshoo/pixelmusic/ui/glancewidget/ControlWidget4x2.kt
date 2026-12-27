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
        val albumArtCornerRadius = 18.dp
        val playButtonCornerRadius = 24.dp
        val controlButtonCornerRadius = 16.dp

        Box(
            modifier = GlanceModifier
                .background(androidx.glance.ImageProvider(R.drawable.kalin_widget_surface))
                .cornerRadius(widgetCornerRadius)
                .padding(16.dp)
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
                        modifier = GlanceModifier.size(72.dp),
                        bitmapData = albumArtBitmapData,
                        albumArtUri = albumArtUri,
                        size = 72.dp,
                        context = context,
                        cornerRadius = albumArtCornerRadius
                    )

                    Spacer(GlanceModifier.width(12.dp))

                    Column(
                        modifier = GlanceModifier.defaultWeight(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = title,
                            style = TextStyle(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface
                            ),
                            maxLines = 2
                        )
                        Spacer(GlanceModifier.height(2.dp))
                        Text(
                            text = artist,
                            style = TextStyle(
                                fontSize = 13.sp,
                                color = colors.artist
                            ),
                            maxLines = 1
                        )
                    }

                    Spacer(GlanceModifier.width(8.dp))

                    FavoriteButton(
                        modifier = GlanceModifier.size(42.dp),
                        isFavorite = isFavorite,
                        iconColor = heartIconColor,
                        cornerRadius = 21.dp,
                        iconSize = 22.dp
                    )
                }

                Spacer(GlanceModifier.defaultWeight())

                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val buttonModifier = GlanceModifier
                        .defaultWeight()
                        .height(48.dp)

                    ShuffleButton(
                        modifier = buttonModifier,
                        backgroundColor = colors.prevNextBackground,
                        iconColor = if (isShuffleEnabled) activeIconColor else colors.prevNextIcon,
                        cornerRadius = controlButtonCornerRadius,
                        backgroundImageRes = if (isShuffleEnabled) R.drawable.kalin_widget_button_active else R.drawable.kalin_widget_button_glass,
                        isShuffleEnabled = isShuffleEnabled,
                        iconSize = 22.dp
                    )

                    Spacer(GlanceModifier.width(6.dp))

                    PreviousButton(
                        modifier = buttonModifier,
                        backgroundColor = colors.prevNextBackground,
                        iconColor = colors.prevNextIcon,
                        cornerRadius = controlButtonCornerRadius,
                        iconSize = 22.dp,
                        backgroundImageRes = R.drawable.kalin_widget_button_glass
                    )

                    Spacer(GlanceModifier.width(6.dp))

                    PlayPauseButton(
                        modifier = GlanceModifier.size(52.dp),
                        isPlaying = isPlaying,
                        backgroundColor = colors.playPauseBackground,
                        iconColor = colors.playPauseIcon,
                        cornerRadius = playButtonCornerRadius,
                        iconSize = 26.dp,
                        backgroundImageRes = R.drawable.kalin_widget_play_orb
                    )

                    Spacer(GlanceModifier.width(6.dp))

                    NextButton(
                        modifier = buttonModifier,
                        backgroundColor = colors.prevNextBackground,
                        iconColor = colors.prevNextIcon,
                        cornerRadius = controlButtonCornerRadius,
                        iconSize = 22.dp,
                        backgroundImageRes = R.drawable.kalin_widget_button_glass
                    )

                    Spacer(GlanceModifier.width(6.dp))

                    val repeatActive = repeatMode != Player.REPEAT_MODE_OFF
                    val iconRes = when (repeatMode) {
                        Player.REPEAT_MODE_ONE -> R.drawable.ic_kalin_repeat_one
                        Player.REPEAT_MODE_ALL -> R.drawable.ic_kalin_repeat_all
                        else -> R.drawable.ic_kalin_repeat_off
                    }
                    RepeatButton(
                        modifier = buttonModifier,
                        backgroundColor = colors.prevNextBackground,
                        iconRes = iconRes,
                        iconColor = if (repeatActive) activeIconColor else colors.prevNextIcon,
                        cornerRadius = controlButtonCornerRadius,
                        backgroundImageRes = if (repeatActive) R.drawable.kalin_widget_button_active else R.drawable.kalin_widget_button_glass,
                        iconSize = 22.dp
                    )
                }
            }
        }
    }
}
