/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.ui.screens

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MicNone
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.NetworkWifi1Bar
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amazonaws.services.chime.sdk.meetings.audiovideo.metric.ObservableMetric
import com.amazonaws.services.chime.sdkdemo.config.DemoConfig
import com.amazonaws.services.chime.sdkdemo.config.Strings
import com.amazonaws.services.chime.sdkdemo.config.regionName
import com.amazonaws.services.chime.sdkdemo.session.ChatMarkup
import com.amazonaws.services.chime.sdkdemo.session.MeetingController
import com.amazonaws.services.chime.sdkdemo.session.Participant
import com.amazonaws.services.chime.sdkdemo.session.REACTION_EMOJI
import com.amazonaws.services.chime.sdkdemo.session.TranscriptLine
import com.amazonaws.services.chime.sdkdemo.session.hueOf
import com.amazonaws.services.chime.sdkdemo.ui.components.Avatar
import com.amazonaws.services.chime.sdkdemo.ui.components.ButtonKind
import com.amazonaws.services.chime.sdkdemo.ui.components.DemoButton
import com.amazonaws.services.chime.sdkdemo.ui.components.DemoTextField
import com.amazonaws.services.chime.sdkdemo.ui.components.Haptic
import com.amazonaws.services.chime.sdkdemo.ui.components.Ref
import com.amazonaws.services.chime.sdkdemo.ui.components.Segmented
import com.amazonaws.services.chime.sdkdemo.ui.components.rememberHaptics
import com.amazonaws.services.chime.sdkdemo.ui.theme.Demo
import com.amazonaws.services.chime.sdkdemo.ui.theme.Radius
import com.amazonaws.services.chime.sdkdemo.ui.theme.SpeakerColors
import java.util.Date
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlinx.coroutines.launch

enum class Panel { People, Chat, Transcript, Metrics }

@Composable
fun PanelHeader(title: String, closeLabel: String, badge: String? = null, badgeDescription: String? = null, onClose: () -> Unit) {
    val colors = Demo.colors
    Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.semantics { heading() }, color = colors.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        if (badge != null) {
            Spacer(Modifier.size(8.dp))
            Box(
                Modifier.background(colors.surfaceActive, RoundedCornerShape(9.dp)).padding(horizontal = 6.dp)
                    .then(if (badgeDescription != null) Modifier.clearAndSetSemantics { contentDescription = badgeDescription } else Modifier)
            ) { Text(badge, color = colors.text, fontSize = 11.sp) }
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onClose) { Icon(Icons.Filled.Close, closeLabel, tint = colors.textMuted) }
    }
    HorizontalDivider(color = colors.border)
}

