package com.symphonysimper.launcher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.Look
import com.symphonysimper.launcher.Tone
import com.symphonysimper.launcher.ui.theme.LocalTones

@Composable
private fun toneColor(tone: Tone) = when (tone) {
    Tone.Dark -> LocalTones.current.neutral10
    Tone.Light -> LocalTones.current.neutral99
}

@Composable
fun WallpaperText(
    text: String,
    look: Look,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    val color = toneColor(look.tone)
    val density = LocalDensity.current
    val dark = look.tone == Tone.Dark
    val shade = if (dark) LocalTones.current.neutral99 else MaterialTheme.colorScheme.scrim
    val shields = if (dark) DarkTextShields else LightTextShields
    Box(modifier) {
        // A text paint with no alpha still draws its shadow at the shadow color's own alpha.
        for (shield in shields.dropLast(1)) Text(text, color = Color.Transparent, style = style.copy(shadow = density.shadow(shade, shield)))
        Text(text, color = color, style = style.copy(shadow = density.shadow(shade, shields.last())))
    }
}

private class TextShadow(val alpha: Float, val blur: Dp)

private fun Density.shadow(shade: Color, shadow: TextShadow) =
    Shadow(shade.copy(alpha = shadow.alpha), Offset.Zero, shadow.blur.toPx())

private val LightTextShields = listOf(TextShadow(0.3f, 10.dp), TextShadow(0.5f, 2.dp), TextShadow(0.6f, 1.dp))
private val DarkTextShields = listOf(TextShadow(0.35f, 8.dp), TextShadow(0.6f, 2.dp), TextShadow(0.7f, 1.dp))
