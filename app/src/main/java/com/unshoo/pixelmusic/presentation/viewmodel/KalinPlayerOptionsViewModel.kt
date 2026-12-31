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
import com.unshoo.pixelmusic.data.kalin.KalinFunctionalPreferences
import com.unshoo.pixelmusic.data.kalin.KalinPlaylistBackupManager
import com.unshoo.pixelmusic.data.kalin.KalinStorageHelper
import com.unshoo.pixelmusic.data.kalin.KalinStorageStats
import com.unshoo.pixelmusic.data.model.LyricsSourcePreference
import com.unshoo.pixelmusic.data.model.Song
import com.unshoo.pixelmusic.data.offline.CloudOfflineRepository
import com.unshoo.pixelmusic.data.offline.OfflineDownloadStatus
import com.unshoo.pixelmusic.data.preferences.PlaylistPreferencesRepository
import com.unshoo.pixelmusic.data.preferences.UserPreferencesRepository
import com.unshoo.pixelmusic.data.repository.LyricsRepository
import com.unshoo.pixelmusic.data.repository.MusicRepository
import com.unshoo.pixelmusic.data.youtube.YouTubeAlbumDetail
import com.unshoo.pixelmusic.data.youtube.YouTubeAlbumRelease
import com.unshoo.pixelmusic.data.youtube.YouTubeArtistDiscography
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
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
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
    data class Downloading(val progress: Float?, val speedBytesPerSec: Long = 0L) : KalinDownloadUiState
    data class Downloaded(val sizeBytes: Long, val localFilePath: String? = null) : KalinDownloadUiState
    data class Failed(val message: String) : KalinDownloadUiState
}

sealed interface KalinCatalogSheetState {
    data object Closed : KalinCatalogSheetState
    data class Loading(val header: String, val subtitle: String) : KalinCatalogSheetState
    data class ArtistDiscography(val discography: YouTubeArtistDiscography) : KalinCatalogSheetState
    data class AlbumView(
        val detail: YouTubeAlbumDetail,
        val parentDiscography: YouTubeArtistDiscography? = null
    ) : KalinCatalogSheetState
    data class Error(val header: String, val subtitle: String, val message: String) : KalinCatalogSheetState
}

data class PlaylistBatchDownloadState(
    val isRunning: Boolean = false,
    val playlistId: String? = null,
    val playlistName: String = "",
    val totalCount: Int = 0,
    val completedCount: Int = 0,
    val skippedCount: Int = 0,
    val failedCount: Int = 0,
    val currentSongTitle: String = "",
    val currentSongProgress: Float = 0f,
    val finishedMessage: String? = null
) {
    val processedCount: Int
        get() = completedCount + failedCount

    val overallProgress: Float
        get() = if (totalCount <= 0) 0f
        else ((processedCount + currentSongProgress.coerceIn(0f, 1f)) / totalCount.toFloat()).coerceIn(0f, 1f)
}

