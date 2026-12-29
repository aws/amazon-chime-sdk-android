/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.ui.screens

import android.graphics.BitmapFactory
import android.os.Build
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.amazonaws.services.chime.sdkdemo.R
import com.amazonaws.services.chime.sdkdemo.app.DemoViewModel
import com.amazonaws.services.chime.sdkdemo.config.Applies
import com.amazonaws.services.chime.sdkdemo.config.Audience
import com.amazonaws.services.chime.sdkdemo.config.Group
import com.amazonaws.services.chime.sdkdemo.config.OPTIONS
import com.amazonaws.services.chime.sdkdemo.config.Option
import com.amazonaws.services.chime.sdkdemo.config.OptionType
import com.amazonaws.services.chime.sdkdemo.config.Strings
import com.amazonaws.services.chime.sdkdemo.devices.BackgroundImages
import com.amazonaws.services.chime.sdkdemo.session.JoinInfoOverride
import com.amazonaws.services.chime.sdkdemo.ui.components.ButtonKind
import com.amazonaws.services.chime.sdkdemo.ui.components.CameraPreview
import com.amazonaws.services.chime.sdkdemo.ui.components.ComposableBoxContent
import com.amazonaws.services.chime.sdkdemo.ui.components.DemoButton
import com.amazonaws.services.chime.sdkdemo.ui.components.DemoSwitch
import com.amazonaws.services.chime.sdkdemo.ui.components.DemoTextField
import com.amazonaws.services.chime.sdkdemo.ui.components.MenuEntry
import com.amazonaws.services.chime.sdkdemo.ui.components.MenuList
import com.amazonaws.services.chime.sdkdemo.ui.components.Segmented
import com.amazonaws.services.chime.sdkdemo.ui.components.ToastStack
import com.amazonaws.services.chime.sdkdemo.ui.components.exposeTestTags
import com.amazonaws.services.chime.sdkdemo.ui.theme.Demo
import com.amazonaws.services.chime.sdkdemo.ui.theme.Radius

private val BACKGROUND_COLORS = listOf(
    "#1d4ed8" to Strings.colorBlue, "#0f766e" to Strings.colorTeal, "#15803d" to Strings.colorGreen, "#7e22ce" to Strings.colorPurple,
    "#be123c" to Strings.colorRed, "#334155" to Strings.colorSlate, "#e7e5e4" to Strings.colorStone
)

private val BACKGROUND_KEYS = setOf("backgroundEffect", "backgroundBlurStrength", "backgroundColor")

