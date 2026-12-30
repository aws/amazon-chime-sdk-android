/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.ui.screens

import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.amazonaws.services.chime.sdk.meetings.utils.Versioning
import com.amazonaws.services.chime.sdkdemo.app.DemoViewModel
import com.amazonaws.services.chime.sdkdemo.config.Group
import com.amazonaws.services.chime.sdkdemo.config.REGIONS
import com.amazonaws.services.chime.sdkdemo.config.Strings
import com.amazonaws.services.chime.sdkdemo.config.regionName
import com.amazonaws.services.chime.sdkdemo.session.JoinInfoOverride
import com.amazonaws.services.chime.sdkdemo.session.LeftReason
import com.amazonaws.services.chime.sdkdemo.ui.components.ButtonKind
import com.amazonaws.services.chime.sdkdemo.ui.components.Card
import com.amazonaws.services.chime.sdkdemo.ui.components.ComposableBoxContent
import com.amazonaws.services.chime.sdkdemo.ui.components.ComposableContent
import com.amazonaws.services.chime.sdkdemo.ui.components.DemoButton
import com.amazonaws.services.chime.sdkdemo.ui.components.DemoTextField
import com.amazonaws.services.chime.sdkdemo.ui.components.FieldLabel
import com.amazonaws.services.chime.sdkdemo.ui.components.Haptic
import com.amazonaws.services.chime.sdkdemo.ui.components.IndeterminateProgress
import com.amazonaws.services.chime.sdkdemo.ui.components.MenuEntry
import com.amazonaws.services.chime.sdkdemo.ui.components.MenuList
import com.amazonaws.services.chime.sdkdemo.ui.components.rememberHaptics
import com.amazonaws.services.chime.sdkdemo.ui.theme.Demo
import com.amazonaws.services.chime.sdkdemo.ui.theme.Radius

/**
 * Centres [content] on the screen. With [anchorHeight] the top edge is placed where content of that height would be
 * centred instead, so content that grows or shrinks at the bottom does not move what is above it.
 */
@Composable
fun CenteredFlow(anchorHeight: Dp = Dp.Unspecified, content: ComposableContent) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Demo.colors.bg).safeDrawingPadding()) {
        val anchored = anchorHeight != Dp.Unspecified
        val top = if (anchored) ((maxHeight - anchorHeight) / 2).coerceAtLeast(0.dp) else 0.dp
        Box(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).padding(top = top),
            contentAlignment = if (anchored) Alignment.TopCenter else Alignment.Center
        ) {
            Box(Modifier.widthIn(max = 420.dp).fillMaxWidth()) { content() }
        }
    }
}

