package com.unshoo.pixelmusic.data.kalin

import android.net.Uri
import com.unshoo.pixelmusic.data.model.ArtistRef
import com.unshoo.pixelmusic.data.model.Song
import com.unshoo.pixelmusic.data.youtube.YouTubeMusicRepository
import com.unshoo.pixelmusic.data.youtube.YouTubeOkHttpDownloader
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import timber.log.Timber

sealed class KalinPlaylistImportResult {
    data class Success(
        val playlistName: String,
        val songs: List<Song>
    ) : KalinPlaylistImportResult()

    data class Error(val message: String) : KalinPlaylistImportResult()
}

/**
 * Imports public or unlisted YouTube / YouTube Music playlists by link using NewPipeExtractor
 * (no login or OAuth required).
 */
object KalinYouTubePlaylistImporter {
    private const val MAX_IMPORTED_TRACKS = 200
    private val RAW_PLAYLIST_ID_REGEX = Regex("^[A-Za-z0-9_-]{10,}$")
    private val LIST_QUERY_REGEX = Regex("[?&]list=([A-Za-z0-9_-]+)")
    private val PRIVATE_SYSTEM_LISTS = setOf("WL", "LL", "LM", "RDMM")

    private fun ensureNewPipeInitialized() {
        val hasDownloader = runCatching { NewPipe.getDownloader() != null }.getOrDefault(false)
        if (!hasDownloader) {
            val locale = Locale.getDefault()
            val lang = locale.language.ifBlank { "es" }
            val country = locale.country.ifBlank { "US" }
            NewPipe.init(
                YouTubeOkHttpDownloader(),
                Localization(lang, country),
                ContentCountry(country)
            )
        }
    }

    private fun extractPlaylistId(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        LIST_QUERY_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }

        val parsed = runCatching { Uri.parse(trimmed) }.getOrNull()
        parsed?.getQueryParameter("list")?.takeIf { it.isNotBlank() }?.let { return it }

        if (!trimmed.contains(" ") && !trimmed.contains("/") && RAW_PLAYLIST_ID_REGEX.matches(trimmed)) {
            return trimmed
        }
        return null
    }

    suspend fun fetchPlaylist(rawInput: String): KalinPlaylistImportResult = withContext(Dispatchers.IO) {
        val playlistId = extractPlaylistId(rawInput)
            ?: return@withContext KalinPlaylistImportResult.Error(
                "El enlace no contiene una lista válida de YouTube o YouTube Music."
            )

        if (playlistId.uppercase(Locale.US) in PRIVATE_SYSTEM_LISTS) {
            return@withContext KalinPlaylistImportResult.Error(
                "Las listas privadas de tu cuenta (como «Me gusta» o «Ver más tarde») requieren inicio de sesión. Usa una lista pública o no listada."
            )
        }

        val normalizedUrl = "https://www.youtube.com/playlist?list=$playlistId"
        try {
            ensureNewPipeInitialized()
            val youtube = ServiceList.YouTube
            val idFactory = youtube.streamLHFactory
            val info = PlaylistInfo.getInfo(youtube, normalizedUrl)
            val playlistTitle = info.name?.trim()?.takeIf { it.isNotBlank() } ?: "Lista de YouTube"

            val collected = mutableListOf<Song>()
            val seenIds = mutableSetOf<String>()

            fun appendItems(items: List<*>) {
                items.filterIsInstance<StreamInfoItem>().forEach { item ->
                    if (collected.size >= MAX_IMPORTED_TRACKS) return@forEach
                    val videoId = runCatching { idFactory.getId(item.url) }
                        .getOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?: return@forEach
                    val songId = "${YouTubeMusicRepository.ID_PREFIX}$videoId"
                    if (!seenIds.add(songId)) return@forEach

                    val bestThumbnail = item.thumbnails
                        .maxByOrNull { it.width * it.height }
                        ?.url
                        ?.let(YouTubeMusicRepository::upgradeThumbnailUrl)

                    val artistName = item.uploaderName
                        ?.replace(" - Topic", "")
                        ?.trim()
                        ?.takeIf { it.isNotBlank() }
                        ?: "YouTube Music"

                    val durationMs = if (item.duration > 0L) item.duration * 1000L else 0L
                    val syntheticId = -abs(videoId.hashCode().toLong()).coerceAtLeast(1L)

                    collected.add(
                        Song(
                            id = songId,
                            title = item.name.orEmpty().ifBlank { "Sin título" },
                            artist = artistName,
                            artistId = syntheticId,
                            artists = listOf(ArtistRef(id = syntheticId, name = artistName, isPrimary = true)),
                            album = playlistTitle,
                            albumId = syntheticId,
                            albumArtist = artistName,
                            path = item.url.orEmpty(),
                            contentUriString = "${YouTubeMusicRepository.URI_SCHEME}://$videoId",
                            albumArtUriString = bestThumbnail,
                            duration = durationMs,
                            genre = "Streaming",
                            mimeType = "",
                            bitrate = 128,
                            sampleRate = 44100
                        )
                    )
                }
            }

            appendItems(info.relatedItems)

            var nextPage = info.nextPage
            var pageCount = 0
            while (nextPage != null && collected.size < MAX_IMPORTED_TRACKS && pageCount < 4) {
                val more = runCatching {
                    PlaylistInfo.getMoreItems(youtube, normalizedUrl, nextPage)
                }.getOrNull() ?: break
                appendItems(more.items)
                nextPage = more.nextPage
                pageCount++
            }

            if (collected.isEmpty()) {
                return@withContext KalinPlaylistImportResult.Error(
                    "No se encontraron canciones disponibles. Verifica que la lista sea pública o no listada y no esté vacía."
                )
            }

            KalinPlaylistImportResult.Success(
                playlistName = playlistTitle,
                songs = collected
            )
        } catch (e: ContentNotAvailableException) {
            Timber.w(e, "YouTube playlist unavailable: $playlistId")
            KalinPlaylistImportResult.Error(
                "No se pudo acceder a la lista. Asegúrate de que sea pública o no listada (no privada)."
            )
        } catch (e: Exception) {
            Timber.e(e, "Failed importing YouTube playlist: $playlistId")
            val msg = e.message.orEmpty()
            val userMessage = if (msg.contains("private", ignoreCase = true) || msg.contains("does not exist", ignoreCase = true)) {
                "La lista es privada o no existe. Cámbiala a «No listada» o «Pública» en YouTube e inténtalo de nuevo."
            } else {
                "No se pudo importar la lista en este momento. Revisa tu conexión y el enlace."
            }
            KalinPlaylistImportResult.Error(userMessage)
        }
    }
}
