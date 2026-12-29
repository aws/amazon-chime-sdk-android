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

/** A join response field is missing or of the wrong type; the message names it by its path. */
class JoinInfoException(message: String) : IllegalArgumentException(message)

/**
 * Settings > General > Override join info: a join made outside the demo server, as the demo server's join response
 * (`{"JoinInfo": {"Meeting": ..., "Attendee": ...}}`) or its `JoinInfo` alone, where Meeting is a GetMeeting response
 * and Attendee a CreateAttendee response.
 */
object JoinInfoOverride {
    /** Null when [text] is blank. */
    fun parse(text: String): Result<JoinInfo>? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        val root = runCatching { JSONObject(trimmed) }.getOrNull() ?: return Result.failure(invalid(Strings.joinInfoNotJson))
        return try {
            Result.success(if (root.has("JoinInfo")) ApiClient.parseJoinInfo(trimmed) else ApiClient.joinInfoOf(root, ""))
        } catch (e: JoinInfoException) {
            Result.failure(invalid(e.message ?: ""))
        }
    }

    /** The meeting's ExternalMeetingId, else its MeetingId. */
    fun title(info: JoinInfo): String = info.configuration.externalMeetingId ?: info.configuration.meetingId

    fun name(info: JoinInfo): String = displayNameOf(info.configuration.credentials.externalUserId)

    private fun invalid(detail: String) = IllegalArgumentException(Strings.invalidJoinInfoOverride(detail))
}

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

        fun parseJoinInfo(body: String): JoinInfo = joinInfoOf(JSONObject(body).obj("JoinInfo", ""), "JoinInfo")

        /** [joinInfo] is a `JoinInfo` object of the demo server's join response; [path] names it in errors. */
        fun joinInfoOf(joinInfo: JSONObject, path: String): JoinInfo {
            val meetingPath = join(path, "Meeting")
            val meeting = joinInfo.obj("Meeting", path).obj("Meeting", meetingPath)
            val inMeeting = join(meetingPath, "Meeting")
            val attendeePath = join(path, "Attendee")
            val attendee = joinInfo.obj("Attendee", path).obj("Attendee", attendeePath)
            val inAttendee = join(attendeePath, "Attendee")
            val placementPath = join(inMeeting, "MediaPlacement")
            val placement = meeting.obj("MediaPlacement", inMeeting)
            val features = meeting.optObj("MeetingFeatures", inMeeting)
            val featuresPath = join(inMeeting, "MeetingFeatures")
            val videoMax = features?.optObj("Video", featuresPath)?.optStr("MaxResolution", join(featuresPath, "Video"))?.ifEmpty { null }
            val contentMax = features?.optObj("Content", featuresPath)?.optStr("MaxResolution", join(featuresPath, "Content"))?.ifEmpty { null }
            val mediaRegion = meeting.str("MediaRegion", inMeeting)
            val createMeeting = CreateMeetingResponse(
                Meeting(
                    meeting.optStr("ExternalMeetingId", inMeeting)?.ifEmpty { null },
                    MediaPlacement(
                        placement.optStr("AudioFallbackUrl", placementPath) ?: "",
                        placement.str("AudioHostUrl", placementPath),
                        placement.str("SignalingUrl", placementPath),
                        placement.optStr("TurnControlUrl", placementPath) ?: "",
                        placement.optStr("EventIngestionUrl", placementPath)?.ifEmpty { null }
                    ),
                    mediaRegion,
                    meeting.str("MeetingId", inMeeting),
                    MeetingFeatures(videoMax, contentMax)
                )
            )
            val createAttendee = CreateAttendeeResponse(
                Attendee(attendee.str("AttendeeId", inAttendee), attendee.str("ExternalUserId", inAttendee), attendee.str("JoinToken", inAttendee))
            )
            return JoinInfo(
                MeetingSessionConfiguration(createMeeting, createAttendee) { it },
                mediaRegion,
                joinInfo.optStr("PrimaryExternalMeetingId", path)?.ifEmpty { null },
                videoMax,
                contentMax
            )
        }

        private fun join(path: String, key: String) = if (path.isEmpty()) key else "$path.$key"

        private fun JSONObject.obj(key: String, path: String): JSONObject = field<JSONObject>(key, path, required = true)!!

        private fun JSONObject.optObj(key: String, path: String): JSONObject? = field(key, path, required = false)

        private fun JSONObject.str(key: String, path: String): String = field<String>(key, path, required = true)!!

        private fun JSONObject.optStr(key: String, path: String): String? = field(key, path, required = false)

        /** Absent: missing if [required]; JSON null: absent for an optional field, the wrong type for a required one. */
        private inline fun <reified T> JSONObject.field(key: String, path: String, required: Boolean): T? {
            val value = opt(key)
            return when {
                value == null -> if (required) throw JoinInfoException(Strings.joinInfoMissing(join(path, key))) else null
                value == JSONObject.NULL -> if (required) throw JoinInfoException(Strings.joinInfoWrongType(join(path, key))) else null
                value is T -> value
                else -> throw JoinInfoException(Strings.joinInfoWrongType(join(path, key)))
            }
        }
    }
}
