/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdk.meetings.audiovideo.audio.activespeakerdetector

import com.amazonaws.services.chime.sdk.meetings.audiovideo.AttendeeInfo
import com.amazonaws.services.chime.sdk.meetings.audiovideo.audio.activespeakerpolicy.DefaultActiveSpeakerPolicy
import com.amazonaws.services.chime.sdk.meetings.internal.audio.AudioClientObserver
import io.mockk.MockKAnnotations
import io.mockk.impl.annotations.MockK
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class DefaultActiveSpeakerDetectorTimerThreadTest {
    @MockK
    private lateinit var audioClientObserver: AudioClientObserver

    private val activeSpeakerObserver = object : ActiveSpeakerObserver {
        override val scoreCallbackIntervalMs: Int? = null

        override fun onActiveSpeakerDetected(attendeeInfo: Array<AttendeeInfo>) {
        }

        override fun onActiveSpeakerScoreChanged(scores: Map<AttendeeInfo, Double>) {
        }
    }

    @Before
    fun setup() {
        MockKAnnotations.init(this, relaxUnitFun = true)
    }

    @Test
    fun `DefaultActiveSpeakerDetector should not leave an activity timer thread running after the last observer is removed`() {
        val threadsBefore = activityTimerThreads()
        val detector = DefaultActiveSpeakerDetector(audioClientObserver)
        detector.addActiveSpeakerObserver(DefaultActiveSpeakerPolicy(), activeSpeakerObserver)
        detector.removeActiveSpeakerObserver(activeSpeakerObserver)

        (activityTimerThreads() - threadsBefore).forEach { it.join(1000) }

        assertEquals(emptySet<Thread>(), activityTimerThreads() - threadsBefore)
    }

    private fun activityTimerThreads(): Set<Thread> =
        Thread.getAllStackTraces().keys.filter { it.name == "ScheduleActivityTimer" && it.isAlive }.toSet()
}
