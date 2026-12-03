/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.amazonaws.services.chime.sdkdemo.ui.components.ComposableContent

@Immutable
data class DemoColors(
    val bg: Color,
    val bgElevated: Color,
    val bgSunken: Color,
    val surface: Color,
    val surfaceHover: Color,
    val surfaceActive: Color,
    val border: Color,
    val controlOff: Color,
    val text: Color,
    val textMuted: Color,
    val tileBg: Color,
    val tileFg: Color,
    val accent: Color,
    val isDark: Boolean
) {
    val accentStrong = Color(0xFF2563EB)
    val danger = Color(0xFFE5484D)
    val dangerStrong = Color(0xFFD93A40)
    val success = Color(0xFF2FBF71)
    val warning = Color(0xFFF5A524)
    val mediaScrim = Color.Black.copy(alpha = 0.55f)
    val mediaScrimStrong = Color.Black.copy(alpha = 0.75f)
}

val DarkDemoColors = DemoColors(
    bg = Color(0xFF0F1115),
    bgElevated = Color(0xFF171A21),
    bgSunken = Color(0xFF0A0C10),
    surface = Color(0xFF1E222B),
    surfaceHover = Color(0xFF262B36),
    surfaceActive = Color(0xFF2F3542),
    border = Color(0xFF2B313D),
    controlOff = Color(0xFF646D80),
    text = Color(0xFFE8EAF0),
    textMuted = Color(0xFF9AA3B2),
    tileBg = Color(0xFF11141A),
    tileFg = Color(0xFFC7CCD6),
    accent = Color(0xFF4F8CFF),
    isDark = true
)

val LightDemoColors = DemoColors(
    bg = Color(0xFFF4F5F8),
    bgElevated = Color(0xFFFFFFFF),
    bgSunken = Color(0xFFE9EBF0),
    surface = Color(0xFFFFFFFF),
    surfaceHover = Color(0xFFEEF1F6),
    surfaceActive = Color(0xFFE2E7F0),
    border = Color(0xFFD9DEE8),
    controlOff = Color(0xFF848D9E),
    text = Color(0xFF171A21),
    textMuted = Color(0xFF5F6878),
    tileBg = Color(0xFF1E222B),
    tileFg = Color(0xFFC7CCD6),
    accent = Color(0xFF2563EB),
    isDark = false
)

val SpeakerColors = listOf(
    Color(0xFF7FB3FF), Color(0xFFFFB86B), Color(0xFF8EE6A3), Color(0xFFFF8FA3),
    Color(0xFFD7A6FF), Color(0xFF6FE3E0), Color(0xFFFFE27A), Color(0xFFF0A1FF)
)

object Radius {
    val s = RoundedCornerShape(6.dp)
    val m = RoundedCornerShape(10.dp)
    val l = RoundedCornerShape(16.dp)
}

object Space {
    val s1 = 4.dp
    val s2 = 8.dp
    val s3 = 12.dp
    val s4 = 16.dp
    val s5 = 24.dp
    val s6 = 32.dp
}

val LocalDemoColors = staticCompositionLocalOf { DarkDemoColors }

object Demo {
    val colors: DemoColors
        @Composable get() = LocalDemoColors.current
}

@Composable
fun DemoTheme(theme: String, content: ComposableContent) {
    val dark = when (theme) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val colors = if (dark) DarkDemoColors else LightDemoColors
    val scheme = if (dark) {
        darkColorScheme(
            primary = colors.accentStrong,
            onPrimary = Color.White,
            background = colors.bg,
            onBackground = colors.text,
            surface = colors.bgElevated,
            onSurface = colors.text,
            surfaceVariant = colors.surface,
            onSurfaceVariant = colors.textMuted,
            outline = colors.border,
            error = colors.danger
        )
    } else {
        lightColorScheme(
            primary = colors.accentStrong,
            onPrimary = Color.White,
            background = colors.bg,
            onBackground = colors.text,
            surface = colors.bgElevated,
            onSurface = colors.text,
            surfaceVariant = colors.surface,
            onSurfaceVariant = colors.textMuted,
            outline = colors.border,
            error = colors.danger
        )
    }
    CompositionLocalProvider(LocalDemoColors provides colors) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