@Composable
fun PeoplePanel(c: MeetingController, onClose: () -> Unit) {
    val colors = Demo.colors
    val people = c.participants.values.sortedWith(compareBy<Participant>({ !it.handRaised }, { it.isContent }, { it.name.lowercase() }))
    val count = c.participants.values.count { !it.isContent }
    val hands = c.participants.values.count { it.handRaised }
    Column(Modifier.fillMaxSize()) {
        PanelHeader(
            Strings.people, Strings.closePanel(Strings.people), if (count > 0) Strings.peopleBadge(count, hands) else null,
            badgeDescription = Strings.peopleCount(count, hands), onClose = onClose
        )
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
    val haptic = rememberHaptics()
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val canSend = !c.isReplica || c.promoted
    var newMessages by remember { mutableStateOf(false) }
    val seen = remember { Ref(0) }
    LaunchedEffect(c.chat.size) {
        val before = seen.value.coerceAtMost(c.chat.size)
        seen.value = c.chat.size
        c.markChatRead()
        if (c.chat.isEmpty()) return@LaunchedEffect
        // Follow new messages only from the bottom (within 24 dp of it), or when they are your own.
        val info = listState.layoutInfo
        val lastSeen = info.visibleItemsInfo.firstOrNull { it.index == before - 1 }
        val nearBottom = before == 0 || (lastSeen != null && lastSeen.offset + lastSeen.size <= info.viewportEndOffset + with(density) { 24.dp.roundToPx() })
        val fromOthers = c.chat.subList(before, c.chat.size).any { !it.isSelf }
        if (nearBottom || !fromOthers) {
            newMessages = false
            listState.animateScrollToItem(c.chat.size - 1)
        } else {
            newMessages = true
        }
    }
    LaunchedEffect(listState) { snapshotFlow { listState.canScrollForward }.collect { if (!it) newMessages = false } }
    val context = LocalContext.current
    val time = remember(context) { DateFormat.getTimeFormat(context) }
    Column(Modifier.fillMaxSize()) {
        PanelHeader(Strings.chat, Strings.closePanel(Strings.chat), onClose = onClose)
        if (c.chat.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(Strings.chatEmpty, color = colors.textMuted, fontSize = 13.sp, textAlign = TextAlign.Center)
            }
        } else {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp), state = listState, verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                            ) { ChatText(message.text, message.isSelf) }
                        }
                    }
                }
                if (newMessages) {
                    DemoButton(
                        Strings.newMessages,
                        {
                            newMessages = false
                            scope.launch { listState.animateScrollToItem(c.chat.size - 1) }
                        },
                        Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp), kind = ButtonKind.Primary, small = true, icon = Icons.Filled.KeyboardArrowDown, tag = "buttonNewMessages"
                    )
                }
            }
        }
        HorizontalDivider(color = colors.border)
        LazyRow(
            Modifier.fillMaxWidth().testTag("reactionBar").semantics { contentDescription = Strings.reactionsBar },
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(REACTION_EMOJI) { (emoji, name) ->
                Box(
                    Modifier.size(48.dp).clip(Radius.m).clickable(enabled = canSend, role = Role.Button) { haptic(Haptic.Confirm); c.react(emoji) }.semantics { contentDescription = name },
                    contentAlignment = Alignment.Center
                ) { Text(emoji, fontSize = 24.sp, modifier = Modifier.graphicsLayer { alpha = if (canSend) 1f else 0.4f }) }
            }
            item {
                val raised = c.handRaised
                Box(
                    Modifier.size(48.dp).clip(Radius.m).background(if (raised) colors.accent.copy(alpha = 0.18f) else Color.Transparent)
                        .toggleable(raised, enabled = canSend, role = Role.Switch) {
                            haptic(if (raised) Haptic.ToggleOff else Haptic.ToggleOn)
                            c.toggleHand()
                        }
                        .testTag("toggleHand").semantics { contentDescription = Strings.raiseHand },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.PanTool, null, Modifier.size(22.dp), tint = if (raised) colors.accent else colors.textMuted)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            DemoTextField(
                draft, { draft = it }, Modifier.weight(1f).heightIn(max = 120.dp),
                placeholder = if (canSend) Strings.messageEveryone else Strings.replicaCannotSend, tag = "editChat",
                imeAction = ImeAction.Send, onDone = { c.sendChat(draft); draft = "" }, singleLine = false, enabled = canSend,
                capitalization = KeyboardCapitalization.Sentences
            )
            IconButton(onClick = { c.sendChat(draft); draft = "" }, enabled = canSend && draft.isNotBlank()) {
                Icon(Icons.AutoMirrored.Filled.Send, Strings.send, tint = colors.accent)
            }
        }
    }
}

/** A chat message with its markup applied; links open in the browser. */
@Composable
private fun ChatText(text: String, isSelf: Boolean) {
    val colors = Demo.colors
    val uriHandler = LocalUriHandler.current
    val linkColor = if (isSelf) Color.White else colors.accent
    val annotated = remember(text, linkColor, uriHandler) {
        buildAnnotatedString {
            ChatMarkup.parse(text).forEach { span ->
                val style = SpanStyle(
                    fontWeight = if (span.bold) FontWeight.SemiBold else null,
                    fontStyle = if (span.italic) FontStyle.Italic else null,
                    fontFamily = if (span.code) FontFamily.Monospace else null,
                    fontSize = if (span.code) 13.sp else TextUnit.Unspecified
                )
                val link = span.link
                if (link == null) {
                    withStyle(style) { append(span.text) }
                } else {
                    val styles = TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))
                    withLink(LinkAnnotation.Url(link, styles) { runCatching { uriHandler.openUri(link) } }) { withStyle(style) { append(span.text) } }
                }
            }
        }
    }
    BasicText(annotated, style = LocalTextStyle.current.merge(TextStyle(color = if (isSelf) Color.White else colors.text, fontSize = 14.sp)))
}

@Composable
fun TranscriptPanel(c: MeetingController, onClose: () -> Unit) {
    val colors = Demo.colors
    val listState = rememberLazyListState()
    val count = c.transcriptStatus.size + c.transcript.size
    LaunchedEffect(count) { if (count > 0) listState.animateScrollToItem(count - 1) }
    Column(Modifier.fillMaxSize()) {
        PanelHeader(Strings.transcript, Strings.closePanel(Strings.transcript), onClose = onClose)
        if (count == 0) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(Strings.transcriptEmpty, color = colors.textMuted, fontSize = 13.sp, textAlign = TextAlign.Center)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(12.dp), state = listState, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(c.transcriptStatus.size) { Text(c.transcriptStatus[it], color = colors.textMuted, fontSize = 11.sp) }
                items(c.transcript.size) { index ->
                    val line = c.transcript[index]
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = colors.textMuted)) { append("${line.name}: ") }
                            appendTranscript(line, colors.successText)
                        },
                        color = if (line.partial) colors.textMuted else colors.text, fontSize = 13.sp
                    )
                }
            }
        }
    }
}

