/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amazonaws.services.chime.sdkdemo.session.hueOf
import com.amazonaws.services.chime.sdkdemo.session.initialsOf
import com.amazonaws.services.chime.sdkdemo.ui.theme.Demo
import com.amazonaws.services.chime.sdkdemo.ui.theme.Radius

/* ktlint-disable paren-spacing */
typealias ComposableContent = @Composable () -> Unit
typealias ComposableTinted = @Composable (Color) -> Unit
typealias ComposableBoxContent = @Composable BoxScope.() -> Unit
/* ktlint-enable paren-spacing */

/** A mutable holder for values a composable keeps across recompositions without making them state. */
class Ref<T>(var value: T)

enum class ButtonKind { Default, Primary, Ghost, Danger, GhostDanger }

enum class Haptic { ToggleOn, ToggleOff, Confirm, Reject, Threshold }

/** Platform haptic constants, since Compose's HapticFeedbackType here has only LongPress and TextHandleMove. */
@Composable
fun rememberHaptics(): (Haptic) -> Unit {
    val view = LocalView.current
    return remember(view) { { kind: Haptic -> view.performHapticFeedback(hapticConstant(kind)) } }
}

private fun hapticConstant(kind: Haptic): Int = when {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> when (kind) {
        Haptic.ToggleOn -> HapticFeedbackConstants.TOGGLE_ON
        Haptic.ToggleOff -> HapticFeedbackConstants.TOGGLE_OFF
        Haptic.Confirm -> HapticFeedbackConstants.CONFIRM
        Haptic.Reject -> HapticFeedbackConstants.REJECT
        Haptic.Threshold -> HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
    }
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> when (kind) {
        Haptic.Confirm -> HapticFeedbackConstants.CONFIRM
        Haptic.Reject -> HapticFeedbackConstants.REJECT
        Haptic.Threshold -> HapticFeedbackConstants.CLOCK_TICK
        else -> HapticFeedbackConstants.VIRTUAL_KEY
    }
    else -> when (kind) {
        Haptic.Reject -> HapticFeedbackConstants.LONG_PRESS
        Haptic.Threshold -> HapticFeedbackConstants.CLOCK_TICK
        else -> HapticFeedbackConstants.VIRTUAL_KEY
    }
}

/** Dialogs and sheets are separate windows, so each one exposes its test tags as resource IDs itself. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
fun Modifier.exposeTestTags(): Modifier = semantics { testTagsAsResourceId = true }

@Composable
fun DemoButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Default,
    enabled: Boolean = true,
    small: Boolean = false,
    large: Boolean = false,
    icon: ImageVector? = null,
    tag: String? = null
) {
    val colors = Demo.colors
    val (bg, fg) = when (kind) {
        ButtonKind.Primary -> colors.accentStrong to Color.White
        ButtonKind.Danger -> colors.dangerStrong to Color.White
        ButtonKind.Ghost -> Color.Transparent to colors.text
        ButtonKind.GhostDanger -> Color.Transparent to colors.danger
        ButtonKind.Default -> colors.surface to colors.text
    }
    val border = if (kind == ButtonKind.Ghost || kind == ButtonKind.GhostDanger) BorderStroke(1.dp, colors.border) else null
    val padding = when {
        small -> PaddingValues(horizontal = 10.dp, vertical = 5.dp)
        large -> PaddingValues(horizontal = 18.dp, vertical = 12.dp)
        else -> PaddingValues(horizontal = 14.dp, vertical = 9.dp)
    }
    Button(
        onClick = onClick,
        modifier = modifier.then(if (tag != null) Modifier.testTag(tag) else Modifier),
        enabled = enabled,
        shape = Radius.m,
        colors = ButtonDefaults.buttonColors(containerColor = bg, contentColor = fg, disabledContainerColor = bg.copy(alpha = bg.alpha * 0.5f), disabledContentColor = fg.copy(alpha = 0.5f)),
        border = border,
        contentPadding = padding
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(if (small) 14.dp else 18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, fontWeight = FontWeight.SemiBold, fontSize = if (small) 12.sp else if (large) 15.sp else 14.sp)
    }
}

@Composable
fun Card(modifier: Modifier = Modifier, content: ComposableContent) {
    val colors = Demo.colors
    Box(
        modifier
            .shadow(12.dp, Radius.l)
            .background(colors.bgElevated, Radius.l)
            .border(1.dp, colors.border, Radius.l)
            .padding(24.dp)
    ) { content() }
}

/** A visible label above a control that carries the same label for TalkBack, so it is not a stop of its own. */
@Composable
fun FieldLabel(text: String) {
    Text(text, color = Demo.colors.textMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 6.dp).clearAndSetSemantics {})
}

@Composable
fun DemoTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    tag: String? = null,
    label: String? = null,
    imeAction: ImeAction = ImeAction.Next,
    onDone: () -> Unit = {},
    singleLine: Boolean = true,
    enabled: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    autoCorrect: Boolean = true,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    lines: Int = 1,
    monospace: Boolean = false
) {
    val colors = Demo.colors
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .then(if (tag != null) Modifier.testTag(tag) else Modifier)
            .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier),
        placeholder = { Text(placeholder, color = colors.textMuted) },
        singleLine = singleLine,
        minLines = lines,
        maxLines = if (singleLine) 1 else lines,
        textStyle = if (monospace) LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp) else LocalTextStyle.current,
        enabled = enabled,
        shape = Radius.s,
        keyboardOptions = KeyboardOptions(capitalization = capitalization, autoCorrectEnabled = autoCorrect, keyboardType = keyboardType, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone() }, onGo = { onDone() }, onSend = { onDone() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = colors.surface,
            unfocusedContainerColor = colors.surface,
            disabledContainerColor = colors.surface,
            focusedBorderColor = colors.accent,
            unfocusedBorderColor = colors.border,
            focusedTextColor = colors.text,
            unfocusedTextColor = colors.text,
            cursorColor = colors.accent
        )
    )
}

