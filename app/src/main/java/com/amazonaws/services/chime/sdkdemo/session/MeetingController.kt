/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.session

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.amazonaws.services.chime.sdk.meetings.analytics.EventAnalyticsObserver
import com.amazonaws.services.chime.sdk.meetings.analytics.EventAttributes
import com.amazonaws.services.chime.sdk.meetings.analytics.EventName
import com.amazonaws.services.chime.sdk.meetings.audiovideo.AttendeeInfo
import com.amazonaws.services.chime.sdk.meetings.audiovideo.AudioVideoConfiguration
import com.amazonaws.services.chime.sdk.meetings.audiovideo.AudioVideoFacade
import com.amazonaws.services.chime.sdk.meetings.audiovideo.AudioVideoObserver
import com.amazonaws.services.chime.sdk.meetings.audiovideo.PrimaryMeetingPromotionObserver
import com.amazonaws.services.chime.sdk.meetings.audiovideo.SignalStrength
import com.amazonaws.services.chime.sdk.meetings.audiovideo.SignalUpdate
import com.amazonaws.services.chime.sdk.meetings.audiovideo.Transcript
import com.amazonaws.services.chime.sdk.meetings.audiovideo.TranscriptEvent
import com.amazonaws.services.chime.sdk.meetings.audiovideo.TranscriptionStatus
import com.amazonaws.services.chime.sdk.meetings.audiovideo.TranscriptionStatusType
import com.amazonaws.services.chime.sdk.meetings.audiovideo.VolumeLevel
import com.amazonaws.services.chime.sdk.meetings.audiovideo.VolumeUpdate
import com.amazonaws.services.chime.sdk.meetings.audiovideo.audio.AudioDeviceCapabilities
import com.amazonaws.services.chime.sdk.meetings.audiovideo.audio.AudioMode
import com.amazonaws.services.chime.sdk.meetings.audiovideo.audio.activespeakerdetector.ActiveSpeakerObserver
import com.amazonaws.services.chime.sdk.meetings.audiovideo.audio.activespeakerpolicy.DefaultActiveSpeakerPolicy
import com.amazonaws.services.chime.sdk.meetings.audiovideo.contentshare.ContentShareObserver
import com.amazonaws.services.chime.sdk.meetings.audiovideo.contentshare.ContentShareStatus
import com.amazonaws.services.chime.sdk.meetings.audiovideo.contentshare.ContentShareStatusCode
import com.amazonaws.services.chime.sdk.meetings.audiovideo.metric.MetricsObserver
import com.amazonaws.services.chime.sdk.meetings.audiovideo.metric.ObservableMetric
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.LocalVideoConfiguration
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.RemoteVideoSource
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.VideoContentHint
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.VideoPauseState
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.VideoPriority
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.VideoResolution
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.VideoSubscriptionConfiguration
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.VideoTileObserver
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.VideoTileState
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.capture.CaptureSourceError
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.capture.CaptureSourceObserver
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.capture.DefaultScreenCaptureSource
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.capture.DefaultSurfaceTextureCaptureSourceFactory
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.gl.EglCoreFactory
import com.amazonaws.services.chime.sdk.meetings.device.DeviceChangeObserver
import com.amazonaws.services.chime.sdk.meetings.device.MediaDevice
import com.amazonaws.services.chime.sdk.meetings.device.MediaDeviceType
import com.amazonaws.services.chime.sdk.meetings.realtime.RealtimeObserver
import com.amazonaws.services.chime.sdk.meetings.realtime.TranscriptEventObserver
import com.amazonaws.services.chime.sdk.meetings.realtime.datamessage.DataMessage
import com.amazonaws.services.chime.sdk.meetings.realtime.datamessage.DataMessageObserver
import com.amazonaws.services.chime.sdk.meetings.session.DefaultMeetingSession
import com.amazonaws.services.chime.sdk.meetings.session.MeetingSessionStatus
import com.amazonaws.services.chime.sdk.meetings.session.MeetingSessionStatusCode
import com.amazonaws.services.chime.sdk.meetings.utils.logger.ConsoleLogger
import com.amazonaws.services.chime.sdk.meetings.utils.logger.LogLevel
import com.amazonaws.services.chime.sdkdemo.config.DemoConfig
import com.amazonaws.services.chime.sdkdemo.config.Strings
import com.amazonaws.services.chime.sdkdemo.devices.LocalCamera
import com.amazonaws.services.chime.sdkdemo.devices.ScreenShareManager
import com.amazonaws.services.chime.sdkdemo.service.ScreenCaptureService
import com.amazonaws.services.chime.sdkdemo.ui.components.ToastState
import com.amazonaws.services.chime.sdkdemo.utils.PostLogger
import com.google.gson.Gson
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * One meeting session and everything the meeting screen shows about it. SDK callbacks arrive on
 * SDK threads and are applied to Compose state on the main thread.
 */
