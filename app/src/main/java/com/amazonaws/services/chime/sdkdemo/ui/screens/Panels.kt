/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MicNone
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.NetworkWifi1Bar
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amazonaws.services.chime.sdkdemo.config.DemoConfig
import com.amazonaws.services.chime.sdkdemo.config.Strings
import com.amazonaws.services.chime.sdkdemo.config.regionName
import com.amazonaws.services.chime.sdkdemo.session.MeetingController
import com.amazonaws.services.chime.sdkdemo.session.Participant
import com.amazonaws.services.chime.sdkdemo.session.hueOf
import com.amazonaws.services.chime.sdkdemo.ui.components.Avatar
import com.amazonaws.services.chime.sdkdemo.ui.components.ButtonKind
import com.amazonaws.services.chime.sdkdemo.ui.components.DemoButton
import com.amazonaws.services.chime.sdkdemo.ui.components.DemoTextField
import com.amazonaws.services.chime.sdkdemo.ui.theme.Demo
import com.amazonaws.services.chime.sdkdemo.ui.theme.SpeakerColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class Panel { People, Chat, Transcript, Metrics }

@Composable
fun PanelHeader(title: String, closeLabel: String, badge: String? = null, onClose: () -> Unit) {
    val colors = Demo.colors
    Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = colors.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        if (badge != null) {
            Spacer(Modifier.size(8.dp))
            Box(Modifier.background(colors.surfaceActive, RoundedCornerShape(9.dp)).padding(horizontal = 6.dp)) { Text(badge, color = colors.text, fontSize = 11.sp) }
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onClose) { Icon(Icons.Filled.Close, closeLabel, tint = colors.textMuted) }
    }
    HorizontalDivider(color = colors.border)
}

