package com.transmission.remote.core.network

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempDirectory

class ApkDownloaderTest {

    private lateinit var mockServer: MockWebServer
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        mockServer = MockWebServer()
        mockServer.start()
        tempDir = createTempDirectory("apk_dl_test").toFile()
    }

    @After
    fun tearDown() {
        mockServer.shutdown()
        tempDir.deleteRecursively()
    }

    @Test
    fun `download streams bytes with progress and writes complete file`() = runTest {
        val payload = ByteArray(40 * 1024) { (it % 127).toByte() }
        mockServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(okio.Buffer().write(payload))
                .addHeader("Content-Length", payload.size)
        )

        val events = ApkDownloader.download(
            url = mockServer.url("/Transmission-release.apk").toString(),
            targetDir = tempDir,
            fileName = "test.apk"
        ).toList()

        val progressEvents = events.filterIsInstance<ApkDownloadEvent.Progress>()
        assertTrue(progressEvents.isNotEmpty())
        assertEquals(1f, progressEvents.last().fraction, 0.0001f)

        val completed = events.filterIsInstance<ApkDownloadEvent.Completed>().single()
        assertTrue(completed.file.exists())
        assertEquals(payload.size.toLong(), completed.file.length())
    }
}
