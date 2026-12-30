/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import com.amazonaws.services.chime.sdkdemo.R
import com.amazonaws.services.chime.sdkdemo.app.DemoActivity
import com.amazonaws.services.chime.sdkdemo.app.DemoApplication
import com.amazonaws.services.chime.sdkdemo.config.Strings

/** Keeps the call alive in the background and shows it as an ongoing-call notification with Mute and Leave. */
class MicrophoneService : Service() {
    private lateinit var notificationManager: NotificationManager
    private val binder = MicrophoneBinder()
    private var title = ""
    private var muted = false
    private var canMute = true
    private var foreground = false

    inner class MicrophoneBinder : Binder() {
        fun getService(): MicrophoneService = this@MicrophoneService
    }

    override fun onCreate() {
        super.onCreate()
        notificationManager =
            applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        intent?.getStringExtra(EXTRA_TITLE)?.let { title = it }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notificationManager.deleteNotificationChannel(LEGACY_CHANNEL_ID)
            val channel = NotificationChannel(CHANNEL_ID, Strings.ongoingMeetingChannel, NotificationManager.IMPORTANCE_LOW)
            channel.description = Strings.ongoingMeetingChannelDescription
            channel.setShowBadge(false)
            notificationManager.createNotificationChannel(channel)
        }

        // A listen-only meeting has no microphone permission, which the microphone type requires on API 34 and later.
        val type = if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                startForeground(NOTIFICATION_ID, notification(), type)
            } else {
                startForeground(NOTIFICATION_ID, notification())
            }
        } catch (e: RuntimeException) {
            // The system can refuse a foreground start (for example from the background); the meeting goes on without it.
            stopSelf()
            return START_NOT_STICKY
        }
        foreground = true
        // Not sticky: after a process death there is no meeting left to show.
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        (application as DemoApplication).viewModel.onTaskRemoved()
    }

    /** Follows the meeting title and mute state; posts only once the service is in the foreground. */
    fun update(title: String, muted: Boolean, canMute: Boolean) {
        this.title = title
        this.muted = muted
        this.canMute = canMute
        if (!foreground) return
        try {
            notificationManager.notify(NOTIFICATION_ID, notification())
        } catch (e: IllegalArgumentException) {
            // CallStyle is refused if the system no longer sees the foreground service; the plain form is not.
            notificationManager.notify(NOTIFICATION_ID, notification(callStyle = false))
        }
    }

    private fun notification(callStyle: Boolean = true): Notification {
        val name = title.ifBlank { Strings.meetingSection }
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, DemoActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        )
        val leave = MeetingActions.pendingIntent(this, MeetingActions.LEAVE)
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_meeting)
            .setContentTitle(name)
            .setContentText(Strings.ongoingMeetingText(muted))
            .setContentIntent(open)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        val mute = if (!canMute) {
            null
        } else if (muted) {
            action(R.drawable.ic_mic_off, Strings.unmute, MeetingActions.UNMUTE)
        } else {
            action(R.drawable.ic_mic, Strings.mute, MeetingActions.MUTE)
        }
        if (callStyle && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setStyle(NotificationCompat.CallStyle.forOngoingCall(Person.Builder().setName(name).setImportant(true).build(), leave))
            mute?.let { builder.addAction(it) }
        } else {
            mute?.let { builder.addAction(it) }
            builder.addAction(action(R.drawable.ic_leave, Strings.leave, MeetingActions.LEAVE))
        }
        return builder.build()
    }

    // Lollipop and Marshmallow draw action icons untinted on a white shade, so they get text only there.
    private fun action(icon: Int, label: String, action: String): NotificationCompat.Action =
        NotificationCompat.Action.Builder(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) icon else 0, label, MeetingActions.pendingIntent(this, action)).build()

    companion object {
        private const val CHANNEL_ID = "OngoingMeeting"
        private const val LEGACY_CHANNEL_ID = "MicrophoneServiceChannel"
        private const val NOTIFICATION_ID = 2
        private const val EXTRA_TITLE = "title"

        fun startIntent(context: Context, title: String): Intent =
            Intent(context, MicrophoneService::class.java).putExtra(EXTRA_TITLE, title)
    }
}
