/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build

/** Meeting controls in the call notification and the picture-in-picture window, received by DemoViewModel. */
object MeetingActions {
    const val MUTE = "com.amazonaws.services.chime.sdkdemo.action.MUTE"
    const val UNMUTE = "com.amazonaws.services.chime.sdkdemo.action.UNMUTE"
    const val CAMERA_ON = "com.amazonaws.services.chime.sdkdemo.action.CAMERA_ON"
    const val CAMERA_OFF = "com.amazonaws.services.chime.sdkdemo.action.CAMERA_OFF"
    const val LEAVE = "com.amazonaws.services.chime.sdkdemo.action.LEAVE"
    private val ALL = listOf(MUTE, UNMUTE, CAMERA_ON, CAMERA_OFF, LEAVE)

    fun filter(): IntentFilter = IntentFilter().apply { ALL.forEach(::addAction) }

    fun pendingIntent(context: Context, action: String): PendingIntent {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        return PendingIntent.getBroadcast(context, ALL.indexOf(action), Intent(action).setPackage(context.packageName), flags)
    }
}
