package com.symphonysimper.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.symphonysimper.launcher.ui.theme.Sizes

val BarPadding = 16.dp

val PageSide = 12.dp

val BarRise = Sizes.Control + BarPadding

val CutRise = Sizes.Control / 2

private val GapLow = 12.dp
private val ThumbLift = 40.dp

@Stable
private class Floor(private val bars: WindowInsets, private val ime: WindowInsets, private val lift: Dp) : WindowInsets {
    var frozen by mutableStateOf(false)
    private var last = 0

    override fun getLeft(density: Density, layoutDirection: LayoutDirection) = 0

    override fun getTop(density: Density) = 0

    override fun getRight(density: Density, layoutDirection: LayoutDirection) = 0

    override fun getBottom(density: Density): Int {
        if (frozen) return last
        val aboveKeyboard = ime.getBottom(density) + with(density) { GapLow.roundToPx() }
        val aboveBar = bars.getBottom(density) + with(density) { lift.roundToPx() }
        return maxOf(aboveKeyboard, aboveBar).also { last = it }
    }
}

@Stable
private class Blend(private val from: WindowInsets, private val to: WindowInsets, private val amount: State<Float>) : WindowInsets {
    override fun getLeft(density: Density, layoutDirection: LayoutDirection) = 0

    override fun getTop(density: Density) = 0

    override fun getRight(density: Density, layoutDirection: LayoutDirection) = 0

    override fun getBottom(density: Density) = lerp(from.getBottom(density), to.getBottom(density), amount.value)
}

@Immutable
private class BottomEdge(val floor: WindowInsets, val barTop: WindowInsets, val barCut: WindowInsets, val bare: WindowInsets)

private val LocalBottomEdge = staticCompositionLocalOf<BottomEdge> { error("The bottom edge is set by LauncherTheme") }

@Composable
fun ProvideBottomEdge(content: @Composable () -> Unit) {
    val bars = WindowInsets.navigationBars
    val ime = WindowInsets.ime
    // Gesture navigation has no tappable inset. Only the button bar has one.
    val lift = if (rememberHasBottom(WindowInsets.tappableElement).value) GapLow else ThumbLift
    val floor = remember(bars, ime, lift) { Floor(bars, ime, lift) }
    LifecycleResumeEffect(floor) {
        floor.frozen = false
        onPauseOrDispose { floor.frozen = true }
    }
    val edge = remember(floor, bars, ime) {
        BottomEdge(floor, floor.add(WindowInsets(bottom = BarRise)), floor.add(WindowInsets(bottom = CutRise)), bars.union(ime))
    }
    CompositionLocalProvider(LocalBottomEdge provides edge, content = content)
}

@Composable
fun bottomFloor(): WindowInsets = LocalBottomEdge.current.floor

@Composable
fun barTop(): WindowInsets = LocalBottomEdge.current.barTop

@Composable
fun barCut(): WindowInsets = LocalBottomEdge.current.barCut

@Composable
fun pageCut(barShown: State<Float>): WindowInsets {
    val edge = LocalBottomEdge.current
    return remember(edge, barShown) { Blend(edge.bare, edge.barCut, barShown) }
}

@Composable
fun rememberKeyboardOpen(): State<Boolean> = rememberHasBottom(WindowInsets.ime)

@Composable
private fun rememberHasBottom(insets: WindowInsets): State<Boolean> {
    val density = LocalDensity.current
    return remember(insets, density) { derivedStateOf { insets.getBottom(density) > 0 } }
}

@Composable
fun BarBacking(color: Color, modifier: Modifier, content: @Composable () -> Unit) {
    Box(modifier.background(color)) {
        Spacer(Modifier.matchParentSize().pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } })
        content()
    }
}
