package com.unshoo.pixelmusic.data.youtube

import android.net.Uri
import com.unshoo.pixelmusic.data.stream.CloudStreamProxy
import com.unshoo.pixelmusic.data.stream.CloudStreamSecurity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Local HTTP proxy server that resolves `youtube://{videoId}` URIs into live YouTube audio
 * streams via [YouTubeMusicRepository] and proxies seekable byte ranges into ExoPlayer.
 *
 * Uses a standalone clean OkHttpClient (no global app interceptors), sends client-matched headers
 * per stream URL, probes candidates before serving, and automatically rotates/re-extracts when
 * `googlevideo.com` responds with HTTP 403/404/410.
 */
@Singleton
class YouTubeStreamProxy @Inject constructor(
    private val repository: YouTubeMusicRepository,
    okHttpClient: OkHttpClient
) : CloudStreamProxy<String>(okHttpClient) {

    // Standalone client used both by CloudStreamProxy for upstream streaming and for short probes.
    private val cleanStreamClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    private val probeClient: OkHttpClient by lazy {
        cleanStreamClient.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    private val candidatesByVideoId = ConcurrentHashMap<String, List<YouTubeAudioStream>>()
    private val headersByUrl = ConcurrentHashMap<String, Map<String, String>>()
    private val rejectedUrlsByVideoId = ConcurrentHashMap<String, MutableSet<String>>()

    override val allowedHostSuffixes: Set<String> = setOf(
        "googlevideo.com",
        "youtube.com",
        "youtu.be"
    )

    override val cacheExpirationMs: Long = 2L * 60 * 60 * 1000L

    override val proxyTag = "YouTubeStreamProxy"
    override val routePath = "/youtube/{videoId}"
    override val routeParamName = "videoId"
    override val uriScheme = YouTubeMusicRepository.URI_SCHEME
    override val routePrefix = "/youtube"

    override fun createStreamingClient(baseClient: OkHttpClient): OkHttpClient = cleanStreamClient

    override fun parseRouteParam(value: String): String? =
        value.takeIf { it.isNotBlank() }

    override fun validateId(id: String): Boolean =
        CloudStreamSecurity.validateYouTubeVideoId(id)

    override fun formatIdForUrl(id: String): String = id

    override fun upstreamHeaders(): Map<String, String> = mapOf(
        "Accept-Encoding" to "identity"
    )

    override fun upstreamHeadersForUrl(url: String): Map<String, String> {
        headersByUrl[url]?.let { return it }
        return YouTubeMusicRepository.headersForStreamUrl(url)
    }

    override suspend fun resolveStreamUrl(id: String): String? {
        return try {
            val candidates = repository.resolveAudioStreamCandidates(id)
            if (candidates.isEmpty()) return null

            storeCandidates(id, candidates)
            val rejected = rejectedUrlsByVideoId.computeIfAbsent(id) { ConcurrentHashMap.newKeySet() }

            val probed = selectWorkingCandidate(id, candidates, rejected)
            val chosen = probed ?: candidates.firstOrNull { it.url !in rejected } ?: candidates.first()
            Timber.d(
                "YouTubeStreamProxy: Selected %s (%dkbps %s) for %s (probed=%b)",
                chosen.clientName,
                chosen.bitrateKbps,
                chosen.mimeType,
                id,
                probed != null
            )
            chosen.url
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Timber.w(e, "YouTubeStreamProxy: Failed to resolve stream URL for $id")
            null
        }
    }

    override suspend fun onUpstreamRejected(
        id: String,
        failedUrl: String,
        statusCode: Int
    ): String? {
        Timber.w(
            "YouTubeStreamProxy: Upstream rejected %s with HTTP %d — selecting fallback",
            id,
            statusCode
        )
        val rejected = rejectedUrlsByVideoId.computeIfAbsent(id) { ConcurrentHashMap.newKeySet() }
        rejected.add(failedUrl)

        val cachedCandidates = candidatesByVideoId[id].orEmpty()
        val nextCached = cachedCandidates.firstOrNull { it.url !in rejected }
        if (nextCached != null) {
            headersByUrl[nextCached.url] = nextCached.headers.ifEmpty {
                YouTubeMusicRepository.headersForStreamUrl(nextCached.url)
            }
            cacheStreamUrl(id, nextCached.url)
            return nextCached.url
        }

        // All cached candidates failed; drop cache and re-extract fresh URLs.
        invalidateCachedUrl(id)
        candidatesByVideoId.remove(id)

        return try {
            val freshCandidates = repository.resolveAudioStreamCandidates(id)
            if (freshCandidates.isEmpty()) return null

            storeCandidates(id, freshCandidates)
            val freshMatch = selectWorkingCandidate(id, freshCandidates, rejected)
                ?: freshCandidates.firstOrNull { it.url != failedUrl && it.url !in rejected }
                ?: freshCandidates.firstOrNull { it.url != failedUrl }

            if (freshMatch != null) {
                cacheStreamUrl(id, freshMatch.url)
            }
            freshMatch?.url
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Timber.w(e, "YouTubeStreamProxy: Re-extraction failed for $id")
            null
        }
    }

    private fun storeCandidates(videoId: String, candidates: List<YouTubeAudioStream>) {
        candidatesByVideoId[videoId] = candidates
        for (candidate in candidates) {
            headersByUrl[candidate.url] = candidate.headers.ifEmpty {
                YouTubeMusicRepository.headersForStreamUrl(candidate.url)
            }
        }
    }

    private suspend fun selectWorkingCandidate(
        videoId: String,
        candidates: List<YouTubeAudioStream>,
        rejected: MutableSet<String>
    ): YouTubeAudioStream? = withContext(Dispatchers.IO) {
        val toProbe = candidates.filter { it.url !in rejected }.take(MAX_PROBE_CANDIDATES)
        for (candidate in toProbe) {
            if (probeStream(videoId, candidate)) {
                return@withContext candidate
            }
            rejected.add(candidate.url)
        }
        null
    }

    private fun probeStream(videoId: String, candidate: YouTubeAudioStream): Boolean {
        return try {
            val headers = candidate.headers.ifEmpty {
                YouTubeMusicRepository.headersForStreamUrl(candidate.url)
            }
            val requestBuilder = Request.Builder()
                .url(candidate.url)
                .header("Range", "bytes=0-1")
            headers.forEach { (name, value) ->
                requestBuilder.header(name, value)
            }

            probeClient.newCall(requestBuilder.build()).execute().use { response ->
                val ok = response.code == 200 || response.code == 206
                if (!ok) {
                    Timber.w(
                        "YouTubeStreamProxy: Probe HTTP %d for %s (%s %s)",
                        response.code,
                        videoId,
                        candidate.clientName,
                        candidate.mimeType
                    )
                }
                ok
            }
        } catch (e: Exception) {
            Timber.w(
                e,
                "YouTubeStreamProxy: Probe failed for %s (%s)",
                videoId,
                candidate.clientName
            )
            false
        }
    }

    override fun extractIdFromUri(uri: Uri): String? =
        uri.host ?: uri.path?.removePrefix("/")

    fun resolveYouTubeUri(uriString: String): String? = resolveUri(uriString)

    /**
     * Pre-fetches and caches the verified `googlevideo.com` URL before ExoPlayer connects.
     */
    suspend fun warmUpStreamUrl(uriString: String) {
        val uri = Uri.parse(uriString)
        if (uri.scheme != YouTubeMusicRepository.URI_SCHEME) return
        val videoId = uri.host ?: uri.path?.removePrefix("/") ?: return
        if (!CloudStreamSecurity.validateYouTubeVideoId(videoId)) return
        try {
            // Reset stale rejection memory when a user explicitly starts warming a track again.
            rejectedUrlsByVideoId.remove(videoId)
            getOrFetchStreamUrl(videoId)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Timber.w(e, "YouTubeStreamProxy warmUpStreamUrl failed for $videoId")
        }
    }

    private companion object {
        const val MAX_PROBE_CANDIDATES = 4
    }
}
