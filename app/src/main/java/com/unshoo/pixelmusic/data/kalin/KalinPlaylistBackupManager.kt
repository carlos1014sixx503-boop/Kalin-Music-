package com.unshoo.pixelmusic.data.kalin

import android.content.Context
import android.net.Uri
import com.unshoo.pixelmusic.data.model.Playlist
import com.unshoo.pixelmusic.data.model.Song
import com.unshoo.pixelmusic.data.model.isSmartPlaylist
import com.unshoo.pixelmusic.data.preferences.PlaylistPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber

data class KalinBackupImportSummary(
    val playlistsImported: Int,
    val songsRestored: Int,
    val favoritesRestored: Int
)

/**
 * Exports and imports a self-contained JSON backup of Kalin Music playlists,
 * YouTube/online track metadata snapshots, favorite snapshots, and functional preferences
 * using Android's Storage Access Framework (zero extra storage permissions needed).
 */
object KalinPlaylistBackupManager {
    private const val BACKUP_FORMAT_VERSION = 1

    suspend fun exportToUri(
        context: Context,
        uri: Uri,
        playlistRepository: PlaylistPreferencesRepository
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val playlists = playlistRepository.userPlaylistsFlow.first()
                .filterNot { it.isSmartPlaylist }
            val ytSnapshots = KalinCollectionStore.getYouTubeSongSnapshots(context)
            val favSnapshots = KalinCollectionStore.getFavoriteSnapshots(context)
            val funcState = KalinFunctionalPreferences.state.value

            val playlistsJson = JSONArray()
            playlists.forEach { pl ->
                playlistsJson.put(
                    JSONObject().apply {
                        put("id", pl.id)
                        put("name", pl.name)
                        put("source", pl.source)
                        put("coverImageUri", pl.coverImageUri.orEmpty())
                        put("autoDownloadWifi", pl.id in funcState.autoDownloadPlaylistIds)
                        val idsArray = JSONArray()
                        pl.songIds.forEach { idsArray.put(it) }
                        put("songIds", idsArray)
                    }
                )
            }

            val ytJson = JSONArray()
            ytSnapshots.values.forEach { song -> ytJson.put(songToJson(song)) }

            val favJson = JSONArray()
            favSnapshots.values.forEach { song -> favJson.put(songToJson(song)) }

            val settingsJson = JSONObject().apply {
                put("mobileAudioQuality", funcState.mobileAudioQuality.storageKey)
                put("wifiAudioQuality", funcState.wifiAudioQuality.storageKey)
                put("wifiOnlyDownloads", funcState.wifiOnlyDownloads)
                put("autoDownloadLyrics", funcState.autoDownloadLyrics)
                put("autoResumeBluetooth", funcState.autoResumeBluetooth)
                put("pitchFollowsSpeed", funcState.pitchFollowsSpeed)
                put("autoDownloadFavoritesOnWifi", funcState.autoDownloadFavoritesOnWifi)
            }

            val root = JSONObject().apply {
                put("app", "Kalin Music")
                put("version", BACKUP_FORMAT_VERSION)
                put("exportedAtMs", System.currentTimeMillis())
                put("playlists", playlistsJson)
                put("youtubeSongs", ytJson)
                put("favoriteSnapshots", favJson)
                put("settings", settingsJson)
            }

            val out = context.contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("No se pudo abrir el archivo para guardar el respaldo")
            out.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(root.toString(2))
            }
            playlists.size
        }.onFailure { e ->
            Timber.w(e, "Failed to export Kalin backup")
        }
    }

    suspend fun importFromUri(
        context: Context,
        uri: Uri,
        playlistRepository: PlaylistPreferencesRepository
    ): Result<KalinBackupImportSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                ?: throw IllegalStateException("No se pudo leer el archivo de respaldo")

            val root = JSONObject(raw)
            val ytSongsArr = root.optJSONArray("youtubeSongs") ?: JSONArray()
            val ytSongsToSave = mutableListOf<Song>()
            for (i in 0 until ytSongsArr.length()) {
                val obj = ytSongsArr.optJSONObject(i) ?: continue
                jsonToSong(obj, defaultAlbum = "YouTube Music", isFavorite = false)
                    ?.let(ytSongsToSave::add)
            }
            if (ytSongsToSave.isNotEmpty()) {
                KalinCollectionStore.saveYouTubeSongSnapshots(context, ytSongsToSave)
            }

            val favArr = root.optJSONArray("favoriteSnapshots") ?: JSONArray()
            var favRestored = 0
            for (i in 0 until favArr.length()) {
                val obj = favArr.optJSONObject(i) ?: continue
                val song = jsonToSong(obj, defaultAlbum = "Favoritos", isFavorite = true) ?: continue
                KalinCollectionStore.saveFavoriteSnapshot(context, song)
                favRestored++
            }

            val existingPlaylists = playlistRepository.userPlaylistsFlow.first()
            val existingById = existingPlaylists.associateBy { it.id }
            val existingByName = existingPlaylists.associateBy { it.name.trim().lowercase() }

            val playlistsArr = root.optJSONArray("playlists") ?: JSONArray()
            var importedCount = 0
            val autoDlIds = KalinFunctionalPreferences.state.value.autoDownloadPlaylistIds.toMutableSet()

            for (i in 0 until playlistsArr.length()) {
                val obj = playlistsArr.optJSONObject(i) ?: continue
                val name = obj.optString("name").trim()
                if (name.isBlank()) continue
                val source = obj.optString("source").ifBlank { "LOCAL" }
                val cover = obj.optString("coverImageUri").takeIf { it.isNotBlank() }
                val rawId = obj.optString("id").takeIf { it.isNotBlank() }
                val idsArr = obj.optJSONArray("songIds") ?: JSONArray()
                val songIds = buildList {
                    for (j in 0 until idsArr.length()) {
                        val sid = idsArr.optString(j).trim()
                        if (sid.isNotBlank()) add(sid)
                    }
                }.distinct()

                val existing: Playlist? = rawId?.let { existingById[it] } ?: existingByName[name.lowercase()]
                val targetId = if (existing != null) {
                    val mergedIds = (existing.songIds + songIds).distinct()
                    playlistRepository.updatePlaylist(
                        existing.copy(
                            songIds = mergedIds,
                            coverImageUri = existing.coverImageUri ?: cover
                        )
                    )
                    existing.id
                } else {
                    val created = playlistRepository.createPlaylist(
                        name = name,
                        songIds = songIds,
                        coverImageUri = cover,
                        customId = rawId,
                        source = source
                    )
                    created.id
                }
                if (obj.optBoolean("autoDownloadWifi", false)) {
                    autoDlIds.add(targetId)
                }
                importedCount++
            }

            KalinFunctionalPreferences.setAutoDownloadPlaylistIds(context, autoDlIds)

            root.optJSONObject("settings")?.let { settings ->
                if (settings.has("mobileAudioQuality")) {
                    KalinFunctionalPreferences.setMobileAudioQuality(
                        context,
                        KalinAudioQuality.fromKey(settings.optString("mobileAudioQuality"))
                    )
                }
                if (settings.has("wifiAudioQuality")) {
                    KalinFunctionalPreferences.setWifiAudioQuality(
                        context,
                        KalinAudioQuality.fromKey(settings.optString("wifiAudioQuality"))
                    )
                }
                if (settings.has("wifiOnlyDownloads")) {
                    KalinFunctionalPreferences.setWifiOnlyDownloads(
                        context,
                        settings.optBoolean("wifiOnlyDownloads")
                    )
                }
                if (settings.has("autoDownloadLyrics")) {
                    KalinFunctionalPreferences.setAutoDownloadLyrics(
                        context,
                        settings.optBoolean("autoDownloadLyrics")
                    )
                }
                if (settings.has("autoResumeBluetooth")) {
                    KalinFunctionalPreferences.setAutoResumeBluetooth(
                        context,
                        settings.optBoolean("autoResumeBluetooth")
                    )
                }
                if (settings.has("pitchFollowsSpeed")) {
                    KalinFunctionalPreferences.setPitchFollowsSpeed(
                        context,
                        settings.optBoolean("pitchFollowsSpeed")
                    )
                }
                if (settings.has("autoDownloadFavoritesOnWifi")) {
                    KalinFunctionalPreferences.setAutoDownloadFavoritesOnWifi(
                        context,
                        settings.optBoolean("autoDownloadFavoritesOnWifi")
                    )
                }
            }

            KalinCollectionStore.notifyExternalChange()
            KalinBackupImportSummary(
                playlistsImported = importedCount,
                songsRestored = ytSongsToSave.size,
                favoritesRestored = favRestored
            )
        }.onFailure { e ->
            Timber.w(e, "Failed to import Kalin backup")
        }
    }

    private fun songToJson(song: Song): JSONObject = JSONObject().apply {
        put("id", song.id)
        put("title", song.title)
        put("artist", song.displayArtist)
        put("album", song.album)
        put("duration", song.duration)
        put("albumArtUriString", song.albumArtUriString.orEmpty())
        put("contentUriString", song.contentUriString)
        put("path", song.path)
        put("mimeType", song.mimeType.orEmpty())
    }

    private fun jsonToSong(json: JSONObject, defaultAlbum: String, isFavorite: Boolean): Song? {
        val id = json.optString("id").takeIf { it.isNotBlank() } ?: return null
        val contentUri = json.optString("contentUriString").takeIf { it.isNotBlank() } ?: return null
        return Song(
            id = id,
            title = json.optString("title").ifBlank { "Sin título" },
            artist = json.optString("artist").ifBlank { "Artista desconocido" },
            artistId = -1L,
            album = json.optString("album").ifBlank { defaultAlbum },
            albumId = -1L,
            path = json.optString("path"),
            contentUriString = contentUri,
            albumArtUriString = json.optString("albumArtUriString").takeIf { it.isNotBlank() },
            duration = json.optLong("duration", 0L),
            isFavorite = isFavorite,
            mimeType = json.optString("mimeType").takeIf { it.isNotBlank() },
            bitrate = null,
            sampleRate = null
        )
    }
}