@Composable
fun CardTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.fillMaxWidth().semantics { heading() }, color = Demo.colors.text, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JoinScreen(vm: DemoViewModel) {
    val config = vm.config
    val colors = Demo.colors
    var regionPicker by remember { mutableStateOf(false) }
    val lookup = vm.lookup
    val exists = lookup?.exists == true
    val overridden = vm.joinInfoOverride != null
    val isNew = config.meeting.isNotBlank() && lookup != null && !exists && !overridden
    // Out of touch mode the window focuses the first field on launch, which opens the keyboard; there only a tap or a
    // key press may focus a field. Touch mode and TalkBack are never gated.
    val view = LocalView.current
    val context = LocalContext.current
    val accessibility = remember { ContextCompat.getSystemService(context, AccessibilityManager::class.java) }
    val noInitialFocus = Modifier.focusProperties {
        canFocus = view.isInTouchMode || vm.userInteracted || accessibility?.isTouchExplorationEnabled == true
    }
    // Anchored, so the region field appearing below Continue does not move the card.
    CenteredFlow(anchorHeight = JOIN_CARD_HEIGHT) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Card {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    CardTitle(Strings.joinAMeeting)
                    Column {
                        FieldLabel(Strings.meetingTitleOrId)
                        DemoTextField(
                            config.meeting, { vm.onMeetingChanged(it) }, noInitialFocus, placeholder = Strings.meetingPlaceholder, tag = "editMeetingId",
                            label = Strings.meetingTitleOrId, autoCorrect = false
                        )
                        // One fixed-height slot for every lookup state, so the fields and Continue below never move.
                        if (config.meeting.isNotBlank()) {
                            StatusSlot {
                                when {
                                    exists -> StatusBox(Strings.meetingExists(regionName(lookup?.mediaRegion ?: "")), colors.success, dot = true)
                                    isNew && vm.meetingFromLink -> StatusBox(Strings.meetingNotRunning, colors.warning)
                                    isNew -> Text(Strings.meetingNew, color = colors.textMuted, fontSize = 11.sp, lineHeight = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                    Column {
                        FieldLabel(Strings.yourName)
                        DemoTextField(
                            config.name, { if (it.length <= 55) config.name = it }, noInitialFocus, placeholder = Strings.namePlaceholder, tag = "editName", label = Strings.yourName,
                            imeAction = ImeAction.Go, onDone = { vm.continueFromJoin() }, autoCorrect = false, capitalization = KeyboardCapitalization.Words
                        )
                    }
                    if (overridden) {
                        StatusSlot { StatusBox(Strings.joinInfoOverrideActive, colors.warning) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DemoButton(
                            if (isNew) Strings.startMeeting else Strings.continueLabel,
                            onClick = { vm.continueFromJoin() },
                            modifier = Modifier.weight(1f).height(48.dp),
                            kind = ButtonKind.Primary,
                            enabled = !vm.joining && (overridden || config.meeting.isNotBlank() && config.name.isNotBlank()),
                            tag = "buttonContinue"
                        )
                        Spacer(Modifier.size(8.dp))
                        OutlinedIconButton(onClick = { vm.settingsTab = Group.General }, modifier = Modifier.size(48.dp).testTag("buttonSettings"), shape = Radius.m) {
                            Icon(Icons.Filled.Settings, Strings.settingsTitle, tint = colors.text)
                        }
                    }
                    if (isNew) {
                        Column {
                            FieldLabel(Strings.mediaRegion)
                            SelectButton(regionName(config.region), label = Strings.mediaRegion) { regionPicker = true }
                        }
                    }
                    if (vm.joining) IndeterminateProgress()
                }
            }
            Text(
                "amazon-chime-sdk-android@${Versioning.sdkVersion()}", color = colors.textMuted, fontSize = 11.sp,
                modifier = Modifier.padding(top = 12.dp)
            )
        }
    }
    if (regionPicker) {
        ModalBottomSheet(onDismissRequest = { regionPicker = false }, containerColor = colors.bgElevated) {
            MenuList(
                listOf(MenuEntry.header(Strings.mediaRegion)) + REGIONS.map { (code, name) ->
                    MenuEntry(name, checked = code == config.region, choice = true) { config.region = code }
                },
                onDismiss = { regionPicker = false }
            )
        }
    }
}

/** Room for two lines of [StatusBox] text, whatever is shown in it. */
@Composable
private fun StatusSlot(content: ComposableBoxContent) {
    val textHeight = with(LocalDensity.current) { (STATUS_LINE_HEIGHT * 2).toDp() }
    // The margin covers font padding above and below the lines, so the second line is never cut.
    Box(
        Modifier.padding(top = 8.dp).fillMaxWidth().height(textHeight + 20.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        contentAlignment = Alignment.CenterStart, content = content
    )
}

@Composable
fun StatusBox(text: String, tint: Color, dot: Boolean = false) {
    Row(
        Modifier
            .fillMaxSize()
            .background(tint.copy(alpha = 0.12f), Radius.m)
            .border(1.dp, tint.copy(alpha = 0.45f), Radius.m)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (dot) {
            Box(Modifier.size(8.dp).background(tint, CircleShape))
            Spacer(Modifier.size(8.dp))
        }
        Text(text, color = Demo.colors.text, fontSize = 13.sp, lineHeight = STATUS_LINE_HEIGHT, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun SelectButton(
    value: String,
    icon: ImageVector? = null,
    tag: String? = null,
    trailing: ImageVector = Icons.Filled.KeyboardArrowDown,
    label: String? = null,
    onClick: () -> Unit
) {
    val colors = Demo.colors
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (tag != null) Modifier.testTag(tag) else Modifier)
            .background(colors.surface, Radius.s)
            .border(1.dp, colors.border, Radius.s)
            .clickable(role = Role.DropdownList, onClick = onClick)
            .then(if (label != null) Modifier.semantics { contentDescription = Strings.withDetail(label, value) } else Modifier)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(16.dp), tint = colors.textMuted)
            Spacer(Modifier.size(8.dp))
        }
        Text(value, Modifier.weight(1f), color = colors.text, fontSize = 16.sp, maxLines = 1)
        Icon(trailing, null, Modifier.size(16.dp), tint = colors.textMuted)
    }
}

@Composable
fun PermissionScreen(vm: DemoViewModel, blocked: Boolean, openAppSettings: () -> Unit) {
    CenteredFlow {
        Card {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                CardTitle(if (blocked) Strings.micAndCameraBlocked else Strings.allowMicAndCamera)
                Text(if (blocked) Strings.micAndCameraBlockedBody else Strings.allowMicAndCameraBody, color = Demo.colors.textMuted, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DemoButton(Strings.continueWithout, { vm.continueWithoutDevices() }, Modifier.weight(1f), kind = ButtonKind.Ghost)
                    if (blocked) {
                        DemoButton(Strings.openSettings, openAppSettings, Modifier.weight(1f), kind = ButtonKind.Primary)
                    } else {
                        DemoButton(Strings.continueLabel, { vm.askForPermissions() }, Modifier.weight(1f), kind = ButtonKind.Primary)
                    }
                }
            }
        }
    }
}

@Composable
fun LeftScreen(vm: DemoViewModel, reason: LeftReason) {
    val haptic = rememberHaptics()
    val title = when (reason) {
        LeftReason.Left -> Strings.leftMeeting
        LeftReason.Ended -> Strings.meetingHasEnded
        LeftReason.Removed -> Strings.removedFromMeeting
        LeftReason.Disconnected -> Strings.disconnectedFromMeeting
    }
    CenteredFlow {
        Card {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                CardTitle(title, Modifier.testTag("textLeftTitle"))
                Text(Strings.meetingLabel(vm.config.meeting), Modifier.fillMaxWidth(), color = Demo.colors.textMuted, textAlign = TextAlign.Center)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DemoButton(Strings.backToStart, { vm.backToStart() }, Modifier.weight(1f), kind = ButtonKind.Ghost)
                    if (reason == LeftReason.Left || reason == LeftReason.Disconnected) {
                        DemoButton(Strings.rejoin, { haptic(Haptic.Confirm); vm.rejoin() }, Modifier.weight(1f), kind = ButtonKind.Primary, enabled = !vm.joining)
                    }
                }
                if (vm.joining) IndeterminateProgress()
            }
        }
    }
}

@Composable
fun FailedScreen(vm: DemoViewModel, joinStage: Boolean, message: String) {
    CenteredFlow {
        Card {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CardTitle(if (joinStage) Strings.unableToJoin else Strings.couldNotJoin)
                val override = vm.joinInfoOverride
                val meeting = if (override == null) vm.config.meeting else override.getOrNull()?.let(JoinInfoOverride::title) ?: ""
                if (meeting.isNotBlank()) Text(Strings.meetingLabel(meeting), color = Demo.colors.textMuted)
                if (joinStage) Text(Strings.unableToJoinBody, color = Demo.colors.text)
                Text(if (joinStage) Strings.errorLabel(message) else message, color = Demo.colors.danger, fontSize = 12.sp)
                DemoButton(Strings.backToJoin, { vm.backToJoin() }, Modifier.fillMaxWidth(), kind = ButtonKind.Primary)
            }
        }
    }
}

/** The join card and the version line without the region field, about where the card sits on most phones. */
private val JOIN_CARD_HEIGHT = 380.dp

private val STATUS_LINE_HEIGHT = 18.sp
