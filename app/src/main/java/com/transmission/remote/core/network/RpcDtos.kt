package com.transmission.remote.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

@Serializable
data class RpcRequest(
    val method: String,
    val arguments: JsonObject? = null,
    val tag: Int? = null
)

@Serializable
data class RpcResponse(
    val result: String,
    val arguments: JsonObject? = null,
    val tag: Int? = null
)

@Serializable
data class TorrentGetResponseArgs(
    val torrents: List<TorrentDto> = emptyList()
)

@Serializable
data class TorrentDto(
    val id: Long,
    val name: String = "",
    val status: Int = 0,
    val percentDone: Double = 0.0,
    val metadataPercentComplete: Double = 1.0,
    val totalSize: Long = 0L,
    val sizeWhenDone: Long = 0L,
    val leftUntilDone: Long = 0L,
    val downloadedEver: Long = 0L,
    val uploadedEver: Long = 0L,
    val rateDownload: Long = 0L,
    val rateUpload: Long = 0L,
    val eta: Long = -1L,
    val uploadRatio: Double = -1.0,
    val addedDate: Long = 0L,
    val activityDate: Long = 0L,
    val doneDate: Long = 0L,
    val queuePosition: Int = 0,
    val downloadDir: String = "",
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
    val downloadLimit: Long = 0L,
    val uploadLimited: Boolean = false,
    val uploadLimit: Long = 0L,
    val seedRatioLimit: Double = 2.0,
    val seedRatioMode: Int = 0,
    val files: List<TorrentFileDto> = emptyList(),
    val fileStats: List<TorrentFileStatsDto> = emptyList(),
    val trackers: List<TorrentTrackerDto> = emptyList(),
    val trackerStats: List<TorrentTrackerStatsDto> = emptyList(),
    val peers: List<TorrentPeerDto> = emptyList()
)

@Serializable
data class TorrentFileDto(
    val name: String = "",
    val length: Long = 0L,
    val bytesCompleted: Long = 0L
)

@Serializable
data class TorrentFileStatsDto(
    val wanted: Boolean = true,
    val priority: Int = 0,
    val bytesCompleted: Long = 0L
)

@Serializable
data class TorrentTrackerDto(
    val id: Long = 0L,
    val announce: String = "",
    val tier: Int = 0
)

@Serializable
data class TorrentTrackerStatsDto(
    val id: Long = 0L,
    val announce: String = "",
    val tier: Int = 0,
    val lastAnnounceResult: String = "",
    val lastAnnounceSucceeded: Boolean = true,
    val seederCount: Int = -1,
    val leecherCount: Int = -1
)

@Serializable
data class TorrentPeerDto(
    val address: String = "",
    val port: Int = 0,
    val clientName: String = "",
    val progress: Double = 0.0,
    val rateToClient: Long = 0L,
    val rateToPeer: Long = 0L,
    val flagStr: String = ""
)

@Serializable
data class SessionDto(
    val version: String = "",
    @SerialName("download-dir") val downloadDir: String = "",
    @SerialName("download-dir-free-space") val downloadDirFreeSpace: Long = -1L,
    @SerialName("incomplete-dir") val incompleteDir: String = "",
    @SerialName("incomplete-dir-enabled") val incompleteDirEnabled: Boolean = false,
    @SerialName("speed-limit-down") val speedLimitDown: Long = 0L,
    @SerialName("speed-limit-down-enabled") val speedLimitDownEnabled: Boolean = false,
    @SerialName("speed-limit-up") val speedLimitUp: Long = 0L,
    @SerialName("speed-limit-up-enabled") val speedLimitUpEnabled: Boolean = false,
    @SerialName("alt-speed-down") val altSpeedDown: Long = 50L,
    @SerialName("alt-speed-up") val altSpeedUp: Long = 50L,
    @SerialName("alt-speed-enabled") val altSpeedEnabled: Boolean = false,
    @SerialName("alt-speed-time-enabled") val altSpeedTimeEnabled: Boolean = false,
    @SerialName("alt-speed-time-begin") val altSpeedTimeBegin: Int = 540,
    @SerialName("alt-speed-time-end") val altSpeedTimeEnd: Int = 1020,
    @SerialName("alt-speed-time-day") val altSpeedTimeDay: Int = 127,
    val seedRatioLimit: Double = 2.0,
    val seedRatioLimited: Boolean = false,
    @SerialName("peer-port") val peerPort: Int = 51413,
    @SerialName("peer-port-random-on-start") val peerPortRandomOnStart: Boolean = false,
    @SerialName("port-forwarding-enabled") val portForwardingEnabled: Boolean = true,
    val encryption: String = "preferred",
    @SerialName("dht-enabled") val dhtEnabled: Boolean = true,
    @SerialName("pex-enabled") val pexEnabled: Boolean = true,
    @SerialName("lpd-enabled") val lpdEnabled: Boolean = false,
    @SerialName("utp-enabled") val utpEnabled: Boolean = true,
    @SerialName("download-queue-enabled") val downloadQueueEnabled: Boolean = true,
    @SerialName("download-queue-size") val downloadQueueSize: Int = 5,
    @SerialName("seed-queue-enabled") val seedQueueEnabled: Boolean = false,
    @SerialName("seed-queue-size") val seedQueueSize: Int = 10
)

@Serializable
data class SessionStatsDto(
    val activeTorrentCount: Int = 0,
    val torrentCount: Int = 0,
    val pausedTorrentCount: Int = 0,
    val downloadSpeed: Long = 0L,
    val uploadSpeed: Long = 0L
)

@Serializable
data class FreeSpaceDto(
    val path: String = "",
    @SerialName("size-bytes") val sizeBytes: Long = -1L
)

@Serializable
data class TorrentAddResultDto(
    @SerialName("torrent-added") val torrentAdded: TorrentAddedItemDto? = null,
    @SerialName("torrent-duplicate") val torrentDuplicate: TorrentAddedItemDto? = null
)

@Serializable
data class TorrentAddedItemDto(
    val id: Long = 0L,
    val name: String = "",
    val hashString: String = ""
)
