/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdk.meetings.internal.audio

import com.xodee.client.audio.audioclient.AttendeeUpdate
import com.xodee.client.audio.audioclient.transcript.TranscriptEvent
import io.mockk.MockKAnnotations
import io.mockk.impl.annotations.MockK
import io.mockk.verify
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SharedAudioClientListenerTest {
    @MockK
    private lateinit var firstObserver: AudioClientObserver

    @MockK
    private lateinit var secondObserver: AudioClientObserver

    private val attendeeUpdates = arrayOf<AttendeeUpdate>()
    private val transcriptEvents = arrayOf<TranscriptEvent>()
    private val metrics = intArrayOf(1)
    private val metricValues = doubleArrayOf(2.0)

    @Before
    fun setup() {
        MockKAnnotations.init(this, relaxUnitFun = true)
    }

    @After
    fun teardown() {
        SharedAudioClientListener.clearActiveObserver(firstObserver)
        SharedAudioClientListener.clearActiveObserver(secondObserver)
    }

    @Test
    fun `callbacks should go to the active observer only`() {
        SharedAudioClientListener.setActiveObserver(firstObserver)

        SharedAudioClientListener.onAudioClientStateChange(1, 2)
        SharedAudioClientListener.onVolumeStateChange(attendeeUpdates)
        SharedAudioClientListener.onSignalStrengthChange(attendeeUpdates)
        SharedAudioClientListener.onLogMessage(3, "message")
        SharedAudioClientListener.onMetrics(metrics, metricValues)
        SharedAudioClientListener.onAttendeesPresenceChange(attendeeUpdates)
        SharedAudioClientListener.onTranscriptEventsReceived(transcriptEvents)
        SharedAudioClientListener.onAudioClientPrimaryMeetingEvent(4, 5)

        verify(exactly = 1) {
            firstObserver.onAudioClientStateChange(1, 2)
            firstObserver.onVolumeStateChange(attendeeUpdates)
            firstObserver.onSignalStrengthChange(attendeeUpdates)
            firstObserver.onLogMessage(3, "message")
            firstObserver.onMetrics(metrics, metricValues)
            firstObserver.onAttendeesPresenceChange(attendeeUpdates)
            firstObserver.onTranscriptEventsReceived(transcriptEvents)
            firstObserver.onAudioClientPrimaryMeetingEvent(4, 5)
        }
        verify(exactly = 0) { secondObserver.onAudioClientStateChange(any(), any()) }
    }

    @Test
    fun `callbacks should go to the observer that became active last`() {
        SharedAudioClientListener.setActiveObserver(firstObserver)
        SharedAudioClientListener.setActiveObserver(secondObserver)

        SharedAudioClientListener.onAudioClientStateChange(1, 2)

        verify(exactly = 0) { firstObserver.onAudioClientStateChange(any(), any()) }
        verify(exactly = 1) { secondObserver.onAudioClientStateChange(1, 2) }
    }

    @Test
    fun `callbacks should be dropped after the active observer is cleared`() {
        SharedAudioClientListener.setActiveObserver(firstObserver)
        SharedAudioClientListener.clearActiveObserver(firstObserver)

        SharedAudioClientListener.onAudioClientStateChange(1, 2)

        verify(exactly = 0) { firstObserver.onAudioClientStateChange(any(), any()) }
    }

    @Test
    fun `clearActiveObserver should not clear a different active observer`() {
        SharedAudioClientListener.setActiveObserver(secondObserver)

        SharedAudioClientListener.clearActiveObserver(firstObserver)

        assertTrue(SharedAudioClientListener.isActiveObserver(secondObserver))
    }
}