@Composable
fun IndeterminateProgress(modifier: Modifier = Modifier) {
    LinearProgressIndicator(modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)), color = Demo.colors.accent, trackColor = Demo.colors.border)
}

@Composable
fun LevelBar(percent: Int, modifier: Modifier = Modifier) {
    val colors = Demo.colors
    Box(modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(colors.border)) {
        Box(Modifier.fillMaxWidth(percent.coerceIn(0, 100) / 100f).height(6.dp).background(colors.success))
    }
}

@Composable
fun DemoSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, enabled: Boolean = true, tag: String? = null) {
    val colors = Demo.colors
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        modifier = if (tag != null) Modifier.testTag(tag) else Modifier,
        colors = SwitchDefaults.colors(checkedTrackColor = colors.accent, uncheckedTrackColor = colors.controlOff, uncheckedThumbColor = Color.White, uncheckedBorderColor = Color.Transparent)
    )
}

@Composable
fun Segmented(choices: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier, role: Role = Role.RadioButton) {
    val colors = Demo.colors
    Row(modifier.border(1.dp, colors.border, Radius.m).background(colors.bg, Radius.m).padding(2.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        choices.forEach { (value, label) ->
            val on = value == selected
            Box(
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (on) colors.accentStrong else Color.Transparent)
                    .selectable(on, role = role) { onSelect(value) }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(label, fontSize = 13.sp, color = if (on) Color.White else colors.textMuted)
            }
        }
    }
}

@Composable
fun Avatar(attendeeId: String, name: String, size: Dp, speaking: Boolean = false, fontSize: Int = 12) {
    val colors = Demo.colors
    val hue = hueOf(attendeeId).toFloat()
    Box(
        Modifier
            .size(size)
            .then(if (speaking) Modifier.border(2.dp, colors.success, CircleShape) else Modifier)
            .padding(if (speaking) 3.dp else 0.dp)
            .clip(CircleShape)
            .background(Color.hsl(hue, 0.42f, 0.32f)),
        contentAlignment = Alignment.Center
    ) {
        Text(initialsOf(name), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = fontSize.sp)
    }
}

class MenuEntry(
    val label: String,
    val description: String? = null,
    val icon: ImageVector? = null,
    val checked: Boolean? = null,
    val enabled: Boolean = true,
    val header: Boolean = false,
    val separator: Boolean = false,
    val content: ComposableContent? = null,
    val keepOpen: Boolean = false,
    val destructive: Boolean = false,
    /** A checked entry that is one choice of several (a radio row) rather than an on/off toggle. */
    val choice: Boolean = false,
    /** A row that only informs; it cannot be tapped. */
    val info: Boolean = false,
    val onClick: () -> Unit = {}
) {
    companion object {
        fun header(text: String) = MenuEntry(text, header = true)
        fun info(label: String, description: String?, icon: ImageVector) = MenuEntry(label, description, icon, info = true)
        fun separator() = MenuEntry("", separator = true)
        fun custom(content: ComposableContent) = MenuEntry("", content = content)
    }
}

/** A menu shown in a bottom sheet. */
@Composable
fun MenuList(entries: List<MenuEntry>, onDismiss: () -> Unit) {
    val colors = Demo.colors
    Column(Modifier.fillMaxWidth().exposeTestTags().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 4.dp)) {
        entries.forEach { entry ->
            when {
                entry.separator -> HorizontalDivider(Modifier.padding(vertical = 6.dp, horizontal = 4.dp), color = colors.border)
                entry.header -> Text(
                    entry.label.uppercase(), color = colors.textMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp).semantics { heading() }
                )
                entry.content != null -> Box(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) { entry.content.invoke() }
                else -> Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(Radius.s)
                        .then(if (entry.info) Modifier.semantics(mergeDescendants = true) {} else Modifier.entryInteraction(entry, onDismiss))
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (entry.icon != null) {
                        Icon(entry.icon, null, Modifier.size(18.dp), tint = if (!entry.enabled) colors.textMuted.copy(alpha = 0.4f) else if (entry.destructive) colors.danger else colors.textMuted)
                        Spacer(Modifier.width(12.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(entry.label, color = if (!entry.enabled) colors.textMuted else if (entry.destructive) colors.danger else colors.text, fontSize = 15.sp)
                        entry.description?.let { Text(it, color = colors.textMuted, fontSize = 12.sp) }
                    }
                    if (entry.checked == true) Icon(Icons.Filled.Check, null, Modifier.size(18.dp), tint = colors.accent)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

private fun Modifier.entryInteraction(entry: MenuEntry, onDismiss: () -> Unit): Modifier {
    val click = {
        if (!entry.keepOpen) onDismiss()
        entry.onClick()
    }
    val checked = entry.checked
    return when {
        checked == null -> clickable(enabled = entry.enabled, onClick = click)
        entry.choice -> selectable(checked, enabled = entry.enabled, role = Role.RadioButton, onClick = click)
        else -> toggleable(checked, enabled = entry.enabled, role = Role.Checkbox) { click() }
    }
}
