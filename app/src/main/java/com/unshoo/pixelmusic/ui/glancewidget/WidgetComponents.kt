package com.unshoo.pixelmusic.ui.glancewidget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.LocalContext
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.size
import androidx.glance.unit.ColorProvider
import com.unshoo.pixelmusic.R
import timber.log.Timber

@Composable
fun AlbumArtImage(
    modifier: GlanceModifier = GlanceModifier,
    bitmapData: ByteArray?,
    albumArtUri: String? = null,
    size: Dp,
    context: Context,
    cornerRadius: Dp
) {
    val imageProvider = bitmapData?.let { data ->
        val cacheKey = AlbumArtBitmapCache.getKey(data)
        var bitmap = AlbumArtBitmapCache.getBitmap(cacheKey)

        if (bitmap == null) {
            try {
                val options = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }
                BitmapFactory.decodeByteArray(data, 0, data.size, options)

                var inSampleSize = 1
                val targetSizePx = (size.value * context.resources.displayMetrics.density).toInt()

                if (options.outHeight > targetSizePx || options.outWidth > targetSizePx) {
                    val halfHeight = options.outHeight / 2
                    val halfWidth = options.outWidth / 2
                    while (halfHeight / inSampleSize >= targetSizePx &&
                        halfWidth / inSampleSize >= targetSizePx
                    ) {
                        inSampleSize *= 2
                    }
                }

                options.inSampleSize = inSampleSize
                options.inJustDecodeBounds = false
                bitmap = BitmapFactory.decodeByteArray(data, 0, data.size, options)

                bitmap?.let { AlbumArtBitmapCache.putBitmap(cacheKey, it) }
            } catch (e: Exception) {
                Timber.tag("WidgetImage").e(e, "Error decoding bitmap")
                bitmap = null
            }
        }
        bitmap?.let { ImageProvider(it) }
    } ?: albumArtUri?.let { rawUri ->
        val cacheKey = "uri:$rawUri"
        var bitmap = AlbumArtBitmapCache.getBitmap(cacheKey)
        if (bitmap == null) {
            bitmap = decodeAlbumArtFromUri(
                context = context,
                rawUri = rawUri,
                requestedSize = size
            )
            bitmap?.let { AlbumArtBitmapCache.putBitmap(cacheKey, it) }
        }
        bitmap?.let { ImageProvider(it) }
    }

    val cdAlbumArt = context.getString(R.string.widget_album_art)
    val cdPlaceholder = context.getString(R.string.widget_album_art_placeholder)
    Box(
        modifier = modifier
    ) {
        if (imageProvider != null) {
            Image(
                provider = imageProvider,
                contentDescription = cdAlbumArt,
                modifier = GlanceModifier
                    .fillMaxSize()
                    .cornerRadius(cornerRadius),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .cornerRadius(cornerRadius)
                    .background(GlanceTheme.colors.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_music_placeholder),
                    contentDescription = cdPlaceholder,
                    modifier = GlanceModifier.size(size * 0.6f),
                    contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.tint(GlanceTheme.colors.onSurfaceVariant)
                )
            }
        }
    }
}

private fun decodeAlbumArtFromUri(
    context: Context,
    rawUri: String,
    requestedSize: Dp,
): Bitmap? {
    val targetPx = (requestedSize.value * context.resources.displayMetrics.density)
        .toInt()
        .coerceAtLeast(64)
    return decodeWidgetAlbumArtBitmap(
        context = context,
        rawUri = rawUri,
        targetWidthPx = targetPx,
        targetHeightPx = targetPx,
    )
}

@Composable
fun WidgetIconButton(
    modifier: GlanceModifier,
    action: Action,
    backgroundColor: ColorProvider,
    iconColor: ColorProvider,
    imageProvider: ImageProvider,
    contentDescription: String,
    iconSize: Dp = 22.dp,
    cornerRadius: Dp,
    applyTint: Boolean = false
) {
    Box(
        modifier = modifier
            .background(backgroundColor)
            .cornerRadius(cornerRadius)
            .clickable(action),
        contentAlignment = Alignment.Center
    ) {
        Image(
            provider = imageProvider,
            contentDescription = contentDescription,
            modifier = GlanceModifier.size(iconSize),
            colorFilter = if (applyTint) ColorFilter.tint(iconColor) else null
        )
    }
}

