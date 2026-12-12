package com.transmission.remote

import android.app.Application
import com.transmission.remote.core.data.LogRepository
import com.transmission.remote.core.data.PreferencesRepository
import com.transmission.remote.core.network.TransmissionRpcClient
import com.transmission.remote.core.util.Formatters
import com.transmission.remote.worker.NotificationHelper
import com.transmission.remote.worker.TorrentCompletionWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File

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
        surfaceLastCrashIfAny()
        installCrashHandler()
        container.logRepository.info("App", "Transmission 已启动")

        appScope.launch {
            val prefs = container.preferencesRepository.preferences.first()
            TorrentCompletionWorker.scheduleOrCancel(this@TransmissionApp, prefs.notificationsEnabled)
        }
    }

    private fun surfaceLastCrashIfAny() {
        runCatching {
            val crashFile = File(filesDir, CRASH_LOG_FILE)
            if (crashFile.exists()) {
                val content = crashFile.readText(Charsets.UTF_8)
                if (content.isNotBlank()) {
                    container.logRepository.error(
                        tag = "Crash",
                        message = "检测到上次异常闪退日志（点击展开查看堆栈）",
                        details = content.take(4000)
                    )
                }
                crashFile.delete()
            }
        }
    }

    private fun installCrashHandler() {
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val crashFile = File(filesDir, CRASH_LOG_FILE)
                val time = Formatters.formatLogTime(System.currentTimeMillis())
                val report = buildString {
                    appendLine("时间: $time")
                    appendLine("线程: ${thread.name}")
                    appendLine(throwable.stackTraceToString())
                }
                crashFile.writeText(report, Charsets.UTF_8)
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    companion object {
        private const val CRASH_LOG_FILE = "last_crash.log"
    }
}
