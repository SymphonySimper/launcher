package com.symphonysimper.launcher.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val ColorScheme.accent: Color get() = primary
val ColorScheme.onAccent: Color get() = onPrimary

val ColorScheme.highlight: Color get() = secondaryContainer
val ColorScheme.onHighlight: Color get() = onSecondaryContainer

// The stock surfaceBright glares at night, so dark mode steps one tone down.
val ColorScheme.raised: Color get() = if (isDark) surfaceContainerHigh else surfaceBright

// A highlighted row is the highlight color too, so the plate steps to raised to stay visible.
@Composable
fun plateColors(highlight: Boolean = false): Pair<Color, Color> = MaterialTheme.colorScheme.run {
    (if (highlight) raised else this.highlight) to onHighlight
}
