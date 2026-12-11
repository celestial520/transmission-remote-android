package com.transmission.remote.core.data

import com.transmission.remote.core.model.AppColorPalette
import com.transmission.remote.core.model.AppPreferences
import com.transmission.remote.core.model.ServerConfig
import com.transmission.remote.core.model.SortOption
import com.transmission.remote.core.model.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppBackupTest {

    @Test
    fun `encode and decode backup preserves all servers and preferences`() {
        val server = ServerConfig(
            id = "srv-1",
            name = "Home NAS",
            host = "192.168.1.100",
            port = 9091,
            rpcPath = "/transmission/rpc",
            useHttps = true,
            trustSelfSigned = true,
            username = "admin",
            password = "my-secret-password",
            defaultDownloadDir = "/volume1/downloads"
        )
        val prefs = AppPreferences(
            themeMode = ThemeMode.DARK,
            useDynamicColor = false,
            colorPalette = AppColorPalette.CORAL_CRIMSON,
            updateIntervalSeconds = 10,
            notificationsEnabled = false,
            showAddFab = false,
            sortOption = SortOption.RATIO,
            sortAscending = false,
            startAddedTorrents = false,
            savedDirectories = listOf("/volume1/downloads", "/volume1/movies")
        )
        val backup = AppBackup(
            version = 1,
            exportedAtMillis = 1796990000000L,
            servers = listOf(server),
            activeServerId = "srv-1",
            preferences = prefs
        )

        val raw = AppBackupCodec.encode(backup)
        val decoded = AppBackupCodec.decode(raw).getOrThrow()

        assertEquals(1, decoded.servers.size)
        assertEquals(server, decoded.servers.first())
        assertEquals("srv-1", decoded.activeServerId)
        assertEquals(prefs, decoded.preferences)
    }

    @Test
    fun `decode rejects invalid json`() {
        val result = AppBackupCodec.decode("not valid json")
        assertTrue(result.isFailure)
    }
}
