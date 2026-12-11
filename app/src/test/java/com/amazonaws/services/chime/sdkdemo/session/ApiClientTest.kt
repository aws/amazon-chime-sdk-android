/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.session

import com.amazonaws.services.chime.sdkdemo.config.Strings
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class ApiClientTest {
    private fun endError(base: String): String = runBlocking {
        try {
            ApiClient { base }.endMeeting("m")
            fail("expected an IOException")
            ""
        } catch (e: IOException) {
            e.message ?: ""
        }
    }

    private fun withServer(status: Int, body: String, block: (String) -> Unit) {
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { server ->
            thread {
                server.accept().use { socket ->
                    val reader = socket.getInputStream().bufferedReader()
                    while (!reader.readLine().isNullOrEmpty()) Unit
                    val bytes = body.toByteArray()
                    socket.getOutputStream().write("HTTP/1.1 $status Error\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray() + bytes)
                }
            }
            block("http://127.0.0.1:${server.localPort}/")
        }
    }

    @Test
    fun `names a missing server URL instead of requesting a relative path`() {
        assertEquals(Strings.noServerUrl, endError(""))
    }

    @Test
    fun `reports the HTTP status and the body when it has no error field`() {
        withServer(502, """{"message":"Internal server error"}""") { base ->
            assertEquals("""Server error: HTTP 502: {"message":"Internal server error"}""", endError(base))
        }
    }

    @Test
    fun `reports the status alone for an empty body`() {
        withServer(503, "") { base ->
            assertEquals("Server error: HTTP 503", endError(base))
        }
    }
}
