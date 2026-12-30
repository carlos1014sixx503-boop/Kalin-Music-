package com.unshoo.pixelmusic.data.kalin

import android.content.Context
import android.net.Uri
import com.unshoo.pixelmusic.data.model.Song
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import timber.log.Timber

data class KalinDownloadedItem(
    val song: Song,
    val file: File,
    val sizeBytes: Long,
    val downloadedAtMs: Long,
    val isCloudOffline: Boolean = false
)

/**
 * Lightweight on-device store for:
 * 1) Metadata sidecars of YouTube songs downloaded from Kalin Music (`filesDir/kalin_downloads/<id>.json`)
 *    so they show real titles, artists, duration, and artwork and play 100% offline.
 * 2) Metadata cache of online/YouTube songs marked as Favorite so they always appear in the
 *    Favoritos section even if they are not local MediaStore tracks.
 */
object KalinCollectionStore {
    private const val DOWNLOADS_DIR_NAME = "kalin_downloads"
    private const val FAV_PREFS_NAME = "kalin_collection_favorites"
    private const val KEY_FAV_JSON_PREFIX = "fav_"

    private val _version = MutableStateFlow(0L)
    val version: StateFlow<Long> = _version.asStateFlow()

    private fun notifyChanged() {
        _version.value = System.currentTimeMillis()
    }

    fun downloadsDir(context: Context): File =
        File(context.filesDir, DOWNLOADS_DIR_NAME).apply { mkdirs() }

    /**
     * Returns the already-downloaded offline audio file for a YouTube [videoId], or null.
     * Lets playback bypass the network completely when a track/playlist has been downloaded.
     */
    fun findDownloadedAudioFile(context: Context, videoId: String): File? {
        if (videoId.isBlank()) return null
        val dir = File(context.filesDir, DOWNLOADS_DIR_NAME)
        if (!dir.isDirectory) return null
        val prefix = "$videoId."
        return dir.listFiles()?.firstOrNull { file ->
            file.isFile &&
                file.name.startsWith(prefix) &&
                !file.name.endsWith(".part") &&
                !file.name.endsWith(".json") &&
                file.length() > 0L
        }
    }

    fun saveDownloadMetadata(
        context: Context,
        videoId: String,
        song: Song,
        audioFile: File,
        mimeType: String?
    ) {
        runCatching {
            val json = JSONObject().apply {
                put("id", song.id)
                put("videoId", videoId)
                put("title", song.title)
                put("artist", song.displayArtist)
                put("album", song.album)
                put("duration", song.duration)
                put("albumArtUriString", song.albumArtUriString.orEmpty())
                put("mimeType", mimeType ?: song.mimeType.orEmpty())
                put("audioFileName", audioFile.name)
                put("downloadedAtMs", System.currentTimeMillis())
            }
            val metaFile = File(downloadsDir(context), "$videoId.json")
            metaFile.writeText(json.toString())
            notifyChanged()
        }.onFailure { e ->
            Timber.w(e, "Failed saving download metadata for $videoId")
        }
    }

    fun removeDownloadFiles(context: Context, videoId: String): Long {
        var freed = 0L
        runCatching {
            downloadsDir(context).listFiles()
                ?.filter { it.name.startsWith("$videoId.") }
                ?.forEach { f ->
                    if (!f.name.endsWith(".json")) {
                        freed += f.length()
                    }
                    f.delete()
                }
            notifyChanged()
        }
        return freed
    }

    fun listDownloadedYouTubeSongs(context: Context): List<KalinDownloadedItem> {
        val dir = downloadsDir(context)
        val files = dir.listFiles().orEmpty()
        val audioFiles = files.filter {
            it.isFile && !it.name.endsWith(".json") && !it.name.endsWith(".part") && it.length() > 0L
        }

        return audioFiles.mapNotNull { audioFile ->
            val videoId = audioFile.nameWithoutExtension
            val metaFile = File(dir, "$videoId.json")
            val json = if (metaFile.exists()) {
                runCatching { JSONObject(metaFile.readText()) }.getOrNull()
            } else {
                null
            }
            val title = json?.optString("title")?.takeIf { it.isNotBlank() } ?: "Audio ($videoId)"
            val artist = json?.optString("artist")?.takeIf { it.isNotBlank() } ?: "Descargada en Kalin Music"
            val album = json?.optString("album")?.takeIf { it.isNotBlank() } ?: "Descargas"
            val duration = json?.optLong("duration", 0L) ?: 0L
            val art = json?.optString("albumArtUriString")?.takeIf { it.isNotBlank() }
            val mime = json?.optString("mimeType")?.takeIf { it.isNotBlank() } ?: guessMimeType(audioFile.extension)
            val songId = json?.optString("id")?.takeIf { it.isNotBlank() } ?: "yt_$videoId"
            val downloadedAt = json?.optLong("downloadedAtMs", audioFile.lastModified()) ?: audioFile.lastModified()

            val song = Song(
                id = songId,
                title = title,
                artist = artist,
                artistId = -1L,
                album = album,
                albumId = -1L,
                path = audioFile.absolutePath,
                contentUriString = Uri.fromFile(audioFile).toString(),
                albumArtUriString = art,
                duration = duration,
                isFavorite = false,
                dateAdded = downloadedAt / 1000L,
                dateModified = audioFile.lastModified() / 1000L,
                mimeType = mime,
                bitrate = null,
                sampleRate = null
            )
            KalinDownloadedItem(
                song = song,
                file = audioFile,
                sizeBytes = audioFile.length(),
                downloadedAtMs = downloadedAt,
                isCloudOffline = false
            )
        }.sortedByDescending { it.downloadedAtMs }
    }

