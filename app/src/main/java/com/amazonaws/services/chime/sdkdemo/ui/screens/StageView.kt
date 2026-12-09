/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NetworkWifi1Bar
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amazonaws.services.chime.sdk.meetings.audiovideo.video.VideoPauseState
import com.amazonaws.services.chime.sdkdemo.config.DemoConfig
import com.amazonaws.services.chime.sdkdemo.config.Strings
import com.amazonaws.services.chime.sdkdemo.session.MeetingController
import com.amazonaws.services.chime.sdkdemo.session.Stage
import com.amazonaws.services.chime.sdkdemo.session.StageItem
import com.amazonaws.services.chime.sdkdemo.session.StageShape
import com.amazonaws.services.chime.sdkdemo.ui.components.Avatar
import com.amazonaws.services.chime.sdkdemo.ui.components.TileVideo
import com.amazonaws.services.chime.sdkdemo.ui.theme.Demo
import kotlin.math.ceil
import kotlin.math.sqrt

/**
 * Picture in picture is video only, with no names or controls: the featured remote video (else the first remote one)
 * with your camera inset in the corner, else your own video, else a plain avatar.
 */
@Composable
fun PictureInPictureStage(c: MeetingController, config: DemoConfig, modifier: Modifier = Modifier) {
    val model = Stage.model(c)
    val remote = (model.featured as? StageItem.Video)?.tile?.takeIf { !it.isLocal }
        ?: model.others.firstNotNullOfOrNull { (it as? StageItem.Video)?.tile?.takeIf { tile -> !tile.isLocal } }
    val self = (model.self as? StageItem.Video)?.tile
    val mirrorSelf = c.camera.isFrontFacing && config.bool("mirrorSelfView")
    BoxWithConstraints(modifier.background(Demo.colors.tileBg)) {
        when {
            remote != null -> {
                TileVideo(c.audioVideo, remote.tileId, mirror = false, fit = remote.isContent, modifier = Modifier.fillMaxSize())
                if (self != null) {
                    TileVideo(
                        c.audioVideo, self.tileId, mirror = mirrorSelf, fit = false,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).width(maxWidth * 0.28f)
                            .aspectRatio(if (maxHeight > maxWidth) 3f / 4f else 16f / 9f)
                            .clip(RoundedCornerShape(6.dp))
                    )
                }
            }
            self != null -> TileVideo(c.audioVideo, self.tileId, mirror = mirrorSelf, fit = false, modifier = Modifier.fillMaxSize())
            else -> {
                val person = (model.featured as? StageItem.Avatar ?: model.others.firstOrNull() as? StageItem.Avatar ?: model.self as? StageItem.Avatar)?.participant
                if (person != null) {
                    val size = (minOf(maxWidth, maxHeight) * 0.4f).coerceIn(40.dp, 120.dp)
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Avatar(person.attendeeId, person.name, size, fontSize = (size.value * 0.36f).toInt())
                    }
                }
            }
        }
    }
}

