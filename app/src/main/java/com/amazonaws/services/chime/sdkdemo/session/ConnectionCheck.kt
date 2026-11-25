/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.session

import android.os.Build
import com.amazonaws.services.chime.sdk.meetings.session.MeetingSessionConfiguration
import com.amazonaws.services.chime.sdk.meetings.utils.Versioning
import com.amazonaws.services.chime.sdk.meetings.utils.logger.Logger
import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.security.SecureRandom
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString

data class TransportResult(val works: Boolean, val elapsedMs: Long)

sealed class ConnectionCheckResult {
    data class Unreached(val error: String) : ConnectionCheckResult()
    data class Reached(val udp: TransportResult?, val tcp: TransportResult?) : ConnectionCheckResult()
}

/**
 * Sends a signaling JOIN for the attendee about to join, takes the TURN servers from JOIN_ACK and
 * leaves without SUBSCRIBE, so no one sees it. Then checks that each TURN server answers over UDP
 * (a STUN Binding request) or accepts a TCP connection.
 */
class ConnectionCheck(private val logger: Logger) {

    suspend fun check(configuration: MeetingSessionConfiguration): ConnectionCheckResult {
        val uris = try {
            turnUris(configuration)
        } catch (e: CheckFailure) {
            return ConnectionCheckResult.Unreached(e.message ?: "signaling connection failed").also { log(it) }
        }
        val results = coroutineScope {
            uris.map { uri -> async(Dispatchers.IO) { uri to probe(uri) } }.awaitAll()
        }
        val udp = results.filter { !isTcp(it.first) }.map { it.second }
        val tcp = results.filter { isTcp(it.first) }.map { it.second }
        return ConnectionCheckResult.Reached(
            udp.firstOrNull { it.works } ?: udp.firstOrNull(),
            tcp.firstOrNull { it.works } ?: tcp.firstOrNull()
        ).also { log(it) }
    }

    private fun log(result: ConnectionCheckResult) = logger.info(TAG, "[DEMO] Connection check: $result")

    private class CheckFailure(message: String) : Exception(message)

