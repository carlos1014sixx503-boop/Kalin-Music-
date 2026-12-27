package com.unshoo.pixelmusic.ui.glancewidget

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.glance.GlanceTheme
import androidx.glance.color.ColorProvider
import androidx.glance.unit.ColorProvider
import com.unshoo.pixelmusic.data.model.PlayerInfo

object AlbumArtBitmapCache {
    private const val CACHE_SIZE_BYTES = 4 * 1024 * 1024
    private val lruCache = object : LruCache<String, Bitmap>(CACHE_SIZE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return value.byteCount
        }
    }

    fun getBitmap(key: String): Bitmap? = lruCache.get(key)

    fun putBitmap(key: String, bitmap: Bitmap) {
        if (getBitmap(key) == null) {
            lruCache.put(key, bitmap)
        }
    }

    fun getKey(byteArray: ByteArray): String {
        return byteArray.contentHashCode().toString()
    }
}

data class WidgetColors(
    val surface: ColorProvider,
    val onSurface: ColorProvider,
    val artist: ColorProvider,
    val playPauseBackground: ColorProvider,
    val playPauseIcon: ColorProvider,
    val prevNextBackground: ColorProvider,
    val prevNextIcon: ColorProvider
)

object KalinWidgetPalette {
    val Surface = Color(0xFF050922)
    val OnSurface = Color(0xFFF0F6FF)
    val Artist = Color(0xFFA5D8F0)
    val PlayPauseBg = Color(0xFF2B0E59)
    val PlayPauseIcon = Color(0xFFF0F6FF)
    val GlassButtonBg = Color(0xCC121E44)
    val CyanIcon = Color(0xFF22E3EE)
    val ActiveBg = Color(0xFF0C6F82)
    val ActiveIcon = Color(0xFFF0F6FF)
    val HeartActive = Color(0xFFFF4D94)
    val HeartInactive = Color(0xFFF3B8FF)
}

@Composable
fun PlayerInfo.getWidgetColors(): WidgetColors {
    return WidgetColors(
        surface = ColorProvider(
            day = KalinWidgetPalette.Surface,
            night = KalinWidgetPalette.Surface
        ),
        onSurface = ColorProvider(
            day = KalinWidgetPalette.OnSurface,
            night = KalinWidgetPalette.OnSurface
        ),
        artist = ColorProvider(
            day = KalinWidgetPalette.Artist,
            night = KalinWidgetPalette.Artist
        ),
        playPauseBackground = ColorProvider(
            day = KalinWidgetPalette.PlayPauseBg,
            night = KalinWidgetPalette.PlayPauseBg
        ),
        playPauseIcon = ColorProvider(
            day = KalinWidgetPalette.PlayPauseIcon,
            night = KalinWidgetPalette.PlayPauseIcon
        ),
        prevNextBackground = ColorProvider(
            day = KalinWidgetPalette.GlassButtonBg,
            night = KalinWidgetPalette.GlassButtonBg
        ),
        prevNextIcon = ColorProvider(
            day = KalinWidgetPalette.CyanIcon,
            night = KalinWidgetPalette.CyanIcon
        )
    )
}

