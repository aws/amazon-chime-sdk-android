/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JoinInfoOverrideTest {
    private val meeting = """{"Meeting": {"MeetingId": "m-1", "ExternalMeetingId": "standup", "MediaRegion": "us-east-1",
        "MediaPlacement": {"AudioHostUrl": "a.example:3478", "AudioFallbackUrl": "wss://a.example", "SignalingUrl": "wss://s.example", "TurnControlUrl": "https://t.example"}}}"""
    private val attendee = """{"Attendee": {"AttendeeId": "a-1", "ExternalUserId": "1a2b3c4d#Pat", "JoinToken": "token"}}"""

    private fun error(text: String) = JoinInfoOverride.parse(text)!!.exceptionOrNull()!!.message

    @Test
    fun `an empty field is no override`() {
        assertNull(JoinInfoOverride.parse("  \n"))
    }

    @Test
    fun `reads the demo server's join response and the bare JoinInfo alike`() {
        for (text in listOf("""{"JoinInfo": {"Meeting": $meeting, "Attendee": $attendee}}""", """{"Meeting": $meeting, "Attendee": $attendee}""")) {
            val info = JoinInfoOverride.parse(text)!!.getOrThrow()
            assertEquals("m-1", info.configuration.meetingId)
            assertEquals("token", info.configuration.credentials.joinToken)
            assertEquals("us-east-1", info.mediaRegion)
            assertEquals("standup", JoinInfoOverride.title(info))
            assertEquals("Pat", JoinInfoOverride.name(info))
        }
    }

    @Test
    fun `the title falls back to the MeetingId`() {
        val bare = meeting.replace(""""ExternalMeetingId": "standup", """, "")
        assertEquals("m-1", JoinInfoOverride.title(JoinInfoOverride.parse("""{"Meeting": $bare, "Attendee": $attendee}""")!!.getOrThrow()))
    }

    @Test
    fun `names text that is not a JSON object`() {
        assertEquals("Invalid join info override: it is not a JSON object.", error("""{"JoinInfo": """))
        assertEquals("Invalid join info override: it is not a JSON object.", error("""[1, 2]"""))
    }

    @Test
    fun `names a missing field by its path`() {
        val noPlacement = meeting.replace(Regex(""",\s*"MediaPlacement": \{[^}]*\}"""), "")
        assertEquals("Invalid join info override: JoinInfo.Meeting.Meeting.MediaPlacement is missing.", error("""{"JoinInfo": {"Meeting": $noPlacement, "Attendee": $attendee}}"""))
        assertEquals("Invalid join info override: Attendee.Attendee.JoinToken is missing.", error("""{"Meeting": $meeting, "Attendee": ${attendee.replace(""", "JoinToken": "token"""", "")}}"""))
        assertEquals("Invalid join info override: JoinInfo.Attendee is missing.", error("""{"JoinInfo": {"Meeting": $meeting}}"""))
    }

    @Test
    fun `names a field of the wrong type by its path`() {
        assertEquals("Invalid join info override: Meeting.Meeting.MeetingId has the wrong type.", error("""{"Meeting": ${meeting.replace("\"m-1\"", "7")}, "Attendee": $attendee}"""))
        assertEquals("Invalid join info override: JoinInfo.Attendee.Attendee.JoinToken has the wrong type.", error("""{"JoinInfo": {"Meeting": $meeting, "Attendee": ${attendee.replace("\"token\"", "null")}}}"""))
        assertEquals("Invalid join info override: JoinInfo has the wrong type.", error("""{"JoinInfo": "x"}"""))
    }
}
