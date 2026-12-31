package com.unshoo.pixelmusic.data.worker

import android.content.Context
import androidx.core.net.toUri
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.unshoo.pixelmusic.data.database.OfflineTrackDao
import com.unshoo.pixelmusic.data.jellyfin.JellyfinRepository
import com.unshoo.pixelmusic.data.navidrome.NavidromeRepository
import com.unshoo.pixelmusic.data.offline.CloudOfflineRepository
import com.unshoo.pixelmusic.data.offline.OfflineDownloadStatus
import com.unshoo.pixelmusic.data.stream.CloudStreamSecurity
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import timber.log.Timber
import kotlin.coroutines.coroutineContext

@HiltWorker
class CloudTrackDownloadWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val dao: OfflineTrackDao,
    private val navidromeRepository: NavidromeRepository,
    private val jellyfinRepository: JellyfinRepository,
    baseOkHttpClient: OkHttpClient
) : CoroutineWorker(appContext, workerParams) {
    private val client = baseOkHttpClient.newBuilder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val downloadId = inputData.getString(KEY_DOWNLOAD_ID)
            ?: return@withContext Result.failure()
        val attemptId = inputData.getString(KEY_ATTEMPT_ID)
            ?: return@withContext Result.failure()
        val sourceUri = inputData.getString(KEY_SOURCE_URI)
            ?: return@withContext Result.failure()
        val entity = dao.getByDownloadId(downloadId)
            ?: return@withContext Result.success()
        if (entity.attemptId != attemptId || entity.sourceUri != sourceUri) {
            return@withContext Result.success()
        }

        val now = System.currentTimeMillis()
        if (dao.updateState(
            downloadId = downloadId,
            attemptId = attemptId,
            state = OfflineDownloadStatus.DOWNLOADING.storageValue,
            bytesDownloaded = 0L,
            totalBytes = null,
            localPath = null,
            errorMessage = null,
            updatedAt = now
        ) == 0) return@withContext Result.success()

        val tempFile = CloudOfflineRepository.downloadDirectory(applicationContext)
            .resolve("${CloudOfflineRepository.attemptFileStem(downloadId, attemptId)}.part")
        var existingBytes = tempFile.takeIf { it.exists() && it.length() > 0L }?.length() ?: 0L
        if (existingBytes > CloudStreamSecurity.MAX_STREAM_CONTENT_LENGTH_BYTES) {
            tempFile.delete()
            existingBytes = 0L
        }
        var finalizedFile: File? = null

        try {
            val source = resolveSource(sourceUri)
            val requestBuilder = Request.Builder().url(source.url)
            source.headers.forEach { (name, value) -> requestBuilder.header(name, value) }
            if (existingBytes > 0L) {
                requestBuilder.header("Range", "bytes=$existingBytes-")
            }

            client.newCall(requestBuilder.get().build()).execute().use { response ->
                val isResumed = response.code == 206 && existingBytes > 0L
                if (!response.isSuccessful) {
                    if (response.code == 416) {
                        tempFile.delete()
                    }
                    throw DownloadHttpException(response.code)
                }
                if (!CloudStreamSecurity.isSupportedAudioContentType(response.header("Content-Type"))) {
                    throw IOException("Server returned a non-audio response")
                }
                if (!CloudStreamSecurity.isAcceptableContentLength(response.header("Content-Length"))) {
                    throw IOException("Audio file is too large")
                }

                val body = response.body
                val appendOffset = if (isResumed) existingBytes else 0L
                if (!isResumed && tempFile.exists()) {
                    tempFile.delete()
                }
                val contentRangeTotal = if (isResumed) {
                    response.header("Content-Range")?.substringAfter('/')?.trim()?.toLongOrNull()?.takeIf { it > 0L }
                } else {
                    null
                }
                val total = contentRangeTotal ?: body.contentLength().takeIf { it >= 0L }?.let { it + appendOffset }
                val extension = extensionFor(response.header("Content-Type"), entity.mimeType)
                val finalFile = CloudOfflineRepository.downloadDirectory(applicationContext)
                    .resolve(
                        "${CloudOfflineRepository.attemptFileStem(downloadId, attemptId)}.$extension"
                    )
                var copied = appendOffset
                var lastPublished = appendOffset

                body.byteStream().use { input ->
                    java.io.FileOutputStream(tempFile, isResumed).buffered(DOWNLOAD_BUFFER_BYTES).use { output ->
                        val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
                        while (true) {
                            coroutineContext.ensureActive()
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            copied += count
                            if (copied > CloudStreamSecurity.MAX_STREAM_CONTENT_LENGTH_BYTES) {
                                throw IOException("Audio file is too large")
                            }
                            if (copied - lastPublished >= PROGRESS_STEP_BYTES) {
                                publishProgress(downloadId, attemptId, copied, total)
                                lastPublished = copied
                            }
                        }
                        output.flush()
                    }
                }

                if (copied <= 0L) throw IOException("Downloaded file is empty")
                if (total != null && copied != total) {
                    throw IOException("Download ended early ($copied/$total bytes)")
                }
                coroutineContext.ensureActive()
                if (!dao.isCurrentAttempt(downloadId, attemptId)) {
                    throw StaleDownloadAttemptException()
                }
                finalFile.delete()
                if (!tempFile.renameTo(finalFile)) {
                    tempFile.copyTo(finalFile, overwrite = true)
                    tempFile.delete()
                }
                finalizedFile = finalFile
                coroutineContext.ensureActive()
                val completed = dao.updateState(
                    downloadId = downloadId,
                    attemptId = attemptId,
                    state = OfflineDownloadStatus.COMPLETE.storageValue,
                    bytesDownloaded = copied,
                    totalBytes = total ?: copied,
                    localPath = finalFile.absolutePath,
                    errorMessage = null,
                    updatedAt = System.currentTimeMillis()
                )
                if (completed == 0) {
                    finalFile.delete()
                }
                Result.success()
            }
        } catch (cancelled: CancellationException) {
            tempFile.delete()
            finalizedFile?.delete()
            throw cancelled
        } catch (_: StaleDownloadAttemptException) {
            tempFile.delete()
            finalizedFile?.delete()
            Result.success()
        } catch (error: Throwable) {
            finalizedFile?.delete()
            val shouldRetry = runAttemptCount < MAX_RETRIES &&
                (error is IOException || (error is DownloadHttpException && error.code >= 500))
            if (!shouldRetry) {
                tempFile.delete()
            }
            Timber.tag(TAG).w(error, "Cloud track download failed for %s", sourceUri)
            val savedPartial = if (shouldRetry && tempFile.exists()) tempFile.length() else 0L
            val updated = dao.updateState(
                downloadId = downloadId,
                attemptId = attemptId,
                state = if (shouldRetry) {
                    OfflineDownloadStatus.QUEUED.storageValue
                } else {
                    OfflineDownloadStatus.FAILED.storageValue
                },
                bytesDownloaded = savedPartial,
                totalBytes = null,
                localPath = null,
                errorMessage = error.message ?: error.javaClass.simpleName,
                updatedAt = System.currentTimeMillis()
            )
            when {
                updated == 0 -> Result.success()
                shouldRetry -> Result.retry()
                else -> Result.failure(
                    workDataOf(KEY_ERROR to (error.message ?: "Download failed"))
                )
            }
        }
    }

    private suspend fun publishProgress(
        downloadId: String,
        attemptId: String,
        copied: Long,
        total: Long?
    ) {
        val updated = dao.updateState(
            downloadId = downloadId,
            attemptId = attemptId,
            state = OfflineDownloadStatus.DOWNLOADING.storageValue,
            bytesDownloaded = copied,
            totalBytes = total,
            localPath = null,
            errorMessage = null,
            updatedAt = System.currentTimeMillis()
        )
        if (updated == 0) throw StaleDownloadAttemptException()
        setProgress(workDataOf(KEY_BYTES to copied, KEY_TOTAL_BYTES to (total ?: -1L)))
    }

    private fun resolveSource(sourceUri: String): DownloadSource {
        val parsed = sourceUri.toUri()
        val id = parsed.host ?: parsed.path?.removePrefix("/")
            ?: throw IOException("Cloud track identifier is missing")
        return when (parsed.scheme?.lowercase()) {
            "navidrome" -> {
                if (!CloudStreamSecurity.validateNavidromeSongId(id)) {
                    throw IOException("Invalid Navidrome track identifier")
                }
                DownloadSource(
                    url = navidromeRepository.getStreamUrl(id),
                    allowedHost = navidromeRepository.serverUrl
                )
            }
            "jellyfin" -> {
                if (!CloudStreamSecurity.validateJellyfinItemId(id)) {
                    throw IOException("Invalid Jellyfin track identifier")
                }
                DownloadSource(
                    url = jellyfinRepository.getStreamUrl(id),
                    headers = jellyfinRepository.getAuthorizationHeader()
                        ?.let { mapOf("Authorization" to it) }
                        .orEmpty(),
                    allowedHost = jellyfinRepository.serverUrl
                )
            }
            else -> throw IOException("Unsupported cloud provider")
        }.also { source ->
            val host = source.allowedHost
                ?.toHttpUrlOrNull()
                ?.host
                ?: throw IOException("Cloud account is not connected")
            if (!CloudStreamSecurity.isSafeRemoteStreamUrl(
                    url = source.url,
                    allowedHostSuffixes = setOf(host),
                    allowHttpForAllowedHosts = true
                )
            ) {
                throw IOException("Unsafe cloud download URL")
            }
        }
    }

    private fun extensionFor(responseType: String?, fallbackType: String?): String {
        val type = responseType?.substringBefore(';')?.lowercase()
            ?: fallbackType?.substringBefore(';')?.lowercase()
        return when (type) {
            "audio/flac", "audio/x-flac" -> "flac"
            "audio/ogg", "application/ogg" -> "ogg"
            "audio/opus" -> "opus"
            "audio/mp4", "audio/m4a", "audio/x-m4a", "application/mp4" -> "m4a"
            "audio/aac", "audio/aacp" -> "aac"
            "audio/wav", "audio/x-wav" -> "wav"
            "audio/webm" -> "webm"
            else -> "mp3"
        }
    }

    private data class DownloadSource(
        val url: String,
        val headers: Map<String, String> = emptyMap(),
        val allowedHost: String?
    )

    private class DownloadHttpException(val code: Int) : IOException("Server returned HTTP $code")
    private class StaleDownloadAttemptException : Exception()

    companion object {
        const val TAG = "cloud_track_download"
        const val KEY_DOWNLOAD_ID = "download_id"
        const val KEY_ATTEMPT_ID = "attempt_id"
        const val KEY_SOURCE_URI = "source_uri"
        const val KEY_BYTES = "bytes"
        const val KEY_TOTAL_BYTES = "total_bytes"
        const val KEY_ERROR = "error"
        private const val PROGRESS_STEP_BYTES = 256L * 1024L
        private const val DOWNLOAD_BUFFER_BYTES = 128 * 1024
        private const val MAX_RETRIES = 4
    }
}
