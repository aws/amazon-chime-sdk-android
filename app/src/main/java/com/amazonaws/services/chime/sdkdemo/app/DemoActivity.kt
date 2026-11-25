/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.app

import android.Manifest
import android.app.PictureInPictureParams
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.Settings
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.amazonaws.services.chime.sdk.meetings.audiovideo.audio.AudioDeviceCapabilities
import com.amazonaws.services.chime.sdkdemo.service.MicrophoneService
import com.amazonaws.services.chime.sdkdemo.ui.components.ToastStack
import com.amazonaws.services.chime.sdkdemo.ui.screens.DevicesScreen
import com.amazonaws.services.chime.sdkdemo.ui.screens.FailedScreen
import com.amazonaws.services.chime.sdkdemo.ui.screens.JoinScreen
import com.amazonaws.services.chime.sdkdemo.ui.screens.LeftScreen
import com.amazonaws.services.chime.sdkdemo.ui.screens.MeetingScreen
import com.amazonaws.services.chime.sdkdemo.ui.screens.PermissionScreen
import com.amazonaws.services.chime.sdkdemo.ui.screens.SettingsScreen
import com.amazonaws.services.chime.sdkdemo.ui.theme.DemoTheme

class DemoActivity : ComponentActivity() {
    private val vm: DemoViewModel by viewModels()
    private var microphoneServiceStarted = false

    private val microphoneServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) = Unit

        override fun onServiceDisconnected(name: ComponentName?) = Unit
    }

    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        vm.onPermissionsResult(results.values.all { it })
    }

    private val screenCaptureLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data
        if (result.resultCode == RESULT_OK && data != null) vm.controller?.startScreenShare(result.resultCode, data)
    }

    private val requiredPermissions: Array<String>
        get() = (AudioDeviceCapabilities.InputAndOutput.requiredPermissions() + Manifest.permission.CAMERA).distinct().toTypedArray()

    @OptIn(ExperimentalComposeUiApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        vm.hasPermissions = { requiredPermissions.all { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED } }
        vm.hasMicPermission = { micPermission() }
        vm.requestPermissions = { permissionLauncher.launch(requiredPermissions) }
        vm.requestScreenCapture = {
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            screenCaptureLauncher.launch(manager.createScreenCaptureIntent())
        }
        vm.startMicrophoneService = { startMicrophoneService() }
        vm.stopMicrophoneService = { stopMicrophoneService() }
        if (savedInstanceState == null) handleLink(intent)
        setContent {
            DemoTheme(vm.config.string("theme")) {
                Box(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }) {
                    Content()
                }
            }
        }
    }

    @Composable
    private fun Content() {
        val controller = vm.controller
        val inMeeting = vm.screen is Screen.Meeting
        LaunchedEffect(inMeeting) {
            if (supportsPip() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setPictureInPictureParams(pipParams())
        }
        BackHandler(vm.screen !is Screen.Join) {
            when (vm.screen) {
                is Screen.Meeting -> if (supportsPip()) enterPip() else moveTaskToBack(true)
                is Screen.Left -> vm.backToStart()
                else -> vm.backToJoin()
            }
        }
        when (val screen = vm.screen) {
            is Screen.Join -> JoinScreen(vm)
            is Screen.Permission -> PermissionScreen(vm, screen.blocked, ::openAppSettings)
            is Screen.Devices -> if (controller != null) DevicesScreen(vm, controller, micPermission(), ::openAppSettings)
            is Screen.Meeting -> if (controller != null) MeetingScreen(vm, controller, ::copyToClipboard, if (supportsPip()) ::enterPip else null)
            is Screen.Left -> LeftScreen(vm, screen.reason)
            is Screen.Failed -> FailedScreen(vm, screen.joinStage, screen.message)
        }
        if (vm.screen !is Screen.Meeting) {
            Box(Modifier.fillMaxSize().statusBarsPadding().padding(top = 8.dp), contentAlignment = Alignment.TopCenter) { ToastStack(vm.toasts) }
        }
        if (vm.settingsTab != null) SettingsScreen(vm, vm.screen is Screen.Meeting, ::copyToClipboard)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleLink(intent)
    }

    private fun handleLink(intent: Intent?) {
        val uri = intent?.data ?: return
        vm.config.applyLink(uri)
        if (vm.config.meeting.isNotEmpty()) vm.onMeetingChanged(vm.config.meeting, fromLink = true)
    }

    private fun micPermission() = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun openAppSettings() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
    }

    private fun copyToClipboard(text: String) {
        (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Join link", text))
    }

    private fun supportsPip() = packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

    private fun pipParams(): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder().setAspectRatio(Rational(9, 16))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) builder.setAutoEnterEnabled(vm.screen is Screen.Meeting)
        return builder.build()
    }

    private fun enterPip() {
        enterPictureInPictureMode(pipParams())
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (vm.screen is Screen.Meeting && supportsPip() && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) enterPip()
    }

    override fun onResume() {
        super.onResume()
        if (supportsPip() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setPictureInPictureParams(pipParams())
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        vm.inPictureInPicture = isInPictureInPictureMode
    }

    private fun startMicrophoneService() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE || microphoneServiceStarted || !micPermission()) return
        val intent = Intent(this, MicrophoneService::class.java)
        startForegroundService(intent)
        bindService(intent, microphoneServiceConnection, Context.BIND_AUTO_CREATE)
        microphoneServiceStarted = true
    }

    private fun stopMicrophoneService() {
        if (!microphoneServiceStarted) return
        unbindService(microphoneServiceConnection)
        stopService(Intent(this, MicrophoneService::class.java))
        microphoneServiceStarted = false
    }

    override fun onDestroy() {
        if (isFinishing) stopMicrophoneService()
        super.onDestroy()
    }
}
