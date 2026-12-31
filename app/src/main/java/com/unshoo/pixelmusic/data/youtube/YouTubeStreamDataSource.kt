package com.unshoo.pixelmusic.data.youtube

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import com.unshoo.pixelmusic.data.stream.CloudStreamSecurity
import timber.log.Timber
import java.io.IOException

/**
 * Direct Media3 [DataSource] for `youtube://{videoId}` URIs.
 *
 * Streams directly from YouTube's HTTPS `googlevideo.com` CDN using [DefaultHttpDataSource]
 * — bypassing any local Ktor HTTP proxy — so there are zero localhost port races, zero R8/ProGuard
 * proxy failures, zero double-buffering overhead, and native HTTP byte-range seeking.
 *
 * On HTTP 403/404/410 or connection failure, automatically tries alternate formats from the same
 * client, then lazily extracts fresh links from the next InnerTube client (`ANDROID_VR` -> `IOS`
 * -> `ANDROID` -> `VISIONOS` -> `NewPipeExtractor`).
 */
@UnstableApi
class YouTubeStreamDataSource(
    private val repository: YouTubeMusicRepository
) : DataSource {

    class Factory(
        private val repository: YouTubeMusicRepository
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource = YouTubeStreamDataSource(repository)
    }

    private val transferListeners = mutableListOf<TransferListener>()
    private var activeDelegate: DefaultHttpDataSource? = null
    private var originalUri: Uri? = null

    private val allowedHosts = setOf(
        "googlevideo.com",
        "youtube.com",
        "youtu.be"
    )

    override fun addTransferListener(transferListener: TransferListener) {
        transferListeners.add(transferListener)
        activeDelegate?.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        originalUri = dataSpec.uri
        val videoId = YouTubeMusicRepository.extractVideoId(dataSpec.uri)
            ?.takeIf { CloudStreamSecurity.validateYouTubeVideoId(it) }
            ?: throw IOException("ID de YouTube inválido: ${dataSpec.uri}")

        val triedUrls = HashSet<String>()
        var lastError: Throwable? = null
        var lastReason: String? = null

        // 1. Fail fast if YouTube recently issued a LOGIN_REQUIRED / IP bot-block
        //    (avoids ExoPlayer's retry blasts across clients on the same blocked mobile IP).
        val nowMs = System.currentTimeMillis()
        val globalBlock = globalBotBlockEntry
        if (globalBlock != null && (nowMs - globalBlock.timestampMs) < GLOBAL_BOT_BLOCK_COOLDOWN_MS) {
            throw IOException(globalBlock.message)
        }
        val recentBlock = recentBotBlocks[videoId]
        if (recentBlock != null && (nowMs - recentBlock.timestampMs) < BOT_BLOCK_BACKOFF_MS) {
            throw IOException(recentBlock.message)
        }

        // 2. Try cached candidates first for instant seeking / re-opening.
        val cached = repository.getCachedStreams(videoId)
        if (cached.isNotEmpty()) {
            val openResult = tryCandidates(videoId, dataSpec, cached, triedUrls)
            if (openResult.openedLength != null) {
                return openResult.openedLength
            }
            lastError = openResult.lastError
            lastReason = openResult.lastReason
            repository.invalidateCachedStreams(videoId)
        }

        // 3. Lazily query each InnerTube client (+ NewPipeExtractor fallback) until one streams.
        val sourceCount = repository.extractionSourceCount
        for (sourceIndex in 0 until sourceCount) {
            if (Thread.currentThread().isInterrupted) {
                throw IOException("Reproducción cancelada")
            }

            val batch = repository.extractFromSourceBlocking(videoId, sourceIndex)
            if (batch.streams.isEmpty()) {
                if (!batch.failureReason.isNullOrBlank()) {
                    lastReason = "${batch.sourceName}: ${batch.failureReason}"
                }
                continue
            }

            val openResult = tryCandidates(videoId, dataSpec, batch.streams, triedUrls)
            if (openResult.openedLength != null) {
                recentBotBlocks.remove(videoId)
                globalBotBlockEntry = null
                return openResult.openedLength
            }
            lastError = openResult.lastError ?: lastError
            lastReason = openResult.lastReason ?: lastReason
        }

        val rawDetail = lastReason?.takeIf { it.isNotBlank() } ?: "No se pudo abrir el audio"
        if (isBotBlockMessage(rawDetail)) {
            val friendlyMessage =
                "YouTube bloqueó temporalmente la IP de tu red móvil. Activa y desactiva el modo avión o cambia a Wi-Fi."
            val entry = BotBlockEntry(friendlyMessage, System.currentTimeMillis())
            recentBotBlocks[videoId] = entry
            globalBotBlockEntry = entry
            Timber.w("YouTubeStreamDataSource bot-blocked for %s: %s", videoId, rawDetail)
            throw IOException(friendlyMessage, lastError)
        }

        Timber.e(lastError, "YouTubeStreamDataSource failed for %s: %s", videoId, rawDetail)
        throw IOException("YouTube ($rawDetail)", lastError)
    }

    private data class AttemptResult(
        val openedLength: Long? = null,
        val lastError: Throwable? = null,
        val lastReason: String? = null
    )

    private fun tryCandidates(
        videoId: String,
        dataSpec: DataSpec,
        candidates: List<YouTubeAudioStream>,
        triedUrls: MutableSet<String>
    ): AttemptResult {
        var lastError: Throwable? = null
        var lastReason: String? = null

        for (candidate in candidates) {
            if (Thread.currentThread().isInterrupted) {
                return AttemptResult(lastError = IOException("Reproducción cancelada"))
            }
            if (!triedUrls.add(candidate.url)) continue

            if (!candidate.mimeType.lowercase().startsWith("audio/")) {
                lastReason = "${candidate.clientName}: formato no es solo audio (${candidate.mimeType})"
                continue
            }

            if (!CloudStreamSecurity.isSafeRemoteStreamUrl(
                    url = candidate.url,
                    allowedHostSuffixes = allowedHosts,
                    allowHttpForAllowedHosts = true
                )
            ) {
                lastReason = "${candidate.clientName}: URL no permitida"
                continue
            }

            val httpDataSource = DefaultHttpDataSource.Factory()
                .setUserAgent(candidate.userAgent)
                .setDefaultRequestProperties(candidate.headersWithoutUserAgent)
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(CONNECT_TIMEOUT_MS)
                .setReadTimeoutMs(READ_TIMEOUT_MS)
                .createDataSource()

            for (listener in transferListeners) {
                httpDataSource.addTransferListener(listener)
            }

            val resolvedSpec = dataSpec.buildUpon()
                .setUri(Uri.parse(candidate.url))
                .build()

            try {
                val length = httpDataSource.open(resolvedSpec)
                activeDelegate = httpDataSource
                repository.rememberWorkingStream(videoId, candidate)
                Timber.d(
                    "YouTubeStreamDataSource: Playing %s (%s %dkbps %s)",
                    videoId,
                    candidate.clientName,
                    candidate.bitrateKbps,
                    candidate.mimeType
                )
                return AttemptResult(openedLength = length)
            } catch (e: HttpDataSource.InvalidResponseCodeException) {
                closeQuietly(httpDataSource)
                // HTTP 416 means EOF / invalid seek range — let ExoPlayer handle it directly.
                if (e.responseCode == 416) {
                    throw e
                }
                lastError = e
                lastReason = "${candidate.clientName}: HTTP ${e.responseCode}"
                Timber.w(
                    "YouTubeStreamDataSource: %s rejected %s with HTTP %d",
                    candidate.clientName,
                    videoId,
                    e.responseCode
                )
            } catch (e: IOException) {
                closeQuietly(httpDataSource)
                lastError = e
                lastReason = "${candidate.clientName}: ${e.message ?: e.javaClass.simpleName}"
                Timber.w(
                    e,
                    "YouTubeStreamDataSource: %s failed opening %s",
                    candidate.clientName,
                    videoId
                )
            }
        }

        return AttemptResult(lastError = lastError, lastReason = lastReason)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val delegate = activeDelegate ?: return C.RESULT_END_OF_INPUT
        return delegate.read(buffer, offset, length)
    }

    override fun getUri(): Uri? = activeDelegate?.uri ?: originalUri

    override fun getResponseHeaders(): Map<String, List<String>> =
        activeDelegate?.responseHeaders ?: emptyMap()

    override fun close() {
        val delegate = activeDelegate
        activeDelegate = null
        originalUri = null
        if (delegate != null) {
            closeQuietly(delegate)
        }
    }

    private fun closeQuietly(dataSource: DataSource) {
        try {
            dataSource.close()
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 5_500
        private const val READ_TIMEOUT_MS = 11_000
        private const val BOT_BLOCK_BACKOFF_MS = 20_000L
        private const val GLOBAL_BOT_BLOCK_COOLDOWN_MS = 15_000L

        private data class BotBlockEntry(
            val message: String,
            val timestampMs: Long
        )

        @Volatile
        private var globalBotBlockEntry: BotBlockEntry? = null
        private val recentBotBlocks = java.util.concurrent.ConcurrentHashMap<String, BotBlockEntry>()

        fun isBotBlockMessage(message: String?): Boolean {
            if (message.isNullOrBlank()) return false
            val lower = message.lowercase()
            return lower.contains("login_required") ||
                lower.contains("not a bot") ||
                lower.contains("temporarily blocked anonymous watch access")
        }

        fun isBotBlockError(throwable: Throwable?): Boolean {
            var current: Throwable? = throwable
            var depth = 0
            while (current != null && depth < 6) {
                if (isBotBlockMessage(current.message)) return true
                current = current.cause
                depth++
            }
            return false
        }
    }
}

/**
 * Lightweight [DataSource] that plays already-downloaded YouTube tracks straight from local disk,
 * sends remaining `youtube://` URIs directly to [YouTubeStreamDataSource], and delegates all other
 * schemes to ExoPlayer's existing resolving/default data source.
 */
@UnstableApi
internal class RoutingMediaDataSource(
    private val youtubeDataSource: DataSource,
    private val defaultDataSource: DataSource,
    private val offlineYouTubeFileResolver: ((String) -> Uri?)? = null
) : DataSource {

    private var activeDelegate: DataSource? = null

    override fun addTransferListener(transferListener: TransferListener) {
        youtubeDataSource.addTransferListener(transferListener)
        defaultDataSource.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val uri = dataSpec.uri
        if (uri.scheme.equals(YouTubeMusicRepository.URI_SCHEME, ignoreCase = true)) {
            val videoId = YouTubeMusicRepository.extractVideoId(uri)
            val localOfflineUri = if (!videoId.isNullOrBlank()) {
                offlineYouTubeFileResolver?.invoke(videoId)
            } else {
                null
            }
            if (localOfflineUri != null) {
                Timber.d("RoutingMediaDataSource: Playing downloaded offline copy for %s", videoId)
                activeDelegate = defaultDataSource
                return defaultDataSource.open(dataSpec.buildUpon().setUri(localOfflineUri).build())
            }
            activeDelegate = youtubeDataSource
            return youtubeDataSource.open(dataSpec)
        }
        activeDelegate = defaultDataSource
        return defaultDataSource.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        activeDelegate?.read(buffer, offset, length) ?: C.RESULT_END_OF_INPUT

    override fun getUri(): Uri? = activeDelegate?.uri

    override fun getResponseHeaders(): Map<String, List<String>> =
        activeDelegate?.responseHeaders ?: emptyMap()

    override fun close() {
        val delegate = activeDelegate
        activeDelegate = null
        delegate?.close()
    }
}
