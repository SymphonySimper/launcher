package com.symphonysimper.launcher.ui.theme

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import com.symphonysimper.launcher.LauncherApp

val ColorScheme.isDark: Boolean
    get() = surface.luminance() < 0.5f

val ColorScheme.pageBackground: Color
    get() = if (isDark) surface else surfaceContainer

val ColorScheme.pageBand: Color
    get() = if (isDark) surfaceContainer else surfaceContainerHighest

// Material's title and label styles use weight 500, which the system font on
// some phones (Motorola's, for one) draws close to bold. Keep everything regular.
private val RegularType = Typography().run {
    copy(
        titleLarge = titleLarge.copy(fontWeight = FontWeight.Normal),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.Normal),
        titleSmall = titleSmall.copy(fontWeight = FontWeight.Normal),
        labelLarge = labelLarge.copy(fontWeight = FontWeight.Normal),
        labelMedium = labelMedium.copy(fontWeight = FontWeight.Normal),
        labelSmall = labelSmall.copy(fontWeight = FontWeight.Normal),
    )
}

@Immutable
class Tones(val neutral10: Color, val neutral20: Color, val neutral90: Color, val neutralVariant30: Color, val primary90: Color)

val LocalTones = staticCompositionLocalOf<Tones> { error("Tones are set by LauncherTheme") }

fun tones(context: Context, seed: Int?): Tones = seed?.let(::seedTones) ?: systemTones(context)

private fun systemTones(context: Context) = Tones(
    neutral10 = Color(context.getColor(android.R.color.system_neutral1_900)),
    neutral20 = Color(context.getColor(android.R.color.system_neutral1_800)),
    neutral90 = Color(context.getColor(android.R.color.system_neutral1_100)),
    neutralVariant30 = Color(context.getColor(android.R.color.system_neutral2_700)),
    primary90 = Color(context.getColor(android.R.color.system_accent1_100)),
)

fun systemScheme(context: Context, dark: Boolean) = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)

private object NoHaptics : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}

@Composable
fun LauncherTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val seed = LauncherApp.instance.prefs.seedColor
    val scheme = if (seed == null) systemScheme(context, dark) else remember(seed, dark) { seedScheme(seed, dark) }
    val tones = if (seed == null) systemTones(context) else remember(seed) { seedTones(seed) }
    val haptics = if (LauncherApp.instance.prefs.haptics) LocalHapticFeedback.current else NoHaptics
    CompositionLocalProvider(LocalTones provides tones, LocalHapticFeedback provides haptics) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            motionScheme = MotionScheme.expressive(),
            typography = RegularType,
            content = content,
        )
    }
}

@Composable
fun Scaled(scale: Float, content: @Composable () -> Unit) {
    val system = LocalDensity.current
    val density = remember(system, scale) { Density(system.density * scale, system.fontScale) }
    CompositionLocalProvider(LocalDensity provides density, content = content)
}
