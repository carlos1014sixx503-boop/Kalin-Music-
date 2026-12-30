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
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabs
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import timber.log.Timber
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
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
) {
    val userAgent: String
        get() = headers.entries.firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }
            ?.value
            ?: YouTubeOkHttpDownloader.DEFAULT_USER_AGENT

    val headersWithoutUserAgent: Map<String, String>
        get() = headers.filterKeys { !it.equals("User-Agent", ignoreCase = true) }
}

/**
 * Outcome of querying a single extraction source (an InnerTube client or NewPipeExtractor).
 */
data class YouTubeExtractionBatch(
    val sourceName: String,
    val streams: List<YouTubeAudioStream>,
    val failureReason: String? = null
)

/**
 * Public YouTube creator channel profile and uploaded playable tracks for featured Home showcases.
 */
data class YouTubeChannelShowcase(
    val name: String,
    val handle: String,
    val channelUrl: String,
    val avatarUrl: String?,
    val subscriberCount: Long,
    val isVerified: Boolean,
    val songs: List<Song>
)

/**
 * Isolated playable video stream metadata for the optional on-demand Video mode.
 * Either carries a single muxed MP4 URL ([audioUrl] == null) or an adaptive video+audio pair.
 */
data class YouTubeVideoStream(
    val videoUrl: String,
    val audioUrl: String? = null,
    val videoHeaders: Map<String, String> = emptyMap(),
    val audioHeaders: Map<String, String> = emptyMap(),
    val height: Int = 0,
    val qualityLabel: String = "",
    val clientName: String = ""
) {
    val isMuxed: Boolean get() = audioUrl.isNullOrBlank()
}

/**
 * Real YouTube & YouTube Music search and audio stream extraction.
 *
 * Search and suggestions use NewPipeExtractor. Audio stream resolution uses direct verified
 * YouTube InnerTube `/youtubei/v1/player` clients (`ANDROID_VR`, `IOS`, `ANDROID`, `VISIONOS`)
 * with NewPipeExtractor as final fallback. Streams are returned directly to ExoPlayer through
 * [YouTubeStreamDataSource] over HTTPS — no local HTTP proxy required.
 */
