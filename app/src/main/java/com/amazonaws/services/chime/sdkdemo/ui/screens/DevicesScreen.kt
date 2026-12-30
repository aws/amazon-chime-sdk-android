/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amazonaws.services.chime.sdk.meetings.audiovideo.audio.AudioDeviceCapabilities
import com.amazonaws.services.chime.sdk.meetings.device.MediaDevice
import com.amazonaws.services.chime.sdk.meetings.device.MediaDeviceType
import com.amazonaws.services.chime.sdkdemo.app.ConnectionStatus
import com.amazonaws.services.chime.sdkdemo.app.DemoViewModel
import com.amazonaws.services.chime.sdkdemo.config.DemoConfig
import com.amazonaws.services.chime.sdkdemo.config.Group
import com.amazonaws.services.chime.sdkdemo.config.Strings
import com.amazonaws.services.chime.sdkdemo.devices.CameraProblem
import com.amazonaws.services.chime.sdkdemo.devices.LocalCamera
import com.amazonaws.services.chime.sdkdemo.session.ConnectionCheckResult
import com.amazonaws.services.chime.sdkdemo.session.MeetingController
import com.amazonaws.services.chime.sdkdemo.ui.components.ButtonKind
import com.amazonaws.services.chime.sdkdemo.ui.components.CameraPreview
import com.amazonaws.services.chime.sdkdemo.ui.components.DemoButton
import com.amazonaws.services.chime.sdkdemo.ui.components.FieldLabel
import com.amazonaws.services.chime.sdkdemo.ui.components.Haptic
import com.amazonaws.services.chime.sdkdemo.ui.components.LevelBar
import com.amazonaws.services.chime.sdkdemo.ui.components.MenuEntry
import com.amazonaws.services.chime.sdkdemo.ui.components.MenuList
import com.amazonaws.services.chime.sdkdemo.ui.components.rememberHaptics
import com.amazonaws.services.chime.sdkdemo.ui.theme.Demo
import com.amazonaws.services.chime.sdkdemo.ui.theme.Radius

enum class DeviceRow { Microphone, Speaker, Camera, Resolution }

private enum class Picker { Microphone, Speaker, Camera, Resolution }

fun effectLabel(effect: String) = when (effect) {
    "blur" -> Strings.effectBlur
    "color" -> Strings.effectColor
    "image" -> Strings.effectImage
    else -> Strings.effectNone
}

fun audioDeviceLabel(device: MediaDevice?): String = device?.label ?: Strings.phoneAudio

fun cameraLabel(device: MediaDevice?): String = when (device?.type) {
    null -> Strings.deviceSelectionUnavailable
    MediaDeviceType.VIDEO_FRONT_CAMERA -> Strings.frontCamera
    MediaDeviceType.VIDEO_BACK_CAMERA -> Strings.backCamera
    else -> device.label
}

/** The camera list of the device page and the meeting's Camera options; a choice is remembered for the next join. */
fun cameraMenuEntries(camera: LocalCamera, config: DemoConfig): List<MenuEntry> =
    listOf(MenuEntry.header(Strings.camera)) + camera.devices().map { device ->
        MenuEntry(cameraLabel(device), checked = device == camera.device, choice = true) {
            camera.select(device)
            config.rememberDevice("video", device.id ?: device.label)
        }
    }

