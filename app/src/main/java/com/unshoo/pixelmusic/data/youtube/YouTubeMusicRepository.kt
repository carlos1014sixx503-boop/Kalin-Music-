package com.unshoo.pixelmusic.data.youtube

import android.net.Uri
import com.unshoo.pixelmusic.data.model.ArtistRef
import com.unshoo.pixelmusic.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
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
import java.util.concurrent.TimeUnit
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
 * Resolved playable audio stream metadata from YouTube, including the exact HTTP headers
 * expected by `googlevideo.com` for the originating InnerTube client.
 */
data class YouTubeAudioStream(
    val url: String,
    val mimeType: String,
    val bitrateKbps: Int,
    val headers: Map<String, String> = emptyMap(),
    val clientName: String = ""
)

/**
 * Real YouTube & YouTube Music search and audio stream extraction.
 *
 * Search and suggestions use NewPipeExtractor. Audio stream resolution uses direct multi-client
 * YouTube InnerTube `/youtubei/v1/player` requests (`ANDROID_VR`, `IOS`, `ANDROID`) with
 * NewPipeExtractor as fallback, returning deduplicated stream candidates along with client-matched
 * headers for [YouTubeStreamProxy].
 */
@Singleton
class YouTubeMusicRepository @Inject constructor(
    private val downloader: YouTubeOkHttpDownloader
) {
    private val initialized = AtomicBoolean(false)

    // Clean standalone client with zero app-level interceptors so InnerTube headers stay intact.
    private val innerTubeClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    private data class InnerTubeClientProfile(
        val name: String,
        val clientId: String,
        val clientVersion: String,
        val userAgent: String,
        val deviceMake: String? = null,
        val deviceModel: String? = null,
        val osName: String? = null,
        val osVersion: String? = null,
        val androidSdkVersion: Int? = null
    )

    private val innerTubeProfiles = listOf(
        InnerTubeClientProfile(
            name = "ANDROID_VR",
            clientId = "28",
            clientVersion = "1.60.19",
            userAgent = USER_AGENT_ANDROID_VR,
            deviceMake = "Oculus",
            deviceModel = "Quest 3",
            osName = "Android",
            osVersion = "12L",
            androidSdkVersion = 32
        ),
        InnerTubeClientProfile(
            name = "IOS",
            clientId = "5",
            clientVersion = "19.45.4",
            userAgent = USER_AGENT_IOS,
            deviceMake = "Apple",
            deviceModel = "iPhone16,2",
            osName = "iPhone",
            osVersion = "18.1.0.22B83"
        ),
        InnerTubeClientProfile(
            name = "ANDROID",
            clientId = "3",
            clientVersion = "19.44.38",
            userAgent = USER_AGENT_ANDROID,
            osName = "Android",
            osVersion = "14",
            androidSdkVersion = 34
        )
    )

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
                        // Leave mimeType blank so MediaItemBuilder.playbackMimeType returns null
                        // and ExoPlayer auto-sniffs M4A/AAC vs WebM/Opus accurately.
                        mimeType = "",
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
     * Resolves an ordered, deduplicated list of playable stream candidates for [videoId].
     * Tries direct InnerTube clients (`ANDROID_VR`, `IOS`, `ANDROID`) first, then falls back to
     * NewPipeExtractor (both audio-only and muxed streams).
     */
    suspend fun resolveAudioStreamCandidates(videoId: String): List<YouTubeAudioStream> =
        withContext(Dispatchers.IO) {
            if (videoId.isBlank()) return@withContext emptyList()

            val collected = LinkedHashMap<String, YouTubeAudioStream>()

            for (profile in innerTubeProfiles) {
                val streams = fetchInnerTubeStreams(videoId, profile)
                for (stream in streams) {
                    collected.putIfAbsent(stream.url, stream)
                }
                if (streams.isNotEmpty()) {
                    // Keep collecting only if we don't yet have an audio-only candidate.
                    val hasAudioOnly = streams.any { it.mimeType.startsWith("audio/") }
                    if (hasAudioOnly && collected.size >= 2) {
                        break
                    }
                }
            }

            // Always try NewPipeExtractor if direct InnerTube yielded fewer than 2 candidates
            // (for example, age-restricted/ciphered tracks or changed InnerTube client versions).
            if (collected.size < 2) {
                val newPipeStreams = fetchNewPipeStreams(videoId)
                for (stream in newPipeStreams) {
                    collected.putIfAbsent(stream.url, stream)
                }
            }

            val result = collected.values.toList()
            if (result.isEmpty()) {
                Timber.w("YouTubeMusicRepository: No playable stream candidates found for $videoId")
            } else {
                Timber.d(
                    "YouTubeMusicRepository: Resolved %d stream candidates for %s (first=%s %dkbps %s)",
                    result.size,
                    videoId,
                    result.first().clientName,
                    result.first().bitrateKbps,
                    result.first().mimeType
                )
            }
            result
        }

    /**
     * Resolves the best playable audio stream URL for the given YouTube videoId.
     */
    suspend fun resolveAudioStream(videoId: String): YouTubeAudioStream? =
        resolveAudioStreamCandidates(videoId).firstOrNull()

    private fun fetchInnerTubeStreams(
        videoId: String,
        profile: InnerTubeClientProfile
    ): List<YouTubeAudioStream> {
        return try {
            val locale = Locale.getDefault()
            val hl = locale.language.ifBlank { "en" }
            val gl = locale.country.ifBlank { "US" }

            val clientJson = JSONObject().apply {
                put("clientName", profile.name)
                put("clientVersion", profile.clientVersion)
                put("hl", hl)
                put("gl", gl)
                profile.deviceMake?.let { put("deviceMake", it) }
                profile.deviceModel?.let { put("deviceModel", it) }
                profile.osName?.let { put("osName", it) }
                profile.osVersion?.let { put("osVersion", it) }
                profile.androidSdkVersion?.let { put("androidSdkVersion", it) }
            }

            val payload = JSONObject().apply {
                put("videoId", videoId)
                put("context", JSONObject().put("client", clientJson))
                put("contentCheckOk", true)
                put("racyCheckOk", true)
            }.toString()

            val request = Request.Builder()
                .url(INNERTUBE_PLAYER_URL)
                .header("Content-Type", "application/json")
                .header("User-Agent", profile.userAgent)
                .header("X-YouTube-Client-Name", profile.clientId)
                .header("X-YouTube-Client-Version", profile.clientVersion)
                .header("Accept", "application/json")
                .header("Accept-Encoding", "identity")
                .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                .build()

            innerTubeClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Timber.w(
                        "InnerTube %s returned HTTP %d for %s",
                        profile.name,
                        response.code,
                        videoId
                    )
                    return emptyList()
                }

                val root = JSONObject(response.body.string())
                val playability = root.optJSONObject("playabilityStatus")
                val status = playability?.optString("status").orEmpty()
                if (status.isNotEmpty() && !status.equals("OK", ignoreCase = true)) {
                    Timber.w(
                        "InnerTube %s playability=%s reason=%s for %s",
                        profile.name,
                        status,
                        playability?.optString("reason").orEmpty(),
                        videoId
                    )
                    return emptyList()
                }

                val streamingData = root.optJSONObject("streamingData") ?: return emptyList()
                val headers = mapOf(
                    "User-Agent" to profile.userAgent,
                    "Accept-Encoding" to "identity"
                )

                val adaptiveAudio = parseFormats(
                    array = streamingData.optJSONArray("adaptiveFormats"),
                    audioOnlyOnly = true,
                    headers = headers,
                    clientName = profile.name
                )
                val sortedAudio = sortAudioCandidates(adaptiveAudio)
                if (sortedAudio.isNotEmpty()) {
                    return sortedAudio
                }

                // Fallback to muxed formats (mp4/webm containing audio track).
                val muxed = parseFormats(
                    array = streamingData.optJSONArray("formats"),
                    audioOnlyOnly = false,
                    headers = headers,
                    clientName = profile.name
                )
                muxed.sortedByDescending { it.bitrateKbps }
            }
        } catch (e: Exception) {
            Timber.w(e, "InnerTube %s extraction failed for %s", profile.name, videoId)
            emptyList()
        }
    }

    private fun parseFormats(
        array: JSONArray?,
        audioOnlyOnly: Boolean,
        headers: Map<String, String>,
        clientName: String
    ): List<YouTubeAudioStream> {
        if (array == null || array.length() == 0) return emptyList()
        val results = mutableListOf<YouTubeAudioStream>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val directUrl = item.optString("url")
            if (!directUrl.startsWith("https://") && !directUrl.startsWith("http://")) {
                continue
            }

            val rawMime = item.optString("mimeType").substringBefore(';').trim().lowercase()
            if (audioOnlyOnly && !rawMime.startsWith("audio/")) continue
            if (!audioOnlyOnly && !rawMime.startsWith("audio/") && !rawMime.startsWith("video/")) {
                continue
            }

            val bitrateBps = item.optInt("averageBitrate", 0)
                .takeIf { it > 0 }
                ?: item.optInt("bitrate", 0)

            val resolvedHeaders = headersForStreamUrl(directUrl, fallbackHeaders = headers)

            results.add(
                YouTubeAudioStream(
                    url = directUrl,
                    mimeType = rawMime.ifBlank { "audio/mp4" },
                    bitrateKbps = (bitrateBps / 1000).coerceAtLeast(0),
                    headers = resolvedHeaders,
                    clientName = clientName
                )
            )
        }
        return results
    }

    private fun fetchNewPipeStreams(videoId: String): List<YouTubeAudioStream> {
        return try {
            ensureInitialized()
            val watchUrl = "https://www.youtube.com/watch?v=$videoId"
            val info = StreamInfo.getInfo(ServiceList.YouTube, watchUrl)

            val audioCandidates = sortNewPipeAudioStreams(info.audioStreams).mapNotNull { stream ->
                val url = stream.content?.takeIf {
                    stream.isUrl && (it.startsWith("https://") || it.startsWith("http://"))
                } ?: return@mapNotNull null

                val mimeType = when (stream.format) {
                    MediaFormat.M4A -> "audio/mp4"
                    MediaFormat.WEBMA_OPUS, MediaFormat.WEBMA -> "audio/webm"
                    else -> stream.format?.mimeType ?: "audio/mp4"
                }

                YouTubeAudioStream(
                    url = url,
                    mimeType = mimeType,
                    bitrateKbps = stream.averageBitrate.coerceAtLeast(0),
                    headers = headersForStreamUrl(url),
                    clientName = "NEWPIPE_${detectClientParam(url) ?: "DEFAULT"}"
                )
            }

            if (audioCandidates.isNotEmpty()) {
                return audioCandidates
            }

            // Fallback to muxed video streams that carry audio.
            info.videoStreams.mapNotNull { stream ->
                val url = stream.content?.takeIf {
                    stream.isUrl && (it.startsWith("https://") || it.startsWith("http://"))
                } ?: return@mapNotNull null
                YouTubeAudioStream(
                    url = url,
                    mimeType = stream.format?.mimeType ?: "video/mp4",
                    bitrateKbps = stream.height.coerceAtLeast(0),
                    headers = headersForStreamUrl(url),
                    clientName = "NEWPIPE_MUXED_${detectClientParam(url) ?: "DEFAULT"}"
                )
            }.sortedBy { it.bitrateKbps }
        } catch (e: Exception) {
            Timber.w(e, "NewPipeExtractor failed to resolve YouTube stream for $videoId")
            emptyList()
        }
    }

    private fun sortAudioCandidates(streams: List<YouTubeAudioStream>): List<YouTubeAudioStream> {
        if (streams.isEmpty()) return emptyList()
        val m4a = streams.filter { it.mimeType == "audio/mp4" }.sortedByDescending { it.bitrateKbps }
        val webm = streams.filter { it.mimeType == "audio/webm" }.sortedByDescending { it.bitrateKbps }
        val other = streams
            .filter { it.mimeType != "audio/mp4" && it.mimeType != "audio/webm" }
            .sortedByDescending { it.bitrateKbps }

        // Prefer M4A/AAC >= 96kbps first (widest hardware decoder compatibility), then WebM/Opus.
        val preferredM4a = m4a.filter { it.bitrateKbps >= 96 }
        val lowerM4a = m4a.filter { it.bitrateKbps < 96 }
        return preferredM4a + webm + lowerM4a + other
    }

    private fun sortNewPipeAudioStreams(streams: List<AudioStream>): List<AudioStream> {
        val direct = streams.filter { it.isUrl && !it.content.isNullOrBlank() }
        if (direct.isEmpty()) return emptyList()

        val m4aHigh = direct
            .filter { it.format == MediaFormat.M4A && it.averageBitrate >= 96 }
            .sortedByDescending { it.averageBitrate }
        val webm = direct
            .filter { it.format == MediaFormat.WEBMA_OPUS || it.format == MediaFormat.WEBMA }
            .sortedByDescending { it.averageBitrate }
        val m4aLow = direct
            .filter { it.format == MediaFormat.M4A && it.averageBitrate < 96 }
            .sortedByDescending { it.averageBitrate }
        val other = direct
            .filter {
                it.format != MediaFormat.M4A &&
                    it.format != MediaFormat.WEBMA_OPUS &&
                    it.format != MediaFormat.WEBMA
            }
            .sortedByDescending { it.averageBitrate }

        return m4aHigh + webm + m4aLow + other
    }

    companion object {
        const val URI_SCHEME = "youtube"
        const val ID_PREFIX = "yt_"

        private const val INNERTUBE_PLAYER_URL =
            "https://www.youtube.com/youtubei/v1/player?prettyPrint=false"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        const val USER_AGENT_ANDROID_VR =
            "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
        const val USER_AGENT_IOS =
            "com.google.ios.youtube/19.45.4 (iPhone16,2; U; CPU iOS 18_1_0 like Mac OS X;)"
        const val USER_AGENT_ANDROID =
            "com.google.android.youtube/19.44.38 (Linux; U; Android 14; gzip)"
        const val USER_AGENT_ANDROID_MUSIC =
            "com.google.android.apps.youtube.music/7.27.52 (Linux; U; Android 14; gzip)"
        const val USER_AGENT_TV =
            "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version"

        fun detectClientParam(url: String): String? =
            runCatching { Uri.parse(url).getQueryParameter("c")?.uppercase(Locale.ROOT) }.getOrNull()

        /**
         * Derives client-matched HTTP headers for a `googlevideo.com` URL.
         * Non-web InnerTube clients reject requests carrying mismatched `Origin`/`Referer`.
         */
        fun headersForStreamUrl(
            url: String,
            fallbackHeaders: Map<String, String> = emptyMap()
        ): Map<String, String> {
            val client = detectClientParam(url)
            val derived = when (client) {
                "ANDROID_VR" -> mapOf(
                    "User-Agent" to USER_AGENT_ANDROID_VR,
                    "Accept-Encoding" to "identity"
                )
                "IOS" -> mapOf(
                    "User-Agent" to USER_AGENT_IOS,
                    "Accept-Encoding" to "identity"
                )
                "ANDROID" -> mapOf(
                    "User-Agent" to USER_AGENT_ANDROID,
                    "Accept-Encoding" to "identity"
                )
                "ANDROID_MUSIC" -> mapOf(
                    "User-Agent" to USER_AGENT_ANDROID_MUSIC,
                    "Accept-Encoding" to "identity"
                )
                "WEB_REMIX" -> mapOf(
                    "User-Agent" to YouTubeOkHttpDownloader.DEFAULT_USER_AGENT,
                    "Origin" to "https://music.youtube.com",
                    "Referer" to "https://music.youtube.com/",
                    "Accept-Encoding" to "identity"
                )
                "WEB", "MWEB", "WEB_EMBEDDED_PLAYER" -> mapOf(
                    "User-Agent" to YouTubeOkHttpDownloader.DEFAULT_USER_AGENT,
                    "Origin" to "https://www.youtube.com",
                    "Referer" to "https://www.youtube.com/",
                    "Accept-Encoding" to "identity"
                )
                "TVHTML5", "TVHTML5_SIMPLY_EMBEDDED_PLAYER" -> mapOf(
                    "User-Agent" to USER_AGENT_TV,
                    "Origin" to "https://www.youtube.com",
                    "Referer" to "https://www.youtube.com/tv",
                    "Accept-Encoding" to "identity"
                )
                else -> emptyMap()
            }

            return when {
                derived.isNotEmpty() -> derived
                fallbackHeaders.isNotEmpty() -> fallbackHeaders + ("Accept-Encoding" to "identity")
                else -> mapOf(
                    "User-Agent" to YouTubeOkHttpDownloader.DEFAULT_USER_AGENT,
                    "Accept-Encoding" to "identity"
                )
            }
        }
    }
}
