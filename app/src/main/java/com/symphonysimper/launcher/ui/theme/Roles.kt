package com.symphonysimper.launcher.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val ColorScheme.pageBackground: Color get() = if (isDark) surfaceContainerLowest else surfaceContainer

val ColorScheme.accent: Color get() = primary
val ColorScheme.onAccent: Color get() = onPrimary

val ColorScheme.mainAction: Color get() = if (isDark) primaryContainer else primary
val ColorScheme.onMainAction: Color get() = if (isDark) onPrimaryContainer else onPrimary

val ColorScheme.highlight: Color get() = secondaryContainer
val ColorScheme.onHighlight: Color get() = onSecondaryContainer

val ColorScheme.raised: Color get() = if (isDark) surfaceContainer else surfaceBright

@Composable
fun plateColors(highlight: Boolean = false): Pair<Color, Color> {
    val colors = MaterialTheme.colorScheme
    val tones = LocalTones.current
    val plate = if (colors.isDark) tones.neutral20 to tones.primary90 else tones.secondary90 to tones.neutralVariant30
    return if (highlight) colors.raised to plate.second else plate
}
