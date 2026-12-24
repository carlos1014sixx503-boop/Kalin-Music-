package com.unshoo.pixelmusic.data.youtube

import com.unshoo.pixelmusic.data.model.ArtistRef
import com.unshoo.pixelmusic.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import timber.log.Timber
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/**
 * Filter mode for YouTube search results inside Kalin Music.
 */
enum class YouTubeSearchMode {
    SONGS,
    VIDEOS
}

/**
 * Resolved playable audio stream metadata from YouTube.
 */
data class YouTubeAudioStream(
    val url: String,
    val mimeType: String,
    val bitrateKbps: Int
)

/**
 * Real YouTube & YouTube Music search and audio stream extraction powered by NewPipeExtractor.
 * Requires no Google API key and streams directly through [YouTubeStreamProxy] into ExoPlayer.
 */
@Singleton
class YouTubeMusicRepository @Inject constructor(
    private val downloader: YouTubeOkHttpDownloader
) {
    private val initialized = AtomicBoolean(false)

    private fun ensureInitialized() {
        if (initialized.compareAndSet(false, true)) {
            val locale = Locale.getDefault()
            val lang = locale.language.ifBlank { "es" }
            val country = locale.country.ifBlank { "US" }
            try {
                NewPipe.init(
                    downloader,
                    Localization(lang, country),
                    ContentCountry(country)
                )
            } catch (e: Exception) {
                initialized.set(false)
                Timber.e(e, "Failed to initialize NewPipeExtractor")
                throw e
            }
        }
    }

    /**
     * Searches YouTube Music songs (or YouTube videos). Falls back to general YouTube videos if
     * the MUSIC_SONGS filter returns zero results so the user always gets playable tracks.
     */
    suspend fun search(
        rawQuery: String,
        mode: YouTubeSearchMode = YouTubeSearchMode.SONGS
    ): List<Song> = withContext(Dispatchers.IO) {
        val query = rawQuery.trim()
        if (query.isEmpty()) return@withContext emptyList()

        ensureInitialized()
        val youtube = ServiceList.YouTube
        val primaryFilter = when (mode) {
            YouTubeSearchMode.SONGS -> YoutubeSearchQueryHandlerFactory.MUSIC_SONGS
            YouTubeSearchMode.VIDEOS -> YoutubeSearchQueryHandlerFactory.VIDEOS
        }

        val primaryResults = runSearch(youtube, query, primaryFilter)
        if (primaryResults.isNotEmpty() || mode == YouTubeSearchMode.VIDEOS) {
            return@withContext primaryResults
        }

        // Fallback to general YouTube videos when MUSIC_SONGS shelf yields no items
        runSearch(youtube, query, YoutubeSearchQueryHandlerFactory.VIDEOS)
    }

    private fun runSearch(
        youtube: org.schabi.newpipe.extractor.StreamingService,
        query: String,
        filter: String
    ): List<Song> {
        return try {
            val handler = youtube.searchQHFactory.fromQuery(query, listOf(filter), "")
            val info = SearchInfo.getInfo(youtube, handler)
            val idFactory = youtube.streamLHFactory

            info.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .mapNotNull { item ->
                    val videoId = runCatching { idFactory.getId(item.url) }
                        .getOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?: return@mapNotNull null

                    val bestThumbnail = item.thumbnails
                        .maxByOrNull { it.width * it.height }
                        ?.url

                    val artistName = item.uploaderName
                        ?.replace(" - Topic", "")
                        ?.trim()
                        ?.takeIf { it.isNotBlank() }
                        ?: "YouTube Music"

                    val durationMs = if (item.duration > 0L) item.duration * 1000L else 0L
                    val syntheticId = -abs(videoId.hashCode().toLong()).coerceAtLeast(1L)

                    Song(
                        id = "$ID_PREFIX$videoId",
                        title = item.name.orEmpty().ifBlank { "Sin título" },
                        artist = artistName,
                        artistId = syntheticId,
                        artists = listOf(ArtistRef(id = syntheticId, name = artistName, isPrimary = true)),
                        album = if (filter == YoutubeSearchQueryHandlerFactory.MUSIC_SONGS) {
                            "YouTube Music"
                        } else {
                            "YouTube"
                        },
                        albumId = syntheticId,
                        albumArtist = artistName,
                        path = item.url.orEmpty(),
                        contentUriString = "$URI_SCHEME://$videoId",
                        albumArtUriString = bestThumbnail,
                        duration = durationMs,
                        genre = "Streaming",
                        mimeType = "audio/mp4",
                        bitrate = 128,
                        sampleRate = 44100
                    )
                }
                .distinctBy { it.id }
        } catch (e: Exception) {
            Timber.w(e, "YouTube search failed for query='$query' filter='$filter'")
            emptyList()
        }
    }

    /**
     * Fetches lightweight search suggestions directly from YouTube.
     */
    suspend fun getSuggestions(rawQuery: String): List<String> = withContext(Dispatchers.IO) {
        val query = rawQuery.trim()
        if (query.length < 2) return@withContext emptyList()
        return@withContext try {
            ensureInitialized()
            ServiceList.YouTube.suggestionExtractor.suggestionList(query).take(8)
        } catch (e: Exception) {
            Timber.w(e, "YouTube suggestions failed for query='$query'")
            emptyList()
        }
    }

    /**
     * Resolves the best playable audio-only stream URL for the given YouTube videoId.
     * Prefers M4A/AAC (widest hardware decode support) and WebM/Opus (high efficiency with FFmpeg).
     */
    suspend fun resolveAudioStream(videoId: String): YouTubeAudioStream? = withContext(Dispatchers.IO) {
        if (videoId.isBlank()) return@withContext null
        return@withContext try {
            ensureInitialized()
            val watchUrl = "https://www.youtube.com/watch?v=$videoId"
            val info = StreamInfo.getInfo(ServiceList.YouTube, watchUrl)
            val best: AudioStream = pickBestAudioStream(info.audioStreams) ?: return@withContext null
            val url = best.content?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
                ?: return@withContext null

            val mimeType = when (best.format) {
                MediaFormat.M4A -> "audio/mp4"
                MediaFormat.WEBMA_OPUS -> "audio/webm"
                MediaFormat.WEBMA -> "audio/webm"
                else -> best.format?.mimeType ?: "audio/mp4"
            }

            YouTubeAudioStream(
                url = url,
                mimeType = mimeType,
                bitrateKbps = best.averageBitrate.coerceAtLeast(0)
            )
        } catch (e: Exception) {
            Timber.e(e, "Failed to resolve YouTube audio stream for videoId=$videoId")
            null
        }
    }

    private fun pickBestAudioStream(streams: List<AudioStream>): AudioStream? {
        val directStreams = streams.filter { stream ->
            stream.isUrl && !stream.content.isNullOrBlank()
        }
        if (directStreams.isEmpty()) return null

        val m4a = directStreams
            .filter { it.format == MediaFormat.M4A }
            .maxByOrNull { it.averageBitrate }
        if (m4a != null && m4a.averageBitrate >= 96) {
            return m4a
        }

        val opus = directStreams
            .filter { it.format == MediaFormat.WEBMA_OPUS || it.format == MediaFormat.WEBMA }
            .maxByOrNull { it.averageBitrate }
        return opus ?: m4a ?: directStreams.maxByOrNull { it.averageBitrate }
    }

    companion object {
        const val URI_SCHEME = "youtube"
        const val ID_PREFIX = "yt_"
    }
}