    private const val YT_SNAPSHOTS_PREFS_NAME = "kalin_youtube_song_snapshots"
    private const val KEY_YT_JSON_PREFIX = "yt_"

    fun saveFavoriteSnapshot(context: Context, song: Song) {
        if (song.id.isBlank()) return
        runCatching {
            val json = songToJson(song)
            context.applicationContext
                .getSharedPreferences(FAV_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString("$KEY_FAV_JSON_PREFIX${song.id}", json.toString())
                .apply()
            notifyChanged()
        }
    }

    fun removeFavoriteSnapshot(context: Context, songId: String) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(FAV_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove("$KEY_FAV_JSON_PREFIX$songId")
                .apply()
            notifyChanged()
        }
    }

    fun getFavoriteSnapshots(context: Context): Map<String, Song> {
        val prefs = context.applicationContext.getSharedPreferences(FAV_PREFS_NAME, Context.MODE_PRIVATE)
        val result = mutableMapOf<String, Song>()
        prefs.all.forEach { (key, value) ->
            if (!key.startsWith(KEY_FAV_JSON_PREFIX) || value !is String) return@forEach
            val song = jsonToSong(value, defaultAlbum = "Favoritos", isFavorite = true) ?: return@forEach
            result[song.id] = song
        }
        return result
    }

    fun saveYouTubeSongSnapshots(context: Context, songs: List<Song>) {
        if (songs.isEmpty()) return
        runCatching {
            val editor = context.applicationContext
                .getSharedPreferences(YT_SNAPSHOTS_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
            songs.forEach { song ->
                if (song.id.isNotBlank() && song.contentUriString.isNotBlank()) {
                    editor.putString("$KEY_YT_JSON_PREFIX${song.id}", songToJson(song).toString())
                }
            }
            editor.apply()
            notifyChanged()
        }
    }

    fun getYouTubeSongSnapshots(context: Context): Map<String, Song> {
        val prefs = context.applicationContext.getSharedPreferences(YT_SNAPSHOTS_PREFS_NAME, Context.MODE_PRIVATE)
        val result = mutableMapOf<String, Song>()
        prefs.all.forEach { (key, value) ->
            if (!key.startsWith(KEY_YT_JSON_PREFIX) || value !is String) return@forEach
            val song = jsonToSong(value, defaultAlbum = "YouTube Music", isFavorite = false) ?: return@forEach
            result[song.id] = song
        }
        return result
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
        put("savedAtMs", System.currentTimeMillis())
    }

    private fun jsonToSong(raw: String, defaultAlbum: String, isFavorite: Boolean): Song? {
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        val id = json.optString("id").takeIf { it.isNotBlank() } ?: return null
        val contentUri = json.optString("contentUriString")
        if (contentUri.isBlank()) return null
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
            dateAdded = json.optLong("savedAtMs", 0L) / 1000L,
            mimeType = json.optString("mimeType").takeIf { it.isNotBlank() },
            bitrate = null,
            sampleRate = null
        )
    }

    fun guessMimeType(extension: String): String = when (extension.lowercase()) {
        "m4a", "mp4" -> "audio/mp4"
        "webm" -> "audio/webm"
        "opus" -> "audio/opus"
        "mp3" -> "audio/mpeg"
        "flac" -> "audio/flac"
        "wav" -> "audio/wav"
        else -> "audio/*"
    }

    private const val LOUDNESS_PREFS_NAME = "kalin_track_loudness"

    fun saveLoudnessDb(context: Context, videoId: String, loudnessDb: Float) {
        if (videoId.isBlank() || !loudnessDb.isFinite()) return
        runCatching {
            context.applicationContext
                .getSharedPreferences(LOUDNESS_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putFloat(videoId.trim(), loudnessDb.coerceIn(-30f, 20f))
                .apply()
        }
    }

    fun getLoudnessDb(context: Context, videoId: String): Float? {
        if (videoId.isBlank()) return null
        val prefs = context.applicationContext.getSharedPreferences(LOUDNESS_PREFS_NAME, Context.MODE_PRIVATE)
        val key = videoId.trim()
        return if (prefs.contains(key)) prefs.getFloat(key, 0f).takeIf { it.isFinite() } else null
    }

    fun notifyExternalChange() {
        notifyChanged()
    }
}
