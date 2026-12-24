package com.unshoo.pixelmusic.data.youtube

import android.net.Uri
import com.unshoo.pixelmusic.data.stream.CloudStreamProxy
import com.unshoo.pixelmusic.data.stream.CloudStreamSecurity
import kotlinx.coroutines.CancellationException
import okhttp3.OkHttpClient
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Local HTTP proxy server that resolves `youtube://{videoId}` URIs into live YouTube audio
 * streams via [YouTubeMusicRepository] and proxies seekable byte ranges into ExoPlayer.
 */
@Singleton
class YouTubeStreamProxy @Inject constructor(
    private val repository: YouTubeMusicRepository,
    okHttpClient: OkHttpClient
) : CloudStreamProxy<String>(okHttpClient) {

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

    override fun parseRouteParam(value: String): String? =
        value.takeIf { it.isNotBlank() }

    override fun validateId(id: String): Boolean =
        CloudStreamSecurity.validateYouTubeVideoId(id)

    override fun formatIdForUrl(id: String): String = id

    override fun upstreamHeaders(): Map<String, String> = mapOf(
        "User-Agent" to YouTubeOkHttpDownloader.DEFAULT_USER_AGENT,
        "Origin" to "https://www.youtube.com",
        "Referer" to "https://www.youtube.com/"
    )

    override suspend fun resolveStreamUrl(id: String): String? {
        return try {
            repository.resolveAudioStream(id)?.url
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Timber.w(e, "YouTubeStreamProxy: Failed to resolve stream URL for $id")
            null
        }
    }

    override fun extractIdFromUri(uri: Uri): String? =
        uri.host ?: uri.path?.removePrefix("/")

    fun resolveYouTubeUri(uriString: String): String? = resolveUri(uriString)

    /**
     * Pre-fetches and caches the real `googlevideo.com` URL before ExoPlayer connects.
     */
    suspend fun warmUpStreamUrl(uriString: String) {
        val uri = Uri.parse(uriString)
        if (uri.scheme != YouTubeMusicRepository.URI_SCHEME) return
        val videoId = uri.host ?: uri.path?.removePrefix("/") ?: return
        if (!CloudStreamSecurity.validateYouTubeVideoId(videoId)) return
        try {
            getOrFetchStreamUrl(videoId)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Timber.w(e, "YouTubeStreamProxy warmUpStreamUrl failed for $videoId")
        }
    }
}
