package com.unshoo.pixelmusic.data.kalin

import android.content.Context
import coil.annotation.ExperimentalCoilApi
import coil.imageLoader
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class KalinStorageStats(
    val downloadsBytes: Long = 0L,
    val lyricsBytes: Long = 0L,
    val cacheBytes: Long = 0L
) {
    val totalBytes: Long
        get() = downloadsBytes + lyricsBytes + cacheBytes
}

/**
 * Computes real disk usage across Kalin Music downloads, cached offline lyrics,
 * and Coil/temp caches, and provides safe one-tap cleanup actions.
 */
object KalinStorageHelper {

    suspend fun computeStats(context: Context): KalinStorageStats = withContext(Dispatchers.IO) {
        val downloadsDir = File(context.filesDir, "kalin_downloads")
        val lyricsDir = File(context.filesDir, "lyrics")
        val downloads = directorySize(downloadsDir)
        val lyrics = directorySize(lyricsDir)
        val cache = directorySize(context.cacheDir)
        KalinStorageStats(
            downloadsBytes = downloads,
            lyricsBytes = lyrics,
            cacheBytes = cache
        )
    }

    @OptIn(ExperimentalCoilApi::class)
    suspend fun clearTempCache(context: Context): Long = withContext(Dispatchers.IO) {
        val before = directorySize(context.cacheDir)
        runCatching { context.imageLoader.memoryCache?.clear() }
        runCatching { context.imageLoader.diskCache?.clear() }
        runCatching { deleteChildren(context.cacheDir) }
        val downloadsDir = File(context.filesDir, "kalin_downloads")
        downloadsDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".part") }
            ?.forEach { it.delete() }
        val after = directorySize(context.cacheDir)
        (before - after).coerceAtLeast(0L)
    }

    suspend fun clearAllDownloads(context: Context): Long = withContext(Dispatchers.IO) {
        val downloadsDir = File(context.filesDir, "kalin_downloads")
        val freed = directorySize(downloadsDir)
        runCatching { deleteChildren(downloadsDir) }
        KalinCollectionStore.notifyExternalChange()
        freed
    }

    fun formatBytes(bytes: Long): String {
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

    private fun directorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        var total = 0L
        dir.walkTopDown().forEach { file ->
            if (file.isFile) {
                total += file.length()
            }
        }
        return total
    }

    private fun deleteChildren(dir: File) {
        if (!dir.isDirectory) return
        dir.listFiles()?.forEach { child ->
            runCatching { child.deleteRecursively() }
        }
    }
}
