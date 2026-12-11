package com.transmission.remote.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.transmission.remote.TransmissionApp
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class TorrentCompletionWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? TransmissionApp ?: return Result.success()
        val container = app.container
        val prefs = container.preferencesRepository.preferences.first()
        if (!prefs.notificationsEnabled) return Result.success()

        val servers = container.preferencesRepository.servers.first()
        val activeId = container.preferencesRepository.activeServerId.first()
        val server = servers.firstOrNull { it.id == activeId } ?: servers.firstOrNull()
            ?: return Result.success()

        return try {
            val torrents = container.rpcClient.getTorrents(server, detailed = false)
            val completedTorrents = torrents.filter { it.isCompleted }
            val currentKeys = completedTorrents.map { "${it.id}:${it.hashString}" }.toSet()
            val knownKeys = container.preferencesRepository.getNotifiedTorrentKeys(server.id)

            if (knownKeys.isNotEmpty()) {
                val newlyCompleted = completedTorrents.filter {
                    "${it.id}:${it.hashString}" !in knownKeys
                }
                newlyCompleted.forEach { torrent ->
                    NotificationHelper.notifyTorrentCompleted(applicationContext, server.name, torrent)
                    container.logRepository.info("通知", "后台检测到下载完成: ${torrent.name}")
                }
            }
            // Merge so first-run seeds existing completed torrents without spamming
            container.preferencesRepository.saveNotifiedTorrentKeys(server.id, knownKeys + currentKeys)
            Result.success()
        } catch (e: Exception) {
            container.logRepository.warn("Worker", "后台检查种子完成状态失败: ${e.message}")
            Result.retry()
        }
    }

    companion object {
        private const val WORK_NAME = "transmission_completion_check"

        fun scheduleOrCancel(context: Context, enabled: Boolean) {
            val manager = WorkManager.getInstance(context)
            if (!enabled) {
                manager.cancelUniqueWork(WORK_NAME)
                return
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<TorrentCompletionWorker>(
                15, TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .build()

            manager.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
