package com.unshoo.pixelmusic.presentation.viewmodel

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.annotation.ExperimentalCoilApi
import coil.imageLoader
import com.unshoo.pixelmusic.data.model.Song
import com.unshoo.pixelmusic.data.offline.CloudOfflineRepository
import com.unshoo.pixelmusic.data.offline.OfflineDownloadStatus
import com.unshoo.pixelmusic.data.repository.MusicRepository
import com.unshoo.pixelmusic.data.youtube.YouTubeMusicRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber

sealed interface KalinDownloadUiState {
    data object Idle : KalinDownloadUiState
    data object LocalDevice : KalinDownloadUiState
    data class Downloading(val progress: Float?) : KalinDownloadUiState
    data class Downloaded(val sizeBytes: Long, val localFilePath: String? = null) : KalinDownloadUiState
    data class Failed(val message: String) : KalinDownloadUiState
}

@HiltViewModel
class KalinPlayerOptionsViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val youTubeMusicRepository: YouTubeMusicRepository,
    private val cloudOfflineRepository: CloudOfflineRepository,
    private val musicRepository: MusicRepository
) : ViewModel() {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _dislikedSongIds = MutableStateFlow(loadDislikedIds())
    val dislikedSongIds: StateFlow<Set<String>> = _dislikedSongIds.asStateFlow()

    private val _downloadStates = MutableStateFlow<Map<String, KalinDownloadUiState>>(emptyMap())
    val downloadStates: StateFlow<Map<String, KalinDownloadUiState>> = _downloadStates.asStateFlow()

    private val _isLoadingRadio = MutableStateFlow(false)
    val isLoadingRadio: StateFlow<Boolean> = _isLoadingRadio.asStateFlow()

    private val _isLoadingRelated = MutableStateFlow(false)
    val isLoadingRelated: StateFlow<Boolean> = _isLoadingRelated.asStateFlow()

    private val _relatedSongs = MutableStateFlow<List<Song>>(emptyList())
    val relatedSongs: StateFlow<List<Song>> = _relatedSongs.asStateFlow()

    private val _relatedError = MutableStateFlow<String?>(null)
    val relatedError: StateFlow<String?> = _relatedError.asStateFlow()

    private val activeDownloads = mutableMapOf<String, Job>()

    fun isDisliked(songId: String): Boolean = songId in _dislikedSongIds.value

    fun toggleDislike(song: Song): Boolean {
        val current = _dislikedSongIds.value.toMutableSet()
        val nowDisliked = if (current.contains(song.id)) {
            current.remove(song.id)
            false
        } else {
            current.add(song.id)
            true
        }
        prefs.edit().putStringSet(KEY_DISLIKED_IDS, current).apply()
        _dislikedSongIds.value = current
        return nowDisliked
    }

    fun isYouTubeSong(song: Song): Boolean = extractYouTubeVideoId(song) != null

    fun extractYouTubeVideoId(song: Song): String? {
        val uri = runCatching { Uri.parse(song.contentUriString) }.getOrNull()
        val fromUri = uri?.let { YouTubeMusicRepository.extractVideoId(it) }
        if (!fromUri.isNullOrBlank()) return fromUri
        return if (song.id.startsWith("yt_")) song.id.removePrefix("yt_").takeIf { it.isNotBlank() } else null
    }

    suspend fun resolveYouTubeVideoStream(videoId: String): com.unshoo.pixelmusic.data.youtube.YouTubeVideoStream? =
        youTubeMusicRepository.resolveVideoStream(videoId)

    fun refreshDownloadState(song: Song) {
        val songId = song.id
        if (activeDownloads[songId]?.isActive == true) return

        val videoId = extractYouTubeVideoId(song)
        if (videoId != null) {
            val existingFile = findYouTubeDownloadFile(videoId)
            updateDownloadState(
                songId,
                if (existingFile != null && existingFile.length() > 0L) {
                    KalinDownloadUiState.Downloaded(existingFile.length(), existingFile.absolutePath)
                } else {
                    KalinDownloadUiState.Idle
                }
            )
            return
        }

        if (CloudOfflineRepository.isCloudSong(song)) {
            viewModelScope.launch {
                val download = cloudOfflineRepository.observe(song).firstOrNull()
                val state = when (download?.status) {
                    OfflineDownloadStatus.QUEUED -> KalinDownloadUiState.Downloading(null)
                    OfflineDownloadStatus.DOWNLOADING -> KalinDownloadUiState.Downloading(download.progress)
                    OfflineDownloadStatus.COMPLETE -> KalinDownloadUiState.Downloaded(
                        sizeBytes = download.bytesDownloaded,
                        localFilePath = download.localPath
                    )
                    OfflineDownloadStatus.FAILED -> KalinDownloadUiState.Failed(
                        download.errorMessage ?: "Error al descargar"
                    )
                    null -> KalinDownloadUiState.Idle
                }
                updateDownloadState(songId, state)
            }
            return
        }

        updateDownloadState(songId, KalinDownloadUiState.LocalDevice)
    }

    fun downloadSong(song: Song) {
        val currentState = _downloadStates.value[song.id]
        if (currentState is KalinDownloadUiState.Downloading) return
        if (currentState is KalinDownloadUiState.LocalDevice) {
            showToast("Esta canción ya está guardada en tu dispositivo")
            return
        }
        if (currentState is KalinDownloadUiState.Downloaded) {
            showToast("Esta canción ya está descargada (${formatBytes(currentState.sizeBytes)})")
            return
        }

        if (CloudOfflineRepository.isCloudSong(song)) {
            viewModelScope.launch {
                updateDownloadState(song.id, KalinDownloadUiState.Downloading(null))
                runCatching { cloudOfflineRepository.enqueue(song) }
                    .onSuccess {
                        showToast("Descarga en cola para «${song.title}»")
                        refreshDownloadState(song)
                    }
                    .onFailure { e ->
                        Timber.e(e, "Failed to enqueue cloud download")
                        updateDownloadState(song.id, KalinDownloadUiState.Failed(e.message ?: "Error"))
                        showToast("No se pudo iniciar la descarga")
                    }
            }
            return
        }

        val videoId = extractYouTubeVideoId(song)
        if (videoId == null) {
            showToast("Esta canción ya está en tu dispositivo")
            updateDownloadState(song.id, KalinDownloadUiState.LocalDevice)
            return
        }

        val job = viewModelScope.launch {
            updateDownloadState(song.id, KalinDownloadUiState.Downloading(null))
            showToast("Descargando «${song.title}»…")
            try {
                val downloadedFile = downloadYouTubeAudio(song, videoId)
                updateDownloadState(
                    song.id,
                    KalinDownloadUiState.Downloaded(
                        sizeBytes = downloadedFile.length(),
                        localFilePath = downloadedFile.absolutePath
                    )
                )
                showToast("Descargada (${formatBytes(downloadedFile.length())})")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "YouTube download failed for videoId=$videoId")
                val msg = e.localizedMessage?.takeIf { it.isNotBlank() } ?: "Error de red o acceso"
                updateDownloadState(song.id, KalinDownloadUiState.Failed(msg))
                showToast("No se pudo descargar: $msg")
            } finally {
                activeDownloads.remove(song.id)
            }
        }
        activeDownloads[song.id] = job
    }

    private suspend fun downloadYouTubeAudio(song: Song, videoId: String): File = withContext(Dispatchers.IO) {
        val stream = youTubeMusicRepository.resolveAudioStream(videoId)
            ?: throw IllegalStateException("No se encontró flujo de audio disponible")

        val ext = when {
            stream.mimeType.contains("mp4", ignoreCase = true) || stream.mimeType.contains("m4a", ignoreCase = true) -> "m4a"
            stream.mimeType.contains("webm", ignoreCase = true) -> "webm"
            stream.mimeType.contains("opus", ignoreCase = true) -> "opus"
            stream.mimeType.contains("mpeg", ignoreCase = true) -> "mp3"
            else -> "m4a"
        }

        val dir = youTubeDownloadsDir(context)
        val tempFile = File(dir, "$videoId.part")
        val targetFile = File(dir, "$videoId.$ext")
        if (tempFile.exists()) tempFile.delete()

        val headers = YouTubeMusicRepository.headersForStreamUrl(stream.url, stream.headers)
        try {
            // 1. Discover content length without downloading the full body (clen query param first, then 1-byte range probe)
            val totalBytes = extractContentLengthFromUrl(stream.url) ?: probeTotalBytes(stream.url, headers)

            val downloadedBytes = if (totalBytes != null && totalBytes > DOWNLOAD_CHUNK_BYTES) {
                runCatching {
                    downloadParallelRangeChunks(
                        songId = song.id,
                        url = stream.url,
                        headers = headers,
                        totalBytes = totalBytes,
                        tempFile = tempFile
                    )
                }.getOrElse { rangeError ->
                    Timber.w(rangeError, "Parallel range download failed for %s; falling back to single fast stream", videoId)
                    if (tempFile.exists()) tempFile.delete()
                    downloadSingleStreamFast(
                        songId = song.id,
                        url = stream.url,
                        headers = headers,
                        tempFile = tempFile,
                        totalBytesHint = totalBytes
                    )
                }
            } else {
                downloadSingleStreamFast(
                    songId = song.id,
                    url = stream.url,
                    headers = headers,
                    tempFile = tempFile,
                    totalBytesHint = totalBytes ?: -1L
                )
            }

            if (downloadedBytes <= 0L) {
                tempFile.delete()
                throw IllegalStateException("El archivo descargado está vacío")
            }
            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            com.unshoo.pixelmusic.data.kalin.KalinCollectionStore.saveDownloadMetadata(
                context = context,
                videoId = videoId,
                song = song,
                audioFile = targetFile,
                mimeType = stream.mimeType
            )
            targetFile
        } catch (e: Exception) {
            tempFile.delete()
            throw e
        }
    }

    private fun extractContentLengthFromUrl(url: String): Long? {
        return runCatching {
            Uri.parse(url).getQueryParameter("clen")?.toLongOrNull()?.takeIf { it > 0L }
        }.getOrNull()
    }

    private fun probeTotalBytes(url: String, headers: Map<String, String>): Long? {
        return runCatching {
            val requestBuilder = Request.Builder().url(url).header("Range", "bytes=0-0")
            headers.forEach { (key, value) ->
                if (!key.equals("Range", ignoreCase = true)) {
                    requestBuilder.header(key, value)
                }
            }
            fastDownloadClient.newCall(requestBuilder.build()).execute().use { response ->
                if (response.code == 206) {
                    val contentRange = response.header("Content-Range")
                    contentRange?.substringAfter('/')?.trim()?.toLongOrNull()?.takeIf { it > 0L }
                } else if (response.isSuccessful) {
                    response.header("Content-Length")?.toLongOrNull()?.takeIf { it > 0L }
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    /**
     * Downloads YouTube audio using parallel byte-range chunks (`~1 MB` each, 4 in flight) to
     * bypass googlevideo.com's aggressive single-stream full-GET bitrate throttling.
     */
    private suspend fun downloadParallelRangeChunks(
        songId: String,
        url: String,
        headers: Map<String, String>,
        totalBytes: Long,
        tempFile: File
    ): Long = coroutineScope {
        val ranges = mutableListOf<LongRange>()
        var offset = 0L
        while (offset < totalBytes) {
            val end = (offset + DOWNLOAD_CHUNK_BYTES - 1L).coerceAtMost(totalBytes - 1L)
            ranges += offset..end
            offset = end + 1L
        }

        // Pre-allocate destination file so concurrent chunk writers never contend on file growth
        RandomAccessFile(tempFile, "rw").use { raf ->
            raf.setLength(totalBytes)
        }

        val writeLock = Any()
        val totalWritten = AtomicLong(0L)
        val lastReportedPct = AtomicInteger(-1)
        val semaphore = Semaphore(PARALLEL_DOWNLOAD_THREADS)

        RandomAccessFile(tempFile, "rw").use { raf ->
            ranges.map { range ->
                async(Dispatchers.IO) {
                    semaphore.withPermit {
                        fetchChunkWithRetry(
                            songId = songId,
                            url = url,
                            headers = headers,
                            range = range,
                            totalBytes = totalBytes,
                            raf = raf,
                            writeLock = writeLock,
                            totalWritten = totalWritten,
                            lastReportedPct = lastReportedPct
                        )
                    }
                }
            }.awaitAll()
        }

        updateDownloadState(songId, KalinDownloadUiState.Downloading(1f))
        totalWritten.get()
    }

    private fun fetchChunkWithRetry(
        songId: String,
        url: String,
        headers: Map<String, String>,
        range: LongRange,
        totalBytes: Long,
        raf: RandomAccessFile,
        writeLock: Any,
        totalWritten: AtomicLong,
        lastReportedPct: AtomicInteger
    ) {
        val expectedLength = (range.last - range.first + 1L)
        var lastError: Exception? = null

        for (attempt in 0..2) {
            val requestBuilder = Request.Builder()
                .url(url)
                .header("Range", "bytes=${range.first}-${range.last}")
            headers.forEach { (key, value) ->
                if (!key.equals("Range", ignoreCase = true)) {
                    requestBuilder.header(key, value)
                }
            }

            try {
                fastDownloadClient.newCall(requestBuilder.build()).execute().use { response ->
                    if (response.code != 206) {
                        throw IllegalStateException("HTTP ${response.code} (se esperaba 206 para descarga paralela)")
                    }
                    val body = response.body ?: throw IllegalStateException("Respuesta vacía en fragmento")
                    var chunkWritten = 0L
                    val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
                    body.byteStream().use { input ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            synchronized(writeLock) {
                                raf.seek(range.first + chunkWritten)
                                raf.write(buffer, 0, read)
                            }
                            chunkWritten += read
                            val currentTotal = totalWritten.addAndGet(read.toLong())
                            val pct = ((currentTotal.toFloat() / totalBytes.toFloat()) * 100f)
                                .toInt()
                                .coerceIn(0, 99)
                            val prev = lastReportedPct.get()
                            if (pct >= prev + 2 && lastReportedPct.compareAndSet(prev, pct)) {
                                updateDownloadState(songId, KalinDownloadUiState.Downloading(pct / 100f))
                            }
                        }
                    }
                    if (chunkWritten != expectedLength) {
                        // Roll back partial chunk count before retry
                        totalWritten.addAndGet(-chunkWritten)
                        throw IllegalStateException("Fragmento incompleto ($chunkWritten/$expectedLength)")
                    }
                    return
                }
            } catch (e: Exception) {
                lastError = e
                if (attempt < 2) {
                    Thread.sleep(220L * (attempt + 1))
                }
            }
        }
        throw lastError ?: IllegalStateException("Error al descargar fragmento")
    }

    private fun downloadSingleStreamFast(
        songId: String,
        url: String,
        headers: Map<String, String>,
        tempFile: File,
        totalBytesHint: Long
    ): Long {
        val requestBuilder = Request.Builder().url(url)
        headers.forEach { (key, value) -> requestBuilder.header(key, value) }

        fastDownloadClient.newCall(requestBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code} al descargar audio")
            }
            val body = response.body ?: throw IllegalStateException("Cuerpo de respuesta vacío")
            val totalBytes = body.contentLength().takeIf { it > 0L } ?: totalBytesHint

            var bytesWritten = 0L
            var lastReportedPct = -1
            body.byteStream().use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        bytesWritten += read
                        if (totalBytes > 0L) {
                            val progress = (bytesWritten.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                            val pct = (progress * 100).toInt()
                            if (pct >= lastReportedPct + 2 || pct == 100) {
                                lastReportedPct = pct
                                updateDownloadState(songId, KalinDownloadUiState.Downloading(progress))
                            }
                        }
                    }
                    output.flush()
                }
            }
            return bytesWritten
        }
    }

    @OptIn(ExperimentalCoilApi::class)
    fun removeFromCache(song: Song) {
        activeDownloads.remove(song.id)?.cancel()
        viewModelScope.launch {
            var freedBytes = 0L
            var invalidatedStream = false

            withContext(Dispatchers.IO) {
                val videoId = extractYouTubeVideoId(song)
                if (videoId != null) {
                    youTubeMusicRepository.invalidateCachedStreams(videoId)
                    invalidatedStream = true
                    freedBytes += com.unshoo.pixelmusic.data.kalin.KalinCollectionStore.removeDownloadFiles(context, videoId)
                }

                if (CloudOfflineRepository.isCloudSong(song)) {
                    val existing = cloudOfflineRepository.observe(song).firstOrNull()
                    freedBytes += existing?.bytesDownloaded ?: 0L
                    runCatching { cloudOfflineRepository.remove(song) }
                }

                // Evict artwork from Coil memory and disk cache
                song.albumArtUriString?.takeIf { it.isNotBlank() }?.let { artKey ->
                    runCatching {
                        context.imageLoader.memoryCache?.remove(coil.memory.MemoryCache.Key(artKey))
                        context.imageLoader.diskCache?.remove(artKey)
                    }
                }
            }

            refreshDownloadState(song)
            val message = when {
                freedBytes > 0L -> "Caché y descarga eliminadas (${formatBytes(freedBytes)})"
                invalidatedStream -> "Caché limpiada para «${song.title}»"
                else -> "Caché de carátula limpiada"
            }
            showToast(message)
        }
    }

    fun revertToOriginal(song: Song, onResetLyricsAndOffset: () -> Unit) {
        viewModelScope.launch {
            extractYouTubeVideoId(song)?.let { videoId ->
                youTubeMusicRepository.invalidateCachedStreams(videoId)
            }
            onResetLyricsAndOffset()
            showToast("«${song.title}» restaurada al original")
        }
    }

    fun startRadio(
        seedSong: Song,
        currentQueue: List<Song>,
        onRadioReady: (List<Song>) -> Unit
    ) {
        if (_isLoadingRadio.value) return
        _isLoadingRadio.value = true
        viewModelScope.launch {
            try {
                val disliked = _dislikedSongIds.value
                val excludedIds = currentQueue.map { it.id }.toSet() + disliked + seedSong.id
                val excludedTitles = setOfNotNull(
                    com.unshoo.pixelmusic.data.kalin.KalinGenreRadioEngine.normalizeTitleForDedup(seedSong.title)
                        .takeIf(String::isNotBlank)
                )
                val videoId = extractYouTubeVideoId(seedSong)
                val anchor = com.unshoo.pixelmusic.data.kalin.KalinGenreRadioEngine.createAnchor(
                    sessionToken = System.currentTimeMillis(),
                    seedSong = seedSong,
                    searchQuery = seedSong.displayArtist,
                    seedVideoId = videoId
                )

                val radioTracks = withContext(Dispatchers.IO) {
                    val results = mutableListOf<Song>()
                    if (anchor.isYouTubeSeed) {
                        if (!videoId.isNullOrBlank()) {
                            val related = runCatching {
                                youTubeMusicRepository.getRelatedSongs(videoId)
                            }.getOrDefault(emptyList())
                            results += com.unshoo.pixelmusic.data.kalin.KalinGenreRadioEngine.filterAndRank(
                                anchor = anchor,
                                candidates = related,
                                excludedIds = excludedIds,
                                excludedNormalizedTitles = excludedTitles,
                                maxCount = 12,
                                seedArtistCap = 4,
                                sourcePriorityBonus = 20
                            )
                        }
                        if (results.size < 8) {
                            val queries = com.unshoo.pixelmusic.data.kalin.KalinGenreRadioEngine.buildAnchoredQueries(anchor, 0)
                            for (q in queries) {
                                val found = runCatching { youTubeMusicRepository.search(q) }.getOrDefault(emptyList())
                                results += com.unshoo.pixelmusic.data.kalin.KalinGenreRadioEngine.filterAndRank(
                                    anchor = anchor,
                                    candidates = found,
                                    excludedIds = excludedIds + results.map { it.id },
                                    excludedNormalizedTitles = excludedTitles + results.mapNotNull {
                                        com.unshoo.pixelmusic.data.kalin.KalinGenreRadioEngine.normalizeTitleForDedup(it.title)
                                            .takeIf(String::isNotBlank)
                                    },
                                    maxCount = (15 - results.size).coerceAtLeast(0),
                                    seedArtistCap = 4
                                )
                                if (results.size >= 12) break
                            }
                        }
                    } else {
                        val allLocal = runCatching { musicRepository.getAllSongsOnce() }.getOrDefault(emptyList())
                        results += com.unshoo.pixelmusic.data.kalin.KalinGenreRadioEngine.filterAndRank(
                            anchor = anchor,
                            candidates = allLocal,
                            excludedIds = excludedIds,
                            excludedNormalizedTitles = excludedTitles,
                            maxCount = 12,
                            seedArtistCap = 5,
                            sourcePriorityBonus = 15
                        )
                        if (results.size < 6) {
                            val queries = com.unshoo.pixelmusic.data.kalin.KalinGenreRadioEngine.buildAnchoredQueries(anchor, 0)
                            for (q in queries) {
                                val found = runCatching { youTubeMusicRepository.search(q) }.getOrDefault(emptyList())
                                results += com.unshoo.pixelmusic.data.kalin.KalinGenreRadioEngine.filterAndRank(
                                    anchor = anchor,
                                    candidates = found,
                                    excludedIds = excludedIds + results.map { it.id },
                                    excludedNormalizedTitles = excludedTitles + results.mapNotNull {
                                        com.unshoo.pixelmusic.data.kalin.KalinGenreRadioEngine.normalizeTitleForDedup(it.title)
                                            .takeIf(String::isNotBlank)
                                    },
                                    maxCount = (15 - results.size).coerceAtLeast(0),
                                    seedArtistCap = 4
                                )
                                if (results.size >= 10) break
                            }
                        }
                    }

                    results.distinctBy { it.id }.take(15)
                }

                if (radioTracks.isEmpty()) {
                    showToast("No se encontraron canciones similares del mismo género")
                } else {
                    onRadioReady(radioTracks)
                    showToast("${anchor.queueLabel}: ${radioTracks.size} canciones")
                }
            } catch (e: Exception) {
                Timber.w(e, "Failed to build radio queue")
                showToast("Error al iniciar la radio")
            } finally {
                _isLoadingRadio.value = false
            }
        }
    }

    fun fetchRelatedTracks(query: String) {
        _relatedSongs.value = emptyList()
        _relatedError.value = null
        _isLoadingRelated.value = true
        viewModelScope.launch {
            try {
                val songs = withContext(Dispatchers.IO) {
                    youTubeMusicRepository.search(query)
                }
                _relatedSongs.value = songs
                if (songs.isEmpty()) {
                    _relatedError.value = "No se encontraron canciones para «$query»"
                }
            } catch (e: Exception) {
                Timber.w(e, "Related search failed for query=$query")
                _relatedError.value = "Sin conexión o no se pudo buscar"
            } finally {
                _isLoadingRelated.value = false
            }
        }
    }

    fun shareSong(activityContext: Context, song: Song) {
        val videoId = extractYouTubeVideoId(song)
        try {
            val intent = if (videoId != null) {
                val link = "https://music.youtube.com/watch?v=$videoId"
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "${song.title} — ${song.displayArtist}")
                    putExtra(Intent.EXTRA_TEXT, "Escucha «${song.title}» de ${song.displayArtist} en Kalin Music:\n$link")
                }
            } else {
                val rawUri = song.contentUriString.toUri()
                val shareUri = if (rawUri.scheme == "file" && song.path.isNotBlank()) {
                    runCatching {
                        FileProvider.getUriForFile(
                            activityContext,
                            "${activityContext.packageName}.fileprovider",
                            File(song.path)
                        )
                    }.getOrElse { rawUri }
                } else {
                    rawUri
                }
                if (shareUri.scheme == "content") {
                    Intent(Intent.ACTION_SEND).apply {
                        type = song.mimeType?.takeIf { it.startsWith("audio/") } ?: "audio/*"
                        putExtra(Intent.EXTRA_STREAM, shareUri)
                        putExtra(Intent.EXTRA_TEXT, "${song.title} — ${song.displayArtist}")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                } else {
                    Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "Escuchando «${song.title}» de ${song.displayArtist} en Kalin Music")
                    }
                }
            }
            activityContext.startActivity(Intent.createChooser(intent, "Compartir canción"))
        } catch (e: Exception) {
            Timber.w(e, "Share fallback to plain text")
            runCatching {
                val fallback = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "Escuchando «${song.title}» de ${song.displayArtist} en Kalin Music")
                }
                activityContext.startActivity(Intent.createChooser(fallback, "Compartir canción"))
            }.onFailure {
                showToast("No se pudo compartir esta canción")
            }
        }
    }

    fun copyDiagnosticLog(
        song: Song,
        positionMs: Long,
        durationMs: Long,
        isPlaying: Boolean,
        isBuffering: Boolean,
        repeatMode: Int,
        isShuffleEnabled: Boolean,
        lyricsOffsetMs: Int,
        queueSourceName: String,
        sampleRate: Int?,
        bitrate: Int?,
        mimeType: String?
    ) {
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
        val videoId = extractYouTubeVideoId(song)
        val downloadState = _downloadStates.value[song.id]
        val logText = buildString {
            appendLine("=== Kalin Music — Registro de reproducción ===")
            appendLine("Fecha: $timestamp")
            appendLine("Dispositivo: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT})")
            appendLine("Canción: ${song.title}")
            appendLine("Artista: ${song.displayArtist}")
            appendLine("Álbum: ${song.album}")
            appendLine("ID: ${song.id}")
            if (videoId != null) appendLine("YouTube ID: $videoId")
            appendLine("Origen: ${queueSourceName.ifBlank { "Desconocido" }}")
            appendLine("URI: ${song.contentUriString}")
            appendLine("Progreso: ${positionMs}ms / ${durationMs}ms (reproduciendo=$isPlaying, cargando=$isBuffering)")
            appendLine("Aleatorio=$isShuffleEnabled | Repetir=$repeatMode | LyricsOffset=${lyricsOffsetMs}ms")
            appendLine("Audio: mime=${mimeType ?: song.mimeType ?: "-"} | bitrate=${bitrate ?: song.bitrate ?: "-"} | sampleRate=${sampleRate ?: song.sampleRate ?: "-"}")
            appendLine("Favorita=${song.isFavorite} | NoMeGusta=${isDisliked(song.id)} | Descarga=$downloadState")
            appendLine("==============================================")
        }
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Kalin Music Log", logText))
        showToast("Registro copiado al portapapeles")
    }

    private fun updateDownloadState(songId: String, state: KalinDownloadUiState) {
        _downloadStates.update { it + (songId to state) }
    }

    private fun loadDislikedIds(): Set<String> =
        prefs.getStringSet(KEY_DISLIKED_IDS, emptySet())?.toSet() ?: emptySet()

    private fun findYouTubeDownloadFile(videoId: String): File? =
        youTubeDownloadsDir(context).listFiles()
            ?.firstOrNull { it.name.startsWith("$videoId.") && !it.name.endsWith(".part") && it.isFile }

    private fun showToast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val PREFS_NAME = "kalin_player_prefs"
        private const val KEY_DISLIKED_IDS = "disliked_song_ids"
        private const val DOWNLOAD_CHUNK_BYTES = 1024L * 1024L // 1 MB per range chunk
        private const val DOWNLOAD_BUFFER_BYTES = 128 * 1024 // 128 KB stream buffer
        private const val PARALLEL_DOWNLOAD_THREADS = 4

        private val fastDownloadClient: OkHttpClient by lazy {
            val dispatcher = Dispatcher().apply {
                maxRequests = 12
                maxRequestsPerHost = 8
            }
            OkHttpClient.Builder()
                .dispatcher(dispatcher)
                .connectionPool(ConnectionPool(8, 2, TimeUnit.MINUTES))
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .retryOnConnectionFailure(true)
                .build()
        }

        fun youTubeDownloadsDir(context: Context): File =
            File(context.filesDir, "kalin_downloads").apply { mkdirs() }

        fun formatBytes(bytes: Long): String {
            if (bytes < 1024L) return "$bytes B"
            val kb = bytes / 1024.0
            if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
            val mb = kb / 1024.0
            return String.format(Locale.US, "%.1f MB", mb)
        }
    }
}
