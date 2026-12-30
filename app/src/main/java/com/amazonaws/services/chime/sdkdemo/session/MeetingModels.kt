/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.session

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.VideoPauseState
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.VideoPriority
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.VideoResolution
import com.amazonaws.services.chime.sdkdemo.config.Strings

class Participant(
    val attendeeId: String,
    val name: String,
    val joinOrder: Long,
    val isSelf: Boolean,
    val isContent: Boolean
) {
    var level by mutableFloatStateOf(0f)
    var muted by mutableStateOf(false)
    var speaking by mutableStateOf(false)
    var signal by mutableIntStateOf(100)
    var handRaised by mutableStateOf(false)
    var reaction by mutableStateOf<String?>(null)
}

data class TileInfo(
    val tileId: Int,
    val attendeeId: String,
    val isLocal: Boolean,
    val isContent: Boolean,
    val pauseState: VideoPauseState
)

enum class Connection { Good, Poor, Reconnecting }

enum class StageLayout { Speaker, Gallery, Spotlight }

enum class LeftReason { Left, Ended, Removed, Disconnected }

data class ChatMessage(
    val senderAttendeeId: String,
    val senderName: String,
    val text: String,
    val timestampMs: Long,
    val isSelf: Boolean
)

data class TranscriptLine(
    val resultId: String,
    val attendeeId: String,
    val name: String,
    val text: String,
    val partial: Boolean,
    val entities: List<IntRange>
)

data class FloatingReaction(val id: Long, val emoji: String, val sender: String, val x: Float)

val REACTION_EMOJI = listOf(
    "👍" to Strings.reactionThumbsUp,
    "👏" to Strings.reactionClap,
    "❤️" to Strings.reactionHeart,
    "😂" to Strings.reactionLaugh,
    "😮" to Strings.reactionSurprised,
    "🎉" to Strings.reactionCelebrate
)

/** The tile menu's Video resolution choices, lowest first. */
val TILE_VIDEO_RESOLUTIONS = listOf(VideoResolution.Low to Strings.low, VideoResolution.Medium to Strings.medium, VideoResolution.High to Strings.high)

/** The tile menu's Video priority choices, lowest first. */
val TILE_VIDEO_PRIORITIES = listOf(
    VideoPriority.Lowest to Strings.lowest,
    VideoPriority.Low to Strings.low,
    VideoPriority.Medium to Strings.medium,
    VideoPriority.High to Strings.high,
    VideoPriority.Highest to Strings.highest
)

/**
 * The priority and resolution one remote video is subscribed with. Content gets the highest. A camera video gets the
 * Video priority and Video resolution chosen in its tile menu; without a choice, high for the featured video and
 * medium for the rest.
 */
fun videoSubscription(attendeeId: String, featured: String?, resolution: VideoResolution?, priority: VideoPriority?): Pair<VideoPriority, VideoResolution> {
    if (attendeeId.endsWith("#content")) return VideoPriority.Highest to VideoResolution.High
    val stage = if (attendeeId == featured) VideoPriority.High to VideoResolution.High else VideoPriority.Medium to VideoResolution.Medium
    return (priority ?: stage.first) to (resolution ?: stage.second)
}

/** The part of an external user ID after `#`, which the demo server sets to the attendee's name. */
fun displayNameOf(externalUserId: String): String = externalUserId.substringAfter("#", externalUserId)

fun initialsOf(name: String): String {
    val words = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return "?"
    val first = words.first().first().uppercaseChar()
    return if (words.size == 1) "$first" else "$first${words.last().first().uppercaseChar()}"
}

fun hueOf(attendeeId: String): Int {
    var hash = 0L
    for (c in attendeeId) hash = (hash * 31 + c.code) and 0xFFFFFFFFL
    return (hash % 360).toInt()
}