/** The video area: featured tile, side tiles, your floating tile in a 1:1 call, or an even grid. */
@Composable
fun StageView(
    c: MeetingController,
    config: DemoConfig,
    compact: Boolean,
    onTileMenu: (StageItem) -> Unit,
    modifier: Modifier = Modifier,
    insets: PaddingValues = PaddingValues(0.dp)
) {
    val colors = Demo.colors
    val model = Stage.model(c)
    val gap = if (compact) 2.dp else 4.dp
    val shape = if (compact) RectangleShape else RoundedCornerShape(10.dp)
    val direction = LocalLayoutDirection.current
    val startInset = insets.calculateStartPadding(direction)
    val endInset = insets.calculateEndPadding(direction)
    Box(modifier.background(colors.bgSunken)) {
        when (model.shape) {
            StageShape.Empty -> EmptyStage()
            StageShape.Alone -> Tile(c, config, model.featured!!, Modifier.fillMaxSize(), shape, featured = true, onTileMenu = onTileMenu, overlayPadding = insets)
            StageShape.Pip -> BoxWithConstraints(Modifier.fillMaxSize()) {
                Tile(c, config, model.featured!!, Modifier.fillMaxSize(), shape, featured = true, onTileMenu = onTileMenu, overlayPadding = insets)
                val width: Dp = (maxWidth * 0.3f).coerceIn(120.dp, 280.dp)
                Tile(
                    c, config, model.self!!,
                    Modifier.align(Alignment.BottomEnd).padding(insets).padding(10.dp).width(width).aspectRatio(if (maxHeight > maxWidth) 3f / 4f else 16f / 9f),
                    RoundedCornerShape(6.dp), onTileMenu = onTileMenu
                )
            }
            StageShape.Featured -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
                val top = PaddingValues(start = startInset, top = insets.calculateTopPadding(), end = endInset)
                Tile(c, config, model.featured!!, Modifier.fillMaxWidth().weight(3f), shape, featured = true, onTileMenu = onTileMenu, overlayPadding = top)
                val side = model.others + listOfNotNull(model.self)
                LazyVerticalGrid(
                    GridCells.Adaptive(120.dp), Modifier.fillMaxWidth().weight(1.4f).padding(start = startInset, end = endInset, bottom = insets.calculateBottomPadding()),
                    horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(gap)
                ) {
                    items(side, key = { it.key }) { Tile(c, config, it, Modifier.fillMaxWidth().heightIn(min = 96.dp).aspectRatio(4f / 3f), shape, onTileMenu = onTileMenu) }
                }
            }
            StageShape.Grid -> BoxWithConstraints(Modifier.fillMaxSize()) {
                val all = model.others + listOfNotNull(model.self)
                val portrait = maxHeight > maxWidth
                val cols = if (portrait) minOf(2, maxOf(1, all.size)) else ceil(sqrt(all.size.toDouble())).toInt().coerceAtLeast(1)
                val rows = (all.size + cols - 1) / cols
                val cellHeight = maxOf(if (portrait) 140.dp else 96.dp, (maxHeight - gap * (rows - 1)) / rows)
                LazyVerticalGrid(GridCells.Fixed(cols), Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(gap)) {
                    itemsIndexed(all, key = { _, item -> item.key }) { index, item ->
                        // Tiles along the screen edges keep their labels and menu clear of the bars and cutouts.
                        val row = index / cols
                        val column = index % cols
                        val edge = PaddingValues(
                            start = if (column == 0) startInset else 0.dp,
                            top = if (row == 0) insets.calculateTopPadding() else 0.dp,
                            end = if (column == cols - 1) endInset else 0.dp,
                            bottom = if (row == rows - 1) insets.calculateBottomPadding() else 0.dp
                        )
                        Tile(c, config, item, Modifier.fillMaxWidth().height(cellHeight), shape, onTileMenu = onTileMenu, overlayPadding = edge)
                    }
                }
            }
        }
        if (model.hasPrevious) PageArrow(Icons.Filled.ChevronLeft, Strings.previousPage, Modifier.align(Alignment.CenterStart).padding(insets)) { c.page = model.page - 1; c.updateSubscriptions() }
        if (model.hasNext) PageArrow(Icons.Filled.ChevronRight, Strings.nextPage, Modifier.align(Alignment.CenterEnd).padding(insets)) { c.page = model.page + 1; c.updateSubscriptions() }
    }
}

@Composable
private fun EmptyStage() {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Filled.People, null, Modifier.size(40.dp), tint = Demo.colors.textMuted)
        Spacer(Modifier.height(8.dp))
        Text(Strings.noOneElseCamera, color = Demo.colors.textMuted)
    }
}

@Composable
private fun PageArrow(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.padding(2.dp).size(48.dp, 72.dp).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(36.dp, 64.dp).clip(RoundedCornerShape(10.dp)).background(Demo.colors.mediaScrim), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White)
        }
    }
}

