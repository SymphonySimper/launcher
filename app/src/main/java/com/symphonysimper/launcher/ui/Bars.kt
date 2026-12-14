package com.symphonysimper.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.ui.theme.Sizes

val BarPadding = 16.dp

val BarSide = 16.dp

val BarRise = Sizes.Control + BarPadding

val CutRise = Sizes.Control / 2

@Composable
fun barTop(): Dp = bottomGap() + BarRise

@Composable
fun barCut(): Dp = bottomGap() + CutRise

@Composable
fun BarBacking(color: Color, modifier: Modifier, content: @Composable () -> Unit) {
    Box(modifier.background(color)) {
        Spacer(Modifier.matchParentSize().pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } })
        content()
    }
}