@HiltViewModel
class KalinPlayerOptionsViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val youTubeMusicRepository: YouTubeMusicRepository,
    private val cloudOfflineRepository: CloudOfflineRepository,
    private val musicRepository: MusicRepository,
    private val lyricsRepository: LyricsRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val playlistPreferencesRepository: PlaylistPreferencesRepository
) : ViewModel() {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val playbackSpeed: StateFlow<Float> = userPreferencesRepository.playbackSpeedFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 1.0f
        )

    private val _storageStats = MutableStateFlow(KalinStorageStats())
    val storageStats: StateFlow<KalinStorageStats> = _storageStats.asStateFlow()

    private val _isBusyBackup = MutableStateFlow(false)
    val isBusyBackup: StateFlow<Boolean> = _isBusyBackup.asStateFlow()

    private val _dislikedSongIds = MutableStateFlow(loadDislikedIds())
    val dislikedSongIds: StateFlow<Set<String>> = _dislikedSongIds.asStateFlow()

    private val _downloadStates = MutableStateFlow<Map<String, KalinDownloadUiState>>(emptyMap())
    val downloadStates: StateFlow<Map<String, KalinDownloadUiState>> = _downloadStates.asStateFlow()

    val playlistBatchState: StateFlow<PlaylistBatchDownloadState> = sharedPlaylistBatchState.asStateFlow()

    init {
        KalinFunctionalPreferences.init(context)
        refreshStorageStats()
    }

    fun setPlaybackSpeed(speed: Float) {
        viewModelScope.launch {
            userPreferencesRepository.setPlaybackSpeed(speed.coerceIn(0.5f, 2.0f))
        }
    }

    fun refreshStorageStats() {
        viewModelScope.launch {
            _storageStats.value = KalinStorageHelper.computeStats(context)
        }
    }

    fun clearTempCache() {
        viewModelScope.launch {
            val freed = KalinStorageHelper.clearTempCache(context)
            refreshStorageStats()
            showToast("Caché liberada (${formatBytes(freed)})")
        }
    }

    fun clearAllDownloads() {
        viewModelScope.launch {
            val freed = KalinStorageHelper.clearAllDownloads(context)
            _downloadStates.value = emptyMap()
            refreshStorageStats()
            showToast("Descargas eliminadas (${formatBytes(freed)})")
        }
    }

    fun exportBackup(uri: Uri) {
        if (_isBusyBackup.value) return
        _isBusyBackup.value = true
        viewModelScope.launch {
            val result = KalinPlaylistBackupManager.exportToUri(context, uri, playlistPreferencesRepository)
            _isBusyBackup.value = false
            result.onSuccess { count ->
                showToast("Respaldo guardado ($count listas)")
            }.onFailure { err ->
                showToast("No se pudo guardar: ${err.localizedMessage ?: "error"}")
            }
        }
    }

    fun importBackup(uri: Uri) {
        if (_isBusyBackup.value) return
        _isBusyBackup.value = true
        viewModelScope.launch {
            val result = KalinPlaylistBackupManager.importFromUri(context, uri, playlistPreferencesRepository)
            _isBusyBackup.value = false
            result.onSuccess { summary ->
                showToast(
                    "Restaurado: ${summary.playlistsImported} listas · ${summary.favoritesRestored} favoritos"
                )
            }.onFailure { err ->
                showToast("No se pudo restaurar: ${err.localizedMessage ?: "archivo inválido"}")
            }
        }
    }

    fun triggerWifiAutoDownloadsIfNeeded() {
        if (!KalinFunctionalPreferences.hasWifiConnection(context)) return
        val funcState = KalinFunctionalPreferences.state.value
        if (funcState.autoDownloadPlaylistIds.isEmpty() && !funcState.autoDownloadFavoritesOnWifi) return
        if (sharedPlaylistBatchState.value.isRunning) return

        viewModelScope.launch(Dispatchers.IO) {
            val ytSnapshots = com.unshoo.pixelmusic.data.kalin.KalinCollectionStore.getYouTubeSongSnapshots(context)
            val favSnapshots = com.unshoo.pixelmusic.data.kalin.KalinCollectionStore.getFavoriteSnapshots(context)
            val allPlaylists = playlistPreferencesRepository.userPlaylistsFlow.firstOrNull().orEmpty()
            val queueSongs = mutableListOf<Song>()

            if (funcState.autoDownloadFavoritesOnWifi) {
                queueSongs += favSnapshots.values
            }
            allPlaylists
                .filter { it.id in funcState.autoDownloadPlaylistIds }
                .forEach { pl ->
                    pl.songIds.forEach { id ->
                        (ytSnapshots[id] ?: favSnapshots[id])?.let(queueSongs::add)
                    }
                }

            val pending = queueSongs
                .distinctBy { it.id }
                .filter { song ->
                    val vid = extractYouTubeVideoId(song) ?: return@filter false
                    findYouTubeDownloadFile(vid)?.let { it.length() > 0L } != true
                }

            if (pending.isNotEmpty()) {
                withContext(Dispatchers.Main.immediate) {
                    downloadPlaylist(
                        playlistId = "auto_wifi_sync",
                        playlistName = "Auto-descarga Wi-Fi",
                        songs = pending
                    )
                }
            }
        }
    }

    private val _isLoadingRadio = MutableStateFlow(false)
    val isLoadingRadio: StateFlow<Boolean> = _isLoadingRadio.asStateFlow()

    private val _isLoadingRelated = MutableStateFlow(false)
    val isLoadingRelated: StateFlow<Boolean> = _isLoadingRelated.asStateFlow()

    private val _relatedSongs = MutableStateFlow<List<Song>>(emptyList())
    val relatedSongs: StateFlow<List<Song>> = _relatedSongs.asStateFlow()

    private val _relatedError = MutableStateFlow<String?>(null)
    val relatedError: StateFlow<String?> = _relatedError.asStateFlow()

    private val _catalogSheetState = MutableStateFlow<KalinCatalogSheetState>(KalinCatalogSheetState.Closed)
    val catalogSheetState: StateFlow<KalinCatalogSheetState> = _catalogSheetState.asStateFlow()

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

    fun isSongDownloadedOffline(song: Song): Boolean {
        val videoId = extractYouTubeVideoId(song) ?: return false
        return findYouTubeDownloadFile(videoId)?.let { it.length() > 0L } == true
    }

    fun extractYouTubeVideoId(song: Song): String? {
        val uri = runCatching { Uri.parse(song.contentUriString) }.getOrNull()
        val fromUri = uri?.let { YouTubeMusicRepository.extractVideoId(it) }
        if (!fromUri.isNullOrBlank()) return fromUri
        return if (song.id.startsWith("yt_")) song.id.removePrefix("yt_").takeIf { it.isNotBlank() } else null
    }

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
        if (!KalinFunctionalPreferences.canDownloadNow(context)) {
            showToast("Solo Wi-Fi activo: conéctate a una red Wi-Fi o desactívalo en Ajustes")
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

    fun downloadPlaylist(playlistId: String, playlistName: String, songs: List<Song>) {
        if (sharedPlaylistBatchState.value.isRunning) {
            if (sharedPlaylistBatchState.value.playlistId == playlistId) {
                showToast("Ya se está descargando esta playlist")
            } else {
                showToast("Ya hay otra playlist descargándose. Espera o cancélala.")
            }
            return
        }
        if (songs.isEmpty()) {
            showToast("La playlist está vacía")
            return
        }
        if (!KalinFunctionalPreferences.canDownloadNow(context)) {
            showToast("Solo Wi-Fi activo: conéctate a Wi-Fi para descargar esta playlist")
            return
        }

        val cloudSongs = songs.filter { CloudOfflineRepository.isCloudSong(it) }
        val youtubePairs = songs.mapNotNull { song ->
            val videoId = extractYouTubeVideoId(song) ?: return@mapNotNull null
            song to videoId
        }.distinctBy { it.second }

        val pendingYouTube = youtubePairs.filter { (_, videoId) ->
            findYouTubeDownloadFile(videoId)?.let { it.length() > 0L } != true
        }
        val skippedCount = (songs.size - pendingYouTube.size - cloudSongs.size).coerceAtLeast(0)

        if (pendingYouTube.isEmpty() && cloudSongs.isEmpty()) {
            showToast("Todas las canciones ya están guardadas en tu dispositivo")
            sharedPlaylistBatchState.value = PlaylistBatchDownloadState(
                playlistId = playlistId,
                playlistName = playlistName,
                totalCount = 0,
                skippedCount = skippedCount,
                finishedMessage = "Todas las canciones ya están descargadas"
            )
            return
        }

        // Enqueue any Navidrome/Jellyfin cloud tracks through the existing cloud offline manager
        if (cloudSongs.isNotEmpty()) {
            batchDownloadScope.launch {
                cloudSongs.forEach { song ->
                    runCatching { cloudOfflineRepository.enqueue(song) }
                        .onFailure { Timber.w(it, "Failed to enqueue cloud song in playlist batch: ${song.title}") }
                }
            }
        }

        if (pendingYouTube.isEmpty()) {
            showToast("Descarga iniciada para ${cloudSongs.size} canciones en la nube")
            sharedPlaylistBatchState.value = PlaylistBatchDownloadState(
                playlistId = playlistId,
                playlistName = playlistName,
                totalCount = cloudSongs.size,
                skippedCount = skippedCount,
                finishedMessage = "En cola: ${cloudSongs.size} canciones en la nube"
            )
            return
        }

        val totalToDownload = pendingYouTube.size
        sharedPlaylistBatchState.value = PlaylistBatchDownloadState(
            isRunning = true,
            playlistId = playlistId,
            playlistName = playlistName,
            totalCount = totalToDownload,
            completedCount = 0,
            skippedCount = skippedCount,
            failedCount = 0,
            currentSongTitle = pendingYouTube.first().first.title,
            currentSongProgress = 0f,
            finishedMessage = null
        )
        showToast("Descargando «$playlistName» ($totalToDownload canciones)…")

        val batchJob = batchDownloadScope.launch {
            val completed = AtomicInteger(0)
            val failed = AtomicInteger(0)
            val semaphore = Semaphore(PLAYLIST_BATCH_CONCURRENCY)
            try {
                coroutineScope {
                    pendingYouTube.map { (song, videoId) ->
                        async(Dispatchers.IO) {
                            semaphore.withPermit {
                                withContext(Dispatchers.Main.immediate) {
                                    updateDownloadState(song.id, KalinDownloadUiState.Downloading(0f))
                                    sharedPlaylistBatchState.update { state ->
                                        if (state.isRunning && state.playlistId == playlistId) {
                                            state.copy(
                                                currentSongTitle = song.title,
                                                currentSongProgress = 0f
                                            )
                                        } else state
                                    }
                                }
                                try {
                                    val file = downloadYouTubeAudio(
                                        song = song,
                                        videoId = videoId,
                                        onProgress = { pct ->
                                            sharedPlaylistBatchState.update { state ->
                                                if (state.isRunning && state.playlistId == playlistId) {
                                                    state.copy(
                                                        currentSongTitle = song.title,
                                                        currentSongProgress = pct
                                                    )
                                                } else state
                                            }
                                        }
                                    )
                                    val done = completed.incrementAndGet()
                                    withContext(Dispatchers.Main.immediate) {
                                        updateDownloadState(
                                            song.id,
                                            KalinDownloadUiState.Downloaded(
                                                sizeBytes = file.length(),
                                                localFilePath = file.absolutePath
                                            )
                                        )
                                        sharedPlaylistBatchState.update { state ->
                                            if (state.isRunning && state.playlistId == playlistId) {
                                                state.copy(
                                                    completedCount = done,
                                                    currentSongProgress = 0f
                                                )
                                            } else state
                                        }
                                    }
                                } catch (e: CancellationException) {
                                    withContext(Dispatchers.Main.immediate) {
                                        updateDownloadState(song.id, KalinDownloadUiState.Idle)
                                    }
                                    throw e
                                } catch (e: Exception) {
                                    Timber.w(e, "Playlist batch download failed for $videoId (${song.title})")
                                    val errCount = failed.incrementAndGet()
                                    val msg = e.localizedMessage?.takeIf { it.isNotBlank() } ?: "Error de red"
                                    withContext(Dispatchers.Main.immediate) {
                                        updateDownloadState(song.id, KalinDownloadUiState.Failed(msg))
                                        sharedPlaylistBatchState.update { state ->
                                            if (state.isRunning && state.playlistId == playlistId) {
                                                state.copy(
                                                    failedCount = errCount,
                                                    currentSongProgress = 0f
                                                )
                                            } else state
                                        }
                                    }
                                }
                            }
                        }
                    }.awaitAll()
                }

                val doneFinal = completed.get()
                val failedFinal = failed.get()
                val summary = buildString {
                    append("Descargadas $doneFinal/$totalToDownload")
                    if (skippedCount > 0) append(" · $skippedCount ya estaban")
                    if (failedFinal > 0) append(" · $failedFinal con error")
                }
                sharedPlaylistBatchState.value = PlaylistBatchDownloadState(
                    isRunning = false,
                    playlistId = playlistId,
                    playlistName = playlistName,
                    totalCount = totalToDownload,
                    completedCount = doneFinal,
                    skippedCount = skippedCount,
                    failedCount = failedFinal,
                    finishedMessage = summary
                )
                showToast("Playlist lista: $summary")
            } catch (e: CancellationException) {
                val doneSoFar = completed.get()
                sharedPlaylistBatchState.value = PlaylistBatchDownloadState(
                    isRunning = false,
                    playlistId = playlistId,
                    playlistName = playlistName,
                    totalCount = totalToDownload,
                    completedCount = doneSoFar,
                    skippedCount = skippedCount,
                    failedCount = failed.get(),
                    finishedMessage = "Descarga cancelada ($doneSoFar/$totalToDownload guardadas)"
                )
                showToast("Descarga de playlist cancelada")
                throw e
            } finally {
                sharedPlaylistBatchJob = null
            }
        }
        sharedPlaylistBatchJob = batchJob
    }

    fun cancelPlaylistDownload() {
        val running = sharedPlaylistBatchJob ?: return
        running.cancel()
    }

    fun clearPlaylistBatchMessage() {
        if (!sharedPlaylistBatchState.value.isRunning) {
            sharedPlaylistBatchState.value = PlaylistBatchDownloadState()
        }
    }

    private suspend fun downloadYouTubeAudio(
        song: Song,
        videoId: String,
        onProgress: ((Float) -> Unit)? = null
    ): File = withContext(Dispatchers.IO) {
        val candidates = youTubeMusicRepository.resolveAudioStreamCandidatesForDownload(videoId)
            .filter { it.mimeType.lowercase(Locale.ROOT).startsWith("audio/") }
        if (candidates.isEmpty()) {
            throw IllegalStateException("No se encontró flujo de solo audio disponible")
        }

        val dir = youTubeDownloadsDir(context)
        val tempFile = File(dir, "$videoId.part")
        var lastError: Exception? = null

        for ((candidateIndex, stream) in candidates.take(4).withIndex()) {
            if (tempFile.exists()) tempFile.delete()
            val ext = when {
                stream.mimeType.contains("mp4", ignoreCase = true) || stream.mimeType.contains("m4a", ignoreCase = true) -> "m4a"
                stream.mimeType.contains("webm", ignoreCase = true) -> "webm"
                stream.mimeType.contains("opus", ignoreCase = true) -> "opus"
                stream.mimeType.contains("mpeg", ignoreCase = true) -> "mp3"
                else -> "m4a"
            }
            val targetFile = File(dir, "$videoId.$ext")
            val headers = YouTubeMusicRepository.headersForStreamUrl(stream.url, stream.headers)

            try {
                // Discover content length without downloading the full body
                val totalBytes = extractContentLengthFromUrl(stream.url) ?: probeTotalBytes(stream.url, headers)
                val chunkBytes = if (totalBytes != null && totalBytes <= 4L * 1024L * 1024L) {
                    DOWNLOAD_CHUNK_SMALL_BYTES
                } else {
                    DOWNLOAD_CHUNK_LARGE_BYTES
                }

                val downloadedBytes = if (totalBytes != null && totalBytes > chunkBytes) {
                    runCatching {
                        downloadParallelRangeChunks(
                            songId = song.id,
                            url = stream.url,
                            headers = headers,
                            totalBytes = totalBytes,
                            chunkBytes = chunkBytes,
                            tempFile = tempFile,
                            onProgress = onProgress
                        )
                    }.getOrElse { rangeError ->
                        if (rangeError is CancellationException) throw rangeError
                        Timber.w(rangeError, "Parallel range download failed for %s; falling back to single stream", videoId)
                        if (tempFile.exists()) tempFile.delete()
                        downloadSingleStreamFast(
                            songId = song.id,
                            url = stream.url,
                            headers = headers,
                            tempFile = tempFile,
                            totalBytesHint = totalBytes,
                            onProgress = onProgress
                        )
                    }
                } else {
                    downloadSingleStreamFast(
                        songId = song.id,
                        url = stream.url,
                        headers = headers,
                        tempFile = tempFile,
                        totalBytesHint = totalBytes ?: -1L,
                        onProgress = onProgress
                    )
                }

                if (downloadedBytes <= 0L) {
                    tempFile.delete()
                    throw IllegalStateException("El archivo descargado está vacío")
                }
                if (totalBytes != null && totalBytes > 0L && downloadedBytes != totalBytes) {
                    tempFile.delete()
                    throw IllegalStateException("Descarga incompleta ($downloadedBytes/$totalBytes bytes)")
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
                // Best-effort automatic synced lyrics caching for offline listening
                if (KalinFunctionalPreferences.state.value.autoDownloadLyrics) {
                    batchDownloadScope.launch(Dispatchers.IO) {
                        runCatching {
                            lyricsRepository.getLyrics(
                                song = song,
                                sourcePreference = LyricsSourcePreference.API_FIRST,
                                forceRefresh = false
                            )
                        }.onFailure { e ->
                            Timber.d(e, "Auto-lyrics save skipped for %s", song.title)
                        }
                    }
                }
                refreshStorageStats()
                return@withContext targetFile
            } catch (e: CancellationException) {
                tempFile.delete()
                throw e
            } catch (e: Exception) {
                tempFile.delete()
                lastError = e
                Timber.w(
                    e,
                    "Download candidate %d/%d (%s %dkbps) failed for %s",
                    candidateIndex + 1,
                    candidates.size,
                    stream.clientName,
                    stream.bitrateKbps,
                    videoId
                )
            }
        }
        throw lastError ?: IllegalStateException("No se pudo descargar el audio")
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
     * Downloads YouTube audio using adaptive parallel byte-range chunks (`512 KB`–`1 MB`, 3 in flight)
     * with smoothed EMA speed tracking and exponential retry backoff to keep download speeds steady.
     */
    private suspend fun downloadParallelRangeChunks(
        songId: String,
        url: String,
        headers: Map<String, String>,
        totalBytes: Long,
        chunkBytes: Long,
        tempFile: File,
        onProgress: ((Float) -> Unit)? = null
    ): Long = coroutineScope {
        val ranges = mutableListOf<LongRange>()
        var offset = 0L
        while (offset < totalBytes) {
            val end = (offset + chunkBytes - 1L).coerceAtMost(totalBytes - 1L)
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
        val speedStartMs = AtomicLong(System.currentTimeMillis())
        val lastSpeedBytes = AtomicLong(0L)
        val smoothedSpeed = AtomicLong(0L)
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
                            lastReportedPct = lastReportedPct,
                            speedStartMs = speedStartMs,
                            lastSpeedBytes = lastSpeedBytes,
                            smoothedSpeed = smoothedSpeed,
                            onProgress = onProgress
                        )
                    }
                }
            }.awaitAll()
        }

        updateDownloadState(songId, KalinDownloadUiState.Downloading(1f, smoothedSpeed.get()))
        onProgress?.invoke(1f)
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
        lastReportedPct: AtomicInteger,
        speedStartMs: AtomicLong,
        lastSpeedBytes: AtomicLong,
        smoothedSpeed: AtomicLong,
        onProgress: ((Float) -> Unit)? = null
    ) {
        val expectedLength = (range.last - range.first + 1L)
        var lastError: Exception? = null

        for (attempt in 0..2) {
            if (Thread.currentThread().isInterrupted) {
                throw CancellationException("Descarga cancelada")
            }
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
                    val body = response.body
                    var chunkWritten = 0L
                    val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
                    body.byteStream().use { input ->
                        while (true) {
                            if (Thread.currentThread().isInterrupted) {
                                throw CancellationException("Descarga cancelada")
                            }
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
                                val speed = updateEmaSpeed(
                                    currentTotal,
                                    speedStartMs,
                                    lastSpeedBytes,
                                    smoothedSpeed
                                )
                                val normalized = pct / 100f
                                updateDownloadState(songId, KalinDownloadUiState.Downloading(normalized, speed))
                                onProgress?.invoke(normalized)
                            }
                        }
                    }
                    if (chunkWritten != expectedLength) {
                        totalWritten.addAndGet(-chunkWritten)
                        throw IllegalStateException("Fragmento incompleto ($chunkWritten/$expectedLength)")
                    }
                    return
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                if (attempt < 2) {
                    val backoffMs = when (attempt) {
                        0 -> 400L
                        1 -> 950L
                        else -> 1600L
                    }
                    Thread.sleep(backoffMs)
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
        totalBytesHint: Long,
        onProgress: ((Float) -> Unit)? = null
    ): Long {
        val requestBuilder = Request.Builder().url(url)
        headers.forEach { (key, value) -> requestBuilder.header(key, value) }

        fastDownloadClient.newCall(requestBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code} al descargar audio")
            }
            val body = response.body
            val totalBytes = body.contentLength().takeIf { it > 0L } ?: totalBytesHint

            var bytesWritten = 0L
            var lastReportedPct = -1
            val speedStartMs = AtomicLong(System.currentTimeMillis())
            val lastSpeedBytes = AtomicLong(0L)
            val smoothedSpeed = AtomicLong(0L)
            body.byteStream().use { input ->
                FileOutputStream(tempFile).buffered(DOWNLOAD_BUFFER_BYTES).use { output ->
                    val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
                    while (true) {
                        if (Thread.currentThread().isInterrupted) {
                            throw CancellationException("Descarga cancelada")
                        }
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        bytesWritten += read
                        if (totalBytes > 0L) {
                            val progress = (bytesWritten.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                            val pct = (progress * 100).toInt()
                            if (pct >= lastReportedPct + 2 || pct == 100) {
                                lastReportedPct = pct
                                val speed = updateEmaSpeed(
                                    bytesWritten,
                                    speedStartMs,
                                    lastSpeedBytes,
                                    smoothedSpeed
                                )
                                updateDownloadState(songId, KalinDownloadUiState.Downloading(progress, speed))
                                onProgress?.invoke(progress)
                            }
                        }
                    }
                    output.flush()
                }
            }
            return bytesWritten
        }
    }

    private fun updateEmaSpeed(
        currentTotalBytes: Long,
        windowStartMs: AtomicLong,
        lastBytes: AtomicLong,
        smoothedSpeed: AtomicLong
    ): Long {
        val now = System.currentTimeMillis()
        val prevTime = windowStartMs.get()
        val elapsedMs = now - prevTime
        if (elapsedMs < 350L) return smoothedSpeed.get()
        val deltaBytes = (currentTotalBytes - lastBytes.get()).coerceAtLeast(0L)
        if (windowStartMs.compareAndSet(prevTime, now)) {
            lastBytes.set(currentTotalBytes)
            val instantBps = (deltaBytes * 1000L) / elapsedMs.coerceAtLeast(1L)
            val prevSmooth = smoothedSpeed.get()
            val nextSmooth = if (prevSmooth <= 0L) instantBps else ((prevSmooth * 7L) + (instantBps * 3L)) / 10L
            smoothedSpeed.set(nextSmooth)
            return nextSmooth
        }
        return smoothedSpeed.get()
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

    fun openArtistDiscography(song: Song) {
        val artistName = song.displayArtist.replace(" - Topic", "").trim().ifBlank { song.title }
        val videoId = extractYouTubeVideoId(song)
        _catalogSheetState.value = KalinCatalogSheetState.Loading("Discografía", artistName)
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                youTubeMusicRepository.getArtistDiscography(artistName, videoId)
            }
            if (result != null && (result.topSongs.isNotEmpty() || result.albums.isNotEmpty() || result.singles.isNotEmpty())) {
                _catalogSheetState.value = KalinCatalogSheetState.ArtistDiscography(result)
            } else {
                _catalogSheetState.value = KalinCatalogSheetState.Error(
                    header = "Discografía",
                    subtitle = artistName,
                    message = "No se pudo cargar la discografía de $artistName en este momento."
                )
            }
        }
    }

    fun openAlbumOrSingle(song: Song) {
        val videoId = extractYouTubeVideoId(song)
        val initialLabel = song.album.takeIf { it.isNotBlank() && !it.equals("YouTube Music", true) && !it.equals("YouTube", true) }
            ?: song.title
        _catalogSheetState.value = KalinCatalogSheetState.Loading("Álbum", initialLabel)
        viewModelScope.launch {
            val detail = withContext(Dispatchers.IO) {
                youTubeMusicRepository.getAlbumOrSingleForSong(song, videoId)
            }
            _catalogSheetState.value = KalinCatalogSheetState.AlbumView(
                detail = detail,
                parentDiscography = null
            )
        }
    }

    fun openAlbumRelease(release: YouTubeAlbumRelease) {
        val parent = (_catalogSheetState.value as? KalinCatalogSheetState.ArtistDiscography)?.discography
        _catalogSheetState.value = KalinCatalogSheetState.Loading(
            if (release.isSingle) "Sencillo" else "Álbum",
            release.title
        )
        viewModelScope.launch {
            val detail = withContext(Dispatchers.IO) {
                youTubeMusicRepository.getAlbumDetailByUrl(release)
            }
            if (detail != null && detail.songs.isNotEmpty()) {
                _catalogSheetState.value = KalinCatalogSheetState.AlbumView(
                    detail = detail,
                    parentDiscography = parent
                )
            } else if (parent != null) {
                showToast("No se pudo abrir «${release.title}»")
                _catalogSheetState.value = KalinCatalogSheetState.ArtistDiscography(parent)
            } else {
                _catalogSheetState.value = KalinCatalogSheetState.Error(
                    header = "Álbum",
                    subtitle = release.title,
                    message = "No se pudo cargar las canciones de este lanzamiento."
                )
            }
        }
    }

    fun navigateBackInCatalogSheet() {
        val current = _catalogSheetState.value
        if (current is KalinCatalogSheetState.AlbumView && current.parentDiscography != null) {
            _catalogSheetState.value = KalinCatalogSheetState.ArtistDiscography(current.parentDiscography)
        } else {
            _catalogSheetState.value = KalinCatalogSheetState.Closed
        }
    }

    fun closeCatalogSheet() {
        _catalogSheetState.value = KalinCatalogSheetState.Closed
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
        private const val DOWNLOAD_CHUNK_SMALL_BYTES = 512L * 1024L // 512 KB for smaller tracks
        private const val DOWNLOAD_CHUNK_LARGE_BYTES = 1024L * 1024L // 1 MB for larger tracks
        private const val DOWNLOAD_BUFFER_BYTES = 128 * 1024 // 128 KB stream buffer
        private const val PARALLEL_DOWNLOAD_THREADS = 3
        private const val PLAYLIST_BATCH_CONCURRENCY = 2

        private val batchDownloadScope = kotlinx.coroutines.CoroutineScope(
            kotlinx.coroutines.SupervisorJob() + Dispatchers.Main.immediate
        )
        private val sharedPlaylistBatchState = MutableStateFlow(PlaylistBatchDownloadState())
        @Volatile
        private var sharedPlaylistBatchJob: Job? = null

        private val fastDownloadClient: OkHttpClient by lazy {
            val dispatcher = Dispatcher().apply {
                maxRequests = 16
                maxRequestsPerHost = 8
            }
            OkHttpClient.Builder()
                .dispatcher(dispatcher)
                .connectionPool(ConnectionPool(12, 3, TimeUnit.MINUTES))
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .callTimeout(180, TimeUnit.SECONDS)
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
