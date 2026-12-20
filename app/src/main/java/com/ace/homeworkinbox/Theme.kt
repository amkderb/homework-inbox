package com.ace.homeworkinbox

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

object HWColors {
    private val amoledState = mutableStateOf(false)

    val Bg: Color get() = if (amoledState.value) Color(0xFF000000) else Color(0xFF080A10)
    val Surface: Color get() = if (amoledState.value) Color(0xFF000000) else Color(0xFF10141F)
    val Card: Color get() = if (amoledState.value) Color(0xFF0B0B0E) else Color(0xFF151A28)
    val Border: Color get() = if (amoledState.value) Color(0xFF1F1F26) else Color(0xFF242B3D)
    val Chip: Color get() = if (amoledState.value) Color(0xFF15151B) else Color(0xFF1B2234)
    val Text = Color(0xFFEEF1F8)
    val Muted = Color(0xFF8C96AD)
    val Red = Color(0xFFFF5B6E)
    val Green = Color(0xFF3DDC97)
    val Amber = Color(0xFFFFB454)

    fun setAmoled(on: Boolean) {
        amoledState.value = on
    }

    fun isAmoled(): Boolean = amoledState.value
}

val ACCENT_CHOICES: List<Long> = listOf(
    0xFF7C8CFF, 0xFF4FC3F7, 0xFF3DDC97, 0xFFFFB454, 0xFFFF6B9A, 0xFFB388FF
)

@Composable
fun HomeworkTheme(accent: Color, fontScale: Float = 1f, content: @Composable () -> Unit) {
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
    val currentDensity = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(currentDensity.density, currentDensity.fontScale * fontScale)
    ) {
        MaterialTheme(colorScheme = scheme, typography = Typography(), content = content)
    }
}

const val APP_VERSION = "1.9"