@Singleton
class YouTubeMusicRepository @Inject constructor(
    private val downloader: YouTubeOkHttpDownloader
) {
    private val initialized = AtomicBoolean(false)

    private data class CachedStreams(
        val streams: List<YouTubeAudioStream>,
        val timestampMs: Long
    ) {
        fun isExpired(): Boolean = System.currentTimeMillis() - timestampMs > STREAM_CACHE_TTL_MS
    }

    private data class CachedList<T>(
        val items: List<T>,
        val timestampMs: Long
    ) {
        fun isExpired(ttlMs: Long): Boolean = System.currentTimeMillis() - timestampMs > ttlMs
    }

    private val streamCache = ConcurrentHashMap<String, CachedStreams>()
    private val searchCache = object : LinkedHashMap<String, CachedList<Song>>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedList<Song>>?): Boolean = size > 40
    }
    private val suggestionCache = object : LinkedHashMap<String, CachedList<String>>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedList<String>>?): Boolean = size > 60
    }
    private val relatedCache = object : LinkedHashMap<String, CachedList<Song>>(24, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedList<Song>>?): Boolean = size > 24
    }
    private data class CachedChannel(
        val showcase: YouTubeChannelShowcase,
        val timestampMs: Long
    ) {
        fun isExpired(ttlMs: Long): Boolean = System.currentTimeMillis() - timestampMs > ttlMs
    }

    private data class CachedVideoStream(
        val stream: YouTubeVideoStream,
        val timestampMs: Long
    ) {
        fun isExpired(): Boolean = System.currentTimeMillis() - timestampMs > STREAM_CACHE_TTL_MS
    }

    private val searchCacheLock = Any()
    private val suggestionCacheLock = Any()
    private val relatedCacheLock = Any()
    private val channelCache = ConcurrentHashMap<String, CachedChannel>()
    private val videoStreamCache = ConcurrentHashMap<String, CachedVideoStream>()
    private val inFlightSearches = ConcurrentHashMap<String, kotlinx.coroutines.CompletableDeferred<List<Song>>>()

    // Clean standalone client with zero app-level interceptors so InnerTube headers stay intact.
    private val innerTubeClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(18, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    @Volatile
    private var cachedVisitorData: String? = null
    @Volatile
    private var visitorDataTimestampMs: Long = 0L

    private data class InnerTubeClientProfile(
        val name: String,
        val clientId: String,
        val clientVersion: String,
        val userAgent: String,
        val deviceMake: String? = null,
        val deviceModel: String? = null,
        val osName: String? = null,
        val osVersion: String? = null,
        val androidSdkVersion: Int? = null,
        val origin: String? = null,
        val referer: String? = null
    )

    // Verified live InnerTube client profiles (2025/2026) that return direct googlevideo.com URLs.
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
            clientVersion = "20.10.4",
            userAgent = USER_AGENT_IOS,
            deviceMake = "Apple",
            deviceModel = "iPhone16,2",
            osName = "iPhone",
            osVersion = "18.3.2.22D82"
        ),
        InnerTubeClientProfile(
            name = "ANDROID",
            clientId = "3",
            clientVersion = "20.10.38",
            userAgent = USER_AGENT_ANDROID,
            osName = "Android",
            osVersion = "14",
            androidSdkVersion = 34
        ),
        InnerTubeClientProfile(
            name = "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
            clientId = "85",
            clientVersion = "2.0",
            userAgent = USER_AGENT_TV,
            origin = "https://www.youtube.com",
            referer = "https://www.youtube.com/tv"
        ),
        InnerTubeClientProfile(
            name = "VISIONOS",
            clientId = "101",
            clientVersion = "0.1",
            userAgent = USER_AGENT_VISIONOS,
            deviceMake = "Apple",
            deviceModel = "RealityDevice14,1",
            osName = "visionOS",
            osVersion = "1.3.21O771"
        )
    )

    /** Total number of extraction sources (InnerTube clients + NewPipeExtractor). */
    val extractionSourceCount: Int
        get() = innerTubeProfiles.size + 1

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
        val query = rawQuery.trim().replace(Regex("\\s+"), " ")
        if (query.isEmpty()) return@withContext emptyList()
        val cacheKey = "${mode.name}|${query.lowercase(Locale.ROOT)}"

        // 1. Return fresh cached search results without hitting YouTube again.
        synchronized(searchCacheLock) {
            val cached = searchCache[cacheKey]
            if (cached != null && !cached.isExpired(SEARCH_CACHE_TTL_MS)) {
                return@withContext cached.items
            }
        }

        // 2. Deduplicate identical concurrent requests so dual callers share one network hit.
        val existingDeferred = inFlightSearches[cacheKey]
        if (existingDeferred != null) {
            return@withContext existingDeferred.await()
        }

        val deferred = kotlinx.coroutines.CompletableDeferred<List<Song>>()
        val raced = inFlightSearches.putIfAbsent(cacheKey, deferred)
        if (raced != null) {
            return@withContext raced.await()
        }

        try {
            ensureInitialized()
            val youtube = ServiceList.YouTube
            val primaryFilter = when (mode) {
                YouTubeSearchMode.SONGS -> YoutubeSearchQueryHandlerFactory.MUSIC_SONGS
                YouTubeSearchMode.VIDEOS -> YoutubeSearchQueryHandlerFactory.VIDEOS
            }

            val primaryResults = runSearch(youtube, query, primaryFilter)
            val resolved = if (primaryResults.isNotEmpty() || mode == YouTubeSearchMode.VIDEOS) {
                primaryResults
            } else {
                // Fallback to general YouTube videos when MUSIC_SONGS shelf yields no items
                runSearch(youtube, query, YoutubeSearchQueryHandlerFactory.VIDEOS)
            }

            if (resolved.isNotEmpty()) {
                synchronized(searchCacheLock) {
                    searchCache[cacheKey] = CachedList(resolved, System.currentTimeMillis())
                }
            }
            deferred.complete(resolved)
            resolved
        } catch (t: Throwable) {
            deferred.completeExceptionally(t)
            throw t
        } finally {
            inFlightSearches.remove(cacheKey, deferred)
        }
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

            val albumLabel = if (filter == YoutubeSearchQueryHandlerFactory.MUSIC_SONGS) {
                "YouTube Music"
            } else {
                "YouTube"
            }

            info.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .mapNotNull { item -> mapStreamItemToSong(item, idFactory, albumLabel) }
                .distinctBy { it.id }
        } catch (e: Exception) {
            Timber.w(e, "YouTube search failed for query='$query' filter='$filter'")
            emptyList()
        }
    }

    private fun mapStreamItemToSong(
        item: StreamInfoItem,
        idFactory: org.schabi.newpipe.extractor.linkhandler.LinkHandlerFactory,
        albumLabel: String
    ): Song? {
        val videoId = runCatching { idFactory.getId(item.url) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: return null

        val bestThumbnail = item.thumbnails
            .maxByOrNull { it.width * it.height }
            ?.url
            ?.let(::upgradeThumbnailUrl)
            ?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
            ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

        val artistName = item.uploaderName
            ?.replace(" - Topic", "")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: "YouTube Music"

        val durationMs = if (item.duration > 0L) item.duration * 1000L else 0L
        val syntheticId = -abs(videoId.hashCode().toLong()).coerceAtLeast(1L)

        return Song(
            id = "$ID_PREFIX$videoId",
            title = item.name.orEmpty().ifBlank { "Sin título" },
            artist = artistName,
            artistId = syntheticId,
            artists = listOf(ArtistRef(id = syntheticId, name = artistName, isPrimary = true)),
            album = albumLabel,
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

    /**
     * Fetches real YouTube Watch-Next related tracks for [videoId] using NewPipeExtractor.
     * Results are cached briefly in memory to avoid redundant network hits during queue refills.
     */
    suspend fun getRelatedSongs(videoId: String): List<Song> = withContext(Dispatchers.IO) {
        val cleanId = videoId.trim()
        if (cleanId.isBlank()) return@withContext emptyList()

        synchronized(relatedCacheLock) {
            val cached = relatedCache[cleanId]
            if (cached != null && !cached.isExpired(SEARCH_CACHE_TTL_MS)) {
                return@withContext cached.items
            }
        }

        return@withContext try {
            ensureInitialized()
            val youtube = ServiceList.YouTube
            val watchUrl = "https://www.youtube.com/watch?v=$cleanId"
            val info = StreamInfo.getInfo(youtube, watchUrl)
            val idFactory = youtube.streamLHFactory

            val related = info.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .mapNotNull { item -> mapStreamItemToSong(item, idFactory, "YouTube Music") }
                .distinctBy { it.id }

            if (related.isNotEmpty()) {
                synchronized(relatedCacheLock) {
                    relatedCache[cleanId] = CachedList(related, System.currentTimeMillis())
                }
            }
            related
        } catch (e: Exception) {
            Timber.w(e, "YouTube related items failed for videoId='$cleanId'")
            emptyList()
        }
    }

    /**
     * Fetches a public YouTube channel showcase (metadata, avatar, and playable uploads) using
     * NewPipeExtractor. Tries candidate `@handle` URLs first and falls back to an exact channel
     * search by [fallbackNameQuery] so lookalike characters (e.g. `l`/`1`/`I`) still resolve.
     */
    suspend fun getChannelShowcase(
        primaryHandle: String,
        candidateHandles: List<String> = listOf(primaryHandle),
        fallbackNameQuery: String,
        maxSongs: Int = 20,
        forceRefresh: Boolean = false
    ): YouTubeChannelShowcase? = withContext(Dispatchers.IO) {
        val cleanPrimary = primaryHandle.trim().let { if (it.startsWith("@")) it else "@$it" }
        val cacheKey = "${cleanPrimary.lowercase(Locale.ROOT)}|${fallbackNameQuery.trim().lowercase(Locale.ROOT)}"

        if (!forceRefresh) {
            val cached = channelCache[cacheKey]
            if (cached != null && !cached.isExpired(CHANNEL_CACHE_TTL_MS)) {
                return@withContext cached.showcase
            }
        }

        try {
            ensureInitialized()
            val youtube = ServiceList.YouTube
            val idFactory = youtube.streamLHFactory

            // 1. Try direct @handle URLs (handles potential l/1/I ambiguity).
            var resolvedInfo: ChannelInfo? = null
            var resolvedHandle = cleanPrimary
            val normalizedHandles = (listOf(cleanPrimary) + candidateHandles)
                .map { h -> h.trim().let { if (it.startsWith("@")) it else "@$it" } }
                .distinct()

            for (handle in normalizedHandles) {
                val url = "https://www.youtube.com/$handle"
                val info = runCatching { ChannelInfo.getInfo(youtube, url) }
                    .onFailure { e ->
                        Timber.d(e, "Channel lookup failed for handle='$handle'")
                    }
                    .getOrNull()
                if (info != null && info.name.isNotBlank()) {
                    resolvedInfo = info
                    resolvedHandle = handle
                    break
                }
            }

            // 2. Fallback: search YouTube channels by display name.
            if (resolvedInfo == null && fallbackNameQuery.isNotBlank()) {
                val targetNorm = normalizeChannelName(fallbackNameQuery)
                val channelItem = runCatching {
                    val handler = youtube.searchQHFactory.fromQuery(
                        fallbackNameQuery.trim(),
                        listOf(YoutubeSearchQueryHandlerFactory.CHANNELS),
                        ""
                    )
                    val searchInfo = SearchInfo.getInfo(youtube, handler)
                    val items = searchInfo.relatedItems.filterIsInstance<ChannelInfoItem>()
                    items.firstOrNull { normalizeChannelName(it.name) == targetNorm }
                        ?: items.firstOrNull { normalizeChannelName(it.name).contains(targetNorm) }
                        ?: items.firstOrNull {
                            val n = normalizeChannelName(it.name)
                            n.contains("distrito") && n.contains("music")
                        }
                }.onFailure { e ->
                    Timber.w(e, "Channel search fallback failed for '$fallbackNameQuery'")
                }.getOrNull()

                if (channelItem != null && !channelItem.url.isNullOrBlank()) {
                    resolvedInfo = runCatching { ChannelInfo.getInfo(youtube, channelItem.url) }
                        .onFailure { e ->
                            Timber.w(e, "ChannelInfo failed for searched url='${channelItem.url}'")
                        }
                        .getOrNull()
                }
            }

            val channelInfo = resolvedInfo ?: return@withContext null
            val displayName = channelInfo.name.ifBlank { fallbackNameQuery.ifBlank { resolvedHandle } }
            val channelUrl = channelInfo.url?.takeIf { it.startsWith("http") }
                ?: "https://www.youtube.com/$resolvedHandle"
            val avatarUrl = channelInfo.avatars
                .maxByOrNull { it.width * it.height }
                ?.url
                ?.let(::upgradeThumbnailUrl)
                ?.takeIf { it.startsWith("https://") || it.startsWith("http://") }

            // 3. Collect playable uploads from Videos and Tracks tabs (with Shorts as last resort).
            val primaryTabs = channelInfo.tabs.filter { tab ->
                val filters = tab.contentFilters.orEmpty()
                filters.contains(ChannelTabs.VIDEOS) || filters.contains(ChannelTabs.TRACKS)
            }
            val tabsToQuery = when {
                primaryTabs.isNotEmpty() -> primaryTabs
                channelInfo.tabs.isNotEmpty() -> channelInfo.tabs.filter { tab ->
                    tab.contentFilters.orEmpty().contains(ChannelTabs.SHORTS)
                }.ifEmpty { channelInfo.tabs.take(1) }
                else -> emptyList()
            }

            val songs = LinkedHashMap<String, Song>()
            for (tab in tabsToQuery) {
                if (songs.size >= maxSongs) break
                val tabItems = runCatching {
                    ChannelTabInfo.getInfo(youtube, tab).relatedItems
                }.onFailure { e ->
                    Timber.w(e, "ChannelTabInfo failed for channel='$displayName' filters=${tab.contentFilters}")
                }.getOrDefault(emptyList())

                for (item in tabItems.filterIsInstance<StreamInfoItem>()) {
                    val mapped = mapStreamItemToSong(item, idFactory, displayName) ?: continue
                    songs.putIfAbsent(mapped.id, mapped)
                    if (songs.size >= maxSongs) break
                }
            }

            // Last-resort check: if Videos/Tracks returned empty, also peek at Shorts tab.
            if (songs.isEmpty()) {
                val shortsTab = channelInfo.tabs.firstOrNull { tab ->
                    tab.contentFilters.orEmpty().contains(ChannelTabs.SHORTS) && tab !in tabsToQuery
                }
                if (shortsTab != null) {
                    val shortItems = runCatching {
                        ChannelTabInfo.getInfo(youtube, shortsTab).relatedItems
                    }.getOrDefault(emptyList())
                    for (item in shortItems.filterIsInstance<StreamInfoItem>()) {
                        val mapped = mapStreamItemToSong(item, idFactory, displayName) ?: continue
                        songs.putIfAbsent(mapped.id, mapped)
                        if (songs.size >= maxSongs) break
                    }
                }
            }

            // Final fallback: search videos matching the channel display name + keep matching uploader.
            if (songs.isEmpty() && displayName.isNotBlank()) {
                val targetNorm = normalizeChannelName(displayName)
                val searchFallback = runSearch(youtube, displayName, YoutubeSearchQueryHandlerFactory.VIDEOS)
                for (candidate in searchFallback) {
                    val uploaderNorm = normalizeChannelName(candidate.artist)
                    if (uploaderNorm == targetNorm || uploaderNorm.contains(targetNorm) || targetNorm.contains(uploaderNorm)) {
                        songs.putIfAbsent(candidate.id, candidate.copy(album = displayName))
                        if (songs.size >= maxSongs) break
                    }
                }
            }

            val showcase = YouTubeChannelShowcase(
                name = displayName,
                handle = resolvedHandle,
                channelUrl = channelUrl,
                avatarUrl = avatarUrl,
                subscriberCount = channelInfo.subscriberCount,
                isVerified = channelInfo.isVerified,
                songs = songs.values.toList()
            )
            channelCache[cacheKey] = CachedChannel(showcase, System.currentTimeMillis())
            showcase
        } catch (e: Exception) {
            Timber.w(e, "Failed to load YouTube channel showcase for '$cleanPrimary'")
            null
        }
    }

    private fun normalizeChannelName(raw: String): String =
        raw.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]"), "")

    /**
     * Fetches lightweight search suggestions directly from YouTube.
     */
    suspend fun getSuggestions(rawQuery: String): List<String> = withContext(Dispatchers.IO) {
        val query = rawQuery.trim().replace(Regex("\\s+"), " ")
        if (query.length < 2) return@withContext emptyList()
        val key = query.lowercase(Locale.ROOT)
        synchronized(suggestionCacheLock) {
            val cached = suggestionCache[key]
            if (cached != null && !cached.isExpired(SUGGESTION_CACHE_TTL_MS)) {
                return@withContext cached.items
            }
        }
        return@withContext try {
            ensureInitialized()
            val list = ServiceList.YouTube.suggestionExtractor.suggestionList(query).take(8)
            if (list.isNotEmpty()) {
                synchronized(suggestionCacheLock) {
                    suggestionCache[key] = CachedList(list, System.currentTimeMillis())
                }
            }
            list
        } catch (e: Exception) {
            Timber.w(e, "YouTube suggestions failed for query='$query'")
            emptyList()
        }
    }

    /** Returns non-expired cached stream candidates for [videoId], if any. */
    fun getCachedStreams(videoId: String): List<YouTubeAudioStream> {
        val cached = streamCache[videoId] ?: return emptyList()
        if (cached.isExpired()) {
            streamCache.remove(videoId)
            return emptyList()
        }
        return cached.streams
    }

    /** Records a verified stream at the front of the cache for instant seeks/reopens. */
    fun rememberWorkingStream(videoId: String, stream: YouTubeAudioStream) {
        val current = getCachedStreams(videoId).filterNot { it.url == stream.url }
        streamCache[videoId] = CachedStreams(
            streams = listOf(stream) + current,
            timestampMs = System.currentTimeMillis()
        )
    }

    /** Removes cached stream URLs for [videoId] so the next attempt re-extracts fresh links. */
    fun invalidateCachedStreams(videoId: String) {
        streamCache.remove(videoId)
    }

    /**
     * Synchronous per-source extraction designed for ExoPlayer's background loader thread.
     * Queries InnerTube clients in order (`0..3`), then NewPipeExtractor (`4`).
     */
    fun extractFromSourceBlocking(videoId: String, sourceIndex: Int): YouTubeExtractionBatch {
        if (videoId.isBlank()) {
            return YouTubeExtractionBatch("INVALID", emptyList(), "ID de video vacío")
        }
        return if (sourceIndex in innerTubeProfiles.indices) {
            fetchInnerTubeStreams(videoId, innerTubeProfiles[sourceIndex])
        } else {
            fetchNewPipeStreams(videoId)
        }
    }

    /**
     * Resolves an ordered, deduplicated list of playable stream candidates for [videoId].
     */
    suspend fun resolveAudioStreamCandidates(videoId: String): List<YouTubeAudioStream> =
        withContext(Dispatchers.IO) {
            if (videoId.isBlank()) return@withContext emptyList()
            val cached = getCachedStreams(videoId)
            if (cached.isNotEmpty()) return@withContext cached

            val collected = LinkedHashMap<String, YouTubeAudioStream>()
            for (idx in 0 until extractionSourceCount) {
                val batch = extractFromSourceBlocking(videoId, idx)
                for (stream in batch.streams) {
                    collected.putIfAbsent(stream.url, stream)
                }
                if (collected.values.any { it.mimeType.startsWith("audio/") }) {
                    break
                }
            }

            val result = collected.values.toList()
            if (result.isNotEmpty()) {
                streamCache[videoId] = CachedStreams(result, System.currentTimeMillis())
            }
            result
        }

    /**
     * Resolves the best playable audio stream URL for the given YouTube videoId.
     */
    suspend fun resolveAudioStream(videoId: String): YouTubeAudioStream? =
        resolveAudioStreamCandidates(videoId).firstOrNull()

    /** Pre-warms the stream cache on a background thread so adjacent track transitions are faster. */
    suspend fun warmUp(videoId: String) {
        if (videoId.isBlank() || getCachedStreams(videoId).isNotEmpty()) return
        runCatching { resolveAudioStreamCandidates(videoId) }
    }

    /**
     * Resolves an on-demand playable video stream for [videoId] without affecting the audio engine.
     * Prefers progressive muxed MP4 for instant mobile startup and zero A/V desync, falling back
     * to adaptive H.264/MP4 (<= 720p) paired with M4A audio via ExoPlayer MergingMediaSource.
     */
    suspend fun resolveVideoStream(videoId: String): YouTubeVideoStream? = withContext(Dispatchers.IO) {
        val cleanId = videoId.trim()
        if (cleanId.isBlank()) return@withContext null

        val cached = videoStreamCache[cleanId]
        if (cached != null && !cached.isExpired()) {
            return@withContext cached.stream
        }

        // 1. Direct verified InnerTube clients (fast, returns direct googlevideo.com URLs).
        for (profile in innerTubeProfiles) {
            val resolved = fetchInnerTubeVideoStream(cleanId, profile)
            if (resolved != null) {
                videoStreamCache[cleanId] = CachedVideoStream(resolved, System.currentTimeMillis())
                return@withContext resolved
            }
        }

        // 2. Final fallback: NewPipeExtractor.
        val fallback = fetchNewPipeVideoStream(cleanId)
        if (fallback != null) {
            videoStreamCache[cleanId] = CachedVideoStream(fallback, System.currentTimeMillis())
        }
        fallback
    }

    private fun fetchInnerTubeVideoStream(
        videoId: String,
        profile: InnerTubeClientProfile
    ): YouTubeVideoStream? {
        return try {
            val locale = Locale.getDefault()
            val hl = locale.language.ifBlank { "es" }
            val gl = locale.country.ifBlank { "US" }
            val visitorData = getOrFetchVisitorData(forceRefresh = false)

            val clientJson = JSONObject().apply {
                put("clientName", profile.name)
                put("clientVersion", profile.clientVersion)
                put("hl", hl)
                put("gl", gl)
                visitorData?.let { put("visitorData", it) }
                profile.deviceMake?.let { put("deviceMake", it) }
                profile.deviceModel?.let { put("deviceModel", it) }
                profile.osName?.let { put("osName", it) }
                profile.osVersion?.let { put("osVersion", it) }
                profile.androidSdkVersion?.let { put("androidSdkVersion", it) }
            }

            val payloadObj = JSONObject().apply {
                put("videoId", videoId)
                put("context", JSONObject().put("client", clientJson))
                put("contentCheckOk", true)
                put("racyCheckOk", true)
            }
            if (profile.name == "TVHTML5_SIMPLY_EMBEDDED_PLAYER") {
                payloadObj.put(
                    "thirdParty",
                    JSONObject().put("embedUrl", "https://www.youtube.com/watch?v=$videoId")
                )
            }

            val requestBuilder = Request.Builder()
                .url(INNERTUBE_PLAYER_URL)
                .header("Content-Type", "application/json")
                .header("User-Agent", profile.userAgent)
                .header("X-YouTube-Client-Name", profile.clientId)
                .header("X-YouTube-Client-Version", profile.clientVersion)
                .header("Accept", "application/json")
                .header("Accept-Encoding", "identity")
                .post(payloadObj.toString().toRequestBody(JSON_MEDIA_TYPE))

            visitorData?.let { requestBuilder.header("X-Goog-Visitor-Id", it) }
            profile.origin?.let { requestBuilder.header("Origin", it) }
            profile.referer?.let { requestBuilder.header("Referer", it) }

            innerTubeClient.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val root = JSONObject(response.body.string())
                val status = root.optJSONObject("playabilityStatus")?.optString("status").orEmpty()
                if (status.isNotEmpty() && !status.equals("OK", ignoreCase = true)) {
                    return@use null
                }
                val streamingData = root.optJSONObject("streamingData") ?: return@use null
                val defaultHeaders = mutableMapOf(
                    "User-Agent" to profile.userAgent,
                    "Accept-Encoding" to "identity"
                ).apply {
                    profile.origin?.let { put("Origin", it) }
                    profile.referer?.let { put("Referer", it) }
                }

                // Prefer progressive muxed MP4 for rock-solid single-stream sync and fast startup.
                val muxedFormats = streamingData.optJSONArray("formats")
                var bestMuxed: YouTubeVideoStream? = null
                if (muxedFormats != null) {
                    for (i in 0 until muxedFormats.length()) {
                        val obj = muxedFormats.optJSONObject(i) ?: continue
                        val url = obj.optString("url")
                        if (!url.startsWith("https://") && !url.startsWith("http://")) continue
                        val mime = obj.optString("mimeType").substringBefore(';').trim().lowercase()
                        if (!mime.startsWith("video/mp4")) continue
                        val height = obj.optInt("height", 0)
                        val label = obj.optString("qualityLabel").ifBlank { if (height > 0) "${height}p" else "MP4" }
                        val candidate = YouTubeVideoStream(
                            videoUrl = url,
                            audioUrl = null,
                            videoHeaders = headersForStreamUrl(url, defaultHeaders),
                            height = height,
                            qualityLabel = label,
                            clientName = profile.name
                        )
                        if (bestMuxed == null || (height in 1..720 && height > bestMuxed.height)) {
                            bestMuxed = candidate
                        }
                    }
                }
                if (bestMuxed != null) return@use bestMuxed

                // Fallback: adaptive H.264 video/mp4 (<= 720p) paired with best audio/mp4.
                val adaptive = streamingData.optJSONArray("adaptiveFormats") ?: return@use null
                var bestVideoUrl: String? = null
                var bestVideoHeight = 0
                var bestVideoLabel = ""
                var bestAudioUrl: String? = null
                var bestAudioBitrate = -1

                for (i in 0 until adaptive.length()) {
                    val obj = adaptive.optJSONObject(i) ?: continue
                    val url = obj.optString("url")
                    if (!url.startsWith("https://") && !url.startsWith("http://")) continue
                    val fullMime = obj.optString("mimeType").lowercase()
                    val baseMime = fullMime.substringBefore(';').trim()

                    if (baseMime == "video/mp4" && fullMime.contains("avc1")) {
                        val height = obj.optInt("height", 0)
                        val preferred = height in 240..720
                        val betterThanCurrent = when {
                            bestVideoUrl == null -> true
                            preferred && bestVideoHeight !in 240..720 -> true
                            preferred && height > bestVideoHeight -> true
                            !preferred && bestVideoHeight !in 240..720 && height < bestVideoHeight -> true
                            else -> false
                        }
                        if (betterThanCurrent) {
                            bestVideoUrl = url
                            bestVideoHeight = height
                            bestVideoLabel = obj.optString("qualityLabel")
                                .ifBlank { if (height > 0) "${height}p" else "HD" }
                        }
                    } else if (baseMime == "audio/mp4") {
                        val bitrate = obj.optInt("averageBitrate", 0).takeIf { it > 0 } ?: obj.optInt("bitrate", 0)
                        if (bitrate > bestAudioBitrate) {
                            bestAudioBitrate = bitrate
                            bestAudioUrl = url
                        }
                    }
                }

                if (bestVideoUrl != null && bestAudioUrl != null) {
                    YouTubeVideoStream(
                        videoUrl = bestVideoUrl,
                        audioUrl = bestAudioUrl,
                        videoHeaders = headersForStreamUrl(bestVideoUrl, defaultHeaders),
                        audioHeaders = headersForStreamUrl(bestAudioUrl, defaultHeaders),
                        height = bestVideoHeight,
                        qualityLabel = bestVideoLabel,
                        clientName = profile.name
                    )
                } else {
                    null
                }
            }
        } catch (e: Exception) {
            Timber.w(e, "InnerTube %s video extraction failed for %s", profile.name, videoId)
            null
        }
    }

    private fun fetchNewPipeVideoStream(videoId: String): YouTubeVideoStream? {
        return try {
            ensureInitialized()
            val watchUrl = "https://www.youtube.com/watch?v=$videoId"
            val info = StreamInfo.getInfo(ServiceList.YouTube, watchUrl)

            // 1. Progressive muxed MP4
            val muxed = info.videoStreams
                .filter { it.isUrl && !it.content.isNullOrBlank() && it.format == MediaFormat.MPEG_4 }
                .sortedByDescending { if (it.height in 1..720) it.height else -it.height }
                .firstOrNull()
            if (muxed != null) {
                val url = muxed.content!!
                return YouTubeVideoStream(
                    videoUrl = url,
                    audioUrl = null,
                    videoHeaders = headersForStreamUrl(url),
                    height = muxed.height,
                    qualityLabel = muxed.getResolution().ifBlank { "${muxed.height}p" },
                    clientName = "NEWPIPE_MUXED"
                )
            }

            // 2. Adaptive MP4 video-only + M4A audio
            val videoOnly = info.videoOnlyStreams
                .filter { it.isUrl && !it.content.isNullOrBlank() && it.format == MediaFormat.MPEG_4 }
                .sortedByDescending { if (it.height in 240..720) it.height else -it.height }
                .firstOrNull()
            val audio = info.audioStreams
                .filter { it.isUrl && !it.content.isNullOrBlank() && it.format == MediaFormat.M4A }
                .maxByOrNull { it.averageBitrate }
            if (videoOnly != null && audio != null) {
                val vUrl = videoOnly.content!!
                val aUrl = audio.content!!
                YouTubeVideoStream(
                    videoUrl = vUrl,
                    audioUrl = aUrl,
                    videoHeaders = headersForStreamUrl(vUrl),
                    audioHeaders = headersForStreamUrl(aUrl),
                    height = videoOnly.height,
                    qualityLabel = videoOnly.getResolution().ifBlank { "${videoOnly.height}p" },
                    clientName = "NEWPIPE_ADAPTIVE"
                )
            } else {
                null
            }
        } catch (e: Exception) {
            Timber.w(e, "NewPipeExtractor video extraction failed for %s", videoId)
            null
        }
    }

    private fun getOrFetchVisitorData(forceRefresh: Boolean = false): String? {
        val now = System.currentTimeMillis()
        val existing = cachedVisitorData
        if (!forceRefresh && !existing.isNullOrBlank() && (now - visitorDataTimestampMs) < VISITOR_DATA_TTL_MS) {
            return existing
        }
        return runCatching {
            val locale = Locale.getDefault()
            val hl = locale.language.ifBlank { "es" }
            val gl = locale.country.ifBlank { "US" }
            val body = JSONObject().put(
                "context",
                JSONObject().put(
                    "client",
                    JSONObject()
                        .put("clientName", "ANDROID")
                        .put("clientVersion", "20.10.38")
                        .put("hl", hl)
                        .put("gl", gl)
                )
            ).toString()
            val req = Request.Builder()
                .url(INNERTUBE_VISITOR_ID_URL)
                .header("Content-Type", "application/json")
                .header("User-Agent", USER_AGENT_ANDROID)
                .header("X-YouTube-Client-Name", "3")
                .header("X-YouTube-Client-Version", "20.10.38")
                .post(body.toRequestBody(JSON_MEDIA_TYPE))
                .build()
            innerTubeClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val json = JSONObject(resp.body.string())
                val vd = json.optJSONObject("responseContext")?.optString("visitorData")
                    ?.takeIf { it.isNotBlank() }
                if (vd != null) {
                    cachedVisitorData = vd
                    visitorDataTimestampMs = System.currentTimeMillis()
                }
                vd
            }
        }.onFailure { e ->
            Timber.w(e, "Failed fetching YouTube visitorData")
        }.getOrNull()
    }

    private fun fetchInnerTubeStreams(
        videoId: String,
        profile: InnerTubeClientProfile,
        allowVisitorRetry: Boolean = true
    ): YouTubeExtractionBatch {
        return try {
            val locale = Locale.getDefault()
            val hl = locale.language.ifBlank { "es" }
            val gl = locale.country.ifBlank { "US" }
            val visitorData = getOrFetchVisitorData(forceRefresh = false)

            val clientJson = JSONObject().apply {
                put("clientName", profile.name)
                put("clientVersion", profile.clientVersion)
                put("hl", hl)
                put("gl", gl)
                visitorData?.let { put("visitorData", it) }
                profile.deviceMake?.let { put("deviceMake", it) }
                profile.deviceModel?.let { put("deviceModel", it) }
                profile.osName?.let { put("osName", it) }
                profile.osVersion?.let { put("osVersion", it) }
                profile.androidSdkVersion?.let { put("androidSdkVersion", it) }
            }

            val payloadObj = JSONObject().apply {
                put("videoId", videoId)
                put("context", JSONObject().put("client", clientJson))
                put("contentCheckOk", true)
                put("racyCheckOk", true)
            }
            if (profile.name == "TVHTML5_SIMPLY_EMBEDDED_PLAYER") {
                payloadObj.put(
                    "thirdParty",
                    JSONObject().put("embedUrl", "https://www.youtube.com/watch?v=$videoId")
                )
            }

            val requestBuilder = Request.Builder()
                .url(INNERTUBE_PLAYER_URL)
                .header("Content-Type", "application/json")
                .header("User-Agent", profile.userAgent)
                .header("X-YouTube-Client-Name", profile.clientId)
                .header("X-YouTube-Client-Version", profile.clientVersion)
                .header("Accept", "application/json")
                .header("Accept-Encoding", "identity")
                .post(payloadObj.toString().toRequestBody(JSON_MEDIA_TYPE))

            visitorData?.let { requestBuilder.header("X-Goog-Visitor-Id", it) }
            profile.origin?.let { requestBuilder.header("Origin", it) }
            profile.referer?.let { requestBuilder.header("Referer", it) }

            innerTubeClient.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    val reason = "HTTP ${response.code}"
                    Timber.w("InnerTube %s returned %s for %s", profile.name, reason, videoId)
                    return YouTubeExtractionBatch(profile.name, emptyList(), reason)
                }

                val root = JSONObject(response.body.string())
                root.optJSONObject("responseContext")?.optString("visitorData")
                    ?.takeIf { it.isNotBlank() }
                    ?.let {
                        cachedVisitorData = it
                        visitorDataTimestampMs = System.currentTimeMillis()
                    }
                val playability = root.optJSONObject("playabilityStatus")
                val status = playability?.optString("status").orEmpty()
                if (status.isNotEmpty() && !status.equals("OK", ignoreCase = true)) {
                    val reasonText = playability?.optString("reason").orEmpty().ifBlank { status }
                    Timber.w("InnerTube %s playability=%s (%s) for %s", profile.name, status, reasonText, videoId)
                    if (allowVisitorRetry &&
                        (status.equals("LOGIN_REQUIRED", ignoreCase = true) ||
                            reasonText.contains("not a bot", ignoreCase = true)) &&
                        (System.currentTimeMillis() - visitorDataTimestampMs) > 10_000L
                    ) {
                        getOrFetchVisitorData(forceRefresh = true)
                        return fetchInnerTubeStreams(videoId, profile, allowVisitorRetry = false)
                    }
                    return YouTubeExtractionBatch(profile.name, emptyList(), reasonText)
                }

                val streamingData = root.optJSONObject("streamingData")
                    ?: return YouTubeExtractionBatch(profile.name, emptyList(), "Sin streamingData")

                val defaultHeaders = mutableMapOf(
                    "User-Agent" to profile.userAgent,
                    "Accept-Encoding" to "identity"
                ).apply {
                    profile.origin?.let { put("Origin", it) }
                    profile.referer?.let { put("Referer", it) }
                }

                val adaptiveAudio = parseFormats(
                    array = streamingData.optJSONArray("adaptiveFormats"),
                    audioOnlyOnly = true,
                    headers = defaultHeaders,
                    clientName = profile.name
                )
                val sortedAudio = sortAudioCandidates(adaptiveAudio)
                if (sortedAudio.isNotEmpty()) {
                    return YouTubeExtractionBatch(profile.name, sortedAudio)
                }

                // Fallback to muxed formats (mp4/webm containing audio track).
                val muxed = parseFormats(
                    array = streamingData.optJSONArray("formats"),
                    audioOnlyOnly = false,
                    headers = defaultHeaders,
                    clientName = profile.name
                ).sortedByDescending { it.bitrateKbps }

                if (muxed.isNotEmpty()) {
                    YouTubeExtractionBatch(profile.name, muxed)
                } else {
                    YouTubeExtractionBatch(profile.name, emptyList(), "Sin enlaces directos")
                }
            }
        } catch (e: Exception) {
            Timber.w(e, "InnerTube %s extraction failed for %s", profile.name, videoId)
            YouTubeExtractionBatch(profile.name, emptyList(), e.message ?: e.javaClass.simpleName)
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

    private fun fetchNewPipeStreams(videoId: String): YouTubeExtractionBatch {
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
                return YouTubeExtractionBatch("NEWPIPE", audioCandidates)
            }

            // Fallback to muxed video streams that carry audio.
            val muxed = info.videoStreams.mapNotNull { stream ->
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

            if (muxed.isNotEmpty()) {
                YouTubeExtractionBatch("NEWPIPE_MUXED", muxed)
            } else {
                YouTubeExtractionBatch("NEWPIPE", emptyList(), "Sin audio disponible")
            }
        } catch (e: Exception) {
            Timber.w(e, "NewPipeExtractor failed to resolve YouTube stream for $videoId")
            YouTubeExtractionBatch("NEWPIPE", emptyList(), e.message ?: e.javaClass.simpleName)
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

        private const val STREAM_CACHE_TTL_MS = 45L * 60L * 1000L
        private const val VISITOR_DATA_TTL_MS = 30L * 60L * 1000L
        private const val SEARCH_CACHE_TTL_MS = 10L * 60L * 1000L
        private const val SUGGESTION_CACHE_TTL_MS = 15L * 60L * 1000L
        private const val CHANNEL_CACHE_TTL_MS = 20L * 60L * 1000L

        private const val INNERTUBE_PLAYER_URL =
            "https://www.youtube.com/youtubei/v1/player?prettyPrint=false"
        private const val INNERTUBE_VISITOR_ID_URL =
            "https://www.youtube.com/youtubei/v1/visitor_id?prettyPrint=false"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        const val USER_AGENT_ANDROID_VR =
            "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
        const val USER_AGENT_IOS =
            "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"
        const val USER_AGENT_ANDROID =
            "com.google.android.youtube/20.10.38 (Linux; U; Android 14; gzip)"
        const val USER_AGENT_VISIONOS =
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Safari/605.1.15"
        const val USER_AGENT_ANDROID_MUSIC =
            "com.google.android.apps.youtube.music/8.10.52 (Linux; U; Android 14; gzip)"
        const val USER_AGENT_TV =
            "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version"

        private val GOOGLE_THUMBNAIL_SIZE_REGEX = Regex("=(?:w\\d+-h\\d+|s\\d+)[^?#&]*")
        private val YTIMG_SQP_REGEX = Regex("\\?sqp=.*$")

        /**
         * Normalizes protocol-relative URLs and upgrades low-resolution YouTube Music thumbnails
         * to crisp mobile-friendly 600x600 HD artwork that loads reliably over LTE.
         */
        fun upgradeThumbnailUrl(rawUrl: String): String {
            var trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) return rawUrl
            if (trimmed.startsWith("//")) {
                trimmed = "https:$trimmed"
            } else if (trimmed.startsWith("http://")) {
                trimmed = "https://" + trimmed.removePrefix("http://")
            }
            val lower = trimmed.lowercase(Locale.ROOT)
            return when {
                lower.contains("googleusercontent.com") || lower.contains("ggpht.com") -> {
                    if (GOOGLE_THUMBNAIL_SIZE_REGEX.containsMatchIn(trimmed)) {
                        trimmed.replace(GOOGLE_THUMBNAIL_SIZE_REGEX, "=w600-h600-l90-rj")
                    } else {
                        trimmed
                    }
                }
                lower.contains("i.ytimg.com/vi/") -> {
                    trimmed.replace(YTIMG_SQP_REGEX, "")
                }
                else -> trimmed
            }
        }

        /**
         * Extracts the exact case-sensitive videoId from `youtube://{videoId}`,
         * handling IDs that contain `_` or `-` safely.
         */
        fun extractVideoId(uri: Uri): String? {
            if (!uri.scheme.equals(URI_SCHEME, ignoreCase = true)) return null
            val candidate = uri.encodedAuthority?.takeIf { it.isNotBlank() }
                ?: uri.host?.takeIf { it.isNotBlank() }
                ?: uri.path?.removePrefix("/")?.takeIf { it.isNotBlank() }
                ?: return null
            return candidate.substringBefore('/').substringBefore('?').takeIf { it.isNotBlank() }
        }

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
                "VISIONOS" -> mapOf(
                    "User-Agent" to USER_AGENT_VISIONOS,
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