@Composable
fun SettingsScreen(vm: DemoViewModel, inMeeting: Boolean, copy: (String) -> Unit) {
    val colors = Demo.colors
    val config = vm.config
    var tab by remember { mutableStateOf(vm.settingsTab ?: Group.General) }
    var filter by remember { mutableStateOf("") }
    val developer = config.bool("developerMode")
    fun visible(option: Option): Boolean =
        option.group != Group.Hidden &&
            (option.audience == Audience.User || developer) &&
            (option.showIf?.invoke(config) ?: true) &&
            !(inMeeting && option.applies == Applies.Create) &&
            (filter.isBlank() || "${option.label} ${option.help ?: ""} ${option.param}".contains(filter, ignoreCase = true))
    val groups = Group.values().filter { it != Group.Hidden && (it == Group.General || OPTIONS.any { o -> o.group == it && visible(o) } || it == Group.Video) }

    Dialog(onDismissRequest = { vm.settingsTab = null }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        FullScreenDialogWindow(colors.isDark)
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().exposeTestTags().background(colors.bgElevated).safeDrawingPadding()) {
                Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(Strings.settingsTitle, color = colors.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    IconButton(onClick = { vm.settingsTab = null }) { Icon(Icons.Filled.Close, Strings.close, tint = colors.textMuted) }
                }
                DemoTextField(filter, { filter = it }, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), placeholder = Strings.findSetting, autoCorrect = false)
                if (filter.isBlank()) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        groups.forEach { group ->
                            val selected = tab == group
                            Box(
                                Modifier.clip(Radius.s).background(if (selected) colors.surfaceActive else Color.Transparent).selectable(selected, role = Role.Tab) { tab = group }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            ) { Text(group.label, color = colors.text, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, fontSize = 14.sp) }
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(top = 8.dp), color = colors.border)
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp)) {
                    val shown = if (filter.isBlank()) OPTIONS.filter { it.group == tab && visible(it) } else OPTIONS.filter { visible(it) }
                    if (filter.isBlank() && tab == Group.Audio) AudioSection(vm, inMeeting)
                    if (filter.isBlank() && tab == Group.Video) VideoSection(vm, inMeeting)
                    var lastHeading: String? = null
                    shown.forEach { option ->
                        val heading = if (filter.isBlank()) option.section else listOfNotNull(option.group.label, option.section).joinToString(" · ")
                        if (heading != lastHeading && heading != null) SectionHeading(heading)
                        lastHeading = heading
                        OptionRow(vm, option, inMeeting)
                    }
                    if (filter.isNotBlank() && shown.isEmpty()) {
                        Text(Strings.noSettingsMatch(filter), color = colors.textMuted, modifier = Modifier.padding(vertical = 16.dp))
                    }
                    if (filter.isBlank() && tab == Group.General) {
                        Spacer(Modifier.size(12.dp))
                        DemoButton(Strings.copyJoinLinkWithOptions, { vm.copyJoinLink(copy) }, kind = ButtonKind.Ghost, small = true)
                    }
                }
                HorizontalDivider(color = colors.border)
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    // The row is the switch, so TalkBack reads the label and its state as one control.
                    Row(
                        Modifier.weight(1f).clip(Radius.s).toggleable(developer, role = Role.Switch) { config.set("developerMode", it) }.testTag("switchDeveloper"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DemoSwitch(developer, null)
                        Spacer(Modifier.size(8.dp))
                        Text(Strings.developerOptions, color = colors.textMuted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    }
                    DemoButton(Strings.reset, { vm.resetSettings() }, kind = ButtonKind.Ghost, small = true)
                    Spacer(Modifier.size(8.dp))
                    DemoButton(Strings.done, { vm.settingsTab = null }, kind = ButtonKind.Primary, small = true, tag = "buttonSettingsDone")
                }
            }
            // The dialog covers the activity's toasts, so Reset's Undo and the other Settings toasts show here.
            ToastStack(vm.toasts, Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(top = 8.dp))
        }
    }
}

// From API 35 the dialog content is measured to a screen height that includes the system bars, while the
// dialog window sits between them, so the window is made to cover the whole screen there.
@Composable
private fun FullScreenDialogWindow(dark: Boolean) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    SideEffect {
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        window.attributes = window.attributes.apply {
            fitInsetsTypes = 0
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
}

@Composable
private fun SectionHeading(text: String) {
    Text(text.uppercase(), color = Demo.colors.textMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp).semantics { heading() })
}

/** The device page's Microphone, input level and Speaker, when there is a meeting to take the devices from. */
@Composable
private fun AudioSection(vm: DemoViewModel, inMeeting: Boolean) {
    val controller = vm.controller ?: return
    SectionHeading(Strings.devicesSection)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DevicePickers(vm, controller, listOf(DeviceRow.Microphone, DeviceRow.Speaker), inMeeting, vm.hasMicPermission(), vm.openAppSettings, inlineLevel = true)
    }
}

