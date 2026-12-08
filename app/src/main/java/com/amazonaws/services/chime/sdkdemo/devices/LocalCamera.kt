/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.devices

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.hardware.camera2.CameraManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.amazonaws.services.chime.sdk.meetings.analytics.EventAnalyticsController
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.VideoResolution
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.VideoSink
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.VideoSource
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.backgroundfilter.backgroundblur.BackgroundBlurConfiguration
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.backgroundfilter.backgroundblur.BackgroundBlurVideoFrameProcessor
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.backgroundfilter.backgroundreplacement.BackgroundReplacementConfiguration
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.backgroundfilter.backgroundreplacement.BackgroundReplacementVideoFrameProcessor
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.capture.CaptureSourceError
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.capture.CaptureSourceObserver
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.capture.DefaultCameraCaptureSource
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.capture.DefaultSurfaceTextureCaptureSourceFactory
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.capture.VideoCaptureFormat
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.gl.EglCoreFactory
import com.amazonaws.services.chime.sdk.meetings.device.MediaDevice
import com.amazonaws.services.chime.sdk.meetings.device.MediaDeviceType
import com.amazonaws.services.chime.sdk.meetings.utils.logger.Logger
import com.amazonaws.services.chime.sdkdemo.R
import com.amazonaws.services.chime.sdkdemo.config.Strings

enum class CameraProblem(val message: String) {
    AccessOff(Strings.cameraAccessOff),
    NotFound(Strings.cameraNotFound),
    Failed(Strings.cameraFailed)
}

/**
 * The local camera and the background effect between it and everything that shows or sends it.
 * Preview views and the meeting's local video both attach to [source].
 */
class LocalCamera(
    private val context: Context,
    private val logger: Logger,
    private val eglCoreFactory: EglCoreFactory,
    analytics: EventAnalyticsController?
) {
    val capture = DefaultCameraCaptureSource(
        context,
        logger,
        DefaultSurfaceTextureCaptureSourceFactory(logger, eglCoreFactory),
        analytics
    )

    var isOn by mutableStateOf(false)
        private set
    var problem by mutableStateOf<CameraProblem?>(null)
        private set
    var effect by mutableStateOf("none")
        private set
    var device by mutableStateOf(capture.device)
        private set

    /** Called with the new source when the effect changes while it is being sent. */
    var onSourceChanged: ((VideoSource) -> Unit)? = null

    /** Called on the main thread when running capture fails, after [problem] is set. */
    var onFailed: (() -> Unit)? = null

    private var released = false
    private var blur: BackgroundBlurVideoFrameProcessor? = null
    private var replacement: BackgroundReplacementVideoFrameProcessor? = null
    private val previews = mutableSetOf<VideoSink>()

    val source: VideoSource
        get() = when (effect) {
            "blur" -> blur ?: capture
            "color", "image" -> replacement ?: capture
            else -> capture
        }

    val isFrontFacing: Boolean get() = device?.type == MediaDeviceType.VIDEO_FRONT_CAMERA

    init {
        capture.addCaptureSourceObserver(object : CaptureSourceObserver {
            override fun onCaptureStarted() {
                problem = null
            }

            override fun onCaptureStopped() = Unit

            override fun onCaptureFailed(error: CaptureSourceError) {
                logger.error(TAG, "Camera capture failed: $error")
                problem = if (error == CaptureSourceError.PermissionError) CameraProblem.AccessOff else CameraProblem.Failed
                isOn = false
                onFailed?.invoke()
            }
        })
    }

    fun devices(): List<MediaDevice> =
        MediaDevice.listVideoDevices(context.getSystemService(Context.CAMERA_SERVICE) as CameraManager)

    /** Caps capture at the meeting's maximum and aims for it; the SDK otherwise aims for 960 x 720 under any cap. */
    fun setMaxResolution(resolution: VideoResolution) {
        capture.setMaxResolution(resolution)
        if (resolution.width > 0 && resolution.height > 0) capture.format = VideoCaptureFormat(resolution.width, resolution.height, MAX_FPS)
    }

    fun select(choice: MediaDevice) {
        capture.device = choice
        device = choice
    }

    fun start() {
        if (released) return
        problem = null
        if (devices().isEmpty()) {
            problem = CameraProblem.NotFound
            return
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            problem = CameraProblem.AccessOff
            return
        }
        capture.start()
        isOn = true
    }

    fun stop() {
        if (released) return
        capture.stop()
        isOn = false
    }

    fun addPreview(sink: VideoSink) {
        previews += sink
        source.addVideoSink(sink)
    }

    fun removePreview(sink: VideoSink) {
        previews -= sink
        source.removeVideoSink(sink)
    }

    /** Applies an effect: `none`, `blur` (with [blurStrength]), `color` (with [color]) or `image`. */
    fun applyEffect(name: String, blurStrength: String, color: String) {
        val before = source
        when (name) {
            "blur" -> {
                val processor = blur ?: BackgroundBlurVideoFrameProcessor(
                    logger, eglCoreFactory, context, BackgroundBlurConfiguration(strength(blurStrength))
                ).also { blur = it }
                processor.configurations = BackgroundBlurConfiguration(strength(blurStrength))
            }
            "color", "image" -> {
                val image = if (name == "image") beachImage() else colorImage(color)
                val processor = replacement ?: BackgroundReplacementVideoFrameProcessor(
                    logger, eglCoreFactory, context, BackgroundReplacementConfiguration(image)
                ).also { replacement = it }
                processor.configurations = BackgroundReplacementConfiguration(image)
            }
        }
        effect = name
        val after = source
        if (after === before) return
        if (before !== capture) capture.removeVideoSink(before as VideoSink)
        if (after !== capture) capture.addVideoSink(after as VideoSink)
        previews.forEach {
            before.removeVideoSink(it)
            after.addVideoSink(it)
        }
        onSourceChanged?.invoke(after)
    }

    // The capture's camera thread is gone after release, and stop() would block on it.
    fun release() {
        if (released) return
        stop()
        released = true
        blur?.release()
        replacement?.release()
        capture.release()
    }

    private fun strength(name: String): Float = when (name) {
        "low" -> 3f
        "high" -> 14f
        else -> 7f
    }

    private fun beachImage(): Bitmap = BitmapFactory.decodeResource(context.resources, R.drawable.beach)

    private fun colorImage(hex: String): Bitmap {
        val bitmap = Bitmap.createBitmap(64, 36, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).drawColor(Color.parseColor(hex))
        return bitmap
    }

    companion object {
        private const val TAG = "LocalCamera"
        private const val MAX_FPS = 30
    }
}