@Composable
fun DevicesScreen(vm: DemoViewModel, c: MeetingController, hasMicPermission: Boolean, openAppSettings: () -> Unit) {
    val colors = Demo.colors
    val config = vm.config
    val camera = c.camera
    val haptic = rememberHaptics()
    val micUsed = MeetingController.audioDeviceCapabilities(config.string("audioDevices")) == AudioDeviceCapabilities.InputAndOutput
    Column(Modifier.fillMaxSize().background(colors.bg).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            // When the screen is tall enough, the preview takes the height the four device rows leave; otherwise scroll.
            val fits = maxHeight >= 600.dp
            Column(
                Modifier.widthIn(max = 920.dp).fillMaxSize().then(if (fits) Modifier else Modifier.verticalScroll(rememberScrollState())).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(Strings.joiningAs(c.title, c.selfName), color = colors.textMuted, fontSize = 14.sp)
                Box(if (fits) Modifier.weight(1f).fillMaxWidth() else Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.heightIn(max = 480.dp).aspectRatio(3f / 4f, matchHeightConstraintsFirst = true).clip(Radius.l).background(colors.tileBg),
                        contentAlignment = Alignment.Center
                    ) {
                        if (camera.isOn) {
                            CameraPreview(camera, vm.eglCoreFactory, camera.isFrontFacing && config.bool("mirrorSelfView"), Modifier.fillMaxSize())
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Filled.VideocamOff, null, Modifier.size(36.dp), tint = colors.tileFg)
                                Text(if (camera.problem != null) Strings.cameraBlockedLabel else Strings.cameraIsOff, color = if (camera.problem != null) colors.warning else colors.tileFg, fontSize = 14.sp)
                            }
                        }
                        Row(Modifier.align(Alignment.BottomCenter).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val micOn = !config.bool("joinMuted") && hasMicPermission && micUsed
                            PreviewToggle(
                                if (micOn) Icons.Filled.Mic else Icons.Filled.MicOff,
                                when {
                                    !micUsed -> Strings.microphoneNotUsed
                                    !hasMicPermission -> Strings.microphoneBlockedLabel
                                    micOn -> Strings.joinWithMicOn
                                    else -> Strings.joinWithMicMuted
                                },
                                off = !micOn, problem = micUsed && !hasMicPermission, enabled = micUsed
                            ) { if (hasMicPermission) vm.toggleMicAtJoin() else openAppSettings() }
                            PreviewToggle(
                                if (camera.isOn) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                                when {
                                    camera.problem != null -> Strings.cameraBlockedLabel
                                    camera.isOn -> Strings.joinWithCameraOn
                                    else -> Strings.joinWithCameraOff
                                },
                                off = !camera.isOn, problem = camera.problem != null, enabled = !c.videoDisabled
                            ) { vm.toggleCameraAtJoin() }
                            val effect = config.string("backgroundEffect")
                            PreviewToggle(
                                Icons.Filled.AutoAwesome,
                                Strings.backgroundToggle(effectLabel(if (effect == "none") config.lastBackgroundEffect else effect)),
                                accent = effect != "none"
                            ) { vm.toggleBackgroundAtJoin() }
                        }
                    }
                }
                DevicePickers(vm, c, listOf(DeviceRow.Microphone, DeviceRow.Speaker, DeviceRow.Camera), inMeeting = false, hasMicPermission, openAppSettings)
                Column {
                    FieldLabel(Strings.backgroundEffect)
                    SelectButton(effectLabel(config.string("backgroundEffect")), Icons.Filled.AutoAwesome, tag = "pickerBackground", trailing = Icons.Filled.ChevronRight, label = Strings.backgroundEffect) { vm.settingsTab = Group.Video }
                }
            }
        }
        Column(Modifier.fillMaxWidth().background(colors.bg).navigationBarsPadding()) {
            HorizontalDivider(color = colors.border)
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { vm.connectionStatus?.let { ConnectionLine(it) } }
                Spacer(Modifier.size(8.dp))
                DemoButton(Strings.back, { vm.backToJoin() }, kind = ButtonKind.Ghost, large = true)
                Spacer(Modifier.size(8.dp))
                DemoButton(Strings.joinNow, { haptic(Haptic.Confirm); vm.joinNow() }, kind = ButtonKind.Primary, large = true, tag = "buttonJoin")
            }
        }
    }
}

