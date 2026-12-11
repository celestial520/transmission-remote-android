package com.transmission.remote.core.model

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class ServerConfig(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val host: String,
    val port: Int = 9091,
    val rpcPath: String = "/transmission/rpc",
    val useHttps: Boolean = false,
    val trustSelfSigned: Boolean = false,
    val username: String = "",
    val password: String = "",
    val defaultDownloadDir: String = ""
) {
    fun buildRpcUrl(): String {
        val scheme = if (useHttps) "https" else "http"
        val cleanHost = host.trim().removePrefix("http://").removePrefix("https://").trimEnd('/')
        val cleanPath = if (rpcPath.startsWith("/")) rpcPath else "/$rpcPath"
        return "$scheme://$cleanHost:$port$cleanPath"
    }

    fun avatarLetter(): String = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "T"
}

@Serializable
enum class ThemeMode(val label: String) {
    AUTO("自动模式"),
    LIGHT("白天模式"),
    DARK("夜间模式");

    fun next(): ThemeMode = when (this) {
        AUTO -> LIGHT
        LIGHT -> DARK
        DARK -> AUTO
    }
}

@Serializable
enum class AppColorPalette(
    val label: String,
    val seedHex: Long
) {
    SLATE_TEAL("海蓝青", 0xFF456173),
    AURORA_VIOLET("极光紫", 0xFF6750A4),
    CORAL_CRIMSON("珊瑚红", 0xFFD94A4A),
    FOREST_GREEN("森林绿", 0xFF2E7D5B),
    AMBER_GOLD("琥珀金", 0xFFB86E00)
}

@Serializable
enum class SortOption(val label: String) {
    QUEUE_ORDER("队列顺序"),
    ACTIVITY("Activity"),
    ADDED_DATE("添加日期"),
    LAST_ACTIVITY("最后活动"),
    NAME("名称"),
    PROGRESS("进度"),
    SIZE("大小"),
    STATE("State"),
    ETA("剩余时间"),
    RATIO("分享率")
}

enum class TorrentFilter(val label: String) {
    ALL("全部"),
    DOWNLOADING("下载中"),
    SEEDING("做种中"),
    ACTIVE("活动中"),
    PAUSED("已暂停"),
    COMPLETED("已完成"),
    ERROR("错误")
}

enum class TorrentStatus(val code: Int, val label: String) {
    STOPPED(0, "已暂停"),
    CHECK_WAIT(1, "等待校验"),
    CHECK(2, "校验中"),
    DOWNLOAD_WAIT(3, "等待下载"),
    DOWNLOAD(4, "下载中"),
    SEED_WAIT(5, "等待做种"),
    SEED(6, "做种中");

    companion object {
        fun fromCode(code: Int): TorrentStatus = entries.firstOrNull { it.code == code } ?: STOPPED
    }
}

data class Torrent(
    val id: Long,
    val name: String,
    val status: TorrentStatus,
    val percentDone: Double,
    val metadataPercentComplete: Double = 1.0,
    val totalSize: Long,
    val sizeWhenDone: Long,
    val leftUntilDone: Long,
    val downloadedEver: Long,
    val uploadedEver: Long,
    val rateDownload: Long,
    val rateUpload: Long,
    val eta: Long,
    val uploadRatio: Double,
    val addedDate: Long,
    val activityDate: Long,
    val doneDate: Long,
    val queuePosition: Int,
    val downloadDir: String,
    val error: Int = 0,
    val errorString: String = "",
    val hashString: String = "",
    val creator: String = "",
    val comment: String = "",
    val labels: List<String> = emptyList(),
    val peersConnected: Int = 0,
    val peersGettingFromUs: Int = 0,
    val peersSendingToUs: Int = 0,
    val bandwidthPriority: Int = 0,
    val downloadLimited: Boolean = false,
    val downloadLimit: Long = 0,
    val uploadLimited: Boolean = false,
    val uploadLimit: Long = 0,
    val seedRatioLimit: Double = 2.0,
    val seedRatioMode: Int = 0,
    val files: List<TorrentFileItem> = emptyList(),
    val trackers: List<TorrentTrackerItem> = emptyList(),
    val peers: List<TorrentPeerItem> = emptyList()
) {
    val isDownloading: Boolean
        get() = status == TorrentStatus.DOWNLOAD || status == TorrentStatus.DOWNLOAD_WAIT

    val isSeeding: Boolean
        get() = status == TorrentStatus.SEED || status == TorrentStatus.SEED_WAIT

    val isPaused: Boolean
        get() = status == TorrentStatus.STOPPED

    val isActive: Boolean
        get() = rateDownload > 0 || rateUpload > 0

    val isCompleted: Boolean
        get() = leftUntilDone == 0L && sizeWhenDone > 0L

    val hasError: Boolean
        get() = error != 0 || errorString.isNotBlank()
}

