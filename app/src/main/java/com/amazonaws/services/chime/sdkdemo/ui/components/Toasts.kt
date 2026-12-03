/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.ui.components

import android.os.Handler
import android.os.Looper
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amazonaws.services.chime.sdkdemo.config.Strings
import com.amazonaws.services.chime.sdkdemo.ui.theme.Demo
import com.amazonaws.services.chime.sdkdemo.ui.theme.Radius

class ToastItem(val id: Long, val message: String, val actionLabel: String?, val action: (() -> Unit)?) {
    val visible = MutableTransitionState(false).apply { targetState = true }
}

/** Toasts stack at the top, newest at the bottom; each one dismisses itself after its duration unless it is 0. */
class ToastState {
    val items = mutableStateListOf<ToastItem>()
    private val handler = Handler(Looper.getMainLooper())
    private var nextId = 0L

    fun show(message: String, durationMs: Long = 8000, actionLabel: String? = null, action: (() -> Unit)? = null) {
        handler.post {
            val item = ToastItem(nextId++, message, actionLabel, action)
            items.add(item)
            if (durationMs > 0) handler.postDelayed({ dismiss(item) }, durationMs)
        }
    }

    /** Plays the exit animation, then drops the item. */
    fun dismiss(item: ToastItem) {
        if (!item.visible.targetState) return
        item.visible.targetState = false
        handler.postDelayed({ items.remove(item) }, EXIT_MS + 100L)
    }

    fun clearAll() {
        handler.post { items.clear() }
    }

    companion object {
        const val EXIT_MS = 200
    }
}

@Composable
fun ToastStack(state: ToastState, modifier: Modifier = Modifier) {
    Column(modifier.widthIn(max = 400.dp).fillMaxWidth().padding(horizontal = 8.dp)) {
        state.items.forEach { item ->
            key(item.id) { ToastRow(state, item) }
        }
    }
}

@Composable
private fun ColumnScope.ToastRow(state: ToastState, item: ToastItem) {
    val colors = Demo.colors
    AnimatedVisibility(
        item.visible,
        enter = fadeIn() + slideInVertically { -it / 4 },
        exit = fadeOut(tween(ToastState.EXIT_MS)) + shrinkVertically(tween(ToastState.EXIT_MS))
    ) {
        // The gap belongs to the toast, so it closes with it.
        Row(
            Modifier
                .padding(bottom = 8.dp)
                .fillMaxWidth()
                .shadow(8.dp, Radius.m)
                .background(colors.bgElevated, Radius.m)
                .border(1.dp, colors.border, Radius.m)
                .padding(start = 14.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(item.message, Modifier.weight(1f).padding(vertical = 6.dp).semantics { liveRegion = LiveRegionMode.Polite }, color = colors.text, fontSize = 14.sp)
            if (item.actionLabel != null) {
                DemoButton(item.actionLabel, small = true, kind = ButtonKind.Primary, onClick = {
                    state.dismiss(item)
                    item.action?.invoke()
                })
            }
            IconButton(onClick = { state.dismiss(item) }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Filled.Close, Strings.dismiss, Modifier.size(16.dp), tint = colors.textMuted)
            }
        }
    }
}