@Composable
fun WidgetIconButton(
    modifier: GlanceModifier,
    action: Action,
    backgroundImageRes: Int,
    iconColor: ColorProvider,
    imageProvider: ImageProvider,
    contentDescription: String,
    iconSize: Dp = 22.dp,
    cornerRadius: Dp,
    applyTint: Boolean = false
) {
    Box(
        modifier = modifier
            .background(ImageProvider(backgroundImageRes))
            .cornerRadius(cornerRadius)
            .clickable(action),
        contentAlignment = Alignment.Center
    ) {
        Image(
            provider = imageProvider,
            contentDescription = contentDescription,
            modifier = GlanceModifier.size(iconSize),
            colorFilter = if (applyTint) ColorFilter.tint(iconColor) else null
        )
    }
}

@Composable
fun PreviousButton(
    modifier: GlanceModifier,
    backgroundColor: ColorProvider,
    iconColor: ColorProvider,
    cornerRadius: Dp,
    iconSize: Dp = 22.dp,
    backgroundImageRes: Int? = null
) {
    val context = LocalContext.current
    val params = actionParametersOf(PlayerActions.key to PlayerActions.PREVIOUS)
    if (backgroundImageRes != null) {
        WidgetIconButton(
            modifier = modifier,
            action = actionRunCallback<PlayerControlActionCallback>(params),
            backgroundImageRes = backgroundImageRes,
            iconColor = iconColor,
            imageProvider = ImageProvider(R.drawable.ic_kalin_skip_prev),
            contentDescription = context.getString(R.string.previous_track),
            iconSize = iconSize,
            cornerRadius = cornerRadius,
            applyTint = false
        )
    } else {
        WidgetIconButton(
            modifier = modifier,
            action = actionRunCallback<PlayerControlActionCallback>(params),
            backgroundColor = backgroundColor,
            iconColor = iconColor,
            imageProvider = ImageProvider(R.drawable.ic_kalin_skip_prev),
            contentDescription = context.getString(R.string.previous_track),
            iconSize = iconSize,
            cornerRadius = cornerRadius,
            applyTint = false
        )
    }
}

@Composable
fun NextButton(
    modifier: GlanceModifier,
    backgroundColor: ColorProvider,
    iconColor: ColorProvider,
    cornerRadius: Dp,
    iconSize: Dp = 22.dp,
    backgroundImageRes: Int? = null
) {
    val context = LocalContext.current
    val params = actionParametersOf(PlayerActions.key to PlayerActions.NEXT)
    if (backgroundImageRes != null) {
        WidgetIconButton(
            modifier = modifier,
            action = actionRunCallback<PlayerControlActionCallback>(params),
            backgroundImageRes = backgroundImageRes,
            iconColor = iconColor,
            imageProvider = ImageProvider(R.drawable.ic_kalin_skip_next),
            contentDescription = context.getString(R.string.next_track),
            iconSize = iconSize,
            cornerRadius = cornerRadius,
            applyTint = false
        )
    } else {
        WidgetIconButton(
            modifier = modifier,
            action = actionRunCallback<PlayerControlActionCallback>(params),
            backgroundColor = backgroundColor,
            iconColor = iconColor,
            imageProvider = ImageProvider(R.drawable.ic_kalin_skip_next),
            contentDescription = context.getString(R.string.next_track),
            iconSize = iconSize,
            cornerRadius = cornerRadius,
            applyTint = false
        )
    }
}

@Composable
fun PlayPauseButton(
    modifier: GlanceModifier,
    isPlaying: Boolean,
    backgroundColor: ColorProvider,
    iconColor: ColorProvider,
    cornerRadius: Dp,
    iconSize: Dp = 24.dp,
    backgroundImageRes: Int? = null
) {
    val context = LocalContext.current
    val params = actionParametersOf(PlayerActions.key to PlayerActions.PLAY_PAUSE)
    val imageProvider = ImageProvider(
        if (isPlaying) R.drawable.ic_kalin_pause
        else R.drawable.ic_kalin_play
    )
    val cd = context.getString(if (isPlaying) R.string.cd_pause else R.string.cd_play)
    if (backgroundImageRes != null) {
        WidgetIconButton(
            modifier = modifier,
            action = actionRunCallback<PlayerControlActionCallback>(params),
            backgroundImageRes = backgroundImageRes,
            iconColor = iconColor,
            imageProvider = imageProvider,
            contentDescription = cd,
            iconSize = iconSize,
            cornerRadius = cornerRadius,
            applyTint = false
        )
    } else {
        WidgetIconButton(
            modifier = modifier,
            action = actionRunCallback<PlayerControlActionCallback>(params),
            backgroundColor = backgroundColor,
            iconColor = iconColor,
            imageProvider = imageProvider,
            contentDescription = cd,
            iconSize = iconSize,
            cornerRadius = cornerRadius,
            applyTint = false
        )
    }
}

