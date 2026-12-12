package com.transmission.remote.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.transmission.remote.AppContainer
import com.transmission.remote.TransmissionApp
import com.transmission.remote.core.data.AppBackup
import com.transmission.remote.core.data.AppBackupCodec
import com.transmission.remote.core.data.TorrentSorter
import com.transmission.remote.core.model.AppColorPalette
import com.transmission.remote.core.model.AppLogEntry
import com.transmission.remote.core.model.AppPreferences
import com.transmission.remote.core.model.LabelSummary
import com.transmission.remote.core.model.ServerConfig
import com.transmission.remote.core.model.SessionSettings
import com.transmission.remote.core.model.SessionStats
import com.transmission.remote.core.model.SortOption
import com.transmission.remote.core.model.ThemeMode
import com.transmission.remote.core.model.Torrent
import com.transmission.remote.core.model.TorrentFilter
import com.transmission.remote.worker.NotificationHelper
import com.transmission.remote.worker.TorrentCompletionWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

data class MainUiState(
    val servers: List<ServerConfig> = emptyList(),
    val activeServer: ServerConfig? = null,
    val preferences: AppPreferences = AppPreferences(),
    val sessionSettings: SessionSettings? = null,
    val sessionStats: SessionStats = SessionStats(),
    val allTorrents: List<Torrent> = emptyList(),
    val filteredTorrents: List<Torrent> = emptyList(),
    val labelSummaries: List<LabelSummary> = emptyList(),
    val unlabeledCount: Int = 0,
    val selectedFilter: TorrentFilter = TorrentFilter.ALL,
    val selectedLabel: String? = null,
    val searchQuery: String = "",
    val isSearchVisible: Boolean = false,
    val selectedTorrentIds: Set<Long> = emptySet(),
    val isInitialLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isConnected: Boolean = false,
    val errorMessage: String? = null,
    val freeSpaceBytes: Long = -1L,
    val detailTorrent: Torrent? = null,
    val isDetailLoading: Boolean = false,
    val pendingMagnetUri: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val container: AppContainer = (application as TransmissionApp).container
    private val prefsRepo = container.preferencesRepository
    private val rpc = container.rpcClient
    val logRepo = container.logRepository

    private val _selectedFilter = MutableStateFlow(TorrentFilter.ALL)
    private val _selectedLabel = MutableStateFlow<String?>(null)
    private val _searchQuery = MutableStateFlow("")
    private val _isSearchVisible = MutableStateFlow(false)
    private val _selectedTorrentIds = MutableStateFlow<Set<Long>>(emptySet())
    private val _allTorrents = MutableStateFlow<List<Torrent>>(emptyList())
    private val _sessionSettings = MutableStateFlow<SessionSettings?>(null)
    private val _sessionStats = MutableStateFlow(SessionStats())
    private val _isInitialLoading = MutableStateFlow(false)
    private val _isRefreshing = MutableStateFlow(false)
    private val _isConnected = MutableStateFlow(false)
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _freeSpaceBytes = MutableStateFlow(-1L)
    private val _detailTorrent = MutableStateFlow<Torrent?>(null)
    private val _isDetailLoading = MutableStateFlow(false)
    private val _pendingMagnetUri = MutableStateFlow<String?>(null)

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    val logs: StateFlow<List<AppLogEntry>> = logRepo.logs

    private var pollingJob: Job? = null
    private var lastPolledServerId: String? = null
    private val _isForeground = MutableStateFlow(true)
    @Volatile
    private var wasInBackground = false
    private val fetchMutex = Mutex()

    private data class PollingKey(
        val server: ServerConfig?,
        val intervalSeconds: Int,
        val isForeground: Boolean
    )

    private data class CoreConfig(
        val servers: List<ServerConfig>,
        val activeServer: ServerConfig?,
        val prefs: AppPreferences
    )

    private data class FilterState(
        val filter: TorrentFilter,
        val label: String?,
        val query: String,
        val searchVisible: Boolean,
        val selectedIds: Set<Long>
    )

    private data class NetworkState(
        val torrents: List<Torrent>,
        val session: SessionSettings?,
        val stats: SessionStats,
        val isInitialLoading: Boolean,
        val isRefreshing: Boolean,
        val isConnected: Boolean,
        val error: String?,
        val freeSpace: Long
    )

    private val coreConfigFlow = combine(
        prefsRepo.servers,
        prefsRepo.activeServerId,
        prefsRepo.preferences
    ) { servers, activeId, prefs ->
        val active = servers.firstOrNull { it.id == activeId } ?: servers.firstOrNull()
        CoreConfig(servers, active, prefs)
    }

    private val filterFlow = combine(
        _selectedFilter,
        _selectedLabel,
        _searchQuery,
        _isSearchVisible,
        _selectedTorrentIds
    ) { filter, label, query, searchVisible, selectedIds ->
        FilterState(filter, label, query, searchVisible, selectedIds)
    }

    private val networkPart1 = combine(
        _allTorrents,
        _sessionSettings,
        _sessionStats,
        _isInitialLoading,
        _isRefreshing
    ) { torrents, session, stats, initial, refreshing ->
        NetworkState(
            torrents = torrents,
            session = session,
            stats = stats,
            isInitialLoading = initial,
            isRefreshing = refreshing,
            isConnected = false,
            error = null,
            freeSpace = -1L
        )
    }

    private val networkFlow = combine(
        networkPart1,
        _isConnected,
        _errorMessage,
        _freeSpaceBytes
    ) { part, connected, error, freeSpace ->
        part.copy(isConnected = connected, error = error, freeSpace = freeSpace)
    }

    val uiState: StateFlow<MainUiState> = combine(
        coreConfigFlow,
        filterFlow,
        networkFlow,
        _detailTorrent,
        _isDetailLoading,
        _pendingMagnetUri
    ) { values ->
        val core = values[0] as CoreConfig
        val filterState = values[1] as FilterState
        val net = values[2] as NetworkState
        val detail = values[3] as Torrent?
        val detailLoading = values[4] as Boolean
        val pendingMagnet = values[5] as String?

        val filtered = TorrentSorter.filterAndSort(
            torrents = net.torrents,
            filter = filterState.filter,
            selectedLabel = filterState.label,
            searchQuery = filterState.query,
            sortOption = core.prefs.sortOption,
            ascending = core.prefs.sortAscending
        )
        val labelSummaries = TorrentSorter.summarizeLabels(net.torrents)
        val unlabeledCount = net.torrents.count { it.labels.isEmpty() }

        MainUiState(
            servers = core.servers,
            activeServer = core.activeServer,
            preferences = core.prefs,
            sessionSettings = net.session,
            sessionStats = net.stats,
            allTorrents = net.torrents,
            filteredTorrents = filtered,
            labelSummaries = labelSummaries,
            unlabeledCount = unlabeledCount,
            selectedFilter = filterState.filter,
            selectedLabel = filterState.label,
            searchQuery = filterState.query,
            isSearchVisible = filterState.searchVisible,
            selectedTorrentIds = filterState.selectedIds,
            isInitialLoading = net.isInitialLoading,
            isRefreshing = net.isRefreshing,
            isConnected = net.isConnected,
            errorMessage = net.error,
            freeSpaceBytes = net.freeSpace,
            detailTorrent = detail,
            isDetailLoading = detailLoading,
            pendingMagnetUri = pendingMagnet
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState(isInitialLoading = true)
    )

    init {
        viewModelScope.launch {
            combine(coreConfigFlow, _isForeground) { core, fg ->
                PollingKey(
                    server = core.activeServer,
                    intervalSeconds = core.prefs.updateIntervalSeconds,
                    isForeground = fg
                )
            }
                .distinctUntilChanged()
                .collect { key ->
                    val server = key.server
                    if (server == null) {
                        pollingJob?.cancel()
                        lastPolledServerId = null
                        _allTorrents.value = emptyList()
                        _sessionSettings.value = null
                        _isConnected.value = false
                        _isInitialLoading.value = false
                        _freeSpaceBytes.value = -1L
                        _errorMessage.value = null
                    } else if (!key.isForeground) {
                        pollingJob?.cancel()
                    } else {
                        val serverChanged = server.id != lastPolledServerId
                        if (serverChanged) {
                            lastPolledServerId = server.id
                            _selectedTorrentIds.value = emptySet()
                            _selectedLabel.value = null
                            _errorMessage.value = null
                            _isInitialLoading.value = true
                        }
                        val shouldEvict = wasInBackground
                        wasInBackground = false
                        startPolling(server, key.intervalSeconds, evictFirst = shouldEvict)
                    }
                }
        }
    }

    fun onForegroundChanged(isForeground: Boolean) {
        val wasForeground = _isForeground.value
        if (!isForeground) {
            wasInBackground = true
        } else if (!wasForeground) {
            _errorMessage.value = null
        }
        _isForeground.value = isForeground
    }

    private fun startPolling(
        server: ServerConfig,
        intervalSeconds: Int,
        evictFirst: Boolean = false
    ) {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            if (evictFirst) {
                withContext(Dispatchers.IO) {
                    runCatching { rpc.evictIdleConnections() }
                }
            }
            fetchAll(server, userInitiated = false)
            if (intervalSeconds <= 0) return@launch
            while (isActive) {
                delay(intervalSeconds * 1000L)
                fetchAll(server, userInitiated = false, silent = true)
            }
        }
    }

    fun refresh(userInitiated: Boolean = true) {
        val server = uiState.value.activeServer ?: return
        viewModelScope.launch {
            fetchAll(server, userInitiated = userInitiated)
        }
    }

    private suspend fun fetchAll(
        server: ServerConfig,
        userInitiated: Boolean,
        silent: Boolean = false
    ) = fetchMutex.withLock {
        if (userInitiated) _isRefreshing.value = true
        try {
            val torrents = rpc.getTorrents(server, detailed = false)
            val stats = rpc.getSessionStats(server)
            val session = rpc.getSession(server)

            _allTorrents.value = torrents
            _sessionStats.value = stats
            _sessionSettings.value = session
            _isConnected.value = true
            _errorMessage.value = null

            val targetDir = server.defaultDownloadDir.ifBlank { session.downloadDir }
            if (targetDir.isNotBlank()) {
                val space = runCatching { rpc.getFreeSpace(server, targetDir) }
                    .getOrDefault(session.downloadDirFreeSpace)
                _freeSpaceBytes.value = if (space >= 0) space else session.downloadDirFreeSpace
            } else {
                _freeSpaceBytes.value = session.downloadDirFreeSpace
            }

            if (session.downloadDir.isNotBlank()) {
                val existing = prefsRepo.preferences.first().savedDirectories
                if (session.downloadDir !in existing) {
                    prefsRepo.addSavedDirectory(session.downloadDir)
                }
            }

            checkNewlyCompletedTorrents(server, torrents)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _isConnected.value = false
            _errorMessage.value = e.message ?: "无法连接到 Transmission"
            if (!silent && userInitiated) {
                emitMessage(_errorMessage.value ?: "刷新失败")
            }
        } finally {
            _isInitialLoading.value = false
            if (userInitiated) _isRefreshing.value = false
        }
    }

    private suspend fun checkNewlyCompletedTorrents(server: ServerConfig, torrents: List<Torrent>) {
        val prefs = prefsRepo.preferences.first()
        if (!prefs.notificationsEnabled) return
        val completed = torrents.filter { it.isCompleted }
        val currentKeys = completed.map { "${it.id}:${it.hashString}" }.toSet()
        val knownKeys = prefsRepo.getNotifiedTorrentKeys(server.id)
        if (knownKeys.isNotEmpty()) {
            completed.filter { "${it.id}:${it.hashString}" !in knownKeys }.forEach { torrent ->
                NotificationHelper.notifyTorrentCompleted(getApplication(), server.name, torrent)
                logRepo.info("通知", "下载完成: ${torrent.name}")
            }
        }
        prefsRepo.saveNotifiedTorrentKeys(server.id, knownKeys + currentKeys)
    }

    fun selectServer(serverId: String) {
        viewModelScope.launch {
            prefsRepo.setActiveServerId(serverId)
        }
    }

    fun saveServer(server: ServerConfig, selectAsActive: Boolean = true) {
        viewModelScope.launch {
            prefsRepo.upsertServer(server, selectAsActive)
            logRepo.info("服务器", "已保存服务器配置: ${server.name} (${server.host}:${server.port})")
            emitMessage("已保存服务器「${server.name}」")
        }
    }

    fun deleteServer(serverId: String) {
        viewModelScope.launch {
            prefsRepo.deleteServer(serverId)
            logRepo.info("服务器", "已删除服务器配置")
            emitMessage("已删除服务器")
        }
    }

    suspend fun testConnection(server: ServerConfig): Result<SessionSettings> {
        return try {
            val session = rpc.getSession(server)
            logRepo.info("连接测试", "成功连接到 ${server.name} (Transmission ${session.version})")
            Result.success(session)
        } catch (e: CancellationException) {
            throw e
        } catch (err: Exception) {
            logRepo.error("连接测试", "连接 ${server.name} 失败: ${err.message}")
            Result.failure(err)
        }
    }

    fun selectSortOption(option: SortOption) {
        viewModelScope.launch {
            val current = uiState.value.preferences
            val nextAscending = if (current.sortOption == option) {
                !current.sortAscending
            } else {
                option == SortOption.NAME || option == SortOption.QUEUE_ORDER
            }
            prefsRepo.setSort(option, nextAscending)
        }
    }

    fun selectFilter(filter: TorrentFilter) {
        _selectedFilter.value = filter
    }

    fun selectLabel(label: String?) {
        _selectedLabel.value = if (_selectedLabel.value == label) null else label
    }

    fun setLabelFilterExplicit(label: String?) {
        _selectedLabel.value = label
    }

    fun toggleSearchVisibility() {
        val next = !_isSearchVisible.value
        _isSearchVisible.value = next
        if (!next) _searchQuery.value = ""
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleTorrentSelection(id: Long) {
        _selectedTorrentIds.update { current ->
            if (id in current) current - id else current + id
        }
    }

    fun selectAllVisible() {
        _selectedTorrentIds.value = uiState.value.filteredTorrents.map { it.id }.toSet()
    }

    fun clearSelection() {
        _selectedTorrentIds.value = emptySet()
    }

    fun cycleThemeMode() {
        viewModelScope.launch {
            val next = uiState.value.preferences.themeMode.next()
            prefsRepo.setThemeMode(next)
            emitMessage("外观已切换为：${next.label}")
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setUseDynamicColor(enabled) }
    }

    fun setColorPalette(palette: AppColorPalette) {
        viewModelScope.launch { prefsRepo.setColorPalette(palette) }
    }

    fun setUpdateInterval(seconds: Int) {
        viewModelScope.launch { prefsRepo.setUpdateIntervalSeconds(seconds) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setNotificationsEnabled(enabled)
            TorrentCompletionWorker.scheduleOrCancel(getApplication(), enabled)
            logRepo.info("设置", if (enabled) "已开启种子完成通知" else "已关闭种子完成通知")
        }
    }

    fun setShowAddFab(show: Boolean) {
        viewModelScope.launch { prefsRepo.setShowAddFab(show) }
    }

    fun setStartAddedTorrents(start: Boolean) {
        viewModelScope.launch { prefsRepo.setStartAddedTorrents(start) }
    }

    fun setShowAddOptionsDialog(show: Boolean) {
        viewModelScope.launch { prefsRepo.setShowAddOptionsDialog(show) }
    }

    suspend fun exportBackupJson(): String {
        val backup = prefsRepo.exportBackup()
        logRepo.info("备份", "已生成配置备份（包含 ${backup.servers.size} 个服务器）")
        return AppBackupCodec.encode(backup)
    }

    fun parseBackupJson(raw: String): Result<AppBackup> = AppBackupCodec.decode(raw)

    fun restoreBackup(backup: AppBackup, mergeServersOnly: Boolean) {
        viewModelScope.launch {
            prefsRepo.restoreBackup(backup, mergeServersOnly)
            if (!mergeServersOnly) {
                TorrentCompletionWorker.scheduleOrCancel(
                    getApplication(),
                    backup.preferences.notificationsEnabled
                )
            }
            val msg = if (mergeServersOnly) {
                "已合并 ${backup.servers.size} 个服务器配置"
            } else {
                "已恢复 ${backup.servers.size} 个服务器及全部应用设置"
            }
            logRepo.info("恢复", msg)
            emitMessage(msg)
        }
    }

    fun toggleAltSpeed() {
        val server = uiState.value.activeServer ?: return
        val current = uiState.value.sessionSettings?.altSpeedEnabled ?: false
        val target = !current
        viewModelScope.launch {
            runRpcAction("切换限速模式") {
                rpc.setSession(server, buildJsonObject {
                    put("alt-speed-enabled", JsonPrimitive(target))
                })
                emitMessage(if (target) "已开启备用限速（龟速模式）" else "已关闭备用限速")
            }
        }
    }

    fun updateSessionArguments(args: JsonObject, successMessage: String) {
        val server = uiState.value.activeServer ?: return
        viewModelScope.launch {
            runRpcAction(successMessage) {
                rpc.setSession(server, args)
                emitMessage(successMessage)
            }
        }
    }

    fun setDefaultDownloadDirectory(path: String) {
        val clean = path.trim()
        if (clean.isEmpty()) return
        val server = uiState.value.activeServer ?: return
        viewModelScope.launch {
            prefsRepo.addSavedDirectory(clean)
            runRpcAction("设置默认保存目录") {
                rpc.setSession(server, buildJsonObject {
                    put("download-dir", JsonPrimitive(clean))
                })
                emitMessage("默认保存目录已更新为: $clean")
            }
        }
    }

    fun addPresetDirectory(path: String) {
        viewModelScope.launch {
            prefsRepo.addSavedDirectory(path)
            emitMessage("已添加常用目录")
        }
    }

    fun removePresetDirectory(path: String) {
        viewModelScope.launch {
            prefsRepo.removeSavedDirectory(path)
        }
    }

    suspend fun fetchFreeSpace(path: String): Long {
        val server = uiState.value.activeServer ?: return -1L
        return runCatching { rpc.getFreeSpace(server, path) }.getOrDefault(-1L)
    }

    fun addTorrent(
        magnetOrUrl: String?,
        metainfoBase64: String?,
        downloadDir: String?,
        paused: Boolean,
        bandwidthPriority: Int,
        labels: List<String>
    ) {
        val server = uiState.value.activeServer ?: return
        viewModelScope.launch {
            try {
                if (!downloadDir.isNullOrBlank()) {
                    prefsRepo.addSavedDirectory(downloadDir)
                }
                val added = rpc.addTorrent(
                    server = server,
                    filenameOrMagnet = magnetOrUrl,
                    metainfoBase64 = metainfoBase64,
                    downloadDir = downloadDir,
                    paused = paused,
                    bandwidthPriority = bandwidthPriority,
                    labels = labels
                )
                val title = added?.name?.ifBlank { "种子" } ?: "种子"
                logRepo.info("添加种子", "成功添加: $title")
                emitMessage("已添加: $title")
                fetchAll(server, userInitiated = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emitMessage("添加失败: ${e.message}")
            }
        }
    }

    fun startTorrents(ids: List<Long>) = performBatchAction("开始任务", ids) { s, list ->
        rpc.startTorrents(s, list)
    }

    fun startNowTorrents(ids: List<Long>) = performBatchAction("立即强制开始", ids) { s, list ->
        rpc.startNowTorrents(s, list)
    }

    fun stopTorrents(ids: List<Long>) = performBatchAction("暂停任务", ids) { s, list ->
        rpc.stopTorrents(s, list)
    }

    fun verifyTorrents(ids: List<Long>) = performBatchAction("校验数据", ids) { s, list ->
        rpc.verifyTorrents(s, list)
    }

    fun reannounceTorrents(ids: List<Long>) = performBatchAction("重新汇报 Tracker", ids) { s, list ->
        rpc.reannounceTorrents(s, list)
    }

    fun removeTorrents(ids: List<Long>, deleteLocalData: Boolean) {
        val server = uiState.value.activeServer ?: return
        viewModelScope.launch {
            runRpcAction(if (deleteLocalData) "删除种子及数据" else "移除种子") {
                rpc.removeTorrents(server, ids, deleteLocalData)
                _selectedTorrentIds.value = emptySet()
                if (_detailTorrent.value?.id in ids) {
                    _detailTorrent.value = null
                }
                emitMessage(if (deleteLocalData) "已删除种子及本地文件" else "已从列表移除种子")
            }
        }
    }

    fun setTorrentLocation(ids: List<Long>, location: String, moveData: Boolean) {
        val server = uiState.value.activeServer ?: return
        val clean = location.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            prefsRepo.addSavedDirectory(clean)
            runRpcAction("更改保存目录") {
                rpc.setTorrentLocation(server, ids, clean, moveData)
                emitMessage(if (moveData) "正在移动数据到: $clean" else "保存路径已设置为: $clean")
                _detailTorrent.value?.id?.let { if (it in ids) loadTorrentDetail(it) }
            }
        }
    }

    fun updateTorrentLabels(torrentId: Long, labels: List<String>) {
        val server = uiState.value.activeServer ?: return
        val cleaned = labels.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        viewModelScope.launch {
            runRpcAction("更新标签") {
                rpc.setTorrent(server, listOf(torrentId), buildJsonObject {
                    put("labels", JsonArray(cleaned.map { JsonPrimitive(it) }))
                })
                emitMessage("标签已更新")
                loadTorrentDetail(torrentId)
            }
        }
    }

    fun updateTorrentBandwidth(
        torrentId: Long,
        priority: Int,
        downloadLimited: Boolean,
        downloadLimitKbps: Long,
        uploadLimited: Boolean,
        uploadLimitKbps: Long
    ) {
        val server = uiState.value.activeServer ?: return
        viewModelScope.launch {
            runRpcAction("更新单种限速与优先级") {
                rpc.setTorrent(server, listOf(torrentId), buildJsonObject {
                    put("bandwidthPriority", JsonPrimitive(priority))
                    put("downloadLimited", JsonPrimitive(downloadLimited))
                    put("downloadLimit", JsonPrimitive(downloadLimitKbps.coerceAtLeast(0)))
                    put("uploadLimited", JsonPrimitive(uploadLimited))
                    put("uploadLimit", JsonPrimitive(uploadLimitKbps.coerceAtLeast(0)))
                })
                emitMessage("已更新单种限速设置")
                loadTorrentDetail(torrentId)
            }
        }
    }

    fun setFilesWanted(torrentId: Long, fileIndices: List<Int>, wanted: Boolean) {
        val server = uiState.value.activeServer ?: return
        if (fileIndices.isEmpty()) return
        val key = if (wanted) "files-wanted" else "files-unwanted"
        viewModelScope.launch {
            runRpcAction("更新文件下载状态") {
                rpc.setTorrent(server, listOf(torrentId), buildJsonObject {
                    put(key, JsonArray(fileIndices.map { JsonPrimitive(it) }))
                })
                loadTorrentDetail(torrentId)
            }
        }
    }

    fun setFilesPriority(torrentId: Long, fileIndices: List<Int>, priority: Int) {
        val server = uiState.value.activeServer ?: return
        if (fileIndices.isEmpty()) return
        val key = when {
            priority < 0 -> "priority-low"
            priority > 0 -> "priority-high"
            else -> "priority-normal"
        }
        viewModelScope.launch {
            runRpcAction("更新文件优先级") {
                rpc.setTorrent(server, listOf(torrentId), buildJsonObject {
                    put(key, JsonArray(fileIndices.map { JsonPrimitive(it) }))
                })
                loadTorrentDetail(torrentId)
            }
        }
    }

    fun loadTorrentDetail(torrentId: Long) {
        val server = uiState.value.activeServer ?: return
        viewModelScope.launch {
            _isDetailLoading.value = true
            try {
                val list = rpc.getTorrents(server, ids = listOf(torrentId), detailed = true)
                _detailTorrent.value = list.firstOrNull()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emitMessage("加载详情失败: ${e.message}")
            } finally {
                _isDetailLoading.value = false
            }
        }
    }

    fun clearTorrentDetail() {
        _detailTorrent.value = null
    }

    fun setPendingMagnetUri(uri: String?) {
        _pendingMagnetUri.value = uri
    }

    private fun performBatchAction(
        label: String,
        ids: List<Long>,
        block: suspend (ServerConfig, List<Long>) -> Unit
    ) {
        val server = uiState.value.activeServer ?: return
        viewModelScope.launch {
            runRpcAction(label) {
                block(server, ids)
                _selectedTorrentIds.value = emptySet()
                emitMessage("$label 成功")
            }
        }
    }

    private suspend fun runRpcAction(actionName: String, block: suspend () -> Unit) {
        val server = uiState.value.activeServer ?: return
        try {
            block()
            fetchAll(server, userInitiated = false, silent = true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logRepo.error("操作失败", "$actionName: ${e.message}")
            emitMessage("$actionName 失败: ${e.message}")
        }
    }

    private fun emitMessage(msg: String) {
        _snackbarEvents.tryEmit(msg)
    }
}
