/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdk.meetings.internal.audio

import com.xodee.client.audio.audioclient.AttendeeUpdate
import com.xodee.client.audio.audioclient.AudioClientLogListener
import com.xodee.client.audio.audioclient.AudioClientMetricsListener
import com.xodee.client.audio.audioclient.AudioClientPresenceListener
import com.xodee.client.audio.audioclient.AudioClientPrimaryMeetingEventListener
import com.xodee.client.audio.audioclient.AudioClientSignalStrengthChangeListener
import com.xodee.client.audio.audioclient.AudioClientStateChangeListener
import com.xodee.client.audio.audioclient.AudioClientTranscriptEventsListener
import com.xodee.client.audio.audioclient.AudioClientVolumeStateChangeListener
import com.xodee.client.audio.audioclient.transcript.TranscriptEvent
import java.util.concurrent.atomic.AtomicReference

/**
 * Receives the callbacks of the [com.xodee.client.audio.audioclient.AudioClient] that all meeting sessions share,
 * and passes them to the [AudioClientObserver] of the session that started it.
 */
internal object SharedAudioClientListener : AudioClientStateChangeListener,
    AudioClientVolumeStateChangeListener,
    AudioClientSignalStrengthChangeListener, AudioClientLogListener,
    AudioClientMetricsListener, AudioClientPresenceListener,
    AudioClientTranscriptEventsListener, AudioClientPrimaryMeetingEventListener {

    private val activeObserver = AtomicReference<AudioClientObserver?>()

    fun setActiveObserver(observer: AudioClientObserver) {
        activeObserver.set(observer)
    }

    fun clearActiveObserver(observer: AudioClientObserver) {
        activeObserver.compareAndSet(observer, null)
    }

    fun isActiveObserver(observer: AudioClientObserver): Boolean {
        return activeObserver.get() === observer
    }

    override fun onAudioClientStateChange(newInternalAudioState: Int, newInternalAudioStatus: Int) {
        activeObserver.get()?.onAudioClientStateChange(newInternalAudioState, newInternalAudioStatus)
    }

    override fun onVolumeStateChange(attendeeUpdates: Array<out AttendeeUpdate>?) {
        activeObserver.get()?.onVolumeStateChange(attendeeUpdates)
    }

    override fun onSignalStrengthChange(attendeeUpdates: Array<out AttendeeUpdate>?) {
        activeObserver.get()?.onSignalStrengthChange(attendeeUpdates)
    }

    override fun onLogMessage(logLevel: Int, message: String?) {
        activeObserver.get()?.onLogMessage(logLevel, message)
    }

    override fun onMetrics(metrics: IntArray?, values: DoubleArray?) {
        activeObserver.get()?.onMetrics(metrics, values)
    }

    override fun onAttendeesPresenceChange(attendeeUpdates: Array<out AttendeeUpdate>?) {
        activeObserver.get()?.onAttendeesPresenceChange(attendeeUpdates)
    }

    override fun onTranscriptEventsReceived(events: Array<out TranscriptEvent>?) {
        activeObserver.get()?.onTranscriptEventsReceived(events)
    }

    override fun onAudioClientPrimaryMeetingEvent(type: Int, status: Int) {
        activeObserver.get()?.onAudioClientPrimaryMeetingEvent(type, status)
    }
}
