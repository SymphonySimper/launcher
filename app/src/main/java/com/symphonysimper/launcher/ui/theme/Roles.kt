package com.symphonysimper.launcher.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val ColorScheme.accent: Color get() = primary
val ColorScheme.onAccent: Color get() = onPrimary

// A page's main button is a wide bar, so in dark it takes the calmer container tone.
val ColorScheme.mainAction: Color get() = if (isDark) primaryContainer else primary
val ColorScheme.onMainAction: Color get() = if (isDark) onPrimaryContainer else onPrimary

val ColorScheme.highlight: Color get() = if (isDark) secondaryContainer else secondaryFixedDim
val ColorScheme.onHighlight: Color get() = if (isDark) onSecondaryContainer else onSecondaryFixed

// The stock surfaceBright glares at night, so dark mode steps one tone down.
val ColorScheme.raised: Color get() = if (isDark) surfaceContainerHigh else surfaceBright

// A highlighted row is the highlight color too, so the plate steps to raised to stay visible.
@Composable
fun plateColors(highlight: Boolean = false): Pair<Color, Color> {
    val colors = MaterialTheme.colorScheme
    val tones = LocalTones.current
    val plate = if (colors.isDark) tones.neutral20 to tones.primary90 else tones.primary90 to tones.neutralVariant30
    return if (highlight) colors.raised to plate.second else plate
}