/**
 * The Microphone, Speaker, Camera and Resolution rows with their sheets, on the device page and in Settings > Audio and
 * Video. In the meeting they change the devices in use; before it, the ones the meeting joins with.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevicePickers(
    vm: DemoViewModel,
    c: MeetingController,
    rows: List<DeviceRow>,
    inMeeting: Boolean,
    hasMicPermission: Boolean,
    openAppSettings: () -> Unit,
    inlineLevel: Boolean = false
) {
    val colors = Demo.colors
    val config = vm.config
    var picker by remember { mutableStateOf<Picker?>(null) }
    val camera = c.camera
    val audioOption = if (inMeeting) c.joinedAudioDevices else config.string("audioDevices")
    val audioDevices = MeetingController.audioDeviceCapabilities(audioOption)
    val micUsed = audioDevices == AudioDeviceCapabilities.InputAndOutput
    val speakerUsed = audioDevices != AudioDeviceCapabilities.None
    val notUsed = Strings.notUsedByAudioDevices(config.choiceLabel("audioDevices", audioOption))
    val speakerDevice = if (inMeeting) c.activeAudioDevice else vm.chosenAudioDevice ?: c.audioDevices.firstOrNull()
    val showLevel = micUsed && hasMicPermission && (!inMeeting || c.micAvailable)
    val level = if (inMeeting) {
        if (c.muted) 0 else ((c.participants[c.selfAttendeeId]?.level ?: 0f) * 100).toInt()
    } else {
        vm.micLevel
    }
    @Composable
    fun LevelRow() {
        Row(Modifier.padding(top = 10.dp).semantics { contentDescription = Strings.inputLevel }, verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.GraphicEq, null, Modifier.size(18.dp), tint = colors.textMuted)
            Spacer(Modifier.size(12.dp))
            LevelBar(level)
        }
    }
    if (inlineLevel && showLevel && !inMeeting) {
        DisposableEffect(Unit) {
            vm.startMeter()
            onDispose { vm.stopMeter() }
        }
    }
    rows.forEach { row ->
        when (row) {
            DeviceRow.Microphone -> Column {
                FieldLabel(Strings.microphone)
                if (!micUsed) {
                    SelectButton(notUsed, Icons.Filled.MicOff, tag = "pickerMicrophone", trailing = Icons.Filled.ChevronRight, label = Strings.microphone) { vm.settingsTab = Group.Audio }
                } else {
                    val label = when {
                        !hasMicPermission -> Strings.deviceSelectionUnavailable
                        inMeeting -> c.microphoneLabel()
                        else -> audioDeviceLabel(vm.chosenAudioDevice)
                    }
                    SelectButton(label, Icons.Filled.Mic, tag = "pickerMicrophone", label = Strings.microphone) { picker = Picker.Microphone }
                }
                if (micUsed && !hasMicPermission) ProblemLine(Strings.microphoneAccessOff, Strings.openSettings, openAppSettings)
                if (inlineLevel && showLevel) LevelRow()
            }
            DeviceRow.Speaker -> Column {
                FieldLabel(Strings.speaker)
                if (!speakerUsed) {
                    SelectButton(notUsed, Icons.AutoMirrored.Filled.VolumeOff, tag = "pickerSpeaker", trailing = Icons.Filled.ChevronRight, label = Strings.speaker) { vm.settingsTab = Group.Audio }
                } else {
                    SelectButton(audioDeviceLabel(speakerDevice), Icons.AutoMirrored.Filled.VolumeUp, tag = "pickerSpeaker", label = Strings.speaker) { picker = Picker.Speaker }
                }
            }
            DeviceRow.Camera -> Column {
                FieldLabel(Strings.camera)
                SelectButton(cameraLabel(camera.device), Icons.Filled.Videocam, tag = "pickerCamera", label = Strings.camera) { picker = Picker.Camera }
                camera.problem?.let { ProblemLine(it.message, if (it == CameraProblem.AccessOff) Strings.openSettings else null, openAppSettings) }
            }
            DeviceRow.Resolution -> Column {
                FieldLabel(Strings.resolution)
                SelectButton(Strings.resolutionValue(camera.format.width, camera.format.height), Icons.Filled.CenterFocusStrong, tag = "pickerResolution", label = Strings.resolution) { picker = Picker.Resolution }
            }
        }
    }
    // A swipe or scrim tap must not close the microphone sheet while its test records.
    val keepWhileTesting = remember { { value: SheetValue -> value != SheetValue.Hidden || vm.micTestLabel == null } }
    picker?.let { which ->
        ModalBottomSheet(
            onDismissRequest = { if (vm.micTestLabel == null) picker = null },
            sheetState = rememberModalBottomSheetState(confirmValueChange = keepWhileTesting),
            containerColor = colors.bgElevated
        ) {
            when (which) {
                Picker.Microphone -> {
                    if (!inlineLevel && !inMeeting) {
                        DisposableEffect(Unit) {
                            vm.startMeter()
                            onDispose { vm.stopMeter() }
                        }
                    }
                    val noiseSuppression = config.bool("noiseSuppression")
                    MenuList(
                        listOfNotNull(
                            MenuEntry.header(Strings.microphone),
                            MenuEntry.custom { Text(Strings.microphoneFollowsSpeaker, color = colors.textMuted, fontSize = 13.sp) },
                            MenuEntry.separator(),
                            MenuEntry(Strings.noiseSuppression, Strings.noiseSuppressionDescription, Icons.Filled.GraphicEq, checked = noiseSuppression) {
                                if (inMeeting) c.setNoiseSuppression(!noiseSuppression) else config.set("noiseSuppression", !noiseSuppression)
                            }.takeIf { !inMeeting || c.micAvailable },
                            MenuEntry.custom { LevelRow() }.takeIf { !inlineLevel && showLevel },
                            MenuEntry(vm.micTestLabel ?: Strings.testMicrophone, if (hasMicPermission) Strings.testMicrophoneDescription else Strings.microphoneAccessOff, Icons.Filled.FiberManualRecord, enabled = vm.micTestLabel == null && hasMicPermission, keepOpen = true) { vm.testMicrophone() }
                                .takeIf { !inMeeting }
                        ),
                        onDismiss = { if (vm.micTestLabel == null) picker = null }
                    )
                }
                Picker.Speaker -> MenuList(
                    listOf(MenuEntry.header(Strings.speaker)) +
                        c.audioDevices.map { device ->
                            MenuEntry(device.label, checked = device == speakerDevice, choice = true) {
                                if (inMeeting) {
                                    c.chooseAudioDevice(device)
                                } else {
                                    vm.chosenAudioDevice = device
                                    vm.config.rememberDevice("audio", device.label)
                                }
                            }
                        } + if (inMeeting) emptyList() else listOf(
                        MenuEntry.separator(),
                        MenuEntry(if (vm.testSoundPlaying) Strings.playing else Strings.playTestSound, Strings.playTestSoundDescription, Icons.Filled.PlayArrow, enabled = !vm.testSoundPlaying, keepOpen = true) { vm.playTestSound() }
                    ),
                    onDismiss = { picker = null }
                )
                Picker.Camera -> MenuList(cameraMenuEntries(camera, vm.config), onDismiss = { picker = null })
                Picker.Resolution -> {
                    val formats = camera.formats()
                    MenuList(
                        listOf(MenuEntry.header(Strings.resolution)) + if (formats.isEmpty()) {
                            listOf(MenuEntry(Strings.deviceSelectionUnavailable, enabled = false) {})
                        } else {
                            formats.map { format ->
                                val current = format.width == camera.format.width && format.height == camera.format.height
                                MenuEntry(Strings.resolutionValue(format.width, format.height), checked = current, choice = true) { camera.selectFormat(format) }
                            }
                        },
                        onDismiss = { picker = null }
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewToggle(icon: ImageVector, label: String, off: Boolean = false, problem: Boolean = false, accent: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val colors = Demo.colors
    val bg = when {
        off -> colors.dangerStrong
        accent -> colors.accentStrong
        else -> colors.mediaScrim
    }
    Box {
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(if (enabled) bg else bg.copy(alpha = 0.5f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, Modifier.size(20.dp), tint = Color.White) }
        if (problem) Box(Modifier.size(10.dp).align(Alignment.TopEnd).offset((-2).dp, 2.dp).background(colors.warning, CircleShape))
    }
}

@Composable
private fun ProblemLine(text: String, action: String?, onAction: () -> Unit) {
    val colors = Demo.colors
    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Warning, null, Modifier.size(14.dp), tint = colors.danger)
        Spacer(Modifier.size(6.dp))
        Text(text, Modifier.weight(1f), color = colors.textMuted, fontSize = 12.sp)
        if (action != null) DemoButton(action, onAction, small = true, kind = ButtonKind.Ghost)
    }
}

@Composable
private fun ConnectionLine(status: ConnectionStatus) {
    val colors = Demo.colors
    val (icon, text, tint) = when (status) {
        is ConnectionStatus.Checking -> Triple(null, Strings.connectionChecking, colors.textMuted)
        is ConnectionStatus.Done -> when (val r = status.result) {
            is ConnectionCheckResult.Unreached -> Triple(Icons.Filled.Warning, Strings.connectionNoSignaling(r.error), colors.warning)
            is ConnectionCheckResult.Reached -> when {
                r.udp?.works == true -> Triple(Icons.Filled.Check, Strings.connectionReady, colors.success)
                r.tcp?.works == true -> Triple(Icons.Filled.Warning, Strings.connectionTcpOnly, colors.warning)
                else -> Triple(Icons.Filled.Warning, Strings.connectionBlockedAll, colors.warning)
            }
        }
    }
    Row(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }.testTag("textConnectionStatus"), verticalAlignment = Alignment.CenterVertically) {
        if (icon == null) {
            CircularProgressIndicator(Modifier.size(10.dp), color = tint, strokeWidth = 2.dp)
        } else {
            Icon(icon, null, Modifier.size(14.dp), tint = tint)
        }
        Spacer(Modifier.size(6.dp))
        Text(text, color = tint, fontSize = 12.sp, lineHeight = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
