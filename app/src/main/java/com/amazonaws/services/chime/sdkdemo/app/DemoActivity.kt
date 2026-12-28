/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.app

import android.Manifest
import android.app.AppOpsManager
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.app.UiModeManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.amazonaws.services.chime.sdkdemo.R
import com.amazonaws.services.chime.sdkdemo.config.Strings
import com.amazonaws.services.chime.sdkdemo.service.MeetingActions
import com.amazonaws.services.chime.sdkdemo.service.MicrophoneService
import com.amazonaws.services.chime.sdkdemo.session.MeetingController
import com.amazonaws.services.chime.sdkdemo.ui.components.ToastStack
import com.amazonaws.services.chime.sdkdemo.ui.components.exposeTestTags
import com.amazonaws.services.chime.sdkdemo.ui.screens.DevicesScreen
import com.amazonaws.services.chime.sdkdemo.ui.screens.FailedScreen
import com.amazonaws.services.chime.sdkdemo.ui.screens.JoinScreen
import com.amazonaws.services.chime.sdkdemo.ui.screens.LeftScreen
import com.amazonaws.services.chime.sdkdemo.ui.screens.MeetingScreen
import com.amazonaws.services.chime.sdkdemo.ui.screens.PermissionScreen
import com.amazonaws.services.chime.sdkdemo.ui.screens.SettingsScreen
import com.amazonaws.services.chime.sdkdemo.ui.theme.Demo
import com.amazonaws.services.chime.sdkdemo.ui.theme.DemoTheme
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

class DemoActivity : ComponentActivity() {
    private val vm: DemoViewModel by lazy { (application as DemoApplication).viewModel }
    private var notificationPermissionAsked = false

