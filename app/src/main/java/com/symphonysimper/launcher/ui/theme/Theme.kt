package com.symphonysimper.launcher.ui.theme

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

val ColorScheme.isDark: Boolean
    get() = surface.luminance() < 0.5f

val ColorScheme.pageBackground: Color
    get() = if (isDark) surface else surfaceContainer

@Immutable
class Tones(val neutral10: Color, val neutral20: Color, val neutral90: Color, val neutralVariant30: Color, val primary90: Color, val secondary90: Color)

val LocalTones = staticCompositionLocalOf<Tones> { error("Tones are set by LauncherTheme") }

private fun systemTones(context: Context) = Tones(
    neutral10 = Color(context.getColor(android.R.color.system_neutral1_900)),
    neutral20 = Color(context.getColor(android.R.color.system_neutral1_800)),
    neutral90 = Color(context.getColor(android.R.color.system_neutral1_100)),
    neutralVariant30 = Color(context.getColor(android.R.color.system_neutral2_700)),
    primary90 = Color(context.getColor(android.R.color.system_accent1_100)),
    secondary90 = Color(context.getColor(android.R.color.system_accent2_100)),
)

@Composable
fun LauncherTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val scheme = if (dark) dynamicDarkColorScheme(context).run { copy(surfaceBright = surfaceContainerHigh) } else dynamicLightColorScheme(context)
    val tones = systemTones(context)
    CompositionLocalProvider(LocalTones provides tones) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            motionScheme = MotionScheme.expressive(),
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