data class TorrentFileItem(
    val index: Int,
    val name: String,
    val length: Long,
    val bytesCompleted: Long,
    val wanted: Boolean,
    val priority: Int // -1 = low, 0 = normal, 1 = high
) {
    val progress: Float
        get() = if (length > 0) (bytesCompleted.toFloat() / length.toFloat()).coerceIn(0f, 1f) else 1f
}

data class TorrentTrackerItem(
    val id: Long,
    val announce: String,
    val tier: Int,
    val lastAnnounceResult: String = "",
    val lastAnnounceSucceeded: Boolean = true,
    val seederCount: Int = -1,
    val leecherCount: Int = -1
)

data class TorrentPeerItem(
    val address: String,
    val port: Int,
    val clientName: String,
    val progress: Double,
    val rateToClient: Long,
    val rateToPeer: Long,
    val flagStr: String
)

data class SessionSettings(
    val version: String = "",
    val downloadDir: String = "",
    val downloadDirFreeSpace: Long = -1L,
    val incompleteDir: String = "",
    val incompleteDirEnabled: Boolean = false,
    val speedLimitDown: Long = 0,
    val speedLimitDownEnabled: Boolean = false,
    val speedLimitUp: Long = 0,
    val speedLimitUpEnabled: Boolean = false,
    val altSpeedDown: Long = 50,
    val altSpeedUp: Long = 50,
    val altSpeedEnabled: Boolean = false,
    val altSpeedTimeEnabled: Boolean = false,
    val altSpeedTimeBegin: Int = 540, // minutes from midnight (09:00)
    val altSpeedTimeEnd: Int = 1020, // 17:00
    val altSpeedTimeDay: Int = 127,
    val seedRatioLimit: Double = 2.0,
    val seedRatioLimited: Boolean = false,
    val peerPort: Int = 51413,
    val peerPortRandomOnStart: Boolean = false,
    val portForwardingEnabled: Boolean = true,
    val encryption: String = "preferred",
    val dhtEnabled: Boolean = true,
    val pexEnabled: Boolean = true,
    val lpdEnabled: Boolean = false,
    val utpEnabled: Boolean = true,
    val downloadQueueEnabled: Boolean = true,
    val downloadQueueSize: Int = 5,
    val seedQueueEnabled: Boolean = false,
    val seedQueueSize: Int = 10
)

data class SessionStats(
    val activeTorrentCount: Int = 0,
    val torrentCount: Int = 0,
    val pausedTorrentCount: Int = 0,
    val downloadSpeed: Long = 0L,
    val uploadSpeed: Long = 0L
)

enum class LogLevel(val label: String) {
    RPC("RPC"),
    INFO("信息"),
    WARN("警告"),
    ERROR("错误")
}

data class AppLogEntry(
    val id: String = UUID.randomUUID().toString(),
    val timestampMillis: Long = System.currentTimeMillis(),
    val level: LogLevel,
    val tag: String,
    val message: String,
    val details: String? = null
)

@Serializable
data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.AUTO,
    val useDynamicColor: Boolean = true,
    val colorPalette: AppColorPalette = AppColorPalette.SLATE_TEAL,
    val updateIntervalSeconds: Int = 5,
    val notificationsEnabled: Boolean = true,
    val showAddFab: Boolean = true,
    val sortOption: SortOption = SortOption.ADDED_DATE,
    val sortAscending: Boolean = true,
    val startAddedTorrents: Boolean = true,
    val showAddOptionsDialog: Boolean = true,
    val savedDirectories: List<String> = emptyList()
)

data class LabelSummary(
    val name: String,
    val count: Int,
    val totalSize: Long,
    val activeCount: Int
)