    private suspend fun turnUris(configuration: MeetingSessionConfiguration): List<String> {
        val ack = CompletableDeferred<List<String>>()
        val url = configuration.urls.signalingURL + "?X-Chime-Control-Protocol-Version=3&X-Amzn-Chime-Send-Close-On-Error=1"
        val request = Request.Builder()
            .url(url)
            .header("Sec-WebSocket-Protocol", "_aws_wt_session, ${configuration.credentials.joinToken}")
            .build()
        val socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                webSocket.send(joinFrame().toByteString())
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                val data = bytes.toByteArray()
                if (data.isEmpty()) return
                val frame = Proto.parse(data, 1) ?: return
                if (frame.varint(2) != JOIN_ACK) return
                val credentials = frame.bytes(5)?.let { Proto.parse(it)?.bytes(1) }
                if (credentials == null) {
                    ack.completeExceptionally(CheckFailure("no TURN credentials"))
                    return
                }
                val uris = Proto.parse(credentials)?.allBytes(4)?.map { String(it) }
                if (uris.isNullOrEmpty()) ack.completeExceptionally(CheckFailure("no TURN credentials")) else ack.complete(uris)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                ack.completeExceptionally(CheckFailure("signaling connection failed"))
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                ack.completeExceptionally(CheckFailure("signaling connection failed"))
            }
        })
        try {
            return withTimeoutOrNull(JOIN_TIMEOUT_MS) { ack.await() } ?: throw CheckFailure("no reply from signaling")
        } finally {
            socket.send(leaveFrame().toByteString())
            socket.close(1000, null)
        }
    }

    private fun probe(uri: String): TransportResult {
        val parsed = URI(uri.replaceFirst(":", "://"))
        val host = parsed.host ?: return TransportResult(false, 0)
        val port = parsed.port.takeIf { it > 0 } ?: if (isTcp(uri)) 443 else 3478
        val start = System.currentTimeMillis()
        val works = runCatching { if (isTcp(uri)) tcpConnects(host, port) else stunAnswers(host, port) }.getOrDefault(false)
        return TransportResult(works, System.currentTimeMillis() - start)
    }

    private fun tcpConnects(host: String, port: Int): Boolean = Socket().use {
        it.connect(InetSocketAddress(host, port), PROBE_TIMEOUT_MS)
        true
    }

    private fun stunAnswers(host: String, port: Int): Boolean = DatagramSocket().use { socket ->
        val transactionId = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val request = byteArrayOf(0x00, 0x01, 0x00, 0x00, 0x21, 0x12, 0xA4.toByte(), 0x42) + transactionId
        socket.soTimeout = PROBE_TIMEOUT_MS
        socket.send(DatagramPacket(request, request.size, InetSocketAddress(host, port)))
        val buffer = ByteArray(1024)
        val reply = DatagramPacket(buffer, buffer.size)
        socket.receive(reply)
        reply.length >= 20 && buffer.copyOfRange(8, 20).contentEquals(transactionId)
    }

    private fun isTcp(uri: String) = uri.startsWith("turns:") || uri.contains("transport=tcp")

    private fun joinFrame(): ByteArray {
        val clientDetails = Proto.string(5, "android") + Proto.string(7, "amazon-chime-sdk") + Proto.string(8, Versioning.sdkVersion()) +
            Proto.string(11, Build.VERSION.RELEASE)
        val join = Proto.varint(1, 2) + Proto.varint(3, 2) + Proto.bytes(4, clientDetails)
        return byteArrayOf(FRAME_TYPE_RTC) + Proto.varint(1, System.currentTimeMillis()) + Proto.varint(2, JOIN) + Proto.bytes(4, join)
    }

    private fun leaveFrame(): ByteArray =
        byteArrayOf(FRAME_TYPE_RTC) + Proto.varint(1, System.currentTimeMillis()) + Proto.varint(2, LEAVE) + Proto.bytes(11, ByteArray(0))

    /** Just enough protobuf for the JOIN, JOIN_ACK and LEAVE frames. */
    private object Proto {
        fun varint(field: Int, value: Long): ByteArray = rawVarint((field shl 3).toLong()) + rawVarint(value)
        fun varint(field: Int, value: Int): ByteArray = varint(field, value.toLong())
        fun bytes(field: Int, value: ByteArray): ByteArray = rawVarint((field shl 3 or 2).toLong()) + rawVarint(value.size.toLong()) + value
        fun string(field: Int, value: String): ByteArray = bytes(field, value.toByteArray())

        private fun rawVarint(input: Long): ByteArray {
            val out = ByteArrayOutputStream()
            var v = input
            while (true) {
                val b = (v and 0x7F).toInt()
                v = v ushr 7
                if (v == 0L) {
                    out.write(b)
                    return out.toByteArray()
                }
                out.write(b or 0x80)
            }
        }

        class Message(private val fields: List<Pair<Int, Any>>) {
            fun varint(field: Int): Long? = fields.firstOrNull { it.first == field && it.second is Long }?.second as Long?
            fun bytes(field: Int): ByteArray? = fields.firstOrNull { it.first == field && it.second is ByteArray }?.second as ByteArray?
            fun allBytes(field: Int): List<ByteArray> = fields.filter { it.first == field && it.second is ByteArray }.map { it.second as ByteArray }
        }

        /** Null for a truncated or malformed message. */
        fun parse(data: ByteArray, offset: Int = 0): Message? {
            val fields = mutableListOf<Pair<Int, Any>>()
            var i = offset
            fun readVarint(): Long? {
                var result = 0L
                var shift = 0
                while (i < data.size && shift < 64) {
                    val b = data[i++].toInt() and 0xFF
                    result = result or ((b and 0x7F).toLong() shl shift)
                    if (b < 0x80) return result
                    shift += 7
                }
                return null
            }
            while (i < data.size) {
                val key = readVarint() ?: return null
                val field = (key ushr 3).toInt()
                when ((key and 7).toInt()) {
                    0 -> fields += field to (readVarint() ?: return null)
                    1 -> i += 8
                    2 -> {
                        val length = readVarint() ?: return null
                        if (length < 0 || length > data.size - i) return null
                        fields += field to data.copyOfRange(i, i + length.toInt())
                        i += length.toInt()
                    }
                    5 -> i += 4
                    else -> return null
                }
                if (i > data.size) return null
            }
            return Message(fields)
        }
    }

    companion object {
        private val client = OkHttpClient.Builder().readTimeout(0, TimeUnit.MILLISECONDS).build()
        private const val TAG = "ConnectionCheck"
        private const val FRAME_TYPE_RTC: Byte = 0x05
        private const val JOIN = 1
        private const val JOIN_ACK = 2L
        private const val LEAVE = 9
        private const val JOIN_TIMEOUT_MS = 10_000L
        private const val PROBE_TIMEOUT_MS = 5_000
    }
}
