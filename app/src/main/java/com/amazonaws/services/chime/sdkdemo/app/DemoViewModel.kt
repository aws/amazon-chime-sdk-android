/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.app

import android.app.Application
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.net.Uri
import android.os.IBinder
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Rect
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.gl.DefaultEglCoreFactory
import com.amazonaws.services.chime.sdk.meetings.device.MediaDevice
import com.amazonaws.services.chime.sdk.meetings.session.MeetingSessionStatusCode
import com.amazonaws.services.chime.sdk.meetings.utils.logger.ConsoleLogger
import com.amazonaws.services.chime.sdk.meetings.utils.logger.LogLevel
import com.amazonaws.services.chime.sdkdemo.R
import com.amazonaws.services.chime.sdkdemo.config.DemoConfig
import com.amazonaws.services.chime.sdkdemo.config.Group
import com.amazonaws.services.chime.sdkdemo.config.Strings
import com.amazonaws.services.chime.sdkdemo.devices.AudioTools
import com.amazonaws.services.chime.sdkdemo.devices.BackgroundImages
import com.amazonaws.services.chime.sdkdemo.service.MeetingActions
import com.amazonaws.services.chime.sdkdemo.service.MicrophoneService
import com.amazonaws.services.chime.sdkdemo.session.ApiClient
import com.amazonaws.services.chime.sdkdemo.session.ConnectionCheck
import com.amazonaws.services.chime.sdkdemo.session.ConnectionCheckResult
import com.amazonaws.services.chime.sdkdemo.session.JoinInfo
import com.amazonaws.services.chime.sdkdemo.session.JoinInfoOverride
import com.amazonaws.services.chime.sdkdemo.session.JoinRequest
import com.amazonaws.services.chime.sdkdemo.session.LeftReason
import com.amazonaws.services.chime.sdkdemo.session.MeetingController
import com.amazonaws.services.chime.sdkdemo.session.MeetingLookup
import com.amazonaws.services.chime.sdkdemo.ui.components.ToastState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

sealed class Screen {
    object Join : Screen()
    data class Permission(val blocked: Boolean) : Screen()
    object Devices : Screen()
    object Meeting : Screen()
    data class Left(val reason: LeftReason) : Screen()
    data class Failed(val joinStage: Boolean, val message: String) : Screen()
}

/** What the call notification and the picture-in-picture actions show. */
data class CallState(
    val inMeeting: Boolean,
    val title: String,
    val muted: Boolean,
    val micAvailable: Boolean,
    val sendingVideo: Boolean,
    val videoDisabled: Boolean,
    val locked: Boolean,
    val stage: Rect?
)

sealed class ConnectionStatus {
    object Checking : ConnectionStatus()
    data class Done(val result: ConnectionCheckResult) : ConnectionStatus()
}

class DemoViewModel(application: Application) : AndroidViewModel(application) {
    val config = DemoConfig(application, application.getString(R.string.test_url))
    val api = ApiClient { config.serverUrl }
    val toasts = ToastState()
    val eglCoreFactory = DefaultEglCoreFactory()
    val backgroundImages = BackgroundImages(application)

    var screen by mutableStateOf<Screen>(Screen.Join)
        private set
    var controller by mutableStateOf<MeetingController?>(null)
        private set
    var settingsTab by mutableStateOf<Group?>(null)
    var lookup by mutableStateOf<MeetingLookup?>(null)
        private set
    var meetingFromLink = false
    var joining by mutableStateOf(false)
        private set
    var connectionStatus by mutableStateOf<ConnectionStatus?>(null)
        private set
    var micLevel by mutableIntStateOf(0)
        private set
    var micTestLabel by mutableStateOf<String?>(null)
        private set
    private var micTesting = false
    var testSoundPlaying by mutableStateOf(false)
        private set
    var chosenAudioDevice by mutableStateOf<MediaDevice?>(null)
    var inPictureInPicture by mutableStateOf(false)