@Composable
fun Tile(
    c: MeetingController,
    config: DemoConfig,
    item: StageItem,
    modifier: Modifier,
    shape: Shape,
    featured: Boolean = false,
    onTileMenu: (StageItem) -> Unit,
    overlayPadding: PaddingValues = PaddingValues(0.dp)
) {
    val colors = Demo.colors
    val participant = c.participants[item.attendeeId] ?: c.participants[item.attendeeId.substringBefore("#")]
    val isContent = item is StageItem.Video && item.tile.isContent
    val isLocal = item is StageItem.Video && item.tile.isLocal || item.attendeeId == c.selfAttendeeId
    val name = when {
        isContent -> (c.participants[item.attendeeId.substringBefore("#")]?.name ?: participant?.name ?: "") + Strings.contentSuffix
        isLocal -> config.name + Strings.youSuffix
        else -> participant?.name ?: ""
    }
    val speaking = !isContent && (if (isLocal) c.participants[c.selfAttendeeId]?.speaking else participant?.speaking) == true
    // A border on a full-bleed tile would outline the whole screen, so it shows speaking in the name scrim instead.
    val fullBleed = featured && shape == RectangleShape
    Box(
        modifier
            .clip(shape)
            .background(colors.tileBg)
            .then(if (speaking && !fullBleed) Modifier.border(2.dp, colors.success, shape) else Modifier)
            // Each tile is its own TalkBack item, not part of the stage's tap target.
            .semantics(mergeDescendants = true) { contentDescription = if (item is StageItem.Avatar) Strings.cameraOffTile(name) else name }
    ) {
        when (item) {
            is StageItem.Video -> {
                TileVideo(
                    c.audioVideo, item.tile.tileId,
                    mirror = item.tile.isLocal && c.camera.isFrontFacing && config.bool("mirrorSelfView"),
                    fit = item.tile.isContent,
                    modifier = Modifier.fillMaxSize()
                )
                if (item.tile.pauseState != VideoPauseState.Unpaused) {
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)))
                }
            }
            is StageItem.Avatar -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                BoxWithConstraints {
                    val size = if (featured) (maxWidth * 0.3f).coerceIn(96.dp, 200.dp) else (maxWidth * 0.28f).coerceIn(40.dp, 112.dp)
                    Avatar(item.attendeeId, participant?.name ?: config.name, size, speaking, fontSize = (size.value * 0.36f).toInt())
                }
            }
        }
        Box(Modifier.fillMaxSize().padding(overlayPadding)) {
            Row(
                Modifier.align(Alignment.BottomStart).fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, colors.mediaScrim)))
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (speaking && fullBleed) {
                    Icon(Icons.Filled.GraphicEq, Strings.speaking, Modifier.padding(end = 4.dp).size(16.dp), tint = colors.success)
                }
                Text(
                    name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (!isContent && participant != null) {
                    if (participant.muted || (isLocal && c.muted)) StatusIcon(Icons.Filled.MicOff, Strings.muted)
                    if (participant.handRaised) StatusIcon(Icons.Filled.PanTool, Strings.handRaisedLabel)
                    if (c.pinned == item.attendeeId) StatusIcon(Icons.Filled.PushPin, Strings.pinned)
                    if (participant.signal == 0) StatusIcon(Icons.Filled.WifiOff, Strings.connectionLost) else if (participant.signal < 100) StatusIcon(Icons.Filled.NetworkWifi1Bar, Strings.weakConnectionShort)
                }
                if (item is StageItem.Video && item.tile.pauseState != VideoPauseState.Unpaused) {
                    Text(
                        if (item.tile.pauseState == VideoPauseState.PausedForPoorConnection) Strings.pausedLowBandwidth else Strings.paused,
                        color = colors.warning, fontSize = 12.sp, modifier = Modifier.padding(start = 6.dp)
                    )
                }
            }
            participant?.reaction?.let { Text(it, fontSize = 28.sp, modifier = Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 44.dp)) }
            if (config.bool("developerMode")) {
                Text(
                    item.attendeeId, style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = Color.White.copy(alpha = 0.7f)),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.align(Alignment.TopStart).padding(start = 6.dp, top = 6.dp, end = 52.dp)
                )
            }
            if (item is StageItem.Video) {
                Box(
                    Modifier.align(Alignment.TopEnd).size(48.dp)
                        .clickable(role = Role.Button) { onTileMenu(item) }.semantics { contentDescription = Strings.videoTileOptions(name) },
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(colors.mediaScrim), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.MoreVert, null, Modifier.size(18.dp), tint = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusIcon(icon: ImageVector, label: String) {
    Icon(icon, label, Modifier.padding(start = 4.dp).size(14.dp), tint = Color.White)
}
