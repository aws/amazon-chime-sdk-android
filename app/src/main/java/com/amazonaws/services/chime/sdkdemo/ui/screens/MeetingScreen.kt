/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.ui.screens

import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ScreenShare
import androidx.compose.material.icons.automirrored.filled.StopScreenShare
import androidx.compose.material.icons.automirrored.filled.ViewQuilt
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.ClosedCaptionOff
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LowPriority
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.NetworkWifi1Bar
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.VideoPauseState
import com.amazonaws.services.chime.sdkdemo.app.DemoViewModel
import com.amazonaws.services.chime.sdkdemo.config.Group
import com.amazonaws.services.chime.sdkdemo.config.Strings
import com.amazonaws.services.chime.sdkdemo.session.Connection
import com.amazonaws.services.chime.sdkdemo.session.MeetingController
import com.amazonaws.services.chime.sdkdemo.session.REACTION_EMOJI
import com.amazonaws.services.chime.sdkdemo.session.StageItem
import com.amazonaws.services.chime.sdkdemo.session.StageLayout
import com.amazonaws.services.chime.sdkdemo.session.TILE_VIDEO_PRIORITIES
import com.amazonaws.services.chime.sdkdemo.session.TILE_VIDEO_RESOLUTIONS
import com.amazonaws.services.chime.sdkdemo.ui.components.ButtonKind
import com.amazonaws.services.chime.sdkdemo.ui.components.ComposableContent
import com.amazonaws.services.chime.sdkdemo.ui.components.ComposableTinted
import com.amazonaws.services.chime.sdkdemo.ui.components.DemoButton
import com.amazonaws.services.chime.sdkdemo.ui.components.DemoTextField
import com.amazonaws.services.chime.sdkdemo.ui.components.Haptic
import com.amazonaws.services.chime.sdkdemo.ui.components.MenuEntry
import com.amazonaws.services.chime.sdkdemo.ui.components.MenuList
import com.amazonaws.services.chime.sdkdemo.ui.components.Ref
import com.amazonaws.services.chime.sdkdemo.ui.components.ToastStack
import com.amazonaws.services.chime.sdkdemo.ui.components.exposeTestTags
import com.amazonaws.services.chime.sdkdemo.ui.components.rememberHaptics
import com.amazonaws.services.chime.sdkdemo.ui.theme.Demo
import com.amazonaws.services.chime.sdkdemo.ui.theme.Radius
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.delay

private sealed class Sheet {
    object React : Sheet()
    object More : Sheet()
    object Audio : Sheet()
    object Camera : Sheet()
    object Details : Sheet()
    data class TileOptions(val item: StageItem) : Sheet()
    data class TileResolution(val attendeeId: String) : Sheet()
    data class TilePriority(val attendeeId: String) : Sheet()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeetingScreen(vm: DemoViewModel, c: MeetingController, copy: (String) -> Unit, share: (String) -> Unit, enterPip: (() -> Unit)?) {
    val colors = Demo.colors
    val config = vm.config
    val haptic = rememberHaptics()
    // Phones stay phones in landscape: the narrow side decides.
    val compact = LocalConfiguration.current.smallestScreenWidthDp < 600
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    var panel by remember { mutableStateOf<Panel?>(null) }
    var leaveDialog by remember { mutableStateOf<Boolean?>(null) }
    var videoConfigDialog by remember { mutableStateOf(false) }
    var dockVisible by remember { mutableStateOf(true) }
    var lastTouch by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var inviteDismissed by remember { mutableStateOf(false) }
    var dockHeight by remember { mutableStateOf(0.dp) }
    // The panel to draw while the sheet slides away after `panel` became null; not state, so no recomposition.
    val lastPanel = remember { Ref<Panel?>(null) }
    val touchExploration = rememberTouchExploration()

    LaunchedEffect(lastTouch, sheet, panel, leaveDialog, videoConfigDialog, touchExploration) {
        dockVisible = true
        if (sheet == null && panel == null && leaveDialog == null && !videoConfigDialog && !touchExploration) {
            delay(AUTO_HIDE_MS)
            dockVisible = false
        }
    }
    LaunchedEffect(panel) { c.chatOpen = panel == Panel.Chat }
    LaunchedEffect(vm.overlayCloses) {
        sheet = null
        leaveDialog = null
        videoConfigDialog = false
    }
    BackHandler(panel != null) { panel = null }
    var captionsShown by remember { mutableStateOf(false) }
    LaunchedEffect(c.captionsUpdatedAtMs) {
        if (c.captionsUpdatedAtMs == 0L) return@LaunchedEffect
        captionsShown = true
        delay(CAPTIONS_HIDE_MS)
        captionsShown = false
    }

    if (vm.inPictureInPicture) {
        PictureInPictureStage(c, config, Modifier.fillMaxSize())
        return
    }

