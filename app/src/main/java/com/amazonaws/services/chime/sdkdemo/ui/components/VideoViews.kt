/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.ui.components

import android.view.ViewGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.amazonaws.services.chime.sdk.meetings.audiovideo.AudioVideoFacade
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.VideoScalingType
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.gl.EglCoreFactory
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.gl.TextureRenderView
import com.amazonaws.services.chime.sdkdemo.devices.LocalCamera

/**
 * A meeting video tile. A texture view, so it clips to rounded corners and sits under overlays.
 * With [fit] the whole frame shows, letterboxed: the renderer always fills its view, so the view wraps its
 * content and sizes itself to the frame, which it only does when it is not given an exact size.
 */
@Composable
fun TileVideo(audioVideo: AudioVideoFacade, tileId: Int, mirror: Boolean, fit: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val view = remember(tileId) {
        TextureRenderView(context).apply { layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT) }
    }
    // Never unbind here: unbindVideoView drops the tile, so the view that replaces this one could not bind.
    LaunchedEffect(view) { audioVideo.bindVideoView(view, tileId) }
    val update: (TextureRenderView) -> Unit = {
        it.mirror = mirror
        it.scalingType = if (fit) VideoScalingType.AspectFit else VideoScalingType.AspectFill
    }
    if (fit) {
        Box(modifier, contentAlignment = Alignment.Center) {
            AndroidView(factory = { view }, modifier = Modifier.wrapContentSize(), update = update)
        }
    } else {
        AndroidView(factory = { view }, modifier = modifier, update = update)
    }
}

/** The camera before it is sent: the device page and the Settings preview. */
@Composable
fun CameraPreview(camera: LocalCamera, eglCoreFactory: EglCoreFactory, mirror: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val view = remember { TextureRenderView(context) }
    DisposableEffect(camera) {
        view.init(eglCoreFactory)
        camera.addPreview(view)
        onDispose {
            camera.removePreview(view)
            view.release()
        }
    }
    AndroidView(factory = { view }, modifier = modifier, update = {
        it.mirror = mirror
        it.scalingType = VideoScalingType.AspectFill
    })
}
