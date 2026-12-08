/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.devices

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import com.amazonaws.services.chime.sdkdemo.config.Strings
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Microphone level, microphone test and test tone for the device page, before the meeting owns the audio. */
object AudioTools {
    private const val SAMPLE_RATE = 16000
    private const val TONE_RATE = 48000

    /** Reads the microphone and reports a 0-100 level (log scale of the peak) until the job is cancelled. */
    @SuppressLint("MissingPermission")
    fun meter(scope: CoroutineScope, onLevel: (Int) -> Unit): Job = scope.launch(Dispatchers.IO) {
        val size = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val record = runCatching {
            AudioRecord(MediaRecorder.AudioSource.MIC, SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, size * 2)
        }.getOrNull() ?: return@launch
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            return@launch
        }
        val buffer = ShortArray(SAMPLE_RATE / 30)
        try {
            record.startRecording()
            while (isActive) {
                val read = record.read(buffer, 0, buffer.size)
                // A negative result is an error (for example a dead audio server) that does not clear by retrying.
                if (read < 0) break
                if (read == 0) continue
                var peak = 0
                for (i in 0 until read) peak = max(peak, abs(buffer[i].toInt()))
                val level = levelOf(peak / 32768.0)
                withContext(Dispatchers.Main) { onLevel(level) }
            }
        } finally {
            record.stop()
            record.release()
        }
    }

    fun levelOf(peak: Double): Int {
        if (peak <= 0.0) return 0
        val percent = (ln(0.01) - ln(peak)) / ln(0.01) * 100
        return min(100, max(0, percent.toInt()))
    }

    /** Records 3 seconds, then plays them back; [onState] gets the label to show. */
    @SuppressLint("MissingPermission")
    suspend fun micTest(onState: (String?) -> Unit) = withContext(Dispatchers.IO) {
        val samples = ShortArray(SAMPLE_RATE * 3)
        val size = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val record = AudioRecord(MediaRecorder.AudioSource.MIC, SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, size * 2)
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            error(Strings.recordingFailed)
        }
        try {
            record.startRecording()
            var offset = 0
            var lastSecond = -1
            while (offset < samples.size) {
                val secondsLeft = 3 - offset / SAMPLE_RATE
                if (secondsLeft != lastSecond) {
                    lastSecond = secondsLeft
                    withContext(Dispatchers.Main) { onState(Strings.micTestRecording(secondsLeft)) }
                }
                val read = record.read(samples, offset, min(SAMPLE_RATE / 10, samples.size - offset))
                if (read < 0) error(Strings.recordingFailed)
                offset += read
            }
        } finally {
            record.stop()
            record.release()
        }
        withContext(Dispatchers.Main) { onState(Strings.playing) }
        play(samples, SAMPLE_RATE)
        withContext(Dispatchers.Main) { onState(null) }
    }

    /** A 440 Hz tone: 0.1 s ramp up, 1 s hold, 0.1 s ramp down, peak gain 0.1. */
    suspend fun testSound() = withContext(Dispatchers.IO) {
        val ramp = (TONE_RATE * 0.1).toInt()
        val hold = TONE_RATE
        val total = ramp * 2 + hold
        val samples = ShortArray(total) { i ->
            val envelope = when {
                i < ramp -> i.toDouble() / ramp
                i >= ramp + hold -> (total - i).toDouble() / ramp
                else -> 1.0
            }
            (sin(2 * PI * 440 * i / TONE_RATE) * envelope * 0.1 * Short.MAX_VALUE).toInt().toShort()
        }
        play(samples, TONE_RATE)
    }

    // The constructor rather than AudioTrack.Builder, which needs API 23.
    private suspend fun play(samples: ShortArray, rate: Int) {
        val track = AudioTrack(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build(),
            AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
            samples.size * 2, AudioTrack.MODE_STATIC, AudioManager.AUDIO_SESSION_ID_GENERATE
        )
        try {
            track.write(samples, 0, samples.size)
            track.play()
            delay(samples.size * 1000L / rate + 100)
        } finally {
            track.stop()
            track.release()
        }
    }
}