@Composable
private fun VideoSection(vm: DemoViewModel, inMeeting: Boolean) {
    val colors = Demo.colors
    val config = vm.config
    val controller = vm.controller
    val camera = controller?.camera
    if (controller != null) {
        DisposableEffect(controller) {
            controller.setSettingsPreviewOpen(true)
            onDispose { controller.setSettingsPreviewOpen(false) }
        }
    }
    if (controller != null && !controller.videoDisabled) SectionHeading(Strings.camera)
    if (camera != null && camera.isOn) {
        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp).clip(Radius.m).background(colors.tileBg).size(width = 260.dp, height = 195.dp)) {
            CameraPreview(camera, vm.eglCoreFactory, camera.isFrontFacing && config.bool("mirrorSelfView"), Modifier.fillMaxSize())
        }
    }
    if (controller != null && !controller.videoDisabled) {
        val rows = if (config.bool("developerMode")) listOf(DeviceRow.Camera, DeviceRow.Resolution) else listOf(DeviceRow.Camera)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            DevicePickers(vm, controller, rows, inMeeting, vm.hasMicPermission(), vm.openAppSettings)
        }
    }
    Text(Strings.backgroundColors.uppercase(), color = colors.textMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp).semantics { heading() })
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BACKGROUND_COLORS.forEach { (hex, name) ->
            val selected = config.string("backgroundEffect") == "color" && config.string("backgroundColor") == hex
            val swatch = Color(android.graphics.Color.parseColor(hex))
            Swatch(name, selected, {
                config.set("backgroundColor", hex)
                config.set("backgroundEffect", "color")
                vm.applyBackground()
            }) {
                Box(Modifier.fillMaxSize().background(swatch))
                if (selected) Icon(Icons.Filled.Check, null, Modifier.size(16.dp), tint = if (swatch.luminance() > 0.5f) Color.Black else Color.White)
            }
        }
    }
    Text(Strings.backgroundImages.uppercase(), color = colors.textMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp).semantics { heading() })
    val imageEffect = config.string("backgroundEffect") == "image"
    val chosenImage = config.string("backgroundImage")
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val beachSelected = imageEffect && chosenImage.isEmpty()
        Swatch(Strings.beachImage, beachSelected, { vm.selectBackgroundImage("") }) {
            Image(beachThumbnail(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            if (beachSelected) Icon(Icons.Filled.Check, null, Modifier.size(16.dp), tint = Color.White)
        }
        vm.backgroundImages.ids.forEachIndexed { index, id ->
            val selected = imageEffect && chosenImage == id
            Box {
                Swatch(Strings.yourImage(index + 1), selected, { vm.selectBackgroundImage(id) }) {
                    uploadedThumbnail(vm.backgroundImages, id)?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                    if (selected) Icon(Icons.Filled.Check, null, Modifier.size(16.dp), tint = Color.White)
                }
                Box(
                    Modifier.align(Alignment.TopEnd).size(24.dp).clip(CircleShape).background(colors.bgElevated).border(1.dp, colors.border, CircleShape)
                        .clickable(role = Role.Button) { vm.deleteBackgroundImage(id) }.semantics { contentDescription = Strings.deleteYourImage(index + 1) },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Filled.Close, null, Modifier.size(14.dp), tint = colors.text) }
            }
        }
        Box(
            Modifier.size(56.dp, 48.dp).clip(Radius.s).clickable(role = Role.Button) { vm.pickBackgroundImage() }.semantics { contentDescription = Strings.uploadImage },
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.size(56.dp, 35.dp).clip(Radius.s).border(1.dp, colors.border, Radius.s), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.AddPhotoAlternate, null, Modifier.size(20.dp), tint = colors.textMuted)
            }
        }
    }
}