/** The line's text with its identified entities in [entityColor]. */
private fun AnnotatedString.Builder.appendTranscript(line: TranscriptLine, entityColor: Color) {
    val start = length
    append(line.text)
    line.entities.forEach { addStyle(SpanStyle(color = entityColor, fontWeight = FontWeight.SemiBold), start + it.first, start + it.last + 1) }
}

private class ChartSeries(val label: String, val metric: ObservableMetric, val scale: Double = 1.0)

private class ChartSpec(val title: String, val unit: String, val floor: Double, val series: List<ChartSeries>, val onlyWithData: Boolean = false)

private val METRIC_TABS: List<Pair<String, List<ChartSpec>>> = listOf(
    Strings.metricsNetwork to listOf(
        ChartSpec(Strings.chartBandwidth, Strings.unitKbps, 100.0, listOf(ChartSeries(Strings.seriesSend, ObservableMetric.videoAvailableSendBandwidth, 0.001), ChartSeries(Strings.seriesReceive, ObservableMetric.videoAvailableReceiveBandwidth, 0.001))),
        ChartSpec(Strings.chartRoundTrip, Strings.unitMs, 50.0, listOf(ChartSeries(Strings.seriesVideo, ObservableMetric.videoSendRttMs), ChartSeries(Strings.seriesAudio, ObservableMetric.audioRttMs)))
    ),
    Strings.metricsAudio to listOf(
        ChartSpec(Strings.chartPacketLoss, Strings.unitPercent, 2.0, listOf(ChartSeries(Strings.seriesSent, ObservableMetric.audioSendPacketLossPercent), ChartSeries(Strings.seriesReceived, ObservableMetric.audioReceivePacketLossPercent))),
        ChartSpec(Strings.chartJitter, Strings.unitMs, 20.0, listOf(ChartSeries(Strings.seriesSent, ObservableMetric.audioSendJitterMs), ChartSeries(Strings.seriesReceived, ObservableMetric.audioReceiveJitterMs)))
    ),
    Strings.metricsVideo to listOf(
        ChartSpec(Strings.chartBitrate, Strings.unitKbps, 100.0, listOf(ChartSeries(Strings.seriesSent, ObservableMetric.videoSendBitrate, 0.001), ChartSeries(Strings.seriesReceived, ObservableMetric.videoReceiveBitrate, 0.001))),
        ChartSpec(Strings.chartFrameRate, Strings.unitFps, 15.0, listOf(ChartSeries(Strings.seriesSent, ObservableMetric.videoSendFps)), onlyWithData = true),
        ChartSpec(Strings.chartPacketLoss, Strings.unitPercent, 2.0, listOf(ChartSeries(Strings.seriesSent, ObservableMetric.videoSendPacketLossPercent), ChartSeries(Strings.seriesReceived, ObservableMetric.videoReceivePacketLossPercent))),
        ChartSpec(Strings.chartContentBitrate, Strings.unitKbps, 100.0, listOf(ChartSeries(Strings.seriesSent, ObservableMetric.contentShareVideoSendBitrate, 0.001)), onlyWithData = true)
    )
)

/** Smallest of 1, 2, 5 x 10^n at or above `value` (and the chart's floor). */
private fun niceMax(value: Double, floor: Double): Double {
    val target = maxOf(value, floor)
    val magnitude = 10.0.pow(floor(log10(target)))
    for (step in listOf(1.0, 2.0, 5.0, 10.0)) if (step * magnitude >= target) return step * magnitude
    return 10 * magnitude
}

private fun chartNumber(value: Double): String =
    if (value >= 100) value.roundToLong().toString() else ((value * 10).roundToLong() / 10.0).toString().removeSuffix(".0")

@Composable
fun MetricsPanel(c: MeetingController, onClose: () -> Unit) {
    var tab by remember { mutableStateOf(METRIC_TABS.first().first) }
    Column(Modifier.fillMaxSize()) {
        PanelHeader(Strings.mediaMetrics, Strings.closePanel(Strings.mediaMetrics), onClose = onClose)
        Segmented(METRIC_TABS.map { it.first to it.first }, tab, { tab = it }, Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp), role = Role.Tab)
        val specs = METRIC_TABS.first { it.first == tab }.second
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp), contentPadding = PaddingValues(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(specs, key = { it.title + it.unit + it.series.first().metric.name }) { ChartCard(c, it) }
        }
    }
}

