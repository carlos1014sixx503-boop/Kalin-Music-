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
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.unshoo.pixelmusic.MainActivity
import com.unshoo.pixelmusic.R
import com.unshoo.pixelmusic.data.model.PlayerInfo
import kotlin.text.ifEmpty

class BarWidget4x1 : GlanceAppWidget() {

    override val sizeMode = SizeMode.Exact
    override val stateDefinition = PlayerInfoStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val playerInfo = currentState<PlayerInfo>()
            GlanceTheme {
                BarWidget4x1Content(playerInfo = playerInfo, context = context)
            }
        }
    }

    @Composable
    private fun BarWidget4x1Content(
        playerInfo: PlayerInfo,
        context: Context
    ) {
        val title = playerInfo.songTitle.ifEmpty { context.getString(R.string.app_name) }
        val artist = playerInfo.artistName.ifEmpty { context.getString(R.string.widget_tap_to_open) }
        val isPlaying = playerInfo.isPlaying
        val albumArtBitmapData = playerInfo.albumArtBitmapData
        val albumArtUri = playerInfo.albumArtUri

        val colors = playerInfo.getWidgetColors()

        val widgetCornerRadius = 28.dp
        val albumArtCornerRadius = 14.dp
        val controlButtonCornerRadius = 19.dp
        val surfaceBitmap = KalinWidgetArtworkRenderer.getHolographicSurface(
            context = context,
            widthDp = 320f,
            heightDp = 76f,
            cornerRadiusDp = 28f
        )

        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(androidx.glance.ImageProvider(surfaceBitmap))
                .cornerRadius(widgetCornerRadius)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .clickable(actionStartActivity<MainActivity>())
        ) {
            Row(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.Horizontal.Start
            ) {
                AlbumArtImage(
                    modifier = GlanceModifier.size(46.dp),
                    bitmapData = albumArtBitmapData,
                    albumArtUri = albumArtUri,
                    size = 46.dp,
                    context = context,
                    cornerRadius = albumArtCornerRadius
                )

                Spacer(GlanceModifier.width(10.dp))

                Column(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .fillMaxHeight(),
                    verticalAlignment = Alignment.Vertical.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = TextStyle(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        ),
                        maxLines = 1
                    )
                    Spacer(GlanceModifier.height(1.dp))
                    Text(
                        text = artist,
                        style = TextStyle(
                            fontSize = 11.sp,
                            color = colors.artist
                        ),
                        maxLines = 1
                    )
                }

                Spacer(GlanceModifier.width(6.dp))

                FavoriteButton(
                    modifier = GlanceModifier.size(34.dp),
                    isFavorite = playerInfo.isFavorite,
                    iconColor = colors.prevNextIcon,
                    cornerRadius = 17.dp,
                    iconSize = 19.dp
                )

                Spacer(GlanceModifier.width(4.dp))

                PreviousButton(
                    modifier = GlanceModifier.size(36.dp),
                    backgroundColor = colors.prevNextBackground,
                    iconColor = colors.prevNextIcon,
                    cornerRadius = controlButtonCornerRadius,
                    iconSize = 20.dp
                )

                Spacer(GlanceModifier.width(4.dp))

                PlayPauseButton(
                    modifier = GlanceModifier.size(48.dp),
                    isPlaying = isPlaying,
                    backgroundColor = colors.playPauseBackground,
                    iconColor = colors.playPauseIcon,
                    cornerRadius = 24.dp,
                    iconSize = 48.dp
                )

                Spacer(GlanceModifier.width(4.dp))

                NextButton(
                    modifier = GlanceModifier.size(36.dp),
                    backgroundColor = colors.prevNextBackground,
                    iconColor = colors.prevNextIcon,
                    cornerRadius = controlButtonCornerRadius,
                    iconSize = 20.dp
                )
            }
        }
    }
}
