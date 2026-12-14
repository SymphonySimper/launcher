package com.symphonysimper.launcher.ui.theme

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import com.symphonysimper.launcher.ui.ProvideBottomEdge

val ColorScheme.isDark: Boolean
    get() = surface.luminance() < 0.5f

val ColorScheme.pageBackground: Color
    get() = if (isDark) surfaceContainerLowest else surfaceContainer

@Immutable
class Tones(
    val neutral10: Color,
    val neutral20: Color,
    val neutral99: Color,
    val primary90: Color,
    val secondary90: Color,
    val neutralVariant30: Color,
)

val LocalTones = staticCompositionLocalOf<Tones> { error("Tones are set by LauncherTheme") }

private fun systemTones(context: Context) = Tones(
    neutral10 = Color(context.getColor(android.R.color.system_neutral1_900)),
    neutral99 = Color(context.getColor(android.R.color.system_neutral1_10)),
    neutral20 = Color(context.getColor(android.R.color.system_neutral1_800)),
    primary90 = Color(context.getColor(android.R.color.system_accent1_100)),
    secondary90 = Color(context.getColor(android.R.color.system_accent2_100)),
    neutralVariant30 = Color(context.getColor(android.R.color.system_neutral2_700)),
)

private val LauncherType = Typography().run {
    copy(bodyLarge = bodyLarge.copy(letterSpacing = 0.sp), bodyMedium = bodyMedium.copy(letterSpacing = 0.sp))
}

@Composable
fun LauncherTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val scheme = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    val tones = systemTones(context)
    CompositionLocalProvider(LocalTones provides tones) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            motionScheme = LauncherMotion,
            typography = LauncherType,
        ) {
            ProvideBottomEdge(content)
        }
    }
}

@Composable
fun Scaled(scale: Float, content: @Composable () -> Unit) {
    val system = LocalDensity.current
    val density = remember(system, scale) { Density(system.density * scale, system.fontScale) }
    CompositionLocalProvider(LocalDensity provides density, content = content)
}