class MeetingController(
    private val context: Context,
    val logger: ConsoleLogger,
    private val config: DemoConfig,
    private val api: ApiClient,
    val joinInfo: JoinInfo,
    val title: String,
    private val eglCoreFactory: EglCoreFactory,
    private val toasts: ToastState
) : AudioVideoObserver, RealtimeObserver, VideoTileObserver, MetricsObserver, ActiveSpeakerObserver,
    ContentShareObserver, TranscriptEventObserver, EventAnalyticsObserver, DeviceChangeObserver {

    val session = DefaultMeetingSession(joinInfo.configuration, logger, context, eglCoreFactory)
    val audioVideo: AudioVideoFacade get() = session.audioVideo
    val camera = LocalCamera(context, logger, eglCoreFactory, session.eventAnalyticsController)
    val selfAttendeeId: String = joinInfo.configuration.credentials.attendeeId
    val selfName: String = displayNameOf(joinInfo.configuration.credentials.externalUserId)
    val isReplica: Boolean = !joinInfo.primaryExternalMeetingId.isNullOrEmpty()
    val videoDisabled: Boolean = joinInfo.videoMaxResolution.equals("None", ignoreCase = true)
    val contentDisabled: Boolean = videoDisabled || joinInfo.contentMaxResolution.equals("None", ignoreCase = true)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val main = Handler(Looper.getMainLooper())
    private val gson = Gson()
    private val postLogger = PostLogger("SDKEvents", joinInfo.configuration, "${config.serverUrl}log_meeting_event", LogLevel.INFO)

    val participants = mutableStateMapOf<String, Participant>()
    val tiles = mutableStateMapOf<Int, TileInfo>()
    val chat = mutableStateListOf<ChatMessage>()
    val transcript = mutableStateListOf<TranscriptLine>()
    val transcriptStatus = mutableStateListOf<String>()
    val floatingReactions = mutableStateListOf<FloatingReaction>()

    /** The last [METRIC_SAMPLES] values of every metric, one per metrics callback, null where a callback had none. */
    val metricHistory = HashMap<ObservableMetric, ArrayDeque<Double?>>()
    var metricsTick by mutableIntStateOf(0)
        private set

    var started by mutableStateOf(false)
        private set
    var startedAtMs by mutableLongStateOf(0L)
        private set
    var muted by mutableStateOf(false)
        private set
    var sendingVideo by mutableStateOf(false)
        private set
    var sharing by mutableStateOf(false)
        private set
    var connection by mutableStateOf(Connection.Good)
        private set
    var leftReason by mutableStateOf<LeftReason?>(null)
        private set

    /** The code the session stopped with. */
    var stopStatus: MeetingSessionStatusCode? = null
        private set

    /** Called when the meeting ends for this attendee, also while the app is in the background. */
    var onLeft: ((LeftReason) -> Unit)? = null
    var featuredSpeaker by mutableStateOf<String?>(null)
        private set
    var pinned by mutableStateOf<String?>(null)
    var layout by mutableStateOf(StageLayout.Speaker)
    var selfViewHidden by mutableStateOf(false)
    val videoOnlyStage: Boolean get() = config.bool("videoOnlyStage")
    var page by mutableIntStateOf(0)
    var incomingVideoOff by mutableStateOf(false)
        private set
    var canStartLocalVideo by mutableStateOf(true)
        private set
    var handRaised by mutableStateOf(false)
        private set
    var transcriptionActive by mutableStateOf(false)
        private set
    var transcriptionStarting by mutableStateOf(false)
        private set
    var captionsVisible by mutableStateOf(false)
    var captionsUpdatedAtMs by mutableLongStateOf(0L)
        private set
    var chatOpen = false
    var unreadChat by mutableIntStateOf(0)
        private set
    var promoted by mutableStateOf(false)
        private set
    var audioDevices by mutableStateOf<List<MediaDevice>>(emptyList())
        private set
    var activeAudioDevice by mutableStateOf<MediaDevice?>(null)
        private set
    var playbackMuted by mutableStateOf(false)
        private set

    /** Whether the camera was on, or only paused while the app was in the background, when the session stopped. */
    var cameraOnAtLeave = false
        private set

    /** False when the meeting has no microphone: joined without the microphone permission, or with Audio devices set to Output only or None. */
    var micAvailable by mutableStateOf(true)
        private set

    /** The bitrate cap for the video you send, from Video configuration; null for the SDK default. */
    var videoMaxBitrateKbps by mutableStateOf<Int?>(null)
        private set
    private var videoBitrateCapped = false

    /** The Audio devices option the meeting was joined with. */
    var joinedAudioDevices by mutableStateOf("inputAndOutput")
        private set

    private var joinMuted = false
    private var startCameraOnJoin = false
    private var pendingAudioDevice: MediaDevice? = null
    private var endedByMe = false
    private var joinOrder = 0L
    private var joinedAtMs = 0L
    private var contentShareStarted = false
    private var contentShareClientRunning = false
    private var stopAfterContentShare: Runnable? = null
    private var screenShare: ScreenShareManager? = null
    private var shareConnection: ServiceConnection? = null
    private var released = false

    /** A share was accepted and its capture is starting. */
    var shareStarting by mutableStateOf(false)
        private set

    /** The screen is being captured for a share, whether or not the meeting has it yet; Share then stops it. */
    val shareActive: Boolean get() = sharing || shareStarting

    // Whether join() started a session, which release() then stops.
    private var joined = false
    private var sessionStopped = false
    private var weakConnectionPrompted = false
    // State, so the stage pages video senders before they are subscribed and have a tile.
    private val remoteSources = mutableStateMapOf<String, RemoteVideoSource>()

    /** The priority and resolution last sent for each subscribed source. */
    private val subscribed = mutableMapOf<String, Pair<VideoPriority, VideoResolution>>()

    /** The Video resolution and Video priority chosen in a remote video's tile menu, for the rest of the meeting. */
    private val videoResolutionChoices = mutableStateMapOf<String, VideoResolution>()
    private val videoPriorityChoices = mutableStateMapOf<String, VideoPriority>()
    private val speakingRefresh = Runnable {
        val now = System.currentTimeMillis()
        participants.values.forEach { it.speaking = !it.isContent && (it.level > 0f || (speakingUntil[it.attendeeId] ?: 0L) > now) }
    }

    /** Attendees sending camera video, whether or not they are subscribed yet. */
    val videoSenders: Set<String> get() = remoteSources.keys.filterTo(mutableSetOf()) { !it.endsWith("#content") }
    private val seenChat = mutableSetOf<String>()
    private val speakingUntil = mutableMapOf<String, Long>()
    private var speakerCandidate: String? = null
    private var speakerCandidateSinceMs = 0L
    private var appStarted = true
    private var appResumed = true

    // The camera is chosen on (sending, or the device-page preview) but not running, because the app is in the
    // background or the OS took the camera away; it starts again when the app comes back.
    private var videoSuspended = false
    private var previewSuspended = false
    private var settingsPreviewOpen = false
    private var cameraOnForSettingsPreview = false
    private var failureCheck: Runnable? = null
    private var restoredAtMs = 0L
    private var restoreRetried = false

    init {
        camera.onSourceChanged = { source -> if (sendingVideo) audioVideo.startLocalVideo(source, localVideoConfiguration()) }
        camera.onFailed = { onCameraFailed() }
        audioVideo.addAudioVideoObserver(this)
        audioVideo.addRealtimeObserver(this)
        audioVideo.addVideoTileObserver(this)
        audioVideo.addMetricsObserver(this)
        audioVideo.addActiveSpeakerObserver(DefaultActiveSpeakerPolicy(), this)
        audioVideo.addContentShareObserver(this)
        audioVideo.addRealtimeTranscriptEventObserver(this)
        audioVideo.addEventAnalyticsObserver(this)
        audioVideo.addDeviceChangeObserver(this)
        audioVideo.addRealtimeDataMessageObserver(CHAT_TOPIC, object : DataMessageObserver {
            override fun onDataMessageReceived(dataMessage: DataMessage) = ui { receiveChat(dataMessage) }
        })
        audioVideo.addRealtimeDataMessageObserver(REACTION_TOPIC, object : DataMessageObserver {
            override fun onDataMessageReceived(dataMessage: DataMessage) = ui { receiveReaction(dataMessage) }
        })
        camera.setMaxResolution(joinInfo.configuration.features.videoMaxResolution)
        audioDevices = audioVideo.listAudioDevices()
    }

    // SDK callbacks can still arrive after release(), from work the SDK finishes on its own threads.
    private fun ui(block: () -> Unit) {
        if (released) return
        if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post { if (!released) block() }
    }

    /** The activity's lifecycle state when the controller is created; later changes come through onApp*(). */
    fun setAppState(started: Boolean, resumed: Boolean) {
        appStarted = started
        appResumed = resumed
    }

    // Joining and leaving

    /** Starts the session; throws if the SDK refuses to start. Without the microphone permission it joins listen-only. */
    fun join(muted: Boolean, cameraOn: Boolean, audioDevice: MediaDevice?) {
        joinMuted = muted
        startCameraOnJoin = cameraOn && !videoDisabled
        joinedAudioDevices = config.string("audioDevices")
        val audioDevices = audioDeviceCapabilities(joinedAudioDevices)
        pendingAudioDevice = audioDevice.takeIf { audioDevices != AudioDeviceCapabilities.None }
        micAvailable = audioDevices == AudioDeviceCapabilities.InputAndOutput &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val mode = when (config.string("audioMode")) {
            "mono48k" -> AudioMode.Mono48K
            "mono16k" -> AudioMode.Mono16K
            else -> AudioMode.Stereo48K
        }
        var audioVideoConfiguration = AudioVideoConfiguration(
            audioMode = mode,
            audioDeviceCapabilities = if (audioDevices == AudioDeviceCapabilities.InputAndOutput && !micAvailable) AudioDeviceCapabilities.OutputOnly else audioDevices,
            enableAudioRedundancy = !config.bool("disableAudioRedundancy")
        )
        config.int("reconnectTimeoutMs")?.let { audioVideoConfiguration = audioVideoConfiguration.copy(reconnectTimeoutMs = it) }
        joinedAtMs = System.currentTimeMillis()
        audioVideo.start(audioVideoConfiguration)
        joined = true
        audioVideo.startRemoteVideo()
    }

    fun leave(reason: String) = stopSession(reason)

    /** Leaves, waits until the session has stopped (or [LEAVE_TIMEOUT_MS] passed), then releases and calls [onReleased]. */
    fun leaveAndRelease(reason: String, onReleased: () -> Unit) {
        if (!joined || sessionStopped) {
            release()
            onReleased()
            return
        }
        val done = {
            release()
            onReleased()
        }
        onLeft = { done() }
        main.postDelayed(done, LEAVE_TIMEOUT_MS)
        stopSession(reason)
    }

    // Only a full stop ends the video client: when the server ends the session, the SDK stops audio alone.
    private fun stopSession(reason: String) {
        if (sessionStopped) return
        sessionStopped = true
        logger.info(TAG, "Stopping the session: $reason")
        if (!contentShareClientRunning) {
            audioVideo.stop()
            return
        }
        val stop = Runnable {
            stopAfterContentShare = null
            audioVideo.stop()
        }
        stopAfterContentShare = stop
        main.postDelayed(stop, CONTENT_SHARE_STOP_TIMEOUT_MS)
        stopScreenShare()
    }

    fun endForEveryone() {
        endedByMe = true
        scope.launch {
            try {
                api.endMeeting(title)
                stopSession("ended for everyone")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                endedByMe = false
                toasts.show(Strings.failedEndingMeeting(e.message ?: e.toString()))
            }
        }
    }

    /** Stops everything this controller owns, including a session that join() started and that has not been stopped. */
    fun release() {
        if (released) return
        stopScreenShare()
        // A bound view keeps its render thread and EGL context until its tile is unbound.
        tiles.keys.toList().forEach { audioVideo.unbindVideoView(it) }
        if (joined) stopSession("released")
        released = true
        stopAfterContentShare?.run()
        main.removeCallbacksAndMessages(null)
        audioVideo.removeAudioVideoObserver(this)
        audioVideo.removeRealtimeObserver(this)
        audioVideo.removeVideoTileObserver(this)
        audioVideo.removeMetricsObserver(this)
        audioVideo.removeActiveSpeakerObserver(this)
        audioVideo.removeContentShareObserver(this)
        audioVideo.removeRealtimeTranscriptEventObserver(this)
        audioVideo.removeEventAnalyticsObserver(this)
        audioVideo.removeDeviceChangeObserver(this)
        audioVideo.removeRealtimeDataMessageObserverFromTopic(CHAT_TOPIC)
        audioVideo.removeRealtimeDataMessageObserverFromTopic(REACTION_TOPIC)
        camera.release()
        scope.cancel()
    }

    override fun onAudioSessionStartedConnecting(reconnecting: Boolean) = ui {
        if (reconnecting) {
            connection = Connection.Reconnecting
            toasts.show(Strings.reconnecting, 4000)
        }
    }

    override fun onAudioSessionStarted(reconnecting: Boolean) = ui {
        connection = Connection.Good
        if (!reconnecting && !started) {
            started = true
            startedAtMs = System.currentTimeMillis()
            if (joinMuted || isReplica || !micAvailable) applyMute(true)
            // Listen-only sends muted packets whatever the mute call returns.
            if (!micAvailable) muted = true
            if (startCameraOnJoin && !isReplica) {
                if (appStarted) {
                    startVideo()
                } else {
                    sendingVideo = true
                    videoSuspended = true
                }
            }
        }
        if (micAvailable && config.bool("noiseSuppression") && !audioVideo.realtimeSetVoiceFocusEnabled(true)) {
            config.set("noiseSuppression", false)
            toasts.show(Strings.noiseSuppressionUnsupported, 6000)
        }
        pendingAudioDevice?.let { chooseAudioDevice(it) }
        pendingAudioDevice = null
        audioDevices = audioVideo.listAudioDevices()
        activeAudioDevice = audioVideo.getActiveAudioDevice()
    }

    override fun onAudioSessionDropped() = Unit

    override fun onAudioSessionCancelledReconnect() = Unit

    override fun onAudioSessionStopped(sessionStatus: MeetingSessionStatus) = ui {
        logger.info(TAG, "Audio session stopped: ${sessionStatus.statusCode}")
        stopStatus = sessionStatus.statusCode
        leftReason = leftReasonFor(sessionStatus.statusCode)
        cameraOnAtLeave = sendingVideo
        failureCheck?.let(main::removeCallbacks)
        videoSuspended = false
        previewSuspended = false
        stopScreenShare()
        camera.stop()
        sendingVideo = false
        started = false
        connection = Connection.Good
        leftReason?.let { onLeft?.invoke(it) }
    }

    // A deleted meeting arrives as a server hang-up, so it ends without Rejoin like an ended call; the view model tells
    // a removed attendee apart by looking the meeting up. Anything else but leaving is a disconnect, with Rejoin.
    private fun leftReasonFor(code: MeetingSessionStatusCode?): LeftReason = when {
        endedByMe || code == MeetingSessionStatusCode.AudioCallEnded || code == MeetingSessionStatusCode.AudioServerHungup -> LeftReason.Ended
        code == MeetingSessionStatusCode.Left || code == MeetingSessionStatusCode.OK -> LeftReason.Left
        else -> LeftReason.Disconnected
    }

    override fun onConnectionRecovered() = ui { connection = Connection.Good }

    override fun onConnectionBecamePoor() = ui {
        connection = Connection.Poor
        toasts.show(Strings.weakConnection, 5000)
        if (!weakConnectionPrompted && !incomingVideoOff) {
            weakConnectionPrompted = true
            main.postDelayed({
                if (connection == Connection.Poor && !incomingVideoOff) {
                    toasts.show(Strings.weakConnectionStill, 15000, Strings.turnOffIncomingVideo) { turnOffIncomingVideo() }
                }
            }, 15_000)
        }
    }

    override fun onVideoSessionStartedConnecting() = Unit

    override fun onVideoSessionStarted(sessionStatus: MeetingSessionStatus) = ui {
        logger.info(TAG, "[onVideoSessionStarted] ${sessionStatus.statusCode}")
        if (sessionStatus.statusCode == MeetingSessionStatusCode.VideoAtCapacityViewOnly) {
            canStartLocalVideo = false
            if (sendingVideo) {
                stopVideo()
                toasts.show(Strings.cannotStartCamera)
            }
        }
    }

    override fun onVideoSessionStopped(sessionStatus: MeetingSessionStatus) {
        logger.info(TAG, "[onVideoSessionStopped] ${sessionStatus.statusCode}")
    }

    override fun onCameraSendAvailabilityUpdated(available: Boolean) = ui {
        if (available != canStartLocalVideo && !sendingVideo) {
            toasts.show(if (available) Strings.cameraAvailable else Strings.cameraAtCapacity, 5000)
        }
        canStartLocalVideo = available
    }

    override fun onRemoteVideoSourceAvailable(sources: List<RemoteVideoSource>) = ui {
        sources.forEach {
            remoteSources[it.attendeeId] = it
            subscribed.remove(it.attendeeId)
        }
        updateSubscriptions()
    }

    override fun onRemoteVideoSourceUnavailable(sources: List<RemoteVideoSource>) = ui {
        sources.forEach {
            remoteSources.remove(it.attendeeId)
            subscribed.remove(it.attendeeId)
        }
        updateSubscriptions()
    }

    // The app in the background

    /** The OS takes the camera from an app that is not visible, so the camera stops with the activity and keeps the choice. */
    fun onAppStopped() {
        appStarted = false
        restoreRetried = false
        if (sendingVideo) {
            suspendVideo()
        } else if (camera.isOn) {
            previewSuspended = true
            camera.stop()
        }
    }

    fun onAppStarted() {
        appStarted = true
        restoreCamera()
    }

    /** Picture in picture also pauses the activity; the camera keeps running there because the app is still visible. */
    fun onAppPaused() {
        appResumed = false
    }

    fun onAppResumed() {
        appResumed = true
        restoreCamera()
    }

    private fun suspendVideo() {
        if (!sendingVideo || videoSuspended) return
        videoSuspended = true
        audioVideo.stopLocalVideo()
        camera.stop()
    }

    private fun restoreCamera() {
        if (!appStarted) return
        val video = videoSuspended
        val preview = previewSuspended
        videoSuspended = false
        previewSuspended = false
        if (video || preview) restoredAtMs = SystemClock.elapsedRealtime()
        if (video) {
            sendingVideo = false
            if (started) startVideo()
        } else if (preview) {
            camera.start()
        }
    }

    // The OS can take the camera (error 3) a moment before the activity hears it is leaving the foreground, so a
    // failure keeps the choice at first and only turns the camera off if the app is still in the foreground after a grace period.
    private fun onCameraFailed() {
        if (sendingVideo) suspendVideo() else previewSuspended = true
        failureCheck?.let(main::removeCallbacks)
        failureCheck = Runnable {
            failureCheck = null
            if (!appResumed) return@Runnable
            // Just after the app comes back the OS can still refuse the camera once, so a restore gets one retry.
            if (!restoreRetried && SystemClock.elapsedRealtime() - restoredAtMs < RESTORE_RETRY_WINDOW_MS) {
                restoreRetried = true
                restoreCamera()
                return@Runnable
            }
            val wasSending = videoSuspended
            videoSuspended = false
            previewSuspended = false
            if (wasSending) {
                sendingVideo = false
                camera.problem?.let { toasts.show(it.message, 6000) }
            }
        }.also { main.postDelayed(it, CAMERA_FAILURE_GRACE_MS) }
    }

    // Mute, camera, devices

    fun toggleMute() = applyMute(!muted)

    fun applyMute(value: Boolean) {
        if (!value && !micAvailable) return
        val ok = if (value) audioVideo.realtimeLocalMute() else audioVideo.realtimeLocalUnmute()
        if (ok) muted = value
    }

    fun startVideo() {
        if (videoDisabled) return
        if (!canStartLocalVideo) {
            toasts.show(Strings.videoAtCapacity)
            return
        }
        if (!camera.isOn) camera.start()
        camera.problem?.let {
            toasts.show(it.message)
            return
        }
        audioVideo.startLocalVideo(camera.source, localVideoConfiguration())
        sendingVideo = true
        cameraOnForSettingsPreview = false
    }

    fun stopVideo() {
        audioVideo.stopLocalVideo()
        if (settingsPreviewOpen) cameraOnForSettingsPreview = true else camera.stop()
        sendingVideo = false
        videoSuspended = false
    }

    /** While the Settings camera preview is open, the camera runs for it even with video off; nothing is sent. */
    fun setSettingsPreviewOpen(open: Boolean) {
        if (open == settingsPreviewOpen) return
        settingsPreviewOpen = open
        if (open) {
            if (released || videoDisabled || camera.isOn) return
            camera.start()
            cameraOnForSettingsPreview = camera.isOn
        } else if (cameraOnForSettingsPreview) {
            cameraOnForSettingsPreview = false
            previewSuspended = false
            if (!sendingVideo) camera.stop()
        }
    }

    fun toggleVideo() = if (sendingVideo) stopVideo() else startVideo()

    /** Sets the Video configuration bitrate cap, null for the SDK default; video that is being sent restarts with it. */
    fun setVideoMaxBitrate(kbps: Int?) {
        videoMaxBitrateKbps = kbps
        if (sendingVideo && !videoSuspended) audioVideo.startLocalVideo(camera.source, localVideoConfiguration())
    }

    private fun localVideoConfiguration(): LocalVideoConfiguration {
        val kbps = videoMaxBitrateKbps
        if (kbps != null) videoBitrateCapped = true
        return LocalVideoConfiguration(kbps ?: if (videoBitrateCapped) DEFAULT_VIDEO_MAX_BITRATE_KBPS else 0)
    }

    /** The input the meeting records from as the system reports it, else the audio route, which the input follows. */
    fun microphoneLabel(): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val input = context.getSystemService(AudioManager::class.java)?.activeRecordingConfigurations?.firstNotNullOfOrNull { it.audioDevice }
            if (input != null) {
                val product = input.productName.toString()
                val kind = when (input.type) {
                    AudioDeviceInfo.TYPE_BUILTIN_MIC -> Strings.microphone
                    AudioDeviceInfo.TYPE_WIRED_HEADSET -> MediaDeviceType.AUDIO_WIRED_HEADSET.toString()
                    AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE -> MediaDeviceType.AUDIO_USB_HEADSET.toString()
                    AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_BLE_HEADSET -> MediaDeviceType.AUDIO_BLUETOOTH.toString()
                    else -> null
                }
                return if (kind == null) product else Strings.inputDevice(product, kind)
            }
        }
        return activeAudioDevice?.label ?: Strings.deviceSelectionUnavailable
    }

    fun chooseAudioDevice(device: MediaDevice) {
        audioVideo.chooseAudioDevice(device)
        activeAudioDevice = device
        config.rememberDevice("audio", device.label)
    }

    fun togglePlaybackMute() {
        val ok = if (playbackMuted) audioVideo.realtimePlaybackUnmute() else audioVideo.realtimePlaybackMute()
        if (ok) playbackMuted = !playbackMuted
    }

    fun setNoiseSuppression(enabled: Boolean) {
        config.set("noiseSuppression", enabled)
        if (started && !audioVideo.realtimeSetVoiceFocusEnabled(enabled) && enabled) {
            config.set("noiseSuppression", false)
            toasts.show(Strings.noiseSuppressionUnsupported, 6000)
        }
    }

    override fun onAudioDeviceChanged(freshAudioDeviceList: List<MediaDevice>) = ui {
        audioDevices = freshAudioDeviceList
        activeAudioDevice = audioVideo.getActiveAudioDevice()
    }

    // Roster and audio levels

    override fun onAttendeesJoined(attendeeInfo: Array<AttendeeInfo>) = ui {
        val toast = System.currentTimeMillis() - joinedAtMs > JOIN_TOAST_QUIET_MS && participants.size < MAX_TOAST_ROSTER
        attendeeInfo.forEach { info ->
            if (participants.containsKey(info.attendeeId)) return@forEach
            val isContent = info.attendeeId.endsWith("#content")
            val name = displayNameOf(info.externalUserId)
            participants[info.attendeeId] = Participant(info.attendeeId, name, joinOrder++, info.attendeeId.substringBefore("#") == selfAttendeeId, isContent)
            if (isContent && sharing && !config.bool("maxContentShare") && info.attendeeId.substringBefore("#") != selfAttendeeId) {
                stopScreenShare()
                toasts.show(Strings.shareReplaced(name))
            }
            if (toast && !isContent && info.attendeeId != selfAttendeeId) toasts.show(Strings.attendeeJoined(name), 3000)
        }
        if (handRaised) sendReaction(JSONObject().put("kind", "hand").put("raised", true))
        updateSubscriptions()
    }

    override fun onAttendeesLeft(attendeeInfo: Array<AttendeeInfo>) = ui { removeAttendees(attendeeInfo) }

    override fun onAttendeesDropped(attendeeInfo: Array<AttendeeInfo>) = ui { removeAttendees(attendeeInfo) }

    private fun removeAttendees(attendeeInfo: Array<AttendeeInfo>) {
        val toast = participants.size <= MAX_TOAST_ROSTER
        attendeeInfo.forEach { info ->
            val removed = participants.remove(info.attendeeId) ?: return@forEach
            if (pinned == info.attendeeId) pinned = null
            if (toast && !removed.isContent && !removed.isSelf) toasts.show(Strings.attendeeLeft(removed.name), 3000)
        }
        if (featuredSpeaker != null && !participants.containsKey(featuredSpeaker)) featuredSpeaker = null
        page = page.coerceAtMost(maxOf(0, Stage.pagedAttendees(this).size - 1) / Stage.PAGE_SIZE)
        updateSubscriptions()
    }

    override fun onAttendeesMuted(attendeeInfo: Array<AttendeeInfo>) = ui {
        attendeeInfo.forEach { info ->
            participants[info.attendeeId]?.muted = true
            if (info.attendeeId == selfAttendeeId) muted = true
        }
    }

    override fun onAttendeesUnmuted(attendeeInfo: Array<AttendeeInfo>) = ui {
        attendeeInfo.forEach { info ->
            participants[info.attendeeId]?.muted = false
            if (info.attendeeId == selfAttendeeId) muted = false
        }
    }

    override fun onVolumeChanged(volumeUpdates: Array<VolumeUpdate>) = ui {
        val now = System.currentTimeMillis()
        volumeUpdates.forEach { update ->
            val participant = participants[update.attendeeInfo.attendeeId] ?: return@forEach
            participant.muted = update.volumeLevel == VolumeLevel.Muted
            val wasLoud = participant.level > 0f
            participant.level = when (update.volumeLevel) {
                VolumeLevel.Low -> 0.34f
                VolumeLevel.Medium -> 0.67f
                VolumeLevel.High -> 1f
                else -> 0f
            }
            if (participant.level > 0f || wasLoud) speakingUntil[participant.attendeeId] = now + SPEAKING_HANG_MS
        }
        participants.values.forEach { it.speaking = !it.isContent && (it.level > 0f || (speakingUntil[it.attendeeId] ?: 0L) > now) }
        main.removeCallbacks(speakingRefresh)
        main.postDelayed(speakingRefresh, SPEAKING_HANG_MS + 50)
    }

    override fun onSignalStrengthChanged(signalUpdates: Array<SignalUpdate>) = ui {
        signalUpdates.forEach { update ->
            participants[update.attendeeInfo.attendeeId]?.signal = when (update.signalStrength) {
                SignalStrength.None -> 0
                SignalStrength.Low -> 50
                else -> 100
            }
        }
    }

    override fun onActiveSpeakerDetected(attendeeInfo: Array<AttendeeInfo>) = ui {
        val loudest = attendeeInfo.map { it.attendeeId }.firstOrNull { it != selfAttendeeId && participants.containsKey(it) } ?: return@ui
        val now = System.currentTimeMillis()
        if (featuredSpeaker == null || !participants.containsKey(featuredSpeaker)) {
            featuredSpeaker = loudest
        } else if (loudest != featuredSpeaker) {
            if (speakerCandidate != loudest) {
                speakerCandidate = loudest
                speakerCandidateSinceMs = now
            } else if (now - speakerCandidateSinceMs >= SPEAKER_HOLD_MS) {
                featuredSpeaker = loudest
            }
        } else {
            speakerCandidate = null
        }
        updateSubscriptions()
    }

    override val scoreCallbackIntervalMs: Int? = null

    override fun onActiveSpeakerScoreChanged(scores: Map<AttendeeInfo, Double>) = Unit

    // Video tiles

    override fun onVideoTileAdded(tileState: VideoTileState) = ui {
        tiles[tileState.tileId] = tileState.toInfo()
        if (incomingVideoOff && !tileState.isLocalTile && !tileState.isContent) audioVideo.pauseRemoteVideoTile(tileState.tileId)
    }

    override fun onVideoTileRemoved(tileState: VideoTileState) = ui {
        tiles.remove(tileState.tileId)
        audioVideo.unbindVideoView(tileState.tileId)
    }

    override fun onVideoTilePaused(tileState: VideoTileState) = ui { tiles[tileState.tileId] = tileState.toInfo() }

    override fun onVideoTileResumed(tileState: VideoTileState) = ui { tiles[tileState.tileId] = tileState.toInfo() }

    override fun onVideoTileSizeChanged(tileState: VideoTileState) = Unit

    private fun VideoTileState.toInfo() =
        TileInfo(tileId, attendeeId, isLocalTile, isContent, pauseState)

    fun togglePin(attendeeId: String) {
        pinned = if (pinned == attendeeId) null else attendeeId
        updateSubscriptions()
    }

    fun togglePause(tile: TileInfo) {
        if (tile.pauseState == VideoPauseState.Unpaused) audioVideo.pauseRemoteVideoTile(tile.tileId) else audioVideo.resumeRemoteVideoTile(tile.tileId)
    }

    fun turnOffIncomingVideo() {
        incomingVideoOff = true
        tiles.values.filter { !it.isLocal && !it.isContent }.forEach { audioVideo.pauseRemoteVideoTile(it.tileId) }
        toasts.show(Strings.incomingVideoOff, 3000)
    }

    fun turnOnIncomingVideo() {
        incomingVideoOff = false
        tiles.values.filter { !it.isLocal && !it.isContent && it.pauseState == VideoPauseState.PausedByUserRequest }
            .forEach { audioVideo.resumeRemoteVideoTile(it.tileId) }
        toasts.show(Strings.incomingVideoOn, 3000)
    }

    /**
     * Subscribes to the video of the attendees on the current page; the featured one gets the highest priority.
     * Only sources that are new, changed or no longer wanted are sent.
     */
    fun updateSubscriptions() {
        val pageIds = Stage.pageAttendeeIds(this).toSet()
        val wanted = remoteSources.keys.filter { id -> id.endsWith("#content") || id in pageIds }.associateWith(::subscriptionOf)
        val added = wanted.filter { (id, setting) -> subscribed[id] != setting }
            .map { (id, setting) -> remoteSources.getValue(id) to VideoSubscriptionConfiguration(setting.first, setting.second) }.toMap()
        val removed = subscribed.keys.filter { it !in wanted }.mapNotNull { remoteSources[it] }
        subscribed.clear()
        subscribed.putAll(wanted)
        if (added.isNotEmpty() || removed.isNotEmpty()) audioVideo.updateVideoSourceSubscriptions(added, removed.toTypedArray())
    }

    fun subscriptionOf(attendeeId: String): Pair<VideoPriority, VideoResolution> =
        videoSubscription(attendeeId, pinned ?: featuredSpeaker, videoResolutionChoices[attendeeId], videoPriorityChoices[attendeeId])

    fun chooseVideoResolution(attendeeId: String, resolution: VideoResolution) {
        videoResolutionChoices[attendeeId] = resolution
        updateSubscriptions()
    }

    fun chooseVideoPriority(attendeeId: String, priority: VideoPriority) {
        videoPriorityChoices[attendeeId] = priority
        updateSubscriptions()
    }

    // Content share

    fun startScreenShare(resultCode: Int, data: Intent) {
        if (released || screenShare != null || shareStarting) return
        shareStarting = true
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                // The share was stopped, or the meeting released, while the capture service was starting.
                if (released || !shareStarting || shareConnection !== this) return
                val source = DefaultScreenCaptureSource(
                    context, logger, DefaultSurfaceTextureCaptureSourceFactory(logger, eglCoreFactory), resultCode, data
                )
                source.setMaxResolution(joinInfo.configuration.features.contentMaxResolution)
                val hint = if (config.bool("optimizeForVideoClip")) VideoContentHint.Motion else source.contentHint
                logger.info(TAG, "Sharing the screen with content hint $hint")
                val manager = ScreenShareManager(source, context, hint)
                manager.screenCaptureConnectionService = this
                manager.addObserver(object : CaptureSourceObserver {
                    // The start callback is posted, so it can arrive after the share was stopped or the meeting released.
                    override fun onCaptureStarted() = ui {
                        if (screenShare !== manager) return@ui
                        audioVideo.startContentShare(manager)
                        contentShareClientRunning = true
                    }

                    override fun onCaptureStopped() = ui { stopScreenShare() }

                    override fun onCaptureFailed(error: CaptureSourceError) = ui {
                        toasts.show(Strings.failedStartingShare(error.toString()))
                        stopScreenShare()
                    }
                })
                screenShare = manager
                shareConnection = null
                manager.start()
            }

            override fun onServiceDisconnected(name: ComponentName?) = Unit
        }
        shareConnection = connection
        val intent = Intent(context, ScreenCaptureService::class.java)
        context.startService(intent)
        if (!context.bindService(intent, connection, Context.BIND_AUTO_CREATE)) {
            // A failed bind never connects; it still has to be unbound, which older releases may refuse.
            runCatching { context.unbindService(connection) }
            context.stopService(intent)
            shareConnection = null
            shareStarting = false
        }
    }

    /** False, with the reason shown, when the meeting already has as many content shares as it allows. */
    fun canStartScreenShare(): Boolean {
        if (participants.values.count { it.isContent && !it.isSelf } < MAX_CONTENT_SHARES) return true
        toasts.show(Strings.contentShareRefused)
        return false
    }

    fun stopScreenShare() {
        main.removeCallbacks(contentShareCheck)
        shareStarting = false
        shareConnection?.let {
            shareConnection = null
            context.unbindService(it)
            context.stopService(Intent(context, ScreenCaptureService::class.java))
        }
        val manager = screenShare ?: return
        screenShare = null
        audioVideo.stopContentShare()
        manager.stop(isBound = true)
        manager.release()
        sharing = false
    }

    private val contentShareCheck = Runnable {
        if (screenShare != null && !participants.containsKey("$selfAttendeeId#content")) {
            toasts.show(Strings.contentShareRefused)
            stopScreenShare()
        }
    }

    override fun onContentShareStarted() = ui {
        if (!contentShareStarted) main.postDelayed(contentShareCheck, CONTENT_SHARE_JOIN_TIMEOUT_MS)
        contentShareStarted = true
        sharing = true
        shareStarting = false
    }

    override fun onContentShareStopped(status: ContentShareStatus) = ui {
        if (!contentShareStarted && screenShare != null) toasts.show(Strings.contentShareRefused)
        if (contentShareStarted && screenShare != null && status.statusCode != ContentShareStatusCode.OK) toasts.show(Strings.contentShareFailed)
        contentShareStarted = false
        contentShareClientRunning = false
        sharing = false
        if (screenShare != null) stopScreenShare()
        stopAfterContentShare?.let {
            main.removeCallbacks(it)
            it.run()
        }
    }

    // Chat

    fun sendChat(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        if (trimmed.toByteArray(Charsets.UTF_8).size > MAX_DATA_MESSAGE_BYTES) {
            toasts.show(Strings.messageTooLong, 5000)
            return
        }
        audioVideo.realtimeSendDataMessage(CHAT_TOPIC, trimmed, CHAT_LIFETIME_MS)
        chat.add(ChatMessage(selfAttendeeId, Strings.you, trimmed, System.currentTimeMillis(), true))
    }

    private fun receiveChat(message: DataMessage) {
        if (message.throttled) return
        val key = "${message.senderAttendeeId}/${message.timestampMs}"
        if (!seenChat.add(key)) return
        val text = String(message.data, Charsets.UTF_8)
        if (message.senderAttendeeId == selfAttendeeId) {
            if (chat.any { it.isSelf && it.text == text }) return
        }
        val isSelf = message.senderAttendeeId == selfAttendeeId
        chat.add(ChatMessage(message.senderAttendeeId, if (isSelf) Strings.you else displayNameOf(message.senderExternalUserId), text, message.timestampMs, isSelf))
        chat.sortBy { it.timestampMs }
        if (!chatOpen && !isSelf) unreadChat++
    }

    fun markChatRead() {
        unreadChat = 0
    }

    // Reactions

    fun react(emoji: String) {
        sendReaction(JSONObject().put("kind", "emoji").put("value", emoji))
        showReaction(selfAttendeeId, emoji, Strings.you)
    }

    fun toggleHand() {
        handRaised = !handRaised
        participants[selfAttendeeId]?.handRaised = handRaised
        sendReaction(JSONObject().put("kind", "hand").put("raised", handRaised))
    }

    private fun sendReaction(payload: JSONObject) {
        if (isReplica && !promoted) return
        audioVideo.realtimeSendDataMessage(REACTION_TOPIC, payload.toString(), REACTION_LIFETIME_MS)
    }

    private fun receiveReaction(message: DataMessage) {
        if (message.senderAttendeeId == selfAttendeeId || message.throttled) return
        val payload = runCatching { JSONObject(String(message.data, Charsets.UTF_8)) }.getOrNull() ?: return
        val name = displayNameOf(message.senderExternalUserId)
        when (payload.optString("kind")) {
            "hand" -> {
                val raised = payload.optBoolean("raised")
                val participant = participants[message.senderAttendeeId]
                if (raised && participant?.handRaised != true) toasts.show(Strings.raisedHand(name), 5000)
                participant?.handRaised = raised
            }
            "emoji" -> {
                val emoji = payload.optString("value")
                if (REACTION_EMOJI.any { it.first == emoji }) showReaction(message.senderAttendeeId, emoji, name)
            }
        }
    }

    private fun showReaction(attendeeId: String, emoji: String, sender: String) {
        val floating = FloatingReaction(System.nanoTime(), emoji, sender, Random.nextFloat() * 0.8f + 0.1f)
        floatingReactions.add(floating)
        main.postDelayed({ floatingReactions.remove(floating) }, FLOATING_REACTION_MS)
        val participant = participants[attendeeId] ?: return
        participant.reaction = emoji
        main.postDelayed({ if (participant.reaction == emoji) participant.reaction = null }, TILE_REACTION_MS)
    }

    // Transcription

    fun startTranscription(onError: (String) -> Unit) {
        val request = try {
            TranscriptionRequest.from(config)
        } catch (e: IllegalArgumentException) {
            onError(e.message ?: "")
            return
        }
        transcriptionStarting = true
        scope.launch {
            try {
                api.startTranscription(title, request.engine, request.language, request.region, request.params)
                captionsVisible = true
                toasts.show(Strings.startingTranscription, 3000)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onError(e.message ?: e.toString())
            } finally {
                transcriptionStarting = false
            }
        }
    }

    fun stopTranscription() {
        scope.launch {
            try {
                api.stopTranscription(title)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toasts.show(Strings.couldNotStopTranscription(e.message ?: e.toString()))
            }
        }
    }

    override fun onTranscriptEventReceived(transcriptEvent: TranscriptEvent) = ui {
        when (transcriptEvent) {
            is TranscriptionStatus -> {
                val type = transcriptEvent.type
                val active = type == TranscriptionStatusType.Started || type == TranscriptionStatusType.Resumed
                val time = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(transcriptEvent.eventTimeMs))
                val typeName = type.name.lowercase()
                transcriptStatus.add(
                    if (config.bool("developerMode")) {
                        Strings.transcriptionStatus(typeName, time, transcriptEvent.transcriptionRegion, transcriptEvent.transcriptionConfiguration, transcriptEvent.message)
                    } else {
                        Strings.transcriptionStatusBrief(typeName, time, transcriptEvent.message)
                    }
                )
                if (active) {
                    transcriptionActive = true
                    captionsVisible = true
                } else if (type == TranscriptionStatusType.Stopped || type == TranscriptionStatusType.Failed) {
                    if (transcriptionActive) toasts.show(Strings.transcriptionStopped, 4000)
                    transcriptionActive = false
                    captionsVisible = false
                }
            }
            is Transcript -> {
                transcriptionActive = true
                transcriptEvent.results.forEach { result ->
                    val alternative = result.alternatives.firstOrNull() ?: return@forEach
                    val speaker = alternative.items.firstOrNull { it.attendee.attendeeId.isNotEmpty() }?.attendee
                    val line = TranscriptLine(
                        result.resultId,
                        speaker?.attendeeId ?: "",
                        speaker?.let { displayNameOf(it.externalUserId) } ?: "",
                        alternative.transcript,
                        result.isPartial,
                        TranscriptEntities.ranges(alternative.transcript, alternative.entities?.map { it.content }.orEmpty())
                    )
                    val index = transcript.indexOfFirst { it.resultId == result.resultId }
                    if (index >= 0) transcript[index] = line else transcript.add(line)
                }
                captionsUpdatedAtMs = System.currentTimeMillis()
            }
        }
    }

    // Replica promotion

    fun togglePromotion() {
        if (promoted) {
            audioVideo.demoteFromPrimaryMeeting()
            return
        }
        val primary = joinInfo.primaryExternalMeetingId ?: return
        scope.launch {
            try {
                val info = api.join(
                    JoinRequest(primary, "promoted-${config.name}", joinInfo.mediaRegion, false, "hd", "fhd", null, null, null, null, null)
                )
                audioVideo.promoteToPrimaryMeeting(info.configuration.credentials, object : PrimaryMeetingPromotionObserver {
                    override fun onPrimaryMeetingPromotion(status: MeetingSessionStatus) = ui {
                        if (status.statusCode == MeetingSessionStatusCode.OK) {
                            promoted = true
                            toasts.show(Strings.promoted, 4000)
                        } else {
                            toasts.show(Strings.promotionFailed(status.statusCode.toString()), 8000, Strings.retry) { togglePromotion() }
                        }
                    }

                    override fun onPrimaryMeetingDemotion(status: MeetingSessionStatus) = ui {
                        promoted = false
                        applyMute(true)
                        if (sendingVideo) stopVideo()
                        toasts.show(Strings.demoted(status.statusCode.toString()), 8000, Strings.retryPromotion) { togglePromotion() }
                    }
                })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toasts.show(Strings.promotionFailed(e.message ?: e.toString()), 8000, Strings.retry) { togglePromotion() }
            }
        }
    }

    // Metrics and events

    override fun onMetricsReceived(metrics: Map<ObservableMetric, Any>) {
        logger.debug(TAG, "Media metrics received: $metrics")
        ui {
            ObservableMetric.values().forEach { metric ->
                val samples = metricHistory.getOrPut(metric) { ArrayDeque() }
                samples.addLast((metrics[metric] as? Number)?.toDouble()?.takeIf { it.isFinite() })
                if (samples.size > METRIC_SAMPLES) samples.removeFirst()
            }
            metricsTick++
        }
    }

    override fun onEventReceived(name: EventName, attributes: EventAttributes) {
        attributes.putAll(audioVideo.getCommonEventAttributes())
        postLogger.info(TAG, gson.toJson(mutableMapOf("name" to name, "attributes" to attributes)))
        if (name == EventName.meetingEnded || name == EventName.meetingFailed) {
            logger.info(TAG, "Meeting history: ${gson.toJson(audioVideo.getMeetingHistory())}")
            postLogger.publishLog(TAG)
        }
    }

    companion object {
        const val TAG = "MeetingController"
        private const val CAMERA_FAILURE_GRACE_MS = 2000L
        private const val RESTORE_RETRY_WINDOW_MS = 5000L
        const val CHAT_TOPIC = "chat"
        const val REACTION_TOPIC = "reaction"
        private const val CHAT_LIFETIME_MS = 300_000
        private const val MAX_DATA_MESSAGE_BYTES = 2048
        const val METRIC_SAMPLES = 60
        private const val REACTION_LIFETIME_MS = 10_000
        private const val SPEAKING_HANG_MS = 800L
        private const val SPEAKER_HOLD_MS = 2000L
        private const val JOIN_TOAST_QUIET_MS = 5000L
        private const val MAX_TOAST_ROSTER = 10
        private const val FLOATING_REACTION_MS = 2600L
        private const val TILE_REACTION_MS = 4000L
        private const val DEFAULT_VIDEO_MAX_BITRATE_KBPS = 1400
        private const val LEAVE_TIMEOUT_MS = 5000L
        private const val MAX_CONTENT_SHARES = 2
        private const val CONTENT_SHARE_JOIN_TIMEOUT_MS = 10_000L
        private const val CONTENT_SHARE_STOP_TIMEOUT_MS = 2000L

        /** A value of the Audio devices option as the SDK's capabilities. */
        fun audioDeviceCapabilities(option: String): AudioDeviceCapabilities = when (option) {
            "outputOnly" -> AudioDeviceCapabilities.OutputOnly
            "none" -> AudioDeviceCapabilities.None
            else -> AudioDeviceCapabilities.InputAndOutput
        }
    }
}