    /** Set on the first touch or key press; out of touch mode the join fields refuse focus until then. */
    var userInteracted = false

    /** Counts requests to close the meeting's sheets and dialogs, which cannot show in picture in picture. */
    var overlayCloses by mutableIntStateOf(0)
        private set

    /** The stage in window coordinates, for the picture-in-picture enter animation. */
    var stageBounds by mutableStateOf<Rect?>(null)

    var hasPermissions: () -> Boolean = { true }
    var hasMicPermission: () -> Boolean = { true }
    var requestPermissions: () -> Unit = {}
    var requestScreenCapture: () -> Unit = {}
    var pickBackgroundImage: () -> Unit = {}
    var openAppSettings: () -> Unit = {}
    var startMicrophoneService: () -> Unit = {}
    var closePictureInPicture: () -> Unit = {}
    var isAppStarted: () -> Boolean = { true }
    var isAppResumed: () -> Boolean = { true }

    var callServiceRunning = false
        private set
    private var callService: MicrophoneService.MicrophoneBinder? = null
    private var callServiceBound = false
    private val callServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            callService = service as? MicrophoneService.MicrophoneBinder
            updateCallNotification()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            callService = null
        }
    }

    private val meetingActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val c = controller ?: return
            if (screen !is Screen.Meeting) return
            when (intent.action) {
                MeetingActions.MUTE -> c.applyMute(true)
                MeetingActions.UNMUTE -> c.applyMute(false)
                MeetingActions.CAMERA_ON -> c.startVideo()
                MeetingActions.CAMERA_OFF -> c.stopVideo()
                MeetingActions.LEAVE -> {
                    c.leave("Leave in the notification or picture in picture")
                    // Leaving from the picture-in-picture window closes it rather than shrinking the Left screen into it.
                    if (inPictureInPicture) closePictureInPicture()
                }
            }
        }
    }

    /** Mute and camera as they were when the last meeting ended, for Rejoin. */
    private var leftMuted: Boolean? = null
    private var leftCameraOn: Boolean? = null
    private var lookupJob: Job? = null
    private var checkJob: Job? = null
    private var meterJob: Job? = null
    private var lookupSequence = 0

    init {
        val image = config.string("backgroundImage")
        if (image.isNotEmpty() && image !in backgroundImages.ids) config.set("backgroundImage", "")
        ContextCompat.registerReceiver(application, meetingActionReceiver, MeetingActions.filter(), ContextCompat.RECEIVER_NOT_EXPORTED)
        // The notification ignores the stage bounds, which change on every frame of a resize.
        viewModelScope.launch { snapshotFlow { callState().copy(stage = null) }.collect { updateCallNotification(it) } }
        viewModelScope.launch {
            if (config.region.isEmpty()) api.nearestRegion()?.let { if (config.region.isEmpty()) config.region = it }
            if (config.region.isEmpty()) config.region = "us-east-1"
        }
    }

    fun logger(): ConsoleLogger = ConsoleLogger(
        when (config.string("logLevel")) {
            "info" -> LogLevel.INFO
            "warn" -> LogLevel.WARN
            "error" -> LogLevel.ERROR
            "off" -> LogLevel.OFF
            else -> LogLevel.DEBUG
        }
    )

    // Join screen

    /** A join link prefills the join screen. During a meeting it is refused, so the live meeting, link and name stay as they are. */
    fun openLink(uri: Uri) {
        when (screen) {
            is Screen.Meeting -> {
                toasts.show(Strings.leaveToOpenLink, 5000)
                return
            }
            is Screen.Devices, is Screen.Permission -> backToJoin()
            is Screen.Left, is Screen.Failed -> screen = Screen.Join
            is Screen.Join -> if (joining) return
        }
        config.applyLink(uri)
        if (config.meeting.isNotEmpty()) onMeetingChanged(config.meeting, fromLink = true)
    }

    fun onMeetingChanged(value: String, fromLink: Boolean = false) {
        config.meeting = value
        meetingFromLink = fromLink
        lookupJob?.cancel()
        val sequence = ++lookupSequence
        if (value.isBlank()) {
            lookup = null
            return
        }
        lookupJob = viewModelScope.launch {
            delay(LOOKUP_DEBOUNCE_MS)
            val result = api.lookupMeeting(value.trim())
            if (sequence != lookupSequence) return@launch
            lookup = result
            result?.mediaRegion?.takeIf { result.exists }?.let { config.region = it }
        }
    }

    /** Settings > General > Override join info; null when the field is empty. */
    val joinInfoOverride: Result<JoinInfo>?
        get() = JoinInfoOverride.parse(config.string("joinInfoOverride"))

    fun continueFromJoin() {
        val override = joinInfoOverride
        if (joining || override == null && (config.meeting.isBlank() || config.name.isBlank())) return
        if (override == null) {
            config.meeting = config.meeting.trim()
            config.name = config.name.trim()
            config.rememberName()
        }
        joining = true
        viewModelScope.launch {
            try {
                val info = override?.getOrThrow() ?: api.join(joinRequest())
                controller = newController(info, override != null)
                chosenAudioDevice = null
                if (hasPermissions()) showDevicePage() else screen = Screen.Permission(false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showFailure(false, e)
            } finally {
                joining = false
            }
        }
    }

    private fun newController(info: JoinInfo, overridden: Boolean): MeetingController =
        MeetingController(getApplication(), logger(), config, api, info, if (overridden) JoinInfoOverride.title(info) else config.meeting, eglCoreFactory, toasts).also { c ->
            c.setAppState(isAppStarted(), isAppResumed())
            // The remembered camera applies to the device page and to Rejoin alike.
            config.rememberedDevice("video")?.let { id -> c.camera.devices().firstOrNull { (it.id ?: it.label) == id }?.let(c.camera::select) }
            c.onLeft = { reason -> if (controller === c) onMeetingLeft(reason) }
        }

    private fun joinRequest(): JoinRequest = JoinRequest(
        meeting = config.meeting,
        name = config.name,
        region = config.region,
        echoReduction = config.bool("echoReduction"),
        videoMaxResolution = config.string("videoMaxResolution"),
        contentMaxResolution = config.string("contentMaxResolution"),
        maxAttendeeCount = config.int("maxAttendeeCount"),
        primaryExternalMeetingId = if (config.bool("replicaMeeting")) config.string("primaryMeetingId") else null,
        audioCapability = config.string("audioCapability").takeIf { it != "SendReceive" },
        videoCapability = config.string("videoCapability").takeIf { it != "SendReceive" },
        contentCapability = config.string("contentCapability").takeIf { it != "SendReceive" }
    )

    // Permissions

    fun askForPermissions() = requestPermissions()

    fun onPermissionsResult(granted: Boolean) {
        if (screen !is Screen.Permission) return
        if (granted) showDevicePage() else screen = Screen.Permission(true)
    }

    fun continueWithoutDevices() = showDevicePage()

    // Device page

    private fun showDevicePage() {
        val c = controller ?: return
        screen = Screen.Devices
        config.rememberedDevice("audio")?.let { label -> chosenAudioDevice = c.audioDevices.firstOrNull { it.label == label } }
        if (config.bool("cameraOnAtJoin") && !c.videoDisabled) c.camera.start()
        applyBackground()
        checkJob?.cancel()
        connectionStatus = ConnectionStatus.Checking
        checkJob = viewModelScope.launch {
            val result = ConnectionCheck(c.logger).check(c.joinInfo.configuration)
            connectionStatus = ConnectionStatus.Done(result)
        }
    }

    fun toggleCameraAtJoin() {
        val c = controller ?: return
        val on = !c.camera.isOn
        if (on) c.camera.start() else c.camera.stop()
        config.set("cameraOnAtJoin", on && c.camera.problem == null)
    }

    fun toggleMicAtJoin() = config.set("joinMuted", !config.bool("joinMuted"))

    fun toggleBackgroundAtJoin() {
        if (config.string("backgroundEffect") == "none") {
            config.set("backgroundEffect", config.lastBackgroundEffect)
        } else {
            config.lastBackgroundEffect = config.string("backgroundEffect")
            config.set("backgroundEffect", "none")
        }
        applyBackground()
    }

    fun applyBackground() {
        val effect = config.string("backgroundEffect")
        if (effect != "none") config.lastBackgroundEffect = effect
        controller?.camera?.applyEffect(effect, config.string("backgroundBlurStrength"), config.string("backgroundColor")) {
            backgroundImages.bitmap(config.string("backgroundImage"))
        }
    }

    /** Makes [id] the background image, or Beach when [id] is empty. */
    fun selectBackgroundImage(id: String) {
        config.set("backgroundImage", id)
        config.set("backgroundEffect", "image")
        applyBackground()
    }

    fun addBackgroundImage(uri: Uri) {
        viewModelScope.launch {
            val added = backgroundImages.add(uri)
            if (added == null) {
                toasts.show(Strings.backgroundImageUnreadable, 6000)
                return@launch
            }
            if (!added.saved) toasts.show(Strings.backgroundImageNotSaved, 6000)
            selectBackgroundImage(added.id)
        }
    }

    fun deleteBackgroundImage(id: String) {
        backgroundImages.delete(id)
        if (config.string("backgroundImage") != id) return
        config.set("backgroundImage", "")
        applyBackground()
    }

    fun startMeter() {
        if (meterJob?.isActive == true || micTesting || !hasMicPermission()) return
        meterJob = AudioTools.meter(viewModelScope) { micLevel = it }
    }

    fun stopMeter() {
        meterJob?.cancel()
        meterJob = null
        micLevel = 0
    }

    fun testMicrophone() {
        if (micTesting) return
        micTesting = true
        stopMeter()
        viewModelScope.launch {
            try {
                AudioTools.micTest { micTestLabel = it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toasts.show(Strings.micTestFailed(e.message ?: Strings.recordingFailed))
            } finally {
                micTestLabel = null
                micTesting = false
                if (screen is Screen.Devices) startMeter()
            }
        }
    }

    fun playTestSound() {
        if (testSoundPlaying) return
        testSoundPlaying = true
        viewModelScope.launch {
            try {
                AudioTools.testSound()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toasts.show(Strings.testSoundFailed, 5000)
            } finally {
                testSoundPlaying = false
            }
        }
    }

    fun backToJoin() {
        checkJob?.cancel()
        stopMeter()
        controller?.release()
        controller = null
        connectionStatus = null
        screen = Screen.Join
    }

    fun joinNow() {
        val c = controller ?: return
        checkJob?.cancel()
        connectionStatus = null
        stopMeter()
        val cameraOn = c.camera.isOn && !c.videoDisabled
        if (!cameraOn) c.camera.stop()
        try {
            c.join(config.bool("joinMuted"), cameraOn, chosenAudioDevice)
        } catch (e: Exception) {
            c.release()
            controller = null
            showFailure(true, e)
            return
        }
        startMicrophoneService()
        screen = Screen.Meeting
    }

    private fun showFailure(joinStage: Boolean, e: Exception) {
        logger().error(TAG, "Join failed: $e")
        screen = Screen.Failed(joinStage, e.message ?: e.toString())
    }

    // Meeting

    fun onMeetingLeft(reason: LeftReason) {
        val hungUp = controller?.stopStatus == MeetingSessionStatusCode.AudioServerHungup
        val title = controller?.title ?: config.meeting
        controller?.let {
            leftMuted = if (it.micAvailable) it.muted else config.bool("joinMuted")
            leftCameraOn = it.cameraOnAtLeave
        }
        stopCallService()
        controller?.release()
        controller = null
        toasts.clearAll()
        screen = Screen.Left(reason)
        // A server hang-up while the meeting still runs means this attendee was removed, not that the meeting ended.
        if (hungUp) {
            viewModelScope.launch {
                val left = Screen.Left(reason)
                if (api.lookupMeeting(title)?.exists == true && screen == left) screen = Screen.Left(LeftReason.Removed)
            }
        }
    }

    fun backToStart() {
        screen = Screen.Join
        onMeetingChanged(config.meeting)
    }

    fun rejoin() {
        if (joining) return
        joining = true
        viewModelScope.launch {
            try {
                val override = joinInfoOverride
                if (override == null && api.lookupMeeting(config.meeting)?.exists == false) {
                    screen = Screen.Left(LeftReason.Ended)
                    return@launch
                }
                val info = override?.getOrThrow() ?: api.join(joinRequest())
                val c = newController(info, override != null)
                controller = c
                val audio = config.rememberedDevice("audio")?.let { label -> c.audioDevices.firstOrNull { it.label == label } }
                c.join(leftMuted ?: config.bool("joinMuted"), leftCameraOn ?: (config.bool("cameraOnAtJoin") && hasPermissions()), audio)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                controller?.release()
                controller = null
                showFailure(true, e)
                return@launch
            } finally {
                joining = false
            }
            startMicrophoneService()
            applyBackground()
            screen = Screen.Meeting
        }
    }

    fun copyJoinLink(copy: (String) -> Unit) {
        copy(config.shareUrl())
        toasts.show(Strings.joinLinkCopied, 2500)
    }

    fun closeOverlays() {
        settingsTab = null
        overlayCloses++
    }

    fun resetSettings() {
        val undo = config.resetToDefaults()
        applyBackground()
        toasts.show(Strings.settingsReset, 8000, Strings.undo) {
            undo()
            applyBackground()
        }
    }

    /** The app was swiped away from Recents: the meeting is left, and the call service stops once it has been. */
    fun onTaskRemoved() {
        val c = controller
        controller = null
        closeOverlays()
        toasts.clearAll()
        screen = Screen.Join
        if (c == null) stopCallService() else c.leaveAndRelease("the app was removed from Recents", ::stopCallService)
    }

    fun detach() {
        hasPermissions = { true }
        hasMicPermission = { true }
        requestPermissions = {}
        requestScreenCapture = {}
        pickBackgroundImage = {}
        openAppSettings = {}
        startMicrophoneService = {}
        closePictureInPicture = {}
        isAppStarted = { false }
        isAppResumed = { false }
    }

    fun callState(): CallState {
        val c = controller
        return CallState(
            inMeeting = screen is Screen.Meeting && c != null,
            title = c?.title ?: "",
            muted = c?.muted == true,
            micAvailable = c?.micAvailable != false,
            sendingVideo = c?.sendingVideo == true,
            videoDisabled = c?.videoDisabled != false,
            locked = c != null && c.isReplica && !c.promoted,
            stage = stageBounds
        )
    }

    fun onCallServiceStarted() {
        callServiceRunning = true
        if (!callServiceBound) {
            val app = getApplication<Application>()
            callServiceBound = app.bindService(Intent(app, MicrophoneService::class.java), callServiceConnection, Context.BIND_AUTO_CREATE)
        }
    }

    fun updateCallNotification(state: CallState = callState()) {
        if (callServiceRunning && state.inMeeting) callService?.getService()?.update(state.title, state.muted, !state.locked && state.micAvailable)
    }

    fun stopCallService() {
        if (!callServiceRunning) return
        callServiceRunning = false
        val app = getApplication<Application>()
        if (callServiceBound) app.unbindService(callServiceConnection)
        callServiceBound = false
        callService = null
        app.stopService(Intent(app, MicrophoneService::class.java))
    }

    companion object {
        private const val TAG = "DemoViewModel"
        private const val LOOKUP_DEBOUNCE_MS = 400L
    }
}
