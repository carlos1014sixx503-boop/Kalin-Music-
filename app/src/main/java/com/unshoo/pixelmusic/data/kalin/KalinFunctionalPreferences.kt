package com.unshoo.pixelmusic.data.kalin

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class KalinAudioQuality(
    val storageKey: String,
    val label: String,
    val maxBitrateKbps: Int?
) {
    LOW("low", "Baja (ahorro)", 68),
    MEDIUM("medium", "Media", 132),
    HIGH("high", "Alta", null);

    companion object {
        fun fromKey(key: String?): KalinAudioQuality =
            entries.firstOrNull { it.storageKey == key } ?: HIGH
    }
}

@Immutable
data class KalinFunctionalState(
    val mobileAudioQuality: KalinAudioQuality = KalinAudioQuality.MEDIUM,
    val wifiAudioQuality: KalinAudioQuality = KalinAudioQuality.HIGH,
    val wifiOnlyDownloads: Boolean = false,
    val autoDownloadLyrics: Boolean = true,
    val autoResumeBluetooth: Boolean = false,
    val pitchFollowsSpeed: Boolean = false,
    val smoothPlayPauseFade: Boolean = true,
    val autoDownloadFavoritesOnWifi: Boolean = false,
    val autoDownloadPlaylistIds: Set<String> = emptySet()
)

/**
 * SharedPreferences + StateFlow store for everyday functional Kalin Music settings:
 * data saver audio quality, Wi-Fi-only downloads, offline lyrics saving,
 * Bluetooth auto-resume, Slowed/pitch-linked speed mode, and per-playlist Wi-Fi auto-download.
 */
object KalinFunctionalPreferences {
    private const val PREFS_NAME = "kalin_functional_preferences"
    private const val KEY_MOBILE_QUALITY = "mobile_audio_quality"
    private const val KEY_WIFI_QUALITY = "wifi_audio_quality"
    private const val KEY_WIFI_ONLY_DOWNLOADS = "wifi_only_downloads"
    private const val KEY_AUTO_DOWNLOAD_LYRICS = "auto_download_lyrics"
    private const val KEY_AUTO_RESUME_BLUETOOTH = "auto_resume_bluetooth"
    private const val KEY_PITCH_FOLLOWS_SPEED = "pitch_follows_speed"
    private const val KEY_SMOOTH_PLAY_PAUSE_FADE = "smooth_play_pause_fade"
    private const val KEY_AUTO_DL_FAVORITES = "auto_download_favorites_wifi"
    private const val KEY_AUTO_DL_PLAYLISTS = "auto_download_playlist_ids"

    @Volatile
    private var prefs: SharedPreferences? = null

    @Volatile
    private var appContext: Context? = null

    private val _state = MutableStateFlow(KalinFunctionalState())
    val state: StateFlow<KalinFunctionalState> = _state.asStateFlow()

    fun init(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        if (prefs != null) return
        synchronized(this) {
            if (prefs != null) return
            val sp = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs = sp
            _state.value = KalinFunctionalState(
                mobileAudioQuality = KalinAudioQuality.fromKey(
                    sp.getString(KEY_MOBILE_QUALITY, KalinAudioQuality.MEDIUM.storageKey)
                ),
                wifiAudioQuality = KalinAudioQuality.fromKey(
                    sp.getString(KEY_WIFI_QUALITY, KalinAudioQuality.HIGH.storageKey)
                ),
                wifiOnlyDownloads = sp.getBoolean(KEY_WIFI_ONLY_DOWNLOADS, false),
                autoDownloadLyrics = sp.getBoolean(KEY_AUTO_DOWNLOAD_LYRICS, true),
                autoResumeBluetooth = sp.getBoolean(KEY_AUTO_RESUME_BLUETOOTH, false),
                pitchFollowsSpeed = sp.getBoolean(KEY_PITCH_FOLLOWS_SPEED, false),
                smoothPlayPauseFade = sp.getBoolean(KEY_SMOOTH_PLAY_PAUSE_FADE, true),
                autoDownloadFavoritesOnWifi = sp.getBoolean(KEY_AUTO_DL_FAVORITES, false),
                autoDownloadPlaylistIds = sp.getStringSet(KEY_AUTO_DL_PLAYLISTS, emptySet())
                    ?.toSet()
                    ?: emptySet()
            )
        }
    }

