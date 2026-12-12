package com.transmission.remote.core.network

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

sealed interface ApkDownloadEvent {
    data class Progress(
        val downloadedBytes: Long,
        val totalBytes: Long,
        val fraction: Float
    ) : ApkDownloadEvent

    data class Completed(val file: File) : ApkDownloadEvent
    data class Failed(val message: String) : ApkDownloadEvent
}

object ApkDownloader {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun download(
        url: String,
        targetDir: File,
        fileName: String = "Transmission-update.apk",
        expectedSizeBytes: Long = 0L
    ): Flow<ApkDownloadEvent> = flow {
        if (!targetDir.exists()) {
            targetDir.mkdirs()
        }
        val finalFile = File(targetDir, fileName)
        val tempFile = File(targetDir, "$fileName.tmp")
        if (tempFile.exists()) tempFile.delete()
        if (finalFile.exists()) finalFile.delete()

        try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Transmission-Android-Updater")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    emit(ApkDownloadEvent.Failed("下载失败：HTTP ${response.code}"))
                    return@flow
                }
                val body = response.body ?: run {
                    emit(ApkDownloadEvent.Failed("下载失败：响应体为空"))
                    return@flow
                }

                val contentLength = body.contentLength().takeIf { it > 0L } ?: expectedSizeBytes
                var downloaded = 0L
                var lastEmitTime = 0L
                val buffer = ByteArray(16 * 1024)

                emit(
                    ApkDownloadEvent.Progress(
                        downloadedBytes = 0L,
                        totalBytes = contentLength,
                        fraction = if (contentLength > 0L) 0f else -1f
                    )
                )

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read

                            val now = System.currentTimeMillis()
                            if (now - lastEmitTime >= 60L || (contentLength in 1..downloaded)) {
                                lastEmitTime = now
                                val fraction = if (contentLength > 0L) {
                                    (downloaded.toFloat() / contentLength.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    -1f
                                }
                                emit(ApkDownloadEvent.Progress(downloaded, contentLength, fraction))
                            }
                        }
                        output.flush()
                    }
                }

                if (!tempFile.renameTo(finalFile)) {
                    tempFile.copyTo(finalFile, overwrite = true)
                    tempFile.delete()
                }
                emit(ApkDownloadEvent.Progress(downloaded, contentLength.coerceAtLeast(downloaded), 1f))
                emit(ApkDownloadEvent.Completed(finalFile))
            }
        } catch (e: CancellationException) {
            tempFile.delete()
            throw e
        } catch (e: Exception) {
            tempFile.delete()
            emit(ApkDownloadEvent.Failed(e.message ?: "下载过程发生网络异常"))
        }
    }.flowOn(Dispatchers.IO)
}