@Composable
fun PeoplePanel(c: MeetingController, config: DemoConfig, onClose: () -> Unit) {
    val colors = Demo.colors
    val people = c.participants.values.sortedWith(compareBy<Participant>({ !it.handRaised }, { it.isContent }, { it.name.lowercase() }))
    val count = c.participants.values.count { !it.isContent }
    val hands = c.participants.values.count { it.handRaised }
    Column(Modifier.fillMaxSize()) {
        PanelHeader(Strings.people, Strings.closePanel(Strings.people), if (count > 0) "$count" + if (hands > 0) "  ✋ $hands" else "" else null, onClose)
        LazyColumn(Modifier.fillMaxSize().padding(6.dp)) {
            items(people, key = { it.attendeeId }) { p ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(p.attendeeId, p.name, 30.dp, p.speaking)
                    Spacer(Modifier.size(10.dp))
                    Text(
                        p.name + when {
                            p.isContent -> Strings.contentSuffix
                            p.isSelf -> Strings.youSuffix
                            else -> ""
                        },
                        Modifier.weight(1f), color = colors.text, fontSize = 14.sp, maxLines = 1
                    )
                    if (p.handRaised) Icon(Icons.Filled.PanTool, Strings.handRaisedLabel, Modifier.size(16.dp), tint = colors.warning)
                    if (!p.isContent) {
                        Spacer(Modifier.size(8.dp))
                        if (p.signal == 0) {
                            Icon(Icons.Filled.WifiOff, Strings.connectionLost, Modifier.size(16.dp), tint = colors.danger)
                        } else {
                            if (p.signal < 100) {
                                Icon(Icons.Filled.NetworkWifi1Bar, Strings.weakConnectionShort, Modifier.size(16.dp), tint = colors.warning)
                                Spacer(Modifier.size(6.dp))
                            }
                            if (p.muted) {
                                Icon(Icons.Filled.MicOff, Strings.muted, Modifier.size(16.dp), tint = colors.danger)
                            } else {
                                MicLevelIcon(p.level, if (p.speaking) Strings.speaking else Strings.microphoneOn, 16.dp, if (p.speaking) colors.success else colors.textMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChatPanel(c: MeetingController, onClose: () -> Unit) {
    val colors = Demo.colors
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val canSend = !c.isReplica || c.promoted
    LaunchedEffect(c.chat.size) {
        if (c.chat.isNotEmpty()) listState.animateScrollToItem(c.chat.size - 1)
        c.markChatRead()
    }
    val time = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    Column(Modifier.fillMaxSize()) {
        PanelHeader(Strings.chat, Strings.closePanel(Strings.chat), onClose = onClose)
        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp), state = listState, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (c.chat.isEmpty()) {
                item { Text(Strings.chatEmpty, color = colors.textMuted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 16.dp)) }
            }
            items(c.chat.size) { index ->
                val message = c.chat[index]
                val previous = c.chat.getOrNull(index - 1)
                val groupStart = previous == null || previous.senderAttendeeId != message.senderAttendeeId
                Column(Modifier.fillMaxWidth(), horizontalAlignment = if (message.isSelf) Alignment.End else Alignment.Start) {
                    if (groupStart) {
                        Text("${message.senderName} ${time.format(Date(message.timestampMs))}", color = colors.textMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
                    }
                    Box(
                        Modifier
                            .widthIn(max = 280.dp)
                            .background(
                                if (message.isSelf) colors.accentStrong else colors.surfaceHover,
                                if (message.isSelf) RoundedCornerShape(12.dp, 12.dp, 4.dp, 12.dp) else RoundedCornerShape(12.dp, 12.dp, 12.dp, 4.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) { Text(message.text, color = if (message.isSelf) Color.White else colors.text, fontSize = 14.sp) }
                }
            }
        }
        HorizontalDivider(color = colors.border)
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            DemoTextField(
                draft, { draft = it }, Modifier.weight(1f).heightIn(max = 120.dp),
                placeholder = if (canSend) Strings.messageEveryone else Strings.replicaCannotSend, tag = "editChat",
                imeAction = ImeAction.Send, onDone = { c.sendChat(draft); draft = "" }, singleLine = false, enabled = canSend
            )
            IconButton(onClick = { c.sendChat(draft); draft = "" }, enabled = canSend && draft.isNotBlank()) {
                Icon(Icons.Filled.Send, Strings.send, tint = colors.accent)
            }
        }
    }
}

@Composable
fun TranscriptPanel(c: MeetingController, onClose: () -> Unit) {
    val colors = Demo.colors
    val listState = rememberLazyListState()
    val count = c.transcriptStatus.size + c.transcript.size
    LaunchedEffect(count) { if (count > 0) listState.animateScrollToItem(count - 1) }
    Column(Modifier.fillMaxSize()) {
        PanelHeader(Strings.transcript, Strings.closePanel(Strings.transcript), onClose = onClose)
        LazyColumn(Modifier.fillMaxSize().padding(12.dp), state = listState, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(c.transcriptStatus.size) { Text(c.transcriptStatus[it], color = colors.textMuted, fontSize = 11.sp) }
            items(c.transcript.size) { index ->
                val line = c.transcript[index]
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = colors.textMuted)) { append("${line.name}: ") }
                        append(line.text)
                    },
                    color = if (line.partial) colors.textMuted else colors.text, fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
fun MetricsPanel(c: MeetingController, onClose: () -> Unit) {
    val colors = Demo.colors
    Column(Modifier.fillMaxSize()) {
        PanelHeader(Strings.mediaMetrics, Strings.closePanel(Strings.mediaMetrics), onClose = onClose)
        LazyColumn(Modifier.fillMaxSize().padding(12.dp)) {
            items(c.metrics.entries.sortedBy { it.key }, key = { it.key }) { (name, value) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text(name, Modifier.weight(1f), color = colors.textMuted, fontSize = 12.sp)
                    Text(value, color = colors.text, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}

@Composable
fun MeetingDetails(c: MeetingController, config: DemoConfig, onCopy: () -> Unit) {
    val colors = Demo.colors
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(Strings.meetingDetails, color = colors.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        DetailRow(Strings.title, c.title)
        DetailRow(Strings.mediaRegion, regionName(c.joinInfo.mediaRegion) + if (regionName(c.joinInfo.mediaRegion) != c.joinInfo.mediaRegion) " (${c.joinInfo.mediaRegion})" else "")
        if (config.bool("developerMode")) {
            DetailRow(Strings.meetingId, c.joinInfo.configuration.meetingId, mono = true)
            DetailRow(Strings.yourAttendeeId, c.selfAttendeeId, mono = true)
        }
        DetailRow(Strings.joinLink, config.shareUrl(), mono = true)
        DemoButton(Strings.copyJoinLink, onCopy, kind = ButtonKind.Primary)
        Spacer(Modifier.size(12.dp))
    }
}

@Composable
private fun DetailRow(label: String, value: String, mono: Boolean = false) {
    Column {
        Text(label, color = Demo.colors.textMuted, fontSize = 12.sp)
        Text(value, color = Demo.colors.text, fontSize = 14.sp, fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default)
    }
}

@Composable
fun CaptionsBar(c: MeetingController, config: DemoConfig, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = Demo.colors
    val lines = c.transcript.takeLast(3)
    if (lines.isEmpty()) return
    val size = when (config.string("captionsSize")) {
        "small" -> 13.sp
        "large" -> 20.sp
        else -> 15.sp
    }
    Column(
        modifier.widthIn(max = 900.dp).background(colors.mediaScrimStrong, RoundedCornerShape(10.dp)).padding(horizontal = 14.dp, vertical = 8.dp)
            .then(Modifier),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        lines.forEach { line ->
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = SpeakerColors[hueOf(line.attendeeId) % 8])) { append("${line.name}: ") }
                    append(line.text)
                },
                color = Color.White, fontSize = size, lineHeight = size * 1.4f,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** The microphone icon with a capsule that fills from the bottom with the level, as in the JS demo's micLevel icon. */
@Composable
fun MicLevelIcon(level: Float, label: String, size: androidx.compose.ui.unit.Dp, tint: Color) {
    val success = Demo.colors.success
    Box(Modifier.size(size)) {
        androidx.compose.foundation.Canvas(Modifier.size(size)) {
            val unit = this.size.width / 24f
            val top = 3f * unit + 11f * unit * (1f - level.coerceIn(0f, 1f))
            drawRoundRect(
                success,
                topLeft = androidx.compose.ui.geometry.Offset(9f * unit, top),
                size = androidx.compose.ui.geometry.Size(6f * unit, 14f * unit - top),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f * unit)
            )
        }
        Icon(Icons.Filled.MicNone, label, Modifier.size(size), tint = tint)
    }
}