    fun hasWifiConnection(context: Context? = appContext): Boolean {
        val ctx = context ?: return false
        return runCatching {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        }.getOrDefault(false)
    }

    fun hasAnyInternetConnection(context: Context? = appContext): Boolean {
        val ctx = context ?: return false
        return runCatching {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(false)
    }

    /** Returns true if a download is allowed under current Wi-Fi-only policy. */
    fun canDownloadNow(context: Context): Boolean {
        init(context)
        if (!_state.value.wifiOnlyDownloads) return true
        return hasWifiConnection(context)
    }

    /** Returns the active maximum audio bitrate cap (null = highest available). */
    fun currentMaxBitrateKbps(): Int? {
        val current = _state.value
        val quality = if (hasWifiConnection()) current.wifiAudioQuality else current.mobileAudioQuality
        return quality.maxBitrateKbps
    }

    fun setMobileAudioQuality(context: Context, quality: KalinAudioQuality) {
        init(context)
        prefs?.edit()?.putString(KEY_MOBILE_QUALITY, quality.storageKey)?.apply()
        _state.value = _state.value.copy(mobileAudioQuality = quality)
    }

    fun setWifiAudioQuality(context: Context, quality: KalinAudioQuality) {
        init(context)
        val safeQuality = if (quality == KalinAudioQuality.LOW) KalinAudioQuality.MEDIUM else quality
        prefs?.edit()?.putString(KEY_WIFI_QUALITY, safeQuality.storageKey)?.apply()
        _state.value = _state.value.copy(wifiAudioQuality = safeQuality)
    }

    fun setWifiOnlyDownloads(context: Context, enabled: Boolean) {
        init(context)
        prefs?.edit()?.putBoolean(KEY_WIFI_ONLY_DOWNLOADS, enabled)?.apply()
        _state.value = _state.value.copy(wifiOnlyDownloads = enabled)
    }

    fun setAutoDownloadLyrics(context: Context, enabled: Boolean) {
        init(context)
        prefs?.edit()?.putBoolean(KEY_AUTO_DOWNLOAD_LYRICS, enabled)?.apply()
        _state.value = _state.value.copy(autoDownloadLyrics = enabled)
    }

    fun setAutoResumeBluetooth(context: Context, enabled: Boolean) {
        init(context)
        prefs?.edit()?.putBoolean(KEY_AUTO_RESUME_BLUETOOTH, enabled)?.apply()
        _state.value = _state.value.copy(autoResumeBluetooth = enabled)
    }

    fun setPitchFollowsSpeed(context: Context, enabled: Boolean) {
        init(context)
        prefs?.edit()?.putBoolean(KEY_PITCH_FOLLOWS_SPEED, enabled)?.apply()
        _state.value = _state.value.copy(pitchFollowsSpeed = enabled)
    }

    fun setSmoothPlayPauseFade(context: Context, enabled: Boolean) {
        init(context)
        prefs?.edit()?.putBoolean(KEY_SMOOTH_PLAY_PAUSE_FADE, enabled)?.apply()
        _state.value = _state.value.copy(smoothPlayPauseFade = enabled)
    }

    fun setAutoDownloadFavoritesOnWifi(context: Context, enabled: Boolean) {
        init(context)
        prefs?.edit()?.putBoolean(KEY_AUTO_DL_FAVORITES, enabled)?.apply()
        _state.value = _state.value.copy(autoDownloadFavoritesOnWifi = enabled)
    }

    fun isPlaylistAutoDownloadEnabled(playlistId: String): Boolean =
        playlistId in _state.value.autoDownloadPlaylistIds

    fun setPlaylistAutoDownload(context: Context, playlistId: String, enabled: Boolean) {
        init(context)
        val updated = _state.value.autoDownloadPlaylistIds.toMutableSet()
        if (enabled) updated.add(playlistId) else updated.remove(playlistId)
        prefs?.edit()?.putStringSet(KEY_AUTO_DL_PLAYLISTS, updated)?.apply()
        _state.value = _state.value.copy(autoDownloadPlaylistIds = updated)
    }

    fun setAutoDownloadPlaylistIds(context: Context, ids: Set<String>) {
        init(context)
        val clean = ids.toSet()
        prefs?.edit()?.putStringSet(KEY_AUTO_DL_PLAYLISTS, clean)?.apply()
        _state.value = _state.value.copy(autoDownloadPlaylistIds = clean)
    }
}
