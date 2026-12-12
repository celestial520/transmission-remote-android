package com.transmission.remote.core.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    @Test
    fun `isNewerVersion compares semantic versions accurately`() {
        assertTrue(UpdateChecker.isNewerVersion("v1.0.7", "1.0.6"))
        assertTrue(UpdateChecker.isNewerVersion("v1.1.0", "1.0.9"))
        assertTrue(UpdateChecker.isNewerVersion("v1.0.10", "1.0.9"))
        assertTrue(UpdateChecker.isNewerVersion("2.0.0", "1.9.9"))

        assertFalse(UpdateChecker.isNewerVersion("v1.0.6", "1.0.6"))
        assertFalse(UpdateChecker.isNewerVersion("1.0.5", "1.0.6"))
        assertFalse(UpdateChecker.isNewerVersion("v1.0.6-rc1", "1.0.6"))
    }

    @Test
    fun `parseReleaseJson selects release apk and detects update`() {
        val sampleJson = """
            {
              "tag_name": "v1.0.7",
              "name": "Transmission v1.0.7",
              "body": "新增关于页面与手动检查更新",
              "html_url": "https://github.com/celestial520/transmission-remote-android/releases/tag/v1.0.7",
              "assets": [
                {
                  "name": "app-debug.apk",
                  "size": 18900000,
                  "browser_download_url": "https://example.com/app-debug.apk"
                },
                {
                  "name": "Transmission-release.apk",
                  "size": 2050000,
                  "browser_download_url": "https://example.com/Transmission-release.apk"
                }
              ]
            }
        """.trimIndent()

        val info = UpdateChecker.parseReleaseJson(sampleJson, "1.0.6")
        assertTrue(info.hasUpdate)
        assertEquals("v1.0.7", info.tagName)
        assertEquals("https://example.com/Transmission-release.apk", info.apkDownloadUrl)
        assertEquals(2050000L, info.apkSizeBytes)
    }
}
