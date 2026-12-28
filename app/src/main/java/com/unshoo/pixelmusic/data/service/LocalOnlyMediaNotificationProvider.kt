package com.unshoo.pixelmusic.data.service

import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import com.unshoo.pixelmusic.PixelPlayerApplication
import com.unshoo.pixelmusic.R
import com.unshoo.pixelmusic.ui.glancewidget.KalinWidgetArtworkRenderer
import com.unshoo.pixelmusic.ui.glancewidget.KalinWidgetIcon

/**
 * Wraps Media3's default provider, marking playback notifications as local-only.
 * When the user enables "Notificación Liquid Glass", renders a custom full-color
 * RemoteViews notification using Kalin Music's HD holographic backdrop, glowing neon
 * icons, vortex Play/Pause orb, and mini waveform progress bar.
 */
@androidx.annotation.OptIn(UnstableApi::class)
class LocalOnlyMediaNotificationProvider(
    private val context: Context,
    private val isFavoriteProvider: (String?) -> Boolean = { false },
    private val isShuffleProvider: () -> Boolean = { false },
    private val qualityLabelProvider: () -> String = { "" },
    private val delegate: DefaultMediaNotificationProvider =
        DefaultMediaNotificationProvider.Builder(context).build(),
) : MediaNotification.Provider {

    fun setSmallIcon(iconResId: Int) {
        delegate.setSmallIcon(iconResId)
    }

    override fun createNotification(
        mediaSession: MediaSession,
        customLayout: ImmutableList<CommandButton>,
        actionFactory: MediaNotification.ActionFactory,
        callback: MediaNotification.Provider.Callback,
    ): MediaNotification {
        val delegateNotification = delegate.createNotification(
            mediaSession,
            customLayout,
            actionFactory,
            callback
        )

        if (KalinNotificationPrefs.isLiquidGlassEnabled(context)) {
            val customNotification = runCatching {
                buildLiquidGlassNotification(
                    mediaSession = mediaSession,
                    customLayout = customLayout,
                    actionFactory = actionFactory,
                    baseNotification = delegateNotification.notification
                )
            }.getOrNull()

            if (customNotification != null) {
                return MediaNotification(delegateNotification.notificationId, customNotification)
            }
        }

        val localOnlyNotification = runCatching {
            Notification.Builder.recoverBuilder(context, delegateNotification.notification)
                .setLocalOnly(true)
                .setColor(KALIN_NOTIFICATION_ACCENT_COLOR)
                .setColorized(true)
                .build()
        }.getOrElse {
            delegateNotification.notification
        }
        return MediaNotification(delegateNotification.notificationId, localOnlyNotification)
    }

    private fun buildLiquidGlassNotification(
        mediaSession: MediaSession,
        customLayout: ImmutableList<CommandButton>,
        actionFactory: MediaNotification.ActionFactory,
        baseNotification: Notification
    ): Notification {
        val player = mediaSession.player
        val metadata = player.currentMediaItem?.mediaMetadata
        val title = metadata?.title?.toString()?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.app_name)
        val artist = metadata?.artist?.toString()?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.widget_tap_to_open)
        val songId = player.currentMediaItem?.mediaId
        val isPlaying = player.isPlaying
        val isFavorite = isFavoriteProvider(songId)
        val isShuffle = isShuffleProvider()
        val repeatMode = player.repeatMode
        val quality = qualityLabelProvider()
        val durationMs = player.duration.coerceAtLeast(0L)
        val positionMs = player.currentPosition.coerceIn(0L, durationMs.coerceAtLeast(1L))
        val progress = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

        val rawArt = extractLargeIconBitmap(baseNotification)
        val roundedArt = rawArt?.let { createRoundedArtBitmap(it, 160, 26f) }

        val playPauseAction = actionFactory.createMediaAction(
            mediaSession,
            IconCompat.createWithResource(
                context,
                if (isPlaying) R.drawable.ic_kalin_pause else R.drawable.ic_kalin_play
            ),
            context.getString(if (isPlaying) R.string.cd_pause else R.string.cd_play),
            Player.COMMAND_PLAY_PAUSE
        )
        val prevAction = actionFactory.createMediaAction(
            mediaSession,
            IconCompat.createWithResource(context, R.drawable.ic_kalin_skip_prev),
            context.getString(R.string.previous_track),
            Player.COMMAND_SEEK_TO_PREVIOUS
        )
        val nextAction = actionFactory.createMediaAction(
            mediaSession,
            IconCompat.createWithResource(context, R.drawable.ic_kalin_skip_next),
            context.getString(R.string.next_track),
            Player.COMMAND_SEEK_TO_NEXT
        )

        val likeBtn = customLayout.firstOrNull {
            it.sessionCommand?.customAction == MusicNotificationProvider.CUSTOM_COMMAND_LIKE
        }
        val shuffleBtn = customLayout.firstOrNull {
            it.sessionCommand?.customAction == MusicNotificationProvider.CUSTOM_COMMAND_SHUFFLE_ON ||
                it.sessionCommand?.customAction == MusicNotificationProvider.CUSTOM_COMMAND_SHUFFLE_OFF ||
                it.sessionCommand?.customAction == MusicNotificationProvider.CUSTOM_COMMAND_TOGGLE_SHUFFLE
        }
        val repeatBtn = customLayout.firstOrNull {
            it.sessionCommand?.customAction == MusicNotificationProvider.CUSTOM_COMMAND_CYCLE_REPEAT_MODE
        }
        val closeBtn = customLayout.firstOrNull {
            it.sessionCommand?.customAction == MusicNotificationProvider.CUSTOM_COMMAND_CLOSE_PLAYER
        }

        val collapsedBg = KalinWidgetArtworkRenderer.getHolographicSurface(context, 340f, 76f, 22f)
        val expandedBg = KalinWidgetArtworkRenderer.getHolographicSurface(context, 340f, 156f, 26f)
        val orbBmp = KalinWidgetArtworkRenderer.getVortexPlayPauseOrb(context, isPlaying, 56f)
        val prevBmp = KalinWidgetArtworkRenderer.getNeonIcon(context, KalinWidgetIcon.PREV, 26f)
        val nextBmp = KalinWidgetArtworkRenderer.getNeonIcon(context, KalinWidgetIcon.NEXT, 26f)
        val likeBmp = KalinWidgetArtworkRenderer.getNeonIcon(
            context,
            if (isFavorite) KalinWidgetIcon.HEART_FILLED else KalinWidgetIcon.HEART_OUTLINE,
            24f,
            active = isFavorite
        )
        val shuffleBmp = KalinWidgetArtworkRenderer.getNeonIcon(
            context,
            KalinWidgetIcon.SHUFFLE,
            24f,
            active = isShuffle
        )
        val repeatIconType = when (repeatMode) {
            Player.REPEAT_MODE_ONE -> KalinWidgetIcon.REPEAT_ONE
            Player.REPEAT_MODE_ALL -> KalinWidgetIcon.REPEAT_ALL
            else -> KalinWidgetIcon.REPEAT_OFF
        }
        val repeatBmp = KalinWidgetArtworkRenderer.getNeonIcon(
            context,
            repeatIconType,
            24f,
            active = repeatIconType != KalinWidgetIcon.REPEAT_OFF
        )
        val closeBmp = KalinWidgetArtworkRenderer.getNeonIcon(context, KalinWidgetIcon.CLOSE, 20f)
        val waveBmp = KalinWidgetArtworkRenderer.renderWaveformBar(context, 300f, 22f, progress, title.hashCode(), 42)

        val collapsedViews = RemoteViews(context.packageName, R.layout.kalin_notification_collapsed).apply {
            setImageViewBitmap(R.id.kalin_notif_bg, collapsedBg)
            if (roundedArt != null) {
                setImageViewBitmap(R.id.kalin_notif_art, roundedArt)
            } else {
                setImageViewResource(R.id.kalin_notif_art, R.drawable.ic_kalin_notif_logo)
            }
            setTextViewText(R.id.kalin_notif_title, title)
            setTextViewText(R.id.kalin_notif_artist, artist)
            setImageViewBitmap(R.id.kalin_notif_prev, prevBmp)
            setImageViewBitmap(R.id.kalin_notif_play_pause, orbBmp)
            setImageViewBitmap(R.id.kalin_notif_next, nextBmp)
            setOnClickPendingIntent(R.id.kalin_notif_prev, prevAction.actionIntent)
            setOnClickPendingIntent(R.id.kalin_notif_play_pause, playPauseAction.actionIntent)
            setOnClickPendingIntent(R.id.kalin_notif_next, nextAction.actionIntent)
        }

        val expandedViews = RemoteViews(context.packageName, R.layout.kalin_notification_expanded).apply {
            setImageViewBitmap(R.id.kalin_notif_bg, expandedBg)
            if (roundedArt != null) {
                setImageViewBitmap(R.id.kalin_notif_art, roundedArt)
            } else {
                setImageViewResource(R.id.kalin_notif_art, R.drawable.ic_kalin_notif_logo)
            }
            setTextViewText(R.id.kalin_notif_title, title)
            setTextViewText(R.id.kalin_notif_artist, artist)
            if (quality.isNotBlank()) {
                setTextViewText(R.id.kalin_notif_quality, quality)
                setViewVisibility(R.id.kalin_notif_quality, View.VISIBLE)
            } else {
                setViewVisibility(R.id.kalin_notif_quality, View.GONE)
            }
            setImageViewBitmap(R.id.kalin_notif_waveform, waveBmp)
            setImageViewBitmap(R.id.kalin_notif_like, likeBmp)
            setImageViewBitmap(R.id.kalin_notif_close, closeBmp)
            setImageViewBitmap(R.id.kalin_notif_shuffle, shuffleBmp)
            setImageViewBitmap(R.id.kalin_notif_prev, prevBmp)
            setImageViewBitmap(R.id.kalin_notif_play_pause, orbBmp)
            setImageViewBitmap(R.id.kalin_notif_next, nextBmp)
            setImageViewBitmap(R.id.kalin_notif_repeat, repeatBmp)

            setOnClickPendingIntent(R.id.kalin_notif_prev, prevAction.actionIntent)
            setOnClickPendingIntent(R.id.kalin_notif_play_pause, playPauseAction.actionIntent)
            setOnClickPendingIntent(R.id.kalin_notif_next, nextAction.actionIntent)

            likeBtn?.let { btn ->
                val action = actionFactory.createCustomActionFromCustomCommandButton(mediaSession, btn)
                setOnClickPendingIntent(R.id.kalin_notif_like, action.actionIntent)
            }
            shuffleBtn?.let { btn ->
                val action = actionFactory.createCustomActionFromCustomCommandButton(mediaSession, btn)
                setOnClickPendingIntent(R.id.kalin_notif_shuffle, action.actionIntent)
            }
            repeatBtn?.let { btn ->
                val action = actionFactory.createCustomActionFromCustomCommandButton(mediaSession, btn)
                setOnClickPendingIntent(R.id.kalin_notif_repeat, action.actionIntent)
            }
            closeBtn?.let { btn ->
                val action = actionFactory.createCustomActionFromCustomCommandButton(mediaSession, btn)
                setOnClickPendingIntent(R.id.kalin_notif_close, action.actionIntent)
            }
        }

        return NotificationCompat.Builder(context, PixelPlayerApplication.NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_kalin_notif_logo)
            .setContentTitle(title)
            .setContentText(artist)
            .setContentIntent(mediaSession.sessionActivity)
            .setCustomContentView(collapsedViews)
            .setCustomBigContentView(expandedViews)
            .setCustomHeadsUpContentView(collapsedViews)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setOngoing(isPlaying)
            .setLocalOnly(true)
            .setColor(KALIN_NOTIFICATION_ACCENT_COLOR)
            .build()
    }

    private fun extractLargeIconBitmap(notification: Notification): Bitmap? {
        val drawable = runCatching {
            notification.getLargeIcon()?.loadDrawable(context)
        }.getOrNull() ?: return null
        if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
            return drawable.bitmap
        }
        val w = drawable.intrinsicWidth.coerceAtLeast(1)
        val h = drawable.intrinsicHeight.coerceAtLeast(1)
        return runCatching {
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            drawable.setBounds(0, 0, c.width, c.height)
            drawable.draw(c)
            bmp
        }.getOrNull()
    }

    private fun createRoundedArtBitmap(source: Bitmap, targetSizePx: Int, cornerRadiusPx: Float): Bitmap {
        val scaled = Bitmap.createScaledBitmap(source, targetSizePx, targetSizePx, true)
        val out = Bitmap.createBitmap(targetSizePx, targetSizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(
            RectF(0f, 0f, targetSizePx.toFloat(), targetSizePx.toFloat()),
            cornerRadiusPx,
            cornerRadiusPx,
            paint
        )
        return out
    }

    companion object {
        private const val KALIN_NOTIFICATION_ACCENT_COLOR = 0xFF0C6F82.toInt()
    }

    override fun handleCustomCommand(
        session: MediaSession,
        action: String,
        extras: Bundle,
    ): Boolean = delegate.handleCustomCommand(session, action, extras)
}
