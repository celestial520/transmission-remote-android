package com.transmission.remote.core.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object Formatters {
    fun formatBytes(bytes: Long): String {
        if (bytes < 0) return "--"
        if (bytes < 1024L) return "$bytes B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB", "PB")
        var value = bytes.toDouble()
        var unitIdx = 0
        while (value >= 1024.0 && unitIdx < units.lastIndex) {
            value /= 1024.0
            unitIdx++
        }
        return if (value >= 100) {
            String.format(Locale.US, "%.1f %s", value, units[unitIdx])
        } else {
            String.format(Locale.US, "%.2f %s", value, units[unitIdx])
        }
    }

    fun formatFreeSpaceGb(bytes: Long): String {
        if (bytes < 0) return "--"
        val gb = bytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
        return if (gb >= 1024.0 * 10) {
            String.format(Locale.US, "%.1f GB (%.2f TB)", gb, gb / 1024.0)
        } else {
            String.format(Locale.US, "%.1f GB", gb)
        }
    }

    fun formatSpeed(bytesPerSecond: Long): String {
        if (bytesPerSecond <= 0L) return "0 B/s"
        return "${formatBytes(bytesPerSecond)}/s"
    }

    fun formatEta(etaSeconds: Long): String {
        if (etaSeconds < 0) return "未知"
        if (etaSeconds == 0L) return "已完成"
        val days = etaSeconds / 86400
        val hours = (etaSeconds % 86400) / 3600
        val minutes = (etaSeconds % 3600) / 60
        val seconds = etaSeconds % 60
        return when {
            days > 0 -> "${days}天 ${hours}小时"
            hours > 0 -> "${hours}小时 ${minutes}分"
            minutes > 0 -> "${minutes}分 ${seconds}秒"
            else -> "${seconds}秒"
        }
    }

    fun formatPercent(fraction: Double): String {
        val pct = (fraction.coerceIn(0.0, 1.0) * 100.0)
        return String.format(Locale.US, "%.1f%%", pct)
    }

    fun formatRatio(ratio: Double): String {
        if (ratio < 0) return "--"
        return String.format(Locale.US, "%.2f", abs(ratio))
    }

    fun formatEpochSeconds(epochSeconds: Long): String {
        if (epochSeconds <= 0L) return "--"
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        return sdf.format(Date(epochSeconds * 1000L))
    }

    fun formatLogTime(millis: Long): String {
        val sdf = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())
        return sdf.format(Date(millis))
    }

    fun formatMinutesOfDay(minutes: Int): String {
        val clamped = minutes.coerceIn(0, 1439)
        return String.format(Locale.US, "%02d:%02d", clamped / 60, clamped % 60)
    }
}
