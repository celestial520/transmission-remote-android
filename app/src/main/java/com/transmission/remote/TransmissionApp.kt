package com.transmission.remote

import android.app.Application
import com.transmission.remote.core.data.LogRepository
import com.transmission.remote.core.data.PreferencesRepository
import com.transmission.remote.core.network.TransmissionRpcClient
import com.transmission.remote.worker.NotificationHelper
import com.transmission.remote.worker.TorrentCompletionWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    val logRepository = LogRepository()
    val preferencesRepository = PreferencesRepository(application)
    val rpcClient = TransmissionRpcClient(logRepository)
}

class TransmissionApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationHelper.ensureChannels(this)
        container.logRepository.info("App", "Transmission Remote 已启动")

        appScope.launch {
            val prefs = container.preferencesRepository.preferences.first()
            TorrentCompletionWorker.scheduleOrCancel(this@TransmissionApp, prefs.notificationsEnabled)
        }
    }
}