    // A dismissed request returns an empty map, so the outcome is read from the permissions themselves.
    // A dismissed request returns an empty map, so the outcome is read from the permissions themselves. With either
    // device allowed the device page follows, which explains the other one; only both denied is the blocked card.
    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        vm.onPermissionsResult(micPermission() || cameraPermission())
    }

    private val notificationPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.updateCallNotification()
    }

    private val screenCaptureLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data
        if (result.resultCode == RESULT_OK && data != null) vm.controller?.startScreenShare(result.resultCode, data)
    }

    private val backgroundImageLauncher = registerForActivityResult(
        object : ActivityResultContracts.PickVisualMedia() {
            override fun createIntent(context: Context, input: PickVisualMediaRequest): Intent =
                super.createIntent(context, input).addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION)
        }
    ) { uri -> uri?.let(vm::addBackgroundImage) }

    private val requiredPermissions: Array<String>
        get() = (MeetingController.audioDeviceCapabilities(vm.config.string("audioDevices")).requiredPermissions() + Manifest.permission.CAMERA).distinct().toTypedArray()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        vm.hasPermissions = { requiredPermissions.all { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED } }
        vm.hasMicPermission = { micPermission() }
        vm.requestPermissions = { permissionLauncher.launch(requiredPermissions) }
        vm.requestScreenCapture = {
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            screenCaptureLauncher.launch(manager.createScreenCaptureIntent().addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION))
        }
        vm.pickBackgroundImage = { backgroundImageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        vm.openAppSettings = { openAppSettings() }
        vm.startMicrophoneService = { startMicrophoneService() }
        vm.closePictureInPicture = { moveTaskToBack(true) }
        vm.isAppStarted = { lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) }
        vm.isAppResumed = { lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) }
        vm.inPictureInPicture = isInPictureInPictureMode
        // Snapshot observation keeps running while the activity is stopped, unlike recomposition.
        lifecycleScope.launch { snapshotFlow { vm.callState() }.collect { showCallState(it) } }
        if (savedInstanceState == null) handleLink(intent)
        setContent {
            val theme = vm.config.string("theme")
            val dark = when (theme) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }
            // The phone stage runs under the status bar and is mostly video, so it keeps light icons.
            val darkStatusBar = dark || vm.screen is Screen.Meeting && LocalConfiguration.current.smallestScreenWidthDp < 600
            LaunchedEffect(dark, darkStatusBar) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) { darkStatusBar },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { dark }
                )
            }
            LaunchedEffect(theme) { applySplashNightMode(theme) }
            DemoTheme(theme) {
                Box(Modifier.fillMaxSize().exposeTestTags()) {
                    Content()
                }
            }
        }
    }

    @Composable
    private fun Content() {
        val controller = vm.controller
        BackHandler(vm.screen !is Screen.Join) {
            when (vm.screen) {
                is Screen.Meeting -> if (!pipAllowed() || !enterPip()) moveTaskToBack(true)
                is Screen.Left -> vm.backToStart()
                else -> vm.backToJoin()
            }
        }
        if (vm.inPictureInPicture && vm.screen !is Screen.Meeting) {
            // The meeting ended while in picture in picture: there is no video left, so the window closes.
            Box(Modifier.fillMaxSize().background(Demo.colors.bg))
            LaunchedEffect(Unit) { moveTaskToBack(true) }
            return
        }
        when (val screen = vm.screen) {
            is Screen.Join -> JoinScreen(vm)
            is Screen.Permission -> PermissionScreen(vm, screen.blocked, ::openAppSettings)
            is Screen.Devices -> if (controller != null) DevicesScreen(vm, controller, micPermission(), ::openAppSettings)
            is Screen.Meeting -> if (controller != null) MeetingScreen(vm, controller, ::copyToClipboard, ::shareLink, if (pipAllowed()) { { enterPip() } } else null)
            is Screen.Left -> LeftScreen(vm, screen.reason)
            is Screen.Failed -> FailedScreen(vm, screen.joinStage, screen.message)
        }
        // Settings is a window of its own and shows the toasts itself while it is open.
        if (vm.screen !is Screen.Meeting && vm.settingsTab == null) {
            Box(Modifier.fillMaxSize().statusBarsPadding().padding(top = 8.dp), contentAlignment = Alignment.TopCenter) { ToastStack(vm.toasts) }
        }
        // Picture in picture shows the meeting screen's video only: no toasts there, and no Settings.
        if (vm.settingsTab != null && !vm.inPictureInPicture) SettingsScreen(vm, vm.screen is Screen.Meeting, ::copyToClipboard)
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        vm.userInteracted = true
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleLink(intent)
    }

    private fun handleLink(intent: Intent?) {
        intent?.data?.let(vm::openLink)
    }

    private fun micPermission() = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun cameraPermission() = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    private fun openAppSettings() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION))
    }

    private fun copyToClipboard(text: String) {
        (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Join link", text))
    }

    private fun shareLink(text: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text).putExtra(Intent.EXTRA_TITLE, Strings.joinLink)
        startActivity(Intent.createChooser(send, Strings.shareJoinLink).addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION))
    }

    /** Lets the system splash match a forced app theme on the next cold start. */
    private fun applySplashNightMode(theme: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val mode = when (theme) {
            "dark" -> UiModeManager.MODE_NIGHT_YES
            "light" -> UiModeManager.MODE_NIGHT_NO
            else -> UiModeManager.MODE_NIGHT_AUTO
        }
        getSystemService(UiModeManager::class.java)?.setApplicationNightMode(mode)
    }

    private fun showCallState(state: CallState) {
        if (state.inMeeting) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (supportsPip()) setPictureInPictureParams(pipParams(state))
    }

    private fun supportsPip() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

    /** Picture in picture is supported and not turned off for the app in the system settings. */
    private fun pipAllowed(): Boolean {
        if (!supportsPip()) return false
        val appOps = ContextCompat.getSystemService(this, AppOpsManager::class.java) ?: return true
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_PICTURE_IN_PICTURE, Process.myUid(), packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_PICTURE_IN_PICTURE, Process.myUid(), packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun pipParams(state: CallState = vm.callState()): PictureInPictureParams {
        val stage = state.stage?.takeIf { it.width > 0f && it.height > 0f }
        val landscape = stage != null && stage.width > stage.height
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(if (landscape) Rational(16, 9) else Rational(9, 16))
            .setActions(if (state.inMeeting) pipActions(state).take(maxNumPictureInPictureActions) else emptyList())
        if (stage != null) builder.setSourceRectHint(sourceRectHint(stage, if (landscape) 16f / 9f else 9f / 16f))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) builder.setAutoEnterEnabled(state.inMeeting)
        return builder.build()
    }

    /** The centred part of the stage with the window's aspect ratio, so the enter animation does not jump. */
    private fun sourceRectHint(stage: Rect, ratio: Float): android.graphics.Rect {
        var width = stage.width
        var height = width / ratio
        if (height > stage.height) {
            height = stage.height
            width = height * ratio
        }
        val left = stage.left + (stage.width - width) / 2
        val top = stage.top + (stage.height - height) / 2
        return android.graphics.Rect(left.roundToInt(), top.roundToInt(), (left + width).roundToInt(), (top + height).roundToInt())
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun pipActions(state: CallState): List<RemoteAction> {
        fun action(icon: Int, label: String, action: String, enabled: Boolean = true) =
            RemoteAction(Icon.createWithResource(this, icon), label, label, MeetingActions.pendingIntent(this, action)).apply { isEnabled = enabled }
        return listOf(
            if (state.muted) {
                action(R.drawable.ic_mic_off, Strings.unmute, MeetingActions.UNMUTE, !state.locked && state.micAvailable)
            } else {
                action(R.drawable.ic_mic, Strings.mute, MeetingActions.MUTE, !state.locked && state.micAvailable)
            },
            if (state.sendingVideo) {
                action(R.drawable.ic_videocam, Strings.stopVideo, MeetingActions.CAMERA_OFF)
            } else {
                action(R.drawable.ic_videocam_off, Strings.startVideo, MeetingActions.CAMERA_ON, !state.videoDisabled && !state.locked)
            },
            action(R.drawable.ic_leave, Strings.leave, MeetingActions.LEAVE)
        )
    }

    private fun enterPip(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        vm.closeOverlays()
        return try {
            enterPictureInPictureMode(pipParams())
        } catch (e: IllegalStateException) {
            false
        }
    }

    // Activities the app starts itself carry FLAG_ACTIVITY_NO_USER_ACTION, so this runs only for Home and Recents.
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (vm.screen !is Screen.Meeting || !pipAllowed()) return
        vm.closeOverlays()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) enterPip()
    }

    override fun onStart() {
        super.onStart()
        vm.controller?.onAppStarted()
        // A meeting that started while the app was away (or before a recreation) gets its call service now.
        if (vm.screen is Screen.Meeting) startMicrophoneService()
    }

    override fun onPause() {
        vm.controller?.onAppPaused()
        super.onPause()
    }

    // Picture in picture only pauses the activity, so the camera keeps running there.
    override fun onStop() {
        if (!isChangingConfigurations) vm.controller?.onAppStopped()
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        vm.controller?.onAppResumed()
        if (supportsPip()) setPictureInPictureParams(pipParams())
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        if (isInPictureInPictureMode) vm.closeOverlays()
        vm.inPictureInPicture = isInPictureInPictureMode
    }

    // The service is started from the foreground only: Android refuses, or kills the app for, a call service started in
    // the background, so a meeting joined while the app is away gets its service when the activity starts again.
    private fun startMicrophoneService() {
        if (vm.callServiceRunning || !lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
        try {
            ContextCompat.startForegroundService(this, MicrophoneService.startIntent(this, vm.controller?.title ?: ""))
        } catch (e: IllegalStateException) {
            return
        }
        vm.onCallServiceStarted()
        // Requested after the service starts, while the app is still in the foreground.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationPermissionAsked &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionAsked = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onDestroy() {
        vm.detach()
        if (!isChangingConfigurations) vm.inPictureInPicture = false
        super.onDestroy()
    }

    companion object {
        // The scrims enableEdgeToEdge() uses by default for three-button navigation.
        private val LIGHT_SCRIM = android.graphics.Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        private val DARK_SCRIM = android.graphics.Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}