@Composable
private fun ChartCard(c: MeetingController, spec: ChartSpec) {
    val colors = Demo.colors
    c.metricsTick // read so the card redraws on every metrics callback
    val samples = spec.series.map { series -> (c.metricHistory[series.metric] ?: ArrayDeque()).map { v -> v?.times(series.scale) } }
    if (spec.onlyWithData && samples.all { list -> list.all { it == null } }) return
    val all = samples.flatten().filterNotNull()
    val max = niceMax(all.maxOrNull() ?: 0.0, spec.floor)
    val latest = samples.map { it.lastOrNull() }
    val seriesColors = listOf(colors.accent, colors.success, colors.warning)
    val spoken = spec.series.mapIndexed { i, s -> "${s.label} ${latest[i]?.let(::chartNumber) ?: "–"}" }.joinToString(", ")
    Column(
        Modifier.fillMaxWidth().testTag("chart-${spec.title}")
            .border(1.dp, colors.border, Radius.m).background(colors.bg, Radius.m)
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 12.dp)
            .semantics(mergeDescendants = true) { contentDescription = "${spec.title}, ${spec.unit}: $spoken" }
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${spec.title} (${spec.unit})", color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(Strings.chartMax(chartNumber(max)), color = colors.textMuted, fontSize = 12.sp, style = TextStyle(fontFeatureSettings = "tnum"))
        }
        Spacer(Modifier.height(4.dp))
        Canvas(Modifier.fillMaxWidth().height(64.dp)) {
            val mid = size.height / 2
            drawLine(colors.border, Offset(0f, mid), Offset(size.width, mid), strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())))
            val step = size.width / (MeetingController.METRIC_SAMPLES - 1)
            samples.forEachIndexed { index, values ->
                val path = Path()
                var drawing = false
                val offset = MeetingController.METRIC_SAMPLES - values.size
                values.forEachIndexed { i, v ->
                    if (v == null) {
                        drawing = false
                    } else {
                        val x = (offset + i) * step
                        val y = size.height - (minOf(v, max) / max).toFloat() * size.height
                        if (drawing) path.lineTo(x, y) else path.moveTo(x, y)
                        drawing = true
                    }
                }
                drawPath(path, seriesColors[index % seriesColors.size], style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            spec.series.forEachIndexed { index, series ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(width = 10.dp, height = 3.dp).background(seriesColors[index % seriesColors.size], RoundedCornerShape(2.dp)))
                    Spacer(Modifier.size(5.dp))
                    Text(series.label, color = colors.textMuted, fontSize = 12.sp)
                    Spacer(Modifier.size(5.dp))
                    Text(
                        latest[index]?.let(::chartNumber) ?: "–", color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        style = TextStyle(fontFeatureSettings = "tnum"), modifier = Modifier.testTag("${series.metric.name} value")
                    )
                }
            }
        }
    }
}

@Composable
fun MeetingDetails(c: MeetingController, config: DemoConfig, onCopy: () -> Unit, onShare: () -> Unit) {
    val colors = Demo.colors
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(Strings.meetingDetails, color = colors.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        DetailRow(Strings.title, c.title)
        val region = c.joinInfo.mediaRegion
        DetailRow(Strings.mediaRegion, regionName(region) + if (regionName(region) != region) " · $region" else "")
        if (config.bool("developerMode")) {
            DetailRow(Strings.meetingId, c.joinInfo.configuration.meetingId, mono = true)
            DetailRow(Strings.yourAttendeeId, c.selfAttendeeId, mono = true)
        }
        DetailRow(Strings.joinLink, config.shareUrl(), mono = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DemoButton(Strings.shareLink, onShare, kind = ButtonKind.Primary, icon = Icons.Filled.Share)
            DemoButton(Strings.copyJoinLink, onCopy, kind = ButtonKind.Ghost, icon = Icons.Filled.ContentCopy)
        }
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
        modifier.widthIn(max = 900.dp).clip(RoundedCornerShape(10.dp)).background(colors.mediaScrimStrong)
            .clickable(onClickLabel = Strings.openTranscript, onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        lines.forEach { line ->
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = SpeakerColors[hueOf(line.attendeeId) % 8])) { append("${line.name}: ") }
                    appendTranscript(line, colors.success)
                },
                color = Color.White, fontSize = size, lineHeight = size * 1.4f,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** The microphone icon with a capsule that fills from the bottom with the level. */
@Composable
fun MicLevelIcon(level: Float, label: String?, size: Dp, tint: Color) {
    val success = Demo.colors.success
    Box(Modifier.size(size)) {
        Canvas(Modifier.size(size)) {
            val unit = this.size.width / 24f
            val top = 3f * unit + 11f * unit * (1f - level.coerceIn(0f, 1f))
            drawRoundRect(
                success,
                topLeft = Offset(9f * unit, top),
                size = Size(6f * unit, 14f * unit - top),
                cornerRadius = CornerRadius(3f * unit)
            )
        }
        Icon(Icons.Filled.MicNone, label, Modifier.size(size), tint = tint)
    }
}