/** A 56 x 35 background choice inside a 48 dp tall touch target. */
@Composable
private fun Swatch(name: String, selected: Boolean, onClick: () -> Unit, content: ComposableBoxContent) {
    val colors = Demo.colors
    Box(
        Modifier.size(56.dp, 48.dp).clip(Radius.s).selectable(selected, role = Role.RadioButton, onClick = onClick).semantics { contentDescription = name },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.size(56.dp, 35.dp).clip(Radius.s)
                .then(if (selected) Modifier.border(2.dp, colors.accent, Radius.s) else Modifier.border(1.dp, colors.border, Radius.s)),
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OptionRow(vm: DemoViewModel, option: Option, inMeeting: Boolean) {
    val colors = Demo.colors
    val config = vm.config
    var choosing by remember { mutableStateOf(false) }
    fun set(value: Any?) {
        config.set(option.key, value)
        if (option.key in BACKGROUND_KEYS) vm.applyBackground()
        if (option.key == "noiseSuppression") vm.controller?.setNoiseSuppression(value == true)
    }
    val type = option.type
    val stacked = type is OptionType.Text || type is OptionType.Number || (type is OptionType.Select && type.segmented)
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        val toggle = if (type == OptionType.Bool) Modifier.toggleable(config.bool(option.key), role = Role.Switch) { set(it) } else Modifier
        Row(toggle, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(option.label, color = colors.text, fontSize = 14.sp)
                option.help?.let { Text(it, color = colors.textMuted, fontSize = 11.sp) }
                if (inMeeting && option.applies == Applies.Join) Text(Strings.appliesNextJoin, color = colors.textMuted, fontSize = 11.sp)
            }
            if (!stacked) {
                Spacer(Modifier.size(12.dp))
                when (type) {
                    OptionType.Bool -> DemoSwitch(config.bool(option.key), null)
                    is OptionType.Select -> Box(Modifier.widthIn(max = 200.dp)) {
                        SelectButton(type.choices.firstOrNull { it.first == config.string(option.key) }?.second ?: config.string(option.key)) { choosing = true }
                    }
                    else -> Unit
                }
            }
        }
        if (stacked) {
            Spacer(Modifier.size(6.dp))
            when (type) {
                is OptionType.Select -> Segmented(type.choices, config.string(option.key), { set(it) })
                is OptionType.Text -> if (type.multiline) {
                    DemoTextField(
                        config.string(option.key), { set(it) }, placeholder = type.placeholder, tag = "setting-${option.key}", imeAction = ImeAction.Default,
                        singleLine = false, autoCorrect = false, lines = 7, monospace = true
                    )
                    if (option.key == "joinInfoOverride") JoinInfoOverrideStatus(config.string(option.key))
                } else {
                    DemoTextField(config.string(option.key), { set(it) }, placeholder = type.placeholder, autoCorrect = false)
                }
                is OptionType.Number -> DemoTextField(
                    config.int(option.key)?.toString() ?: "", { raw -> set(raw.toIntOrNull()?.coerceIn(type.min, type.max)) },
                    placeholder = type.placeholder, keyboardType = KeyboardType.Number
                )
                else -> Unit
            }
        }
    }
    HorizontalDivider(color = colors.border)
    if (choosing && type is OptionType.Select) {
        ModalBottomSheet(onDismissRequest = { choosing = false }, containerColor = colors.bgElevated) {
            MenuList(listOf(MenuEntry.header(option.label)) + type.choices.map { (value, label) -> MenuEntry(label, checked = value == config.string(option.key), choice = true) { set(value) } }, onDismiss = { choosing = false })
        }
    }
}

/** Which meeting Continue joins with the override, or why the text cannot be used. */
@Composable
private fun JoinInfoOverrideStatus(text: String) {
    val result = remember(text) { JoinInfoOverride.parse(text) } ?: return
    val colors = Demo.colors
    val info = result.getOrNull()
    Text(
        if (info != null) Strings.joinInfoOverrideReady(JoinInfoOverride.title(info), JoinInfoOverride.name(info)) else result.exceptionOrNull()?.message ?: "",
        color = if (info != null) colors.textMuted else colors.danger, fontSize = 12.sp,
        modifier = Modifier.padding(top = 6.dp).testTag("settingJoinInfoOverrideStatus")
    )
}

@Composable
private fun uploadedThumbnail(images: BackgroundImages, id: String): ImageBitmap? =
    produceState<ImageBitmap?>(null, id) { value = images.thumbnail(id)?.asImageBitmap() }.value

/** The beach photo decoded at an eighth of its size, which is plenty for a 56 dp swatch. */
@Composable
private fun beachThumbnail(): ImageBitmap {
    val context = LocalContext.current
    return remember {
        BitmapFactory.decodeResource(context.resources, R.drawable.beach, BitmapFactory.Options().apply { inSampleSize = 8 }).asImageBitmap()
    }
}
