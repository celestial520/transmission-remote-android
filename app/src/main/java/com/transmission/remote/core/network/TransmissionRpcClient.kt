package com.transmission.remote.core.network

import com.transmission.remote.core.model.LogLevel
import com.transmission.remote.core.model.ServerConfig
import com.transmission.remote.core.model.SessionSettings
import com.transmission.remote.core.model.SessionStats
import com.transmission.remote.core.model.Torrent
import com.transmission.remote.core.model.TorrentFileItem
import com.transmission.remote.core.model.TorrentPeerItem
import com.transmission.remote.core.model.TorrentStatus
import com.transmission.remote.core.model.TorrentTrackerItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

class TransmissionRpcException(
    message: String,
    val httpCode: Int? = null
) : Exception(message)

interface RpcLogger {
    fun log(level: LogLevel, tag: String, message: String, details: String? = null)
}

class TransmissionRpcClient(
    private val logger: RpcLogger
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
        coerceInputValues = true
    }

    private val sessionIdCache = ConcurrentHashMap<String, String>()
    @Volatile
    private var unsafeClientCreated = false

    private val baseClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val unsafeClient: OkHttpClient by lazy {
        unsafeClientCreated = true
        val trustAllCerts = arrayOf<TrustManager>(
            object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) = Unit
                override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) = Unit
                override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            }
        )
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, trustAllCerts, SecureRandom())
        }
        baseClient.newBuilder()
            .sslSocketFactory(sslContext.socketFactory, trustAllCerts[0] as X509TrustManager)
            .hostnameVerifier { _, _ -> true }
            .build()
    }

    fun evictIdleConnections() {
        baseClient.connectionPool.evictAll()
        if (unsafeClientCreated) {
            unsafeClient.connectionPool.evictAll()
        }
    }

    private fun clientFor(server: ServerConfig): OkHttpClient =
        if (server.useHttps && server.trustSelfSigned) unsafeClient else baseClient

    private suspend fun executeRpc(
        server: ServerConfig,
        method: String,
        arguments: JsonObject? = null
    ): JsonObject? = withContext(Dispatchers.IO) {
        val url = server.buildRpcUrl()
        val payload = json.encodeToString(RpcRequest(method = method, arguments = arguments))
        val mediaType = "application/json; charset=utf-8".toMediaType()
        val client = clientFor(server)

        var lastError: Exception? = null
        val startTime = System.currentTimeMillis()
        val maxAttempts = 3

        repeat(maxAttempts) { attempt ->
            val requestBuilder = Request.Builder()
                .url(url)
                .post(payload.toRequestBody(mediaType))
                .header("Content-Type", "application/json")

            sessionIdCache[server.id]?.let { sid ->
                requestBuilder.header("X-Transmission-Session-Id", sid)
            }

            if (server.username.isNotBlank() || server.password.isNotBlank()) {
                requestBuilder.header("Authorization", Credentials.basic(server.username, server.password))
            }

            try {
                client.newCall(requestBuilder.build()).execute().use { response ->
                    val elapsed = System.currentTimeMillis() - startTime
                    if (response.code == 409) {
                        val newSessionId = response.header("X-Transmission-Session-Id")
                        if (!newSessionId.isNullOrBlank()) {
                            sessionIdCache[server.id] = newSessionId
                            logger.log(
                                LogLevel.RPC,
                                "RPC",
                                "[$method] 获取新 Session-Id，准备重试 (${elapsed}ms)"
                            )
                            return@repeat
                        }
                    }

                    if (response.code == 401 || response.code == 403) {
                        val msg = "认证失败 (HTTP ${response.code})，请检查用户名或密码"
                        logger.log(LogLevel.ERROR, "RPC", "[$method] $msg", url)
                        throw TransmissionRpcException(msg, response.code)
                    }

                    val bodyStr = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val msg = "HTTP ${response.code}: ${response.message}"
                        logger.log(LogLevel.ERROR, "RPC", "[$method] $msg", bodyStr.take(400))
                        throw TransmissionRpcException(msg, response.code)
                    }

                    val rpcResp = json.decodeFromString<RpcResponse>(bodyStr)
                    if (rpcResp.result != "success") {
                        val msg = "RPC 返回错误: ${rpcResp.result}"
                        logger.log(LogLevel.ERROR, "RPC", "[$method] $msg", bodyStr.take(400))
                        throw TransmissionRpcException(msg)
                    }

                    if (method != "torrent-get" && method != "session-stats") {
                        logger.log(LogLevel.RPC, "RPC", "[$method] 成功 (${elapsed}ms)")
                    }
                    return@withContext rpcResp.arguments
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: TransmissionRpcException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                // Evict stale pooled socket (common when app returns from background or network switches)
                client.connectionPool.evictAll()
                if (attempt == maxAttempts - 1) {
                    logger.log(
                        LogLevel.ERROR,
                        "RPC",
                        "[$method] 连接异常: ${e.message ?: e::class.java.simpleName}",
                        "$url\n${e.stackTraceToString().take(400)}"
                    )
                    throw TransmissionRpcException(e.message ?: "网络连接失败")
                }
            }
        }
        throw TransmissionRpcException(lastError?.message ?: "Transmission Session 握手失败")
    }

    suspend fun getSession(server: ServerConfig): SessionSettings {
        val args = executeRpc(server, "session-get") ?: JsonObject(emptyMap())
        val dto = json.decodeFromJsonElement<SessionDto>(args)
        return SessionSettings(
            version = dto.version,
            downloadDir = dto.downloadDir,
            downloadDirFreeSpace = dto.downloadDirFreeSpace,
            incompleteDir = dto.incompleteDir,
            incompleteDirEnabled = dto.incompleteDirEnabled,
            speedLimitDown = dto.speedLimitDown,
            speedLimitDownEnabled = dto.speedLimitDownEnabled,
            speedLimitUp = dto.speedLimitUp,
            speedLimitUpEnabled = dto.speedLimitUpEnabled,
            altSpeedDown = dto.altSpeedDown,
            altSpeedUp = dto.altSpeedUp,
            altSpeedEnabled = dto.altSpeedEnabled,
            altSpeedTimeEnabled = dto.altSpeedTimeEnabled,
            altSpeedTimeBegin = dto.altSpeedTimeBegin,
            altSpeedTimeEnd = dto.altSpeedTimeEnd,
            altSpeedTimeDay = dto.altSpeedTimeDay,
            seedRatioLimit = dto.seedRatioLimit,
            seedRatioLimited = dto.seedRatioLimited,
            peerPort = dto.peerPort,
            peerPortRandomOnStart = dto.peerPortRandomOnStart,
            portForwardingEnabled = dto.portForwardingEnabled,
            encryption = dto.encryption,
            dhtEnabled = dto.dhtEnabled,
            pexEnabled = dto.pexEnabled,
            lpdEnabled = dto.lpdEnabled,
            utpEnabled = dto.utpEnabled,
            downloadQueueEnabled = dto.downloadQueueEnabled,
            downloadQueueSize = dto.downloadQueueSize,
            seedQueueEnabled = dto.seedQueueEnabled,
            seedQueueSize = dto.seedQueueSize
        )
    }

    suspend fun setSession(server: ServerConfig, arguments: JsonObject) {
        executeRpc(server, "session-set", arguments)
    }

    suspend fun getSessionStats(server: ServerConfig): SessionStats {
        val args = executeRpc(server, "session-stats") ?: JsonObject(emptyMap())
        val dto = json.decodeFromJsonElement<SessionStatsDto>(args)
        return SessionStats(
            activeTorrentCount = dto.activeTorrentCount,
            torrentCount = dto.torrentCount,
            pausedTorrentCount = dto.pausedTorrentCount,
            downloadSpeed = dto.downloadSpeed,
            uploadSpeed = dto.uploadSpeed
        )
    }

    suspend fun getFreeSpace(server: ServerConfig, path: String): Long {
        val args = buildJsonObject { put("path", JsonPrimitive(path)) }
        val result = executeRpc(server, "free-space", args) ?: return -1L
        return json.decodeFromJsonElement<FreeSpaceDto>(result).sizeBytes
    }

    suspend fun getTorrents(
        server: ServerConfig,
        ids: List<Long>? = null,
        detailed: Boolean = false
    ): List<Torrent> {
        val fields = buildList {
            addAll(SUMMARY_FIELDS)
            if (detailed) addAll(DETAIL_FIELDS)
        }
        val args = buildJsonObject {
            put("fields", JsonArray(fields.map { JsonPrimitive(it) }))
            if (!ids.isNullOrEmpty()) {
                put("ids", JsonArray(ids.map { JsonPrimitive(it) }))
            }
        }
        val result = executeRpc(server, "torrent-get", args) ?: return emptyList()
        val resp = json.decodeFromJsonElement<TorrentGetResponseArgs>(result)
        return resp.torrents.map { it.toDomain() }
    }

    suspend fun addTorrent(
        server: ServerConfig,
        filenameOrMagnet: String? = null,
        metainfoBase64: String? = null,
        downloadDir: String? = null,
        paused: Boolean = false,
        bandwidthPriority: Int = 0,
        labels: List<String> = emptyList()
    ): TorrentAddedItemDto? {
        val args = buildJsonObject {
            if (!filenameOrMagnet.isNullOrBlank()) {
                put("filename", JsonPrimitive(filenameOrMagnet.trim()))
            }
            if (!metainfoBase64.isNullOrBlank()) {
                put("metainfo", JsonPrimitive(metainfoBase64))
            }
            if (!downloadDir.isNullOrBlank()) {
                put("download-dir", JsonPrimitive(downloadDir.trim()))
            }
            put("paused", JsonPrimitive(paused))
            put("bandwidthPriority", JsonPrimitive(bandwidthPriority))
            if (labels.isNotEmpty()) {
                put("labels", JsonArray(labels.map { JsonPrimitive(it) }))
            }
        }
        val result = executeRpc(server, "torrent-add", args) ?: return null
        val parsed = json.decodeFromJsonElement<TorrentAddResultDto>(result)
        return parsed.torrentAdded ?: parsed.torrentDuplicate
    }

    suspend fun startTorrents(server: ServerConfig, ids: List<Long>) {
        executeRpc(server, "torrent-start", idsObject(ids))
    }

    suspend fun startNowTorrents(server: ServerConfig, ids: List<Long>) {
        executeRpc(server, "torrent-start-now", idsObject(ids))
    }

    suspend fun stopTorrents(server: ServerConfig, ids: List<Long>) {
        executeRpc(server, "torrent-stop", idsObject(ids))
    }

    suspend fun verifyTorrents(server: ServerConfig, ids: List<Long>) {
        executeRpc(server, "torrent-verify", idsObject(ids))
    }

    suspend fun reannounceTorrents(server: ServerConfig, ids: List<Long>) {
        executeRpc(server, "torrent-reannounce", idsObject(ids))
    }

    suspend fun removeTorrents(server: ServerConfig, ids: List<Long>, deleteLocalData: Boolean) {
        val args = buildJsonObject {
            if (ids.isNotEmpty()) {
                put("ids", JsonArray(ids.map { JsonPrimitive(it) }))
            }
            put("delete-local-data", JsonPrimitive(deleteLocalData))
        }
        executeRpc(server, "torrent-remove", args)
    }

    suspend fun setTorrentLocation(
        server: ServerConfig,
        ids: List<Long>,
        location: String,
        move: Boolean
    ) {
        val args = buildJsonObject {
            put("ids", JsonArray(ids.map { JsonPrimitive(it) }))
            put("location", JsonPrimitive(location.trim()))
            put("move", JsonPrimitive(move))
        }
        executeRpc(server, "torrent-set-location", args)
    }

    suspend fun setTorrent(server: ServerConfig, ids: List<Long>, updates: JsonObject) {
        val args = buildJsonObject {
            put("ids", JsonArray(ids.map { JsonPrimitive(it) }))
            updates.forEach { (k, v) -> put(k, v) }
        }
        executeRpc(server, "torrent-set", args)
    }

    private fun idsObject(ids: List<Long>): JsonObject = buildJsonObject {
        if (ids.isNotEmpty()) {
            put("ids", JsonArray(ids.map { JsonPrimitive(it) }))
        }
    }

    private fun TorrentDto.toDomain(): Torrent {
        val mappedFiles = files.mapIndexed { idx, f ->
            val stat = fileStats.getOrNull(idx)
            TorrentFileItem(
                index = idx,
                name = f.name,
                length = f.length,
                bytesCompleted = stat?.bytesCompleted ?: f.bytesCompleted,
                wanted = stat?.wanted ?: true,
                priority = stat?.priority ?: 0
            )
        }
        val mappedTrackers = if (trackerStats.isNotEmpty()) {
            trackerStats.map { ts ->
                TorrentTrackerItem(
                    id = ts.id,
                    announce = ts.announce,
                    tier = ts.tier,
                    lastAnnounceResult = ts.lastAnnounceResult,
                    lastAnnounceSucceeded = ts.lastAnnounceSucceeded,
                    seederCount = ts.seederCount,
                    leecherCount = ts.leecherCount
                )
            }
        } else {
            trackers.map { t ->
                TorrentTrackerItem(id = t.id, announce = t.announce, tier = t.tier)
            }
        }
        val mappedPeers = peers.map { p ->
            TorrentPeerItem(
                address = p.address,
                port = p.port,
                clientName = p.clientName,
                progress = p.progress,
                rateToClient = p.rateToClient,
                rateToPeer = p.rateToPeer,
                flagStr = p.flagStr
            )
        }
        return Torrent(
            id = id,
            name = name,
            status = TorrentStatus.fromCode(status),
            percentDone = percentDone,
            metadataPercentComplete = metadataPercentComplete,
            totalSize = totalSize,
            sizeWhenDone = sizeWhenDone,
            leftUntilDone = leftUntilDone,
            downloadedEver = downloadedEver,
            uploadedEver = uploadedEver,
            rateDownload = rateDownload,
            rateUpload = rateUpload,
            eta = eta,
            uploadRatio = uploadRatio,
            addedDate = addedDate,
            activityDate = activityDate,
            doneDate = doneDate,
            queuePosition = queuePosition,
            downloadDir = downloadDir,
            error = error,
            errorString = errorString,
            hashString = hashString,
            creator = creator,
            comment = comment,
            labels = labels,
            peersConnected = peersConnected,
            peersGettingFromUs = peersGettingFromUs,
            peersSendingToUs = peersSendingToUs,
            bandwidthPriority = bandwidthPriority,
            downloadLimited = downloadLimited,
            downloadLimit = downloadLimit,
            uploadLimited = uploadLimited,
            uploadLimit = uploadLimit,
            seedRatioLimit = seedRatioLimit,
            seedRatioMode = seedRatioMode,
            files = mappedFiles,
            trackers = mappedTrackers,
            peers = mappedPeers
        )
    }

    companion object {
        private val SUMMARY_FIELDS = listOf(
            "id", "name", "status", "percentDone", "metadataPercentComplete",
            "totalSize", "sizeWhenDone", "leftUntilDone", "downloadedEver",
            "uploadedEver", "rateDownload", "rateUpload", "eta", "uploadRatio",
            "addedDate", "activityDate", "doneDate", "queuePosition",
            "downloadDir", "error", "errorString", "hashString", "labels",
            "peersConnected", "peersGettingFromUs", "peersSendingToUs",
            "bandwidthPriority", "downloadLimited", "downloadLimit",
            "uploadLimited", "uploadLimit", "seedRatioLimit", "seedRatioMode"
        )

        private val DETAIL_FIELDS = listOf(
            "creator", "comment", "files", "fileStats", "trackers", "trackerStats", "peers"
        )
    }
}