    val touch = { lastTouch = System.currentTimeMillis() }
    BoxWithConstraints(Modifier.fillMaxSize().background(colors.bg)) {
        val screenHeight = maxHeight
        val landscape = maxWidth > maxHeight
        val density = LocalDensity.current
        val direction = LocalLayoutDirection.current
        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
        val sideInsets = WindowInsets.displayCutout.union(WindowInsets.navigationBars).only(WindowInsetsSides.Horizontal)
        val side = sideInsets.asPaddingValues()
        val dockShown = dockVisible || panel != null
        // Follows the dock's 200 ms slide so the floating tile, captions and name scrims move with it; layout changes snap.
        val overStageTarget = if (dockShown) dockHeight else navBottom
        val overStage = remember { Animatable(overStageTarget, Dp.VectorConverter) }
        val lastDockShown = remember { Ref(dockShown) }
        LaunchedEffect(overStageTarget) {
            if (dockShown != lastDockShown.value) {
                lastDockShown.value = dockShown
                overStage.animateTo(overStageTarget, tween(200))
            } else {
                overStage.snapTo(overStageTarget)
            }
        }
        val overStageBottom = overStage.value
        // The phone sheet sits above the keyboard itself; the wide layout lifts the panel and dock above it.
        Column(Modifier.fillMaxSize().then(if (compact) Modifier else Modifier.imePadding())) {
            if (!compact) Header(c, vm, onInfo = { sheet = Sheet.Details })
            Box(Modifier.weight(1f).fillMaxWidth().then(if (compact) Modifier else Modifier.padding(horizontal = 6.dp))) {
                StageView(
                    c, config, compact,
                    onTileMenu = { sheet = Sheet.TileOptions(it) },
                    insets = if (compact) {
                        PaddingValues(start = side.calculateStartPadding(direction), top = statusTop, end = side.calculateEndPadding(direction), bottom = overStageBottom)
                    } else {
                        PaddingValues(0.dp)
                    },
                    modifier = Modifier.fillMaxSize().testTag("stage").then(if (compact) Modifier else Modifier.clip(Radius.m))
                        .onGloballyPositioned { coordinates -> coordinates.boundsInWindow().let { if (vm.stageBounds != it) vm.stageBounds = it } }
                        // Only the phone dock hides; the wide layout draws its dock all the time.
                        .then(
                            if (!compact) {
                                Modifier
                            } else {
                                Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClickLabel = if (dockVisible) Strings.hideControls else Strings.showControls) {
                                    if (dockVisible) dockVisible = false else touch()
                                }
                            }
                        )
                )
                if (compact) {
                    // Both pills sit centred in a 48 dp row under the status bar.
                    // Fully qualified here and below: inside the Column the ColumnScope overload would win.
                    androidx.compose.animation.AnimatedVisibility(
                        dockVisible && panel == null, Modifier.align(Alignment.TopStart).padding(top = statusTop).windowInsetsPadding(sideInsets).padding(start = 8.dp),
                        enter = fadeIn(tween(200)), exit = fadeOut(tween(200))
                    ) {
                        TitlePill(c) { sheet = Sheet.Details; touch() }
                    }
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(top = statusTop).windowInsetsPadding(sideInsets).padding(end = 8.dp).defaultMinSize(minHeight = 48.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        ConnectionPill(c)
                    }
                }
                val alone = c.participants.values.count { !it.isContent } <= 1
                if (alone && !inviteDismissed && c.started) {
                    InviteBanner(
                        compact, Modifier.align(Alignment.TopCenter).padding(top = if (compact) statusTop + 56.dp else 12.dp).windowInsetsPadding(sideInsets),
                        onShare = { share(config.shareUrl()) }, onCopy = { vm.copyJoinLink(copy) }, onDismiss = { inviteDismissed = true }
                    )
                }
                FloatingReactions(c, Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.6f))
                val captionsFresh = c.captionsVisible && captionsShown
                if (captionsFresh) {
                    CaptionsBar(
                        c, config, onClick = { panel = Panel.Transcript },
                        modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(sideInsets).padding(bottom = if (compact) overStageBottom + 12.dp else 12.dp, start = 8.dp, end = 8.dp)
                    )
                }
                if (panel != null) lastPanel.value = panel
                val panelContent: ComposableContent = {
                    when (lastPanel.value) {
                        Panel.People -> PeoplePanel(c) { panel = null }
                        Panel.Chat -> ChatPanel(c) { panel = null }
                        Panel.Transcript -> TranscriptPanel(c) { panel = null }
                        Panel.Metrics -> MetricsPanel(c) { panel = null }
                        null -> Unit
                    }
                }
                if (compact) {
                    // Bottom sheet over the lower two thirds (nearly full height in landscape), above the dock or the keyboard.
                    val sheetBottom = maxOf(dockHeight, imeBottom)
                    val sheetTop = (if (landscape) 0.dp else screenHeight / 3).coerceAtMost(screenHeight - sheetBottom - 200.dp).coerceAtLeast(statusTop + 8.dp)
                    // The backdrop fades with the same timing as the slide, so both move together.
                    androidx.compose.animation.AnimatedVisibility(panel != null, enter = fadeIn(tween(250)), exit = fadeOut(tween(200))) {
                        Box(
                            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.32f))
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClickLabel = Strings.closePanel(Strings.panelGeneric)) { panel = null }
                        )
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        panel != null, Modifier.align(Alignment.BottomCenter).padding(bottom = sheetBottom),
                        enter = slideInVertically(tween(250)) { it }, exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(200))
                    ) {
                        PanelSheet(Modifier.widthIn(max = 640.dp).height(screenHeight - sheetTop - sheetBottom), onClose = { panel = null }, content = panelContent)
                    }
                } else if (panel != null) {
                    Box(Modifier.fillMaxSize().padding(8.dp).background(colors.bgElevated, Radius.l)) { panelContent() }
                }
                if (compact) {
                    androidx.compose.animation.AnimatedVisibility(
                        dockShown, Modifier.align(Alignment.BottomCenter).onGloballyPositioned { dockHeight = with(density) { it.size.height.toDp() } },
                        enter = slideInVertically(tween(200)) { it }, exit = slideOutVertically(tween(200)) { it } + fadeOut()
                    ) {
                        Dock(c, vm, compact = true, panel, onPanel = { panel = if (panel == it) null else it; touch() }, onSheet = { sheet = it; touch() }, onLeave = { leaveDialog = false })
                    }
                }
            }
            if (!compact) Dock(c, vm, compact = false, panel, onPanel = { panel = if (panel == it) null else it }, onSheet = { sheet = it }, onLeave = { leaveDialog = false })
        }
        if (vm.settingsTab == null) ToastStack(vm.toasts, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp))
    }

    sheet?.let { current ->
        ModalBottomSheet(onDismissRequest = { sheet = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = colors.bgElevated) {
            val close = { sheet = null }
            when (current) {
                Sheet.React -> ReactSheet(c, close)
                Sheet.More -> MenuList(moreEntries(c, vm, enterPip, phone = compact, onPanel = { panel = it }, onDetails = { sheet = Sheet.Details }, onAudio = { sheet = Sheet.Audio }, onCamera = { sheet = Sheet.Camera }, onVideoConfiguration = { videoConfigDialog = true }, onEnd = { leaveDialog = true }), onDismiss = close)
                Sheet.Audio -> MenuList(audioEntries(c, vm), onDismiss = close)
                Sheet.Camera -> MenuList(cameraEntries(c, vm), onDismiss = close)
                Sheet.Details -> MeetingDetails(c, config, onCopy = { vm.copyJoinLink(copy) }, onShare = { share(config.shareUrl()) })
                is Sheet.TileOptions -> MenuList(
                    tileEntries(c, vm, current.item, onResolution = { sheet = Sheet.TileResolution(it) }, onPriority = { sheet = Sheet.TilePriority(it) }),
                    onDismiss = close
                )
                is Sheet.TileResolution -> MenuList(
                    tileChoiceEntries(Strings.videoResolution, Strings.videoResolutionNote, TILE_VIDEO_RESOLUTIONS, c.subscriptionOf(current.attendeeId).second) {
                        c.chooseVideoResolution(current.attendeeId, it)
                    },
                    onDismiss = close
                )
                is Sheet.TilePriority -> MenuList(
                    tileChoiceEntries(Strings.videoPriority, Strings.videoPriorityNote, TILE_VIDEO_PRIORITIES, c.subscriptionOf(current.attendeeId).first) {
                        c.chooseVideoPriority(current.attendeeId, it)
                    },
                    onDismiss = close
                )
            }
        }
    }

    leaveDialog?.let { endMode ->
        AlertDialog(
            onDismissRequest = { leaveDialog = null },
            containerColor = colors.bgElevated,
            title = { Text(if (endMode) Strings.endTitle else Strings.leaveTitle, color = colors.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) },
            text = { Text(if (endMode) Strings.endBody else Strings.leaveBody, color = colors.textMuted) },
            confirmButton = {
                Row(Modifier.exposeTestTags(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DemoButton(
                        Strings.endForEveryone,
                        { if (endMode) { leaveDialog = null; haptic(Haptic.Reject); c.endForEveryone() } else leaveDialog = true },
                        kind = if (endMode) ButtonKind.Danger else ButtonKind.GhostDanger, small = true, tag = "buttonEndConfirm"
                    )
                    if (!endMode) DemoButton(Strings.leave, { leaveDialog = null; haptic(Haptic.Reject); c.leave("Leave in the meeting") }, kind = ButtonKind.Danger, small = true, tag = "buttonLeaveConfirm")
                }
            },
            dismissButton = { DemoButton(Strings.cancel, { leaveDialog = null }, kind = ButtonKind.Ghost, small = true) }
        )
    }
    if (videoConfigDialog) VideoConfigurationDialog(c) { videoConfigDialog = false }
}

@Composable
private fun VideoConfigurationDialog(c: MeetingController, onClose: () -> Unit) {
    val colors = Demo.colors
    var text by remember { mutableStateOf(c.videoMaxBitrateKbps?.toString() ?: "") }
    val apply = {
        c.setVideoMaxBitrate(text.toIntOrNull()?.takeIf { it > 0 })
        onClose()
    }
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = colors.bgElevated,
        title = { Text(Strings.videoConfiguration, color = colors.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(Modifier.exposeTestTags(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(Strings.videoMaxBitrateHelp, color = colors.textMuted)
                DemoTextField(
                    text, { value -> text = value.filter(Char::isDigit).take(5) }, placeholder = Strings.videoMaxBitrateDefault, tag = "fieldVideoMaxBitrate",
                    label = Strings.videoMaxBitrate, imeAction = ImeAction.Done, onDone = apply, keyboardType = KeyboardType.Number
                )
            }
        },
        confirmButton = { Row(Modifier.exposeTestTags()) { DemoButton(Strings.apply, apply, kind = ButtonKind.Primary, small = true, tag = "buttonVideoConfigApply") } },
        dismissButton = { DemoButton(Strings.cancel, onClose, kind = ButtonKind.Ghost, small = true) }
    )
}

@Composable
private fun PanelSheet(modifier: Modifier, onClose: () -> Unit, content: ComposableContent) {
    val colors = Demo.colors
    val density = LocalDensity.current
    val haptic = rememberHaptics()
    var drag by remember { mutableStateOf(0f) }
    Column(
        modifier.fillMaxWidth().testTag("panelSheet")
            .shadow(12.dp, RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            .background(colors.bgElevated, RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
    ) {
        Box(
            Modifier.fillMaxWidth().height(20.dp).pointerInput(Unit) {
                val threshold = with(density) { 80.dp.toPx() }
                var armed = false
                detectVerticalDragGestures(
                    onDragEnd = { if (drag > threshold) onClose(); drag = 0f; armed = false },
                    onDragCancel = { drag = 0f; armed = false }
                ) { _, dy ->
                    drag = (drag + dy).coerceAtLeast(0f)
                    if ((drag > threshold) != armed) {
                        armed = !armed
                        if (armed) haptic(Haptic.Threshold)
                    }
                }
            },
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.size(width = 36.dp, height = 4.dp).background(colors.border, RoundedCornerShape(2.dp)))
        }
        Box(Modifier.weight(1f).fillMaxWidth()) { content() }
    }
}

@Composable
private fun Header(c: MeetingController, vm: DemoViewModel, onInfo: () -> Unit) {
    val colors = Demo.colors
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp).height(36.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(c.title, color = colors.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
        IconButton(onClick = onInfo, modifier = Modifier.size(48.dp)) { Icon(Icons.Filled.Info, Strings.meetingDetails, Modifier.size(16.dp), tint = colors.textMuted) }
        Spacer(Modifier.weight(1f))
        ConnectionPill(c)
        if (vm.config.bool("developerMode")) {
            Text(c.joinInfo.mediaRegion, color = colors.textMuted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp))
        }
        MeetingTimer(c)
    }
}

@Composable
private fun MeetingTimer(c: MeetingController) {
    val elapsed = elapsedText(c) ?: return
    Text(elapsed, color = Demo.colors.textMuted, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp))
}

/** Time since this attendee joined as m:ss, or null before the session starts. */
@Composable
private fun elapsedText(c: MeetingController): String? {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(c.startedAtMs) {
        while (true) {
            now = System.currentTimeMillis()
            // Wake just after the next whole second since the start, so no second is skipped or shown twice.
            val start = c.startedAtMs
            delay(if (start == 0L) 1000L else 1000L - (now - start).mod(1000L) + 20L)
        }
    }
    if (c.startedAtMs == 0L) return null
    val seconds = (now - c.startedAtMs) / 1000
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}

@Composable
private fun TitlePill(c: MeetingController, onClick: () -> Unit) {
    val elapsed = elapsedText(c)
    val label = Strings.meetingDetailsLabel(c.title, elapsed)
    Box(
        Modifier.defaultMinSize(minHeight = 48.dp).clickable(role = Role.Button, onClick = onClick).testTag("titlePill").semantics(mergeDescendants = true) { contentDescription = label },
        contentAlignment = Alignment.CenterStart
    ) {
        Row(Modifier.background(Demo.colors.mediaScrimStrong, RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(c.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 180.dp))
            if (elapsed != null) Text(elapsed, color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun ConnectionPill(c: MeetingController) {
    if (c.connection == Connection.Good) return
    val colors = Demo.colors
    Row(
        Modifier.background(colors.mediaScrimStrong, RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 2.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.NetworkWifi1Bar, null, Modifier.size(14.dp), tint = colors.warning)
        Spacer(Modifier.size(4.dp))
        Text(if (c.connection == Connection.Reconnecting) Strings.reconnecting else Strings.weakConnectionShort, color = colors.warning, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun InviteBanner(compact: Boolean, modifier: Modifier, onShare: () -> Unit, onCopy: () -> Unit, onDismiss: () -> Unit) {
    val colors = Demo.colors
    Row(
        modifier.padding(horizontal = 8.dp).background(colors.bgElevated, Radius.l).padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(Strings.onlyOneHere, Modifier.weight(1f, fill = false), color = colors.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        if (!compact) Text(" " + Strings.onlyOneHereDetail, color = colors.text, fontSize = 13.sp)
        Spacer(Modifier.size(12.dp))
        DemoButton(if (compact) Strings.shareLink else Strings.shareJoinLink, onShare, kind = ButtonKind.Primary, small = true, icon = Icons.Filled.Share, tag = "buttonShareLink")
        if (compact) {
            IconButton(onClick = onCopy, modifier = Modifier.size(48.dp)) { Icon(Icons.Filled.ContentCopy, Strings.copyLink, Modifier.size(18.dp), tint = colors.text) }
        } else {
            Spacer(Modifier.size(8.dp))
            DemoButton(Strings.copyJoinLink, onCopy, kind = ButtonKind.Ghost, small = true, icon = Icons.Filled.ContentCopy)
        }
        IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) { Icon(Icons.Filled.Close, Strings.dismiss, Modifier.size(16.dp), tint = colors.textMuted) }
    }
}

@Composable
private fun FloatingReactions(c: MeetingController, modifier: Modifier) {
    BoxWithConstraints(modifier) {
        val width = maxWidth
        val height = maxHeight
        c.floatingReactions.forEach { reaction ->
            key(reaction.id) {
                val progress = remember { Animatable(0f) }
                LaunchedEffect(reaction.id) { progress.animateTo(1f, tween(2600, easing = LinearOutSlowInEasing)) }
                // Read in the layout and draw phases, so the animation does not recompose the reactions on every frame.
                Column(
                    Modifier
                        .offset {
                            val p = progress.value
                            val drift = 10.dp * sin(p * 2 * PI.toFloat() + (reaction.id % 7).toFloat())
                            IntOffset((width * reaction.x - 20.dp + drift).roundToPx(), (height - height * 1.2f * p).roundToPx())
                        }
                        .graphicsLayer {
                            val p = progress.value
                            alpha = (if (p < 0.1f) p * 10 else if (p > 0.7f) (1f - p) / 0.3f else 1f).coerceIn(0f, 1f)
                        },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(reaction.emoji, fontSize = 32.sp)
                    Text(reaction.sender, color = Color.White, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun Dock(c: MeetingController, vm: DemoViewModel, compact: Boolean, panel: Panel?, onPanel: (Panel) -> Unit, onSheet: (Sheet) -> Unit, onLeave: () -> Unit) {
    val colors = Demo.colors
    val haptic = rememberHaptics()
    val disabledForReplica = c.isReplica && !c.promoted
    val me = c.participants[c.selfAttendeeId]
    // A landscape phone keeps the icon-only dock, grouped in the middle rather than spread across the width.
    val wide = compact && LocalConfiguration.current.screenWidthDp >= 600
    Row(
        Modifier.fillMaxWidth().background(colors.bgElevated).navigationBarsPadding().padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = if (wide) Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally) else Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        DockButton(
            if (!c.micAvailable) Strings.microphoneBlockedLabel else if (c.muted) Strings.unmute else Strings.mute, "buttonMute",
            state = if (c.muted || !c.micAvailable) DockState.DeviceOff else DockState.Normal, enabled = !disabledForReplica, showLabel = !compact,
            iconContent = { tint ->
                if (c.muted || !c.micAvailable) Icon(Icons.Filled.MicOff, null, Modifier.size(22.dp), tint = tint) else MicLevelIcon(me?.level ?: 0f, null, 22.dp, tint)
            }
        ) {
            if (c.joinedAudioDevices != "inputAndOutput") {
                vm.toasts.show(Strings.joinedWithoutAudioInput(vm.config.choiceLabel("audioDevices", c.joinedAudioDevices)), 8000, Strings.settings) { vm.settingsTab = Group.Audio }
            } else if (!c.micAvailable) {
                vm.toasts.show(Strings.joinedWithoutMicrophone, 8000, Strings.openSettings) { vm.openAppSettings() }
            } else {
                haptic(if (c.muted) Haptic.ToggleOn else Haptic.ToggleOff)
                c.toggleMute()
            }
        }
        val cameraLabel = if (c.sendingVideo) Strings.stopVideo else Strings.startVideo
        val effectOn = vm.config.string("backgroundEffect") != "none"
        DockButton(
            cameraLabel, "buttonCamera",
            icon = if (c.sendingVideo) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
            state = if (c.sendingVideo) DockState.Normal else DockState.DeviceOff, enabled = !c.videoDisabled && !disabledForReplica, showLabel = !compact,
            dot = effectOn, description = if (effectOn) Strings.withBackgroundEffect(cameraLabel) else cameraLabel
        ) { c.toggleVideo() }
        if (!compact) {
            DockButton(
                if (c.shareActive) Strings.stopShare else Strings.share, "buttonShare",
                icon = if (c.shareActive) Icons.AutoMirrored.Filled.StopScreenShare else Icons.AutoMirrored.Filled.ScreenShare,
                state = if (c.shareActive) DockState.FeatureOn else DockState.Normal, enabled = !c.contentDisabled && !disabledForReplica, showLabel = true
            ) { if (c.shareActive) c.stopScreenShare() else if (c.canStartScreenShare()) vm.requestScreenCapture() }
            DockButton(
                if (c.handRaised) Strings.reactHandRaised else Strings.react, "buttonReact",
                icon = if (c.handRaised) Icons.Filled.PanTool else Icons.Filled.EmojiEmotions,
                state = if (c.handRaised) DockState.FeatureOn else DockState.Normal, enabled = !disabledForReplica, showLabel = true
            ) { onSheet(Sheet.React) }
        }
        val count = c.participants.values.count { !it.isContent }
        val hands = c.participants.values.count { it.handRaised }
        DockButton(
            Strings.people, "buttonPeople", icon = Icons.Filled.People, state = if (panel == Panel.People) DockState.FeatureOn else DockState.Normal, showLabel = !compact,
            badge = if (count > 0) "$count" else null, description = if (count > 0) Strings.withDetail(Strings.people, Strings.peopleCount(count, hands)) else Strings.people
        ) { onPanel(Panel.People) }
        DockButton(
            Strings.chat, "buttonChat", icon = Icons.Filled.ChatBubbleOutline, state = if (panel == Panel.Chat) DockState.FeatureOn else DockState.Normal, showLabel = !compact,
            badge = c.unreadChat.takeIf { it > 0 }?.toString(), accentBadge = true,
            description = if (c.unreadChat > 0) Strings.withDetail(Strings.chat, Strings.unreadCount(c.unreadChat)) else Strings.chat
        ) { onPanel(Panel.Chat) }
        DockButton(Strings.more, "buttonMore", icon = Icons.Filled.MoreHoriz, showLabel = !compact) { onSheet(Sheet.More) }
        Box(
            Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).clip(Radius.m).background(colors.dangerStrong).clickable(role = Role.Button, onClick = onLeave).testTag("buttonLeave")
                .semantics { contentDescription = Strings.leave }.padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Filled.Logout, null, Modifier.size(20.dp), tint = Color.White)
                if (!compact) {
                    Spacer(Modifier.width(8.dp))
                    Text(Strings.leave, color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private enum class DockState { Normal, DeviceOff, FeatureOn }

@Composable
private fun DockButton(
    label: String,
    tag: String,
    icon: ImageVector? = null,
    state: DockState = DockState.Normal,
    enabled: Boolean = true,
    showLabel: Boolean,
    badge: String? = null,
    accentBadge: Boolean = false,
    dot: Boolean = false,
    iconContent: ComposableTinted? = null,
    description: String = label,
    onClick: () -> Unit
) {
    val colors = Demo.colors
    val (bg, tint) = when (state) {
        DockState.DeviceOff -> colors.danger.copy(alpha = 0.16f) to colors.danger
        DockState.FeatureOn -> colors.accent.copy(alpha = 0.18f) to colors.accent
        DockState.Normal -> Color.Transparent to colors.text
    }
    Box(
        Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(Radius.m)
            .background(bg)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .testTag(tag)
            .semantics { contentDescription = description }
            .alpha(if (enabled) 1f else 0.4f)
            .padding(horizontal = if (showLabel) 10.dp else 8.dp, vertical = if (showLabel) 6.dp else 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (iconContent != null) iconContent(tint) else if (icon != null) Icon(icon, null, Modifier.size(22.dp), tint = tint)
            if (showLabel) Text(label, color = colors.textMuted, fontSize = 11.sp, maxLines = 1, modifier = Modifier.padding(top = 3.dp))
        }
        if (badge != null) {
            Box(
                Modifier.align(Alignment.TopEnd).offset(x = 7.dp, y = (-7).dp)
                    .border(1.5.dp, colors.bgElevated, RoundedCornerShape(9.dp)).padding(1.5.dp)
                    .background(if (accentBadge) colors.accentStrong else colors.surfaceActive, RoundedCornerShape(9.dp)).widthIn(min = 18.dp).padding(horizontal = 5.dp),
                contentAlignment = Alignment.Center
            ) { Text(badge, color = if (accentBadge) Color.White else colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center) }
        }
        if (dot) Box(Modifier.align(Alignment.TopEnd).size(7.dp).background(colors.accent, CircleShape))
    }
}

@Composable
private fun ReactSheet(c: MeetingController, close: () -> Unit) {
    val haptic = rememberHaptics()
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        LazyVerticalGrid(GridCells.Fixed(6), Modifier.fillMaxWidth()) {
            items(REACTION_EMOJI) { (emoji, name) ->
                Box(
                    Modifier.size(52.dp).clip(Radius.m).clickable(role = Role.Button) { close(); haptic(Haptic.Confirm); c.react(emoji) }.semantics { contentDescription = name },
                    contentAlignment = Alignment.Center
                ) { Text(emoji, fontSize = 26.sp) }
            }
        }
        MenuList(
            listOf(
                MenuEntry.separator(),
                MenuEntry(if (c.handRaised) Strings.lowerHand else Strings.raiseHand, icon = Icons.Filled.PanTool, checked = c.handRaised) {
                    haptic(if (c.handRaised) Haptic.ToggleOff else Haptic.ToggleOn)
                    c.toggleHand()
                }
            ),
            onDismiss = close
        )
    }
}

private fun moreEntries(
    c: MeetingController,
    vm: DemoViewModel,
    enterPip: (() -> Unit)?,
    phone: Boolean,
    onPanel: (Panel) -> Unit,
    onDetails: () -> Unit,
    onAudio: () -> Unit,
    onCamera: () -> Unit,
    onVideoConfiguration: () -> Unit,
    onEnd: () -> Unit
): List<MenuEntry> {
    val config = vm.config
    val entries = mutableListOf(MenuEntry.header(Strings.meetingSection))
    entries += MenuEntry(Strings.meetingDetails, icon = Icons.Filled.Info, onClick = onDetails)
    if (c.joinedAudioDevices != "none") entries += MenuEntry(Strings.audioOptions, icon = Icons.AutoMirrored.Filled.VolumeUp, onClick = onAudio)
    if (!c.videoDisabled) entries += MenuEntry(Strings.cameraOptions, icon = Icons.Filled.Videocam, onClick = onCamera)
    if (!c.videoDisabled) {
        entries += MenuEntry(Strings.videoConfiguration, c.videoMaxBitrateKbps?.let(Strings::videoMaxBitrateValue) ?: Strings.videoMaxBitrateDefault, Icons.Filled.Tune, onClick = onVideoConfiguration)
    }
    if (phone) {
        val disabledForReplica = c.isReplica && !c.promoted
        entries += MenuEntry(
            if (c.shareActive) Strings.stopShare else Strings.shareScreen,
            icon = if (c.shareActive) Icons.AutoMirrored.Filled.StopScreenShare else Icons.AutoMirrored.Filled.ScreenShare,
            enabled = !c.contentDisabled && !disabledForReplica
        ) { if (c.shareActive) c.stopScreenShare() else if (c.canStartScreenShare()) vm.requestScreenCapture() }
    }
    if (!c.contentDisabled) {
        entries += MenuEntry(
            Strings.optimizeForVideoClip, if (c.shareActive) Strings.takesEffectNextShare else null, Icons.Filled.Movie,
            checked = config.bool("optimizeForVideoClip"), keepOpen = true
        ) { config.set("optimizeForVideoClip", !config.bool("optimizeForVideoClip")) }
    }
    if (c.isReplica) entries += MenuEntry(if (c.promoted) Strings.demote else Strings.promote, icon = Icons.Filled.WorkspacePremium) { c.togglePromotion() }
    if (c.transcriptionActive) entries += MenuEntry(Strings.transcript, icon = Icons.Filled.ClosedCaption) { onPanel(Panel.Transcript) }
    entries += if (c.transcriptionActive) {
        MenuEntry(Strings.captions, icon = Icons.Filled.ClosedCaption, checked = c.captionsVisible) { c.captionsVisible = !c.captionsVisible }
    } else {
        MenuEntry(Strings.startCaptions, Strings.startCaptionsDescription, Icons.Filled.ClosedCaption, enabled = !c.transcriptionStarting) {
            c.startTranscription { message ->
                vm.toasts.show(Strings.couldNotStartTranscription(message), 8000, Strings.captionsSettings) { vm.settingsTab = Group.Captions }
            }
        }
    }
    if (c.transcriptionActive) entries += MenuEntry(Strings.stopTranscriptionForEveryone, icon = Icons.Filled.ClosedCaptionOff) { c.stopTranscription() }
    entries += MenuEntry.separator()
    entries += MenuEntry.header(Strings.layout)
    entries += MenuEntry(Strings.layoutSpeaker, Strings.layoutSpeakerDescription, Icons.AutoMirrored.Filled.ViewQuilt, checked = c.layout == StageLayout.Speaker, choice = true) { c.layout = StageLayout.Speaker }
    entries += MenuEntry(Strings.layoutGallery, Strings.layoutGalleryDescription, Icons.Filled.GridView, checked = c.layout == StageLayout.Gallery, choice = true) { c.layout = StageLayout.Gallery }
    entries += MenuEntry(Strings.layoutSpotlight, Strings.layoutSpotlightDescription, Icons.Filled.CenterFocusStrong, checked = c.layout == StageLayout.Spotlight, choice = true) { c.layout = StageLayout.Spotlight }
    entries += MenuEntry.separator()
    entries += MenuEntry.header(Strings.viewSection)
    entries += MenuEntry(if (c.selfViewHidden) Strings.showSelfView else Strings.hideSelfView, icon = if (c.selfViewHidden) Icons.Filled.Visibility else Icons.Filled.VisibilityOff) { c.selfViewHidden = !c.selfViewHidden }
    entries += MenuEntry(Strings.videoOnlyStage, icon = Icons.Filled.Videocam, checked = config.bool("videoOnlyStage")) {
        config.set("videoOnlyStage", !config.bool("videoOnlyStage"))
        c.updateSubscriptions()
    }
    entries += if (c.incomingVideoOff) {
        MenuEntry(Strings.turnOnIncomingVideo, icon = Icons.Filled.Videocam) { c.turnOnIncomingVideo() }
    } else {
        MenuEntry(Strings.turnOffIncomingVideo, icon = Icons.Filled.VideocamOff) { c.turnOffIncomingVideo() }
    }
    if (enterPip != null) entries += MenuEntry(Strings.openPip, icon = Icons.Filled.PictureInPictureAlt, onClick = enterPip)
    entries += MenuEntry.separator()
    entries += MenuEntry(Strings.settings, icon = Icons.Filled.Settings) { vm.settingsTab = Group.General }
    entries += MenuEntry(Strings.developerOptions, icon = Icons.Filled.Code, checked = config.bool("developerMode")) { config.set("developerMode", !config.bool("developerMode")) }
    if (config.bool("developerMode")) entries += MenuEntry(Strings.showMediaMetrics, icon = Icons.Filled.GraphicEq) { onPanel(Panel.Metrics) }
    entries += MenuEntry.separator()
    entries += MenuEntry(Strings.endMeetingForEveryone, icon = Icons.Filled.CallEnd, destructive = true, onClick = onEnd)
    return entries
}

private fun audioEntries(c: MeetingController, vm: DemoViewModel): List<MenuEntry> {
    val microphone = when {
        c.joinedAudioDevices != "inputAndOutput" ->
            MenuEntry.info(Strings.notUsedByAudioDevices(vm.config.choiceLabel("audioDevices", c.joinedAudioDevices)), null, Icons.Filled.MicOff)
        !c.micAvailable -> MenuEntry.info(Strings.microphoneBlockedLabel, Strings.microphoneAccessOff, Icons.Filled.MicOff)
        else -> MenuEntry.info(c.microphoneLabel(), Strings.microphoneFollowsSpeaker, Icons.Filled.Mic)
    }
    return listOfNotNull(
        MenuEntry.header(Strings.microphone),
        microphone,
        MenuEntry(Strings.noiseSuppression, Strings.noiseSuppressionDescription, Icons.Filled.GraphicEq, checked = vm.config.bool("noiseSuppression")) {
            c.setNoiseSuppression(!vm.config.bool("noiseSuppression"))
        }.takeIf { c.micAvailable },
        MenuEntry.separator(),
        MenuEntry.header(Strings.speaker)
    ) +
        c.audioDevices.map { device -> MenuEntry(device.label, checked = device == c.activeAudioDevice, choice = true) { c.chooseAudioDevice(device) } } +
        MenuEntry(Strings.muteIncomingAudio, icon = Icons.AutoMirrored.Filled.VolumeOff, checked = c.playbackMuted) { c.togglePlaybackMute() }
}

private fun cameraEntries(c: MeetingController, vm: DemoViewModel): List<MenuEntry> =
    cameraMenuEntries(c.camera, vm.config) +
        listOf(
            MenuEntry.separator(),
            MenuEntry(Strings.applyBackgroundEffects, icon = Icons.Filled.AutoAwesome) { vm.settingsTab = Group.Video }
        )

private fun tileEntries(c: MeetingController, vm: DemoViewModel, item: StageItem, onResolution: (String) -> Unit, onPriority: (String) -> Unit): List<MenuEntry> {
    val tile = (item as? StageItem.Video)?.tile ?: return emptyList()
    if (tile.isLocal) {
        val mirrored = vm.config.bool("mirrorSelfView")
        return listOf(
            MenuEntry(if (mirrored) Strings.stopMirroring else Strings.mirrorMyVideo, icon = Icons.Filled.Flip) { vm.config.set("mirrorSelfView", !mirrored) },
            MenuEntry(Strings.hideSelfView, icon = Icons.Filled.VisibilityOff) { c.selfViewHidden = true }
        )
    }
    val pinned = c.pinned == tile.attendeeId
    val entries = mutableListOf(
        MenuEntry(if (pinned) Strings.unpin else Strings.pinToStage, icon = Icons.Filled.PushPin) { c.togglePin(tile.attendeeId) },
        MenuEntry(if (tile.pauseState == VideoPauseState.Unpaused) Strings.pauseVideo else Strings.resumeVideo, icon = if (tile.pauseState == VideoPauseState.Unpaused) Icons.Filled.Pause else Icons.Filled.PlayArrow) { c.togglePause(tile) }
    )
    if (!tile.isContent) {
        val (priority, resolution) = c.subscriptionOf(tile.attendeeId)
        entries += MenuEntry.separator()
        entries += MenuEntry(Strings.videoResolution, TILE_VIDEO_RESOLUTIONS.first { it.first == resolution }.second, Icons.Filled.HighQuality) { onResolution(tile.attendeeId) }
        entries += MenuEntry(Strings.videoPriority, TILE_VIDEO_PRIORITIES.first { it.first == priority }.second, Icons.Filled.LowPriority) { onPriority(tile.attendeeId) }
    }
    return entries
}

private fun <T> tileChoiceEntries(title: String, note: String, choices: List<Pair<T, String>>, current: T, choose: (T) -> Unit): List<MenuEntry> =
    listOf(MenuEntry.header(title), MenuEntry.custom { Text(note, color = Demo.colors.textMuted, fontSize = 13.sp) }) +
        choices.map { (value, label) -> MenuEntry(label, checked = value == current, choice = true) { choose(value) } }

private const val AUTO_HIDE_MS = 4000L
private const val CAPTIONS_HIDE_MS = 6000L

/** Whether TalkBack-style touch exploration is on, following changes while the meeting runs. */
@Composable
private fun rememberTouchExploration(): Boolean {
    val context = LocalContext.current
    val manager = remember { ContextCompat.getSystemService(context, AccessibilityManager::class.java) }
    var enabled by remember { mutableStateOf(manager?.isTouchExplorationEnabled == true) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { enabled = it }
        manager?.addTouchExplorationStateChangeListener(listener)
        onDispose { manager?.removeTouchExplorationStateChangeListener(listener) }
    }
    return enabled
}
