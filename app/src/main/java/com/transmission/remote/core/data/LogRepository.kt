package com.transmission.remote.core.data

import com.transmission.remote.core.model.AppLogEntry
import com.transmission.remote.core.model.LogLevel
import com.transmission.remote.core.network.RpcLogger
import com.transmission.remote.core.util.Formatters
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class LogRepository : RpcLogger {
    private val _logs = MutableStateFlow<List<AppLogEntry>>(emptyList())
    val logs: StateFlow<List<AppLogEntry>> = _logs.asStateFlow()

    override fun log(level: LogLevel, tag: String, message: String, details: String?) {
        val entry = AppLogEntry(
            level = level,
            tag = tag,
            message = message,
            details = details
        )
        _logs.update { current ->
            val updated = listOf(entry) + current
            if (updated.size > MAX_LOG_ENTRIES) updated.take(MAX_LOG_ENTRIES) else updated
        }
    }

    fun info(tag: String, message: String, details: String? = null) =
        log(LogLevel.INFO, tag, message, details)

    fun warn(tag: String, message: String, details: String? = null) =
        log(LogLevel.WARN, tag, message, details)

    fun error(tag: String, message: String, details: String? = null) =
        log(LogLevel.ERROR, tag, message, details)

    fun clear() {
        _logs.value = emptyList()
        info("Log", "日志已清空")
    }

    fun exportAsText(): String = _logs.value.joinToString("\n") { entry ->
        val time = Formatters.formatLogTime(entry.timestampMillis)
        val detailSuffix = entry.details?.let { "\n  详情: $it" }.orEmpty()
        "[$time][${entry.level.label}][${entry.tag}] ${entry.message}$detailSuffix"
    }

    companion object {
        private const val MAX_LOG_ENTRIES = 500
    }
}
