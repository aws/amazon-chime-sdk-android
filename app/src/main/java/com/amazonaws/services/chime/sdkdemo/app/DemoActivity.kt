/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.app

import android.Manifest
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.app.UiModeManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.Settings
import android.util.Rational
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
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
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.amazonaws.services.chime.sdk.meetings.audiovideo.audio.AudioDeviceCapabilities
import com.amazonaws.services.chime.sdkdemo.R
import com.amazonaws.services.chime.sdkdemo.config.Strings
import com.amazonaws.services.chime.sdkdemo.service.MeetingActions
import com.amazonaws.services.chime.sdkdemo.service.MicrophoneService
import com.amazonaws.services.chime.sdkdemo.ui.components.ToastStack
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

/** What the call notification and the picture-in-picture actions show. */
private data class CallState(
    val inMeeting: Boolean,
    val title: String,
    val muted: Boolean,
    val micAvailable: Boolean,
    val sendingVideo: Boolean,
    val videoDisabled: Boolean,
    val locked: Boolean,
    val stage: Rect?
)

class DemoActivity : ComponentActivity() {
    private val vm: DemoViewModel by viewModels()
    private var microphoneServiceStarted = false
    private var microphoneService: MicrophoneService? = null
    private var notificationPermissionAsked = false

    private val microphoneServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            microphoneService = (service as? MicrophoneService.MicrophoneBinder)?.getService()
            showCallState(callState())
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            microphoneService = null
        }
    }

    private val meetingActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val c = vm.controller ?: return
            if (vm.screen !is Screen.Meeting) return
            when (intent.action) {
                MeetingActions.MUTE -> c.applyMute(true)
                MeetingActions.UNMUTE -> c.applyMute(false)
                MeetingActions.CAMERA_ON -> c.startVideo()
                MeetingActions.CAMERA_OFF -> c.stopVideo()
                MeetingActions.LEAVE -> {
                    c.leave()
                    // Leaving from the picture-in-picture window closes it rather than shrinking the Left screen into it.
                    if (vm.inPictureInPicture) moveTaskToBack(true)
                }
            }
        }
    }

    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        vm.onPermissionsResult(results.values.all { it })
    }

    private val notificationPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) showCallState(callState())
    }

    private val screenCaptureLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data
        if (result.resultCode == RESULT_OK && data != null) vm.controller?.startScreenShare(result.resultCode, data)
    }

    private val requiredPermissions: Array<String>
        get() = (AudioDeviceCapabilities.InputAndOutput.requiredPermissions() + Manifest.permission.CAMERA).distinct().toTypedArray()

    @OptIn(ExperimentalComposeUiApi::class)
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
        vm.openAppSettings = { openAppSettings() }
        vm.startMicrophoneService = { startMicrophoneService() }
        vm.stopMicrophoneService = { stopMicrophoneService() }
        ContextCompat.registerReceiver(this, meetingActionReceiver, MeetingActions.filter(), ContextCompat.RECEIVER_NOT_EXPORTED)
        // Snapshot observation keeps running while the activity is stopped, unlike recomposition.
        lifecycleScope.launch { snapshotFlow { callState() }.collect { showCallState(it) } }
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
                Box(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }) {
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
                is Screen.Meeting -> if (supportsPip()) enterPip() else moveTaskToBack(true)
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
            is Screen.Meeting -> if (controller != null) MeetingScreen(vm, controller, ::copyToClipboard, ::shareLink, if (supportsPip()) ::enterPip else null)
            is Screen.Left -> LeftScreen(vm, screen.reason)
            is Screen.Failed -> FailedScreen(vm, screen.joinStage, screen.message)
        }
        if (vm.screen !is Screen.Meeting) {
            Box(Modifier.fillMaxSize().statusBarsPadding().padding(top = 8.dp), contentAlignment = Alignment.TopCenter) { ToastStack(vm.toasts) }
        }
        // Picture in picture shows the meeting screen's video only: no toasts there, and no Settings.
        if (vm.settingsTab != null && !vm.inPictureInPicture) SettingsScreen(vm, vm.screen is Screen.Meeting, ::copyToClipboard)
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        vm.userInteracted = true
        return super.dispatchTouchEvent(event)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        vm.userInteracted = true
        return super.dispatchKeyEvent(event)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleLink(intent)
    }

    private fun handleLink(intent: Intent?) {
        intent?.data?.let(vm::openLink)
    }

    private fun micPermission() = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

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

    private fun callState(): CallState {
        val c = vm.controller
        return CallState(
            inMeeting = vm.screen is Screen.Meeting && c != null,
            title = c?.title ?: "",
            muted = c?.muted == true,
            micAvailable = c?.micAvailable != false,
            sendingVideo = c?.sendingVideo == true,
            videoDisabled = c?.videoDisabled != false,
            locked = c != null && c.isReplica && !c.promoted,
            stage = vm.stageBounds
        )
    }

    private fun showCallState(state: CallState) {
        if (state.inMeeting) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (microphoneServiceStarted && state.inMeeting) microphoneService?.update(state.title, state.muted, !state.locked && state.micAvailable)
        if (supportsPip()) setPictureInPictureParams(pipParams(state))
    }

    private fun supportsPip() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

    @RequiresApi(Build.VERSION_CODES.O)
    private fun pipParams(state: CallState = callState()): PictureInPictureParams {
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

    private fun enterPip() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        vm.closeOverlays()
        enterPictureInPictureMode(pipParams())
    }

    // Activities the app starts itself carry FLAG_ACTIVITY_NO_USER_ACTION, so this runs only for Home and Recents.
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (vm.screen !is Screen.Meeting || !supportsPip()) return
        vm.closeOverlays()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) enterPip()
    }

    override fun onStart() {
        super.onStart()
        vm.controller?.onAppStarted()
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

    private fun startMicrophoneService() {
        // A microphone foreground service needs the microphone permission on API 34 and later.
        if (microphoneServiceStarted || !micPermission()) return
        val intent = MicrophoneService.startIntent(this, vm.controller?.title ?: "")
        ContextCompat.startForegroundService(this, intent)
        bindService(intent, microphoneServiceConnection, Context.BIND_AUTO_CREATE)
        microphoneServiceStarted = true
        // Requested after the service starts, while the app is still in the foreground.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationPermissionAsked &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionAsked = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun stopMicrophoneService() {
        if (!microphoneServiceStarted) return
        unbindService(microphoneServiceConnection)
        stopService(Intent(this, MicrophoneService::class.java))
        microphoneService = null
        microphoneServiceStarted = false
    }

    override fun onDestroy() {
        unregisterReceiver(meetingActionReceiver)
        if (isFinishing) stopMicrophoneService()
        super.onDestroy()
    }

    companion object {
        // The scrims enableEdgeToEdge() uses by default for three-button navigation.
        private val LIGHT_SCRIM = android.graphics.Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        private val DARK_SCRIM = android.graphics.Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}
