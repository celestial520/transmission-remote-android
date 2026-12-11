package com.transmission.remote.core.network

import com.transmission.remote.core.model.LogLevel
import com.transmission.remote.core.model.ServerConfig
import com.transmission.remote.core.model.TorrentStatus
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class TransmissionRpcClientTest {

    private lateinit var mockServer: MockWebServer
    private lateinit var client: TransmissionRpcClient

    @Before
    fun setUp() {
        mockServer = MockWebServer()
        mockServer.start()
        client = TransmissionRpcClient(object : RpcLogger {
            override fun log(level: LogLevel, tag: String, message: String, details: String?) = Unit
        })
    }

    @After
    fun tearDown() {
        mockServer.shutdown()
    }

    @Test
    fun `retries on 409 session id handshake and parses torrents with labels`() = runTest {
        mockServer.enqueue(
            MockResponse()
                .setResponseCode(409)
                .addHeader("X-Transmission-Session-Id", "abc-session-123")
        )
        mockServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "result": "success",
                      "arguments": {
                        "torrents": [
                          {
                            "id": 7,
                            "name": "Debian 12",
                            "status": 4,
                            "percentDone": 0.75,
                            "totalSize": 1000000,
                            "labels": ["Linux", "Server"]
                          }
                        ]
                      }
                    }
                    """.trimIndent()
                )
        )

        val server = ServerConfig(
            name = "Test",
            host = mockServer.hostName,
            port = mockServer.port,
            username = "admin",
            password = "secret"
        )

        val torrents = client.getTorrents(server)
        assertEquals(1, torrents.size)
        assertEquals("Debian 12", torrents.first().name)
        assertEquals(TorrentStatus.DOWNLOAD, torrents.first().status)
        assertEquals(listOf("Linux", "Server"), torrents.first().labels)

        val firstReq = mockServer.takeRequest()
        val secondReq = mockServer.takeRequest()
        assertEquals("abc-session-123", secondReq.getHeader("X-Transmission-Session-Id"))
        assertEquals(true, firstReq.getHeader("Authorization")?.startsWith("Basic "))
    }
}
