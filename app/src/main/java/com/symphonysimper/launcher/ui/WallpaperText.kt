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
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.Look
import com.symphonysimper.launcher.Tone
import com.symphonysimper.launcher.ui.theme.LocalTones

@Composable
fun toneColor(tone: Tone) = when (tone) {
    Tone.Dark -> LocalTones.current.neutral10
    Tone.Light -> LocalTones.current.neutral90
}

@Composable
fun WallpaperText(
    text: String,
    look: Look,
    style: TextStyle,
    modifier: Modifier = Modifier,
    onTextLayout: (TextLayoutResult) -> Unit = {},
) {
    val color = toneColor(look.tone)
    if (!look.shielded) return Text(text, modifier, color = color, style = style, onTextLayout = onTextLayout)
    val density = LocalDensity.current
    val shade = MaterialTheme.colorScheme.scrim
    Box(modifier) {
        // A text paint with no alpha still draws its shadow at the shadow color's own alpha.
        Text(text, color = Color.Transparent, style = style.copy(shadow = density.shadow(style, shade, AmbientShadow)))
        Text(text, color = color, style = style.copy(shadow = density.shadow(style, shade, KeyShadow)), onTextLayout = onTextLayout)
    }
}

private class TextShadow(val alpha: Float, val blurEm: Float, val minBlur: Dp, val dropEm: Float)

private fun Density.shadow(style: TextStyle, shade: Color, shadow: TextShadow): Shadow {
    val em = style.fontSize.toPx()
    return Shadow(
        shade.copy(alpha = shadow.alpha),
        Offset(0f, em * shadow.dropEm),
        (em * shadow.blurEm).coerceAtLeast(shadow.minBlur.toPx()),
    )
}

private val AmbientShadow = TextShadow(alpha = 0.35f, blurEm = 0.09f, minBlur = 3.dp, dropEm = 0f)
private val KeyShadow = TextShadow(alpha = 0.5f, blurEm = 0.025f, minBlur = 1.dp, dropEm = 0.012f)
