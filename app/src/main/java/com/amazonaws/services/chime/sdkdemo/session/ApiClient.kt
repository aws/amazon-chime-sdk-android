/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.session

import com.amazonaws.services.chime.sdk.meetings.session.Attendee
import com.amazonaws.services.chime.sdk.meetings.session.CreateAttendeeResponse
import com.amazonaws.services.chime.sdk.meetings.session.CreateMeetingResponse
import com.amazonaws.services.chime.sdk.meetings.session.MediaPlacement
import com.amazonaws.services.chime.sdk.meetings.session.Meeting
import com.amazonaws.services.chime.sdk.meetings.session.MeetingFeatures
import com.amazonaws.services.chime.sdk.meetings.session.MeetingSessionConfiguration
import com.amazonaws.services.chime.sdkdemo.config.Strings
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class JoinRequest(
    val meeting: String,
    val name: String,
    val region: String,
    val echoReduction: Boolean,
    val videoMaxResolution: String,
    val contentMaxResolution: String,
    val maxAttendeeCount: Int?,
    val primaryExternalMeetingId: String?,
    val audioCapability: String?,
    val videoCapability: String?,
    val contentCapability: String?
)

data class JoinInfo(
    val configuration: MeetingSessionConfiguration,
    val mediaRegion: String,
    val primaryExternalMeetingId: String?,
    val videoMaxResolution: String?,
    val contentMaxResolution: String?
)

data class MeetingLookup(val exists: Boolean, val mediaRegion: String?)

class ApiClient(private val baseUrl: () -> String) {

    suspend fun join(request: JoinRequest): JoinInfo {
        val params = linkedMapOf(
            "title" to request.meeting,
            "name" to request.name,
            "region" to request.region,
            "ns_es" to request.echoReduction.toString(),
            "v_rs" to request.videoMaxResolution,
            "c_rs" to request.contentMaxResolution
        )
        request.maxAttendeeCount?.let { params["a_cnt"] = it.toString() }
        request.primaryExternalMeetingId?.takeIf { it.isNotEmpty() }?.let { params["primaryExternalMeetingId"] = it }
        request.audioCapability?.let { params["attendeeAudioCapability"] = it }
        request.videoCapability?.let { params["attendeeVideoCapability"] = it }
        request.contentCapability?.let { params["attendeeContentCapability"] = it }
        return parseJoinInfo(request("POST", "join", params))
    }

    suspend fun lookupMeeting(title: String): MeetingLookup? = runCatching {
        val json = JSONObject(request("GET", "meeting", mapOf("title" to title)))
        MeetingLookup(json.optBoolean("exists"), json.optString("mediaRegion").ifEmpty { null })
    }.getOrNull()

    suspend fun endMeeting(title: String) {
        request("POST", "end", mapOf("title" to title))
    }

    suspend fun startTranscription(title: String, engine: String, language: String?, region: String, streamParams: JSONObject) {
        val params = linkedMapOf("title" to title, "engine" to engine)
        language?.let { params["language"] = it }
        params["region"] = region
        params["transcriptionStreamParams"] = streamParams.toString()
        request("POST", "start_transcription", params)
    }

    suspend fun stopTranscription(title: String) {
        request("POST", "stop_transcription", mapOf("title" to title))
    }

    suspend fun nearestRegion(): String? = withContext(Dispatchers.IO) {
        runCatching {
            val connection = URL(NEAREST_REGION_URL).openConnection() as HttpURLConnection
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            JSONObject(connection.inputStream.bufferedReader().use { it.readText() }).optString("region").ifEmpty { null }
        }.getOrNull()
    }

    private suspend fun request(method: String, path: String, params: Map<String, String>): String = withContext(Dispatchers.IO) {
        val base = baseUrl()
        if (base.isEmpty()) throw IOException(Strings.noServerUrl)
        val query = params.entries.joinToString("&") { (k, v) -> "${encode(k)}=${encode(v)}" }
        val connection = URL("$base$path?$query").openConnection() as HttpURLConnection
        connection.requestMethod = method
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        if (method == "POST") {
            connection.doOutput = true
            connection.outputStream.close()
        }
        val code = connection.responseCode
        val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader()?.use { it.readText() } ?: ""
        if (code !in 200..299) {
            val error = runCatching { JSONObject(body).optString("error") }.getOrNull()?.ifEmpty { null }
            throw IOException(Strings.serverError(code, error ?: body.trim().take(MAX_ERROR_BODY)))
        }
        body
    }

    private fun encode(value: String) = URLEncoder.encode(value, "UTF-8")

    companion object {
        private const val TIMEOUT_MS = 15_000
        private const val MAX_ERROR_BODY = 200
        private const val NEAREST_REGION_URL = "https://nearest-media-region.l.chime.aws"

        fun parseJoinInfo(body: String): JoinInfo {
            val joinInfo = JSONObject(body).getJSONObject("JoinInfo")
            val meeting = joinInfo.getJSONObject("Meeting").getJSONObject("Meeting")
            val attendee = joinInfo.getJSONObject("Attendee").getJSONObject("Attendee")
            val placement = meeting.getJSONObject("MediaPlacement")
            val features = meeting.optJSONObject("MeetingFeatures")
            val videoMax = features?.optJSONObject("Video")?.optString("MaxResolution")?.ifEmpty { null }
            val contentMax = features?.optJSONObject("Content")?.optString("MaxResolution")?.ifEmpty { null }
            val mediaRegion = meeting.getString("MediaRegion")
            val createMeeting = CreateMeetingResponse(
                Meeting(
                    meeting.optString("ExternalMeetingId").ifEmpty { null },
                    MediaPlacement(
                        placement.getString("AudioFallbackUrl"),
                        placement.getString("AudioHostUrl"),
                        placement.getString("SignalingUrl"),
                        placement.optString("TurnControlUrl"),
                        placement.optString("EventIngestionUrl").ifEmpty { null }
                    ),
                    mediaRegion,
                    meeting.getString("MeetingId"),
                    MeetingFeatures(videoMax, contentMax)
                )
            )
            val createAttendee = CreateAttendeeResponse(
                Attendee(attendee.getString("AttendeeId"), attendee.getString("ExternalUserId"), attendee.getString("JoinToken"))
            )
            return JoinInfo(
                MeetingSessionConfiguration(createMeeting, createAttendee) { it },
                mediaRegion,
                joinInfo.optString("PrimaryExternalMeetingId").ifEmpty { null },
                videoMax,
                contentMax
            )
        }
    }
}
