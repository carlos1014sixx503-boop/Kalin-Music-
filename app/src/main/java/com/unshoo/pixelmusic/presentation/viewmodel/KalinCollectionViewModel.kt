package com.unshoo.pixelmusic.presentation.viewmodel

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.unshoo.pixelmusic.data.kalin.KalinCollectionStore
import com.unshoo.pixelmusic.data.kalin.KalinDownloadedItem
import com.unshoo.pixelmusic.data.model.Song
import com.unshoo.pixelmusic.data.offline.CloudOfflineRepository
import com.unshoo.pixelmusic.data.offline.OfflineDownloadStatus
import com.unshoo.pixelmusic.data.repository.MusicRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class KalinCollectionDownload(
    val item: KalinDownloadedItem,
    val cloudSourceUri: String? = null
)

@HiltViewModel
class KalinCollectionViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val musicRepository: MusicRepository,
    private val cloudOfflineRepository: CloudOfflineRepository
) : ViewModel() {

    val downloadedItems: StateFlow<List<KalinCollectionDownload>> = combine(
        KalinCollectionStore.version,
        cloudOfflineRepository.observeAll()
    ) { _, cloudDownloads ->
        val ytDownloads = KalinCollectionStore.listDownloadedYouTubeSongs(context).map {
            KalinCollectionDownload(item = it, cloudSourceUri = null)
        }
        val knownPaths = ytDownloads.mapTo(mutableSetOf()) { it.item.file.absolutePath }

        val cloudItems = cloudDownloads
            .asSequence()
            .filter { it.status == OfflineDownloadStatus.COMPLETE && !it.localPath.isNullOrBlank() }
            .mapNotNull { dl ->
                val path = dl.localPath ?: return@mapNotNull null
                val file = File(path)
                if (!file.isFile || file.length() <= 0L) return@mapNotNull null
                if (!knownPaths.add(file.absolutePath)) return@mapNotNull null

                val song = Song(
                    id = dl.downloadId,
                    title = dl.title.ifBlank { file.nameWithoutExtension },
                    artist = dl.provider.replaceFirstChar { it.uppercase(Locale.getDefault()) }
                        .ifBlank { "Nube offline" },
                    artistId = -1L,
                    album = "Descargas",
                    albumId = -1L,
                    path = file.absolutePath,
                    contentUriString = Uri.fromFile(file).toString(),
                    albumArtUriString = null,
                    duration = 0L,
                    isFavorite = false,
                    dateAdded = file.lastModified() / 1000L,
                    dateModified = file.lastModified() / 1000L,
                    mimeType = KalinCollectionStore.guessMimeType(file.extension),
                    bitrate = null,
                    sampleRate = null
                )
                KalinCollectionDownload(
                    item = KalinDownloadedItem(
                        song = song,
                        file = file,
                        sizeBytes = file.length(),
                        downloadedAtMs = file.lastModified(),
                        isCloudOffline = true
                    ),
                    cloudSourceUri = dl.sourceUri
                )
            }
            .toList()

        (ytDownloads + cloudItems).sortedByDescending { it.item.downloadedAtMs }
    }
        .flowOn(Dispatchers.IO)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val totalDownloadedBytes: StateFlow<Long> = downloadedItems
        .map { list -> list.sumOf { it.item.sizeBytes } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 0L
        )

    val favoriteSongs: StateFlow<List<Song>> = combine(
        musicRepository.getFavoriteSongIdsFlow(),
        KalinCollectionStore.version
    ) { favIds, _ ->
        if (favIds.isEmpty()) {
            emptyList()
        } else {
            val localFavorites = runCatching {
                musicRepository.getFavoriteSongsOnce()
            }.getOrDefault(emptyList())
            val localById = localFavorites.associateBy { it.id }
            val snapshots = KalinCollectionStore.getFavoriteSnapshots(context)

            val merged = mutableListOf<Song>()
            val addedIds = mutableSetOf<String>()

            localFavorites.forEach { song ->
                if (addedIds.add(song.id)) {
                    merged.add(song.copy(isFavorite = true))
                }
            }

            favIds.forEach { id ->
                if (addedIds.contains(id)) return@forEach
                val snap = snapshots[id] ?: localById[id]
                if (snap != null && addedIds.add(id)) {
                    merged.add(snap.copy(isFavorite = true))
                }
            }

            merged.sortedByDescending { it.dateAdded }
        }
    }
        .flowOn(Dispatchers.IO)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    fun deleteDownloadedItem(entry: KalinCollectionDownload) {
        viewModelScope.launch(Dispatchers.IO) {
            val freedBytes = if (entry.item.isCloudOffline && !entry.cloudSourceUri.isNullOrBlank()) {
                val size = entry.item.sizeBytes
                runCatching { cloudOfflineRepository.remove(entry.cloudSourceUri) }
                if (entry.item.file.exists()) {
                    entry.item.file.delete()
                }
                size
            } else {
                val rawId = entry.item.song.id
                val videoId = if (rawId.startsWith("yt_")) {
                    rawId.removePrefix("yt_")
                } else {
                    entry.item.file.nameWithoutExtension
                }
                var freed = KalinCollectionStore.removeDownloadFiles(context, videoId)
                if (entry.item.file.exists()) {
                    freed += entry.item.file.length()
                    entry.item.file.delete()
                }
                freed
            }

            withContext(Dispatchers.Main) {
                Toast.makeText(
                    context,
                    "Eliminada (${formatKalinBytes(freedBytes)} liberados)",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    fun removeFavoriteSnapshot(songId: String) {
        KalinCollectionStore.removeFavoriteSnapshot(context, songId)
    }

    companion object {
        fun formatKalinBytes(bytes: Long): String {
            if (bytes <= 0L) return "0 KB"
            val kb = bytes / 1024.0
            val mb = kb / 1024.0
            val gb = mb / 1024.0
            return when {
                gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
                mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
                else -> String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
            }
        }
    }
}
