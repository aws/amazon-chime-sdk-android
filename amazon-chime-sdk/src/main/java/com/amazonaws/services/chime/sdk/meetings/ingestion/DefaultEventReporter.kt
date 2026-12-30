/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdk.meetings.ingestion

import com.amazonaws.services.chime.sdk.meetings.internal.ingestion.SDKEvent
import com.amazonaws.services.chime.sdk.meetings.utils.logger.Logger
import java.util.Timer
import java.util.TimerTask

class DefaultEventReporter constructor(
    private val ingestionConfiguration: IngestionConfiguration,
    private val eventBuffer: EventBuffer,
    private val logger: Logger,
    // isDaemon is false to kill when app gets killed.
    // This is to make sure timer doesn't continuously run after app is killed.
    private var timer: Timer = Timer("DefaultEventReporter", false)
) : EventReporter {
    private val TAG = "DefaultEventReporter"

    private var isStarted = false
    private var isTimerScheduled = false
    private var isTimerCancelled = false

    init {
        start()
    }

    override fun report(event: SDKEvent) {
        val updatedEvent = event.putAttributes(ingestionConfiguration.clientConfiguration.metadataAttributes)

        eventBuffer.add(updatedEvent)
    }

    @Synchronized
    override fun start() {
        if (isStarted || ingestionConfiguration.disabled) {
            return
        }

        isStarted = true
        if (isTimerScheduled) {
            return
        }

        try {
            if (isTimerCancelled) {
                timer = Timer("DefaultEventReporter", false)
                isTimerCancelled = false
            }
            timer.scheduleAtFixedRate(
                object : TimerTask() {
                    override fun run() = processAndCancelTimerIfStopped()
                },
                ingestionConfiguration.flushIntervalMs,
                ingestionConfiguration.flushIntervalMs
            )
            isTimerScheduled = true
        } catch (error: Error) {
            logger.error(TAG, "Failed to start timer for event buffer to process")
            isStarted = false
        }
    }

    @Synchronized
    override fun stop() {
        isStarted = false
    }

    private fun processAndCancelTimerIfStopped() {
        eventBuffer.process()
        synchronized(this) {
            if (!isStarted) {
                timer.cancel()
                isTimerScheduled = false
                isTimerCancelled = true
            }
        }
    }
}
