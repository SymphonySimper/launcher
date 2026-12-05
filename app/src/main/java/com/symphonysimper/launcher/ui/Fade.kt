package com.symphonysimper.launcher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.ui.theme.Sizes
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

enum class VerticalEdge { Top, Bottom }

val EdgeFade = 24.dp
val BarFadeAbove = 16.dp
private val BarFade = BarFadeAbove + Sizes.Control / 2

fun Modifier.fadingEdges(state: ScrollableState, color: Color, start: VerticalEdge = VerticalEdge.Top): Modifier =
    this then FadingEdges(state, color, start)

fun Modifier.fadedBackground(color: Color, clear: VerticalEdge, length: Dp): Modifier = drawWithCache {
    val fade = length.toPx()
    val brush = when (clear) {
        VerticalEdge.Top -> fadeBrush(color, clearAt = 0f, solidAt = fade)
        VerticalEdge.Bottom -> fadeBrush(color, clearAt = size.height, solidAt = size.height - fade)
    }
    onDrawBehind { drawRect(brush) }
}

@Composable
fun BarBacking(color: Color, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.fadedBackground(color, VerticalEdge.Top, BarFade)) {
        Spacer(
            Modifier
                .matchParentSize()
                .padding(top = BarFade)
                .pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } },
        )
        content()
    }
}

private fun fadeBrush(color: Color, clearAt: Float, solidAt: Float) =
    Brush.verticalGradient(listOf(color.copy(alpha = 0f), color), startY = clearAt, endY = solidAt)

private data class FadingEdges(val state: ScrollableState, val color: Color, val start: VerticalEdge) :
    ModifierNodeElement<FadingEdgesNode>() {
    override fun create() = FadingEdgesNode(state, color, start)

    override fun update(node: FadingEdgesNode) = node.update(state, color, start)
}

private class FadingEdgesNode(var state: ScrollableState, var color: Color, var start: VerticalEdge) :
    Modifier.Node(), DrawModifierNode {
    private val top = Animatable(0f)
    private val bottom = Animatable(0f)
    private var watching: Job? = null
    private var brushes: Pair<Brush, Brush>? = null
    private var brushHeight = 0f

    override fun onAttach() = watch()

    fun update(state: ScrollableState, color: Color, start: VerticalEdge) {
        if (color != this.color) brushes = null
        this.color = color
        if (state != this.state || start != this.start) {
            this.state = state
            this.start = start
            watch()
        }
        invalidateDraw()
    }

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    private fun watch() {
        watching?.cancel()
        watching = coroutineScope.launch {
            val spec = MotionScheme.expressive().fastEffectsSpec<Float>()
            val reversed = start == VerticalEdge.Bottom
            launch {
                snapshotFlow { if (reversed) state.canScrollForward else state.canScrollBackward }
                    .collect { top.animateTo(if (it) 1f else 0f, spec) }
            }
            launch {
                snapshotFlow { if (reversed) state.canScrollBackward else state.canScrollForward }
                    .collect { bottom.animateTo(if (it) 1f else 0f, spec) }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val length = EdgeFade.toPx().coerceAtMost(size.height / 2)
        val (fromTop, fromBottom) = brushes?.takeIf { brushHeight == size.height } ?: Pair(
            fadeBrush(color, clearAt = length, solidAt = 0f),
            fadeBrush(color, clearAt = size.height - length, solidAt = size.height),
        ).also {
            brushes = it
            brushHeight = size.height
        }
        if (top.value > 0f) drawRect(fromTop, size = Size(size.width, length), alpha = top.value)
        if (bottom.value > 0f) {
            drawRect(fromBottom, Offset(0f, size.height - length), Size(size.width, length), alpha = bottom.value)
        }
    }
}