@Composable
fun ShuffleButton(
    modifier: GlanceModifier,
    backgroundColor: ColorProvider,
    iconColor: ColorProvider,
    cornerRadius: Dp,
    backgroundImageRes: Int? = null,
    isShuffleEnabled: Boolean = false,
    iconSize: Dp = 22.dp
) {
    val context = LocalContext.current
    val params = actionParametersOf(PlayerActions.key to PlayerActions.SHUFFLE)
    val shuffleIconRes = if (isShuffleEnabled) R.drawable.ic_kalin_shuffle_on else R.drawable.ic_kalin_shuffle_off
    if (backgroundImageRes != null) {
        WidgetIconButton(
            modifier = modifier,
            action = actionRunCallback<PlayerControlActionCallback>(params),
            backgroundImageRes = backgroundImageRes,
            iconColor = iconColor,
            imageProvider = ImageProvider(shuffleIconRes),
            contentDescription = context.getString(R.string.shortcut_shuffle_short),
            iconSize = iconSize,
            cornerRadius = cornerRadius,
            applyTint = false
        )
    } else {
        WidgetIconButton(
            modifier = modifier,
            action = actionRunCallback<PlayerControlActionCallback>(params),
            backgroundColor = backgroundColor,
            iconColor = iconColor,
            imageProvider = ImageProvider(shuffleIconRes),
            contentDescription = context.getString(R.string.shortcut_shuffle_short),
            iconSize = iconSize,
            cornerRadius = cornerRadius,
            applyTint = false
        )
    }
}

@Composable
fun RepeatButton(
    modifier: GlanceModifier,
    backgroundColor: ColorProvider,
    iconRes: Int,
    iconColor: ColorProvider,
    cornerRadius: Dp,
    backgroundImageRes: Int? = null,
    iconSize: Dp = 22.dp
) {
    val context = LocalContext.current
    val params = actionParametersOf(PlayerActions.key to PlayerActions.REPEAT)
    if (backgroundImageRes != null) {
        WidgetIconButton(
            modifier = modifier,
            action = actionRunCallback<PlayerControlActionCallback>(params),
            backgroundImageRes = backgroundImageRes,
            iconColor = iconColor,
            imageProvider = ImageProvider(iconRes),
            contentDescription = context.getString(R.string.cd_repeat),
            iconSize = iconSize,
            cornerRadius = cornerRadius,
            applyTint = false
        )
    } else {
        WidgetIconButton(
            modifier = modifier,
            action = actionRunCallback<PlayerControlActionCallback>(params),
            backgroundColor = backgroundColor,
            iconColor = iconColor,
            imageProvider = ImageProvider(iconRes),
            contentDescription = context.getString(R.string.cd_repeat),
            iconSize = iconSize,
            cornerRadius = cornerRadius,
            applyTint = false
        )
    }
}

@Composable
fun FavoriteButton(
    modifier: GlanceModifier,
    isFavorite: Boolean,
    iconColor: ColorProvider,
    cornerRadius: Dp = 24.dp,
    iconSize: Dp = 22.dp
) {
    val context = LocalContext.current
    val params = actionParametersOf(PlayerActions.key to PlayerActions.FAVORITE)
    WidgetIconButton(
        modifier = modifier,
        action = actionRunCallback<PlayerControlActionCallback>(params),
        backgroundImageRes = if (isFavorite) R.drawable.kalin_widget_button_active else R.drawable.kalin_widget_button_glass,
        iconColor = iconColor,
        imageProvider = ImageProvider(
            if (isFavorite) R.drawable.ic_kalin_heart_filled else R.drawable.ic_kalin_heart_outline
        ),
        contentDescription = context.getString(R.string.cd_favorite),
        iconSize = iconSize,
        cornerRadius = cornerRadius,
        applyTint = false
    )
}

