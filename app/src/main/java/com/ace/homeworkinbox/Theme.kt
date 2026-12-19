package com.ace.homeworkinbox

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object HWColors {
    val Bg = Color(0xFF080A10)
    val Surface = Color(0xFF10141F)
    val Card = Color(0xFF151A28)
    val Border = Color(0xFF242B3D)
    val Text = Color(0xFFEEF1F8)
    val Muted = Color(0xFF8C96AD)
    val Red = Color(0xFFFF5B6E)
    val Green = Color(0xFF3DDC97)
    val Amber = Color(0xFFFFB454)
    val Chip = Color(0xFF1B2234)
}

val ACCENT_CHOICES: List<Long> = listOf(
    0xFF7C8CFF, 0xFF4FC3F7, 0xFF3DDC97, 0xFFFFB454, 0xFFFF6B9A, 0xFFB388FF
)

@Composable
fun HomeworkTheme(accent: Color, content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = accent,
        onPrimary = Color(0xFF0A0C12),
        secondary = accent,
        background = HWColors.Bg,
        onBackground = HWColors.Text,
        surface = HWColors.Surface,
        onSurface = HWColors.Text,
        surfaceVariant = HWColors.Card,
        onSurfaceVariant = HWColors.Muted,
        outline = HWColors.Border,
        error = HWColors.Red
    )
    MaterialTheme(colorScheme = scheme, typography = Typography(), content = content)
}

const val APP_VERSION = "1.3"
