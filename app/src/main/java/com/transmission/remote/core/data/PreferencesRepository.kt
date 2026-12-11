package com.transmission.remote.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.transmission.remote.core.model.AppColorPalette
import com.transmission.remote.core.model.AppPreferences
import com.transmission.remote.core.model.ServerConfig
import com.transmission.remote.core.model.SortOption
import com.transmission.remote.core.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "transmission_remote_prefs")

class PreferencesRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val preferences: Flow<AppPreferences> = context.dataStore.data.map { prefs ->
        AppPreferences(
            themeMode = prefs[KEY_THEME_MODE]?.let { name ->
                ThemeMode.entries.firstOrNull { it.name == name }
            } ?: ThemeMode.AUTO,
            useDynamicColor = prefs[KEY_DYNAMIC_COLOR] ?: true,
            colorPalette = prefs[KEY_COLOR_PALETTE]?.let { name ->
                AppColorPalette.entries.firstOrNull { it.name == name }
            } ?: AppColorPalette.SLATE_TEAL,
            updateIntervalSeconds = prefs[KEY_UPDATE_INTERVAL] ?: 5,
            notificationsEnabled = prefs[KEY_NOTIFICATIONS] ?: true,
            showAddFab = prefs[KEY_SHOW_ADD_FAB] ?: true,
            sortOption = prefs[KEY_SORT_OPTION]?.let { name ->
                SortOption.entries.firstOrNull { it.name == name }
            } ?: SortOption.ADDED_DATE,
            sortAscending = prefs[KEY_SORT_ASCENDING] ?: true,
            startAddedTorrents = prefs[KEY_START_ADDED] ?: true,
            showAddOptionsDialog = prefs[KEY_SHOW_ADD_DIALOG] ?: true,
            savedDirectories = prefs[KEY_SAVED_DIRS]?.let { raw ->
                runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
            } ?: emptyList()
        )
    }

    val servers: Flow<List<ServerConfig>> = context.dataStore.data.map { prefs ->
        val raw = prefs[KEY_SERVERS] ?: return@map emptyList()
        runCatching { json.decodeFromString<List<ServerConfig>>(raw) }.getOrDefault(emptyList())
    }

    val activeServerId: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[KEY_ACTIVE_SERVER_ID]
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[KEY_THEME_MODE] = mode.name }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[KEY_DYNAMIC_COLOR] = enabled }
    }

    suspend fun setColorPalette(palette: AppColorPalette) {
        context.dataStore.edit { it[KEY_COLOR_PALETTE] = palette.name }
    }

    suspend fun setUpdateIntervalSeconds(seconds: Int) {
        context.dataStore.edit { it[KEY_UPDATE_INTERVAL] = seconds.coerceAtLeast(0) }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_NOTIFICATIONS] = enabled }
    }

    suspend fun setShowAddFab(show: Boolean) {
        context.dataStore.edit { it[KEY_SHOW_ADD_FAB] = show }
    }

    suspend fun setSort(option: SortOption, ascending: Boolean) {
        context.dataStore.edit {
            it[KEY_SORT_OPTION] = option.name
            it[KEY_SORT_ASCENDING] = ascending
        }
    }

    suspend fun setStartAddedTorrents(start: Boolean) {
        context.dataStore.edit { it[KEY_START_ADDED] = start }
    }

    suspend fun setShowAddOptionsDialog(show: Boolean) {
        context.dataStore.edit { it[KEY_SHOW_ADD_DIALOG] = show }
    }

    suspend fun addSavedDirectory(path: String) {
        val clean = path.trim()
        if (clean.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_SAVED_DIRS]?.let { raw ->
                runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
            } ?: emptyList()
            val updated = (listOf(clean) + current.filterNot { it == clean }).take(20)
            prefs[KEY_SAVED_DIRS] = json.encodeToString(updated)
        }
    }

    suspend fun removeSavedDirectory(path: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_SAVED_DIRS]?.let { raw ->
                runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
            } ?: emptyList()
            val updated = current.filterNot { it == path }
            prefs[KEY_SAVED_DIRS] = json.encodeToString(updated)
        }
    }

    suspend fun upsertServer(server: ServerConfig, selectAsActive: Boolean = true) {
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_SERVERS]?.let { raw ->
                runCatching { json.decodeFromString<List<ServerConfig>>(raw) }.getOrDefault(emptyList())
            } ?: emptyList()
            val existingIdx = current.indexOfFirst { it.id == server.id }
            val updated = if (existingIdx >= 0) {
                current.toMutableList().apply { set(existingIdx, server) }
            } else {
                current + server
            }
            prefs[KEY_SERVERS] = json.encodeToString(updated)
            if (selectAsActive || prefs[KEY_ACTIVE_SERVER_ID] == null) {
                prefs[KEY_ACTIVE_SERVER_ID] = server.id
            }
        }
    }

    suspend fun deleteServer(serverId: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_SERVERS]?.let { raw ->
                runCatching { json.decodeFromString<List<ServerConfig>>(raw) }.getOrDefault(emptyList())
            } ?: emptyList()
            val updated = current.filterNot { it.id == serverId }
            prefs[KEY_SERVERS] = json.encodeToString(updated)
            if (prefs[KEY_ACTIVE_SERVER_ID] == serverId) {
                if (updated.isNotEmpty()) {
                    prefs[KEY_ACTIVE_SERVER_ID] = updated.first().id
                } else {
                    prefs.remove(KEY_ACTIVE_SERVER_ID)
                }
            }
        }
    }

    suspend fun setActiveServerId(serverId: String) {
        context.dataStore.edit { it[KEY_ACTIVE_SERVER_ID] = serverId }
    }

    suspend fun getNotifiedTorrentKeys(serverId: String): Set<String> {
        val prefs = context.dataStore.data.first()
        return prefs[stringSetPreferencesKey("notified_$serverId")] ?: emptySet()
    }

    suspend fun saveNotifiedTorrentKeys(serverId: String, keys: Set<String>) {
        context.dataStore.edit { prefs ->
            prefs[stringSetPreferencesKey("notified_$serverId")] = keys
        }
    }

    suspend fun exportBackup(): AppBackup {
        val currentServers = servers.first()
        val currentActive = activeServerId.first()
        val currentPrefs = preferences.first()
        return AppBackup(
            version = 1,
            appName = "Transmission",
            exportedAtMillis = System.currentTimeMillis(),
            servers = currentServers,
            activeServerId = currentActive,
            preferences = currentPrefs
        )
    }

    suspend fun restoreBackup(backup: AppBackup, mergeServersOnly: Boolean) {
        context.dataStore.edit { prefs ->
            if (mergeServersOnly) {
                val existing = prefs[KEY_SERVERS]?.let { raw ->
                    runCatching { json.decodeFromString<List<ServerConfig>>(raw) }.getOrDefault(emptyList())
                } ?: emptyList()
                val existingKeys = existing.map { "${it.host.lowercase()}:${it.port}:${it.rpcPath}" }.toSet()
                val toAdd = backup.servers.filter { server ->
                    "${server.host.lowercase()}:${server.port}:${server.rpcPath}" !in existingKeys
                }
                val merged = existing + toAdd
                prefs[KEY_SERVERS] = json.encodeToString(merged)
                if (prefs[KEY_ACTIVE_SERVER_ID] == null && merged.isNotEmpty()) {
                    prefs[KEY_ACTIVE_SERVER_ID] = backup.activeServerId ?: merged.first().id
                }
            } else {
                prefs[KEY_SERVERS] = json.encodeToString(backup.servers)
                val targetActive = backup.activeServerId?.takeIf { id ->
                    backup.servers.any { it.id == id }
                } ?: backup.servers.firstOrNull()?.id
                if (targetActive != null) {
                    prefs[KEY_ACTIVE_SERVER_ID] = targetActive
                } else {
                    prefs.remove(KEY_ACTIVE_SERVER_ID)
                }

                val p = backup.preferences
                prefs[KEY_THEME_MODE] = p.themeMode.name
                prefs[KEY_DYNAMIC_COLOR] = p.useDynamicColor
                prefs[KEY_COLOR_PALETTE] = p.colorPalette.name
                prefs[KEY_UPDATE_INTERVAL] = p.updateIntervalSeconds.coerceAtLeast(0)
                prefs[KEY_NOTIFICATIONS] = p.notificationsEnabled
                prefs[KEY_SHOW_ADD_FAB] = p.showAddFab
                prefs[KEY_SORT_OPTION] = p.sortOption.name
                prefs[KEY_SORT_ASCENDING] = p.sortAscending
                prefs[KEY_START_ADDED] = p.startAddedTorrents
                prefs[KEY_SHOW_ADD_DIALOG] = p.showAddOptionsDialog
                prefs[KEY_SAVED_DIRS] = json.encodeToString(p.savedDirectories)
            }
        }
    }

    companion object {
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        private val KEY_COLOR_PALETTE = stringPreferencesKey("color_palette")
        private val KEY_UPDATE_INTERVAL = intPreferencesKey("update_interval_seconds")
        private val KEY_NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
        private val KEY_SHOW_ADD_FAB = booleanPreferencesKey("show_add_fab")
        private val KEY_SORT_OPTION = stringPreferencesKey("sort_option")
        private val KEY_SORT_ASCENDING = booleanPreferencesKey("sort_ascending")
        private val KEY_START_ADDED = booleanPreferencesKey("start_added_torrents")
        private val KEY_SHOW_ADD_DIALOG = booleanPreferencesKey("show_add_options_dialog")
        private val KEY_SAVED_DIRS = stringPreferencesKey("saved_directories")
        private val KEY_SERVERS = stringPreferencesKey("servers_json")
        private val KEY_ACTIVE_SERVER_ID = stringPreferencesKey("active_server_id")
    }
}
