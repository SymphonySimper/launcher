package com.symphonysimper.launcher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

enum class ScrollStart { Top, Bottom }

fun Modifier.fadingEdges(state: ScrollableState, color: Color, start: ScrollStart = ScrollStart.Top): Modifier =
    this then FadingEdges(state, color, start)

private val FadeLength = 24.dp

private data class FadingEdges(val state: ScrollableState, val color: Color, val start: ScrollStart) :
    ModifierNodeElement<FadingEdgesNode>() {
    override fun create() = FadingEdgesNode(state, color, start)

    override fun update(node: FadingEdgesNode) = node.update(state, color, start)
}

private class FadingEdgesNode(var state: ScrollableState, var color: Color, var start: ScrollStart) :
    Modifier.Node(), DrawModifierNode {
    private val top = Animatable(0f)
    private val bottom = Animatable(0f)
    private var watching: Job? = null
    private var brushes: Pair<Brush, Brush>? = null
    private var brushHeight = 0f

    override fun onAttach() = watch()

    fun update(state: ScrollableState, color: Color, start: ScrollStart) {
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
            val reversed = start == ScrollStart.Bottom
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
        val length = FadeLength.toPx().coerceAtMost(size.height / 2)
        val (fromTop, fromBottom) = brushes?.takeIf { brushHeight == size.height } ?: Pair(
            Brush.verticalGradient(listOf(color, color.copy(alpha = 0f)), endY = length),
            Brush.verticalGradient(listOf(color.copy(alpha = 0f), color), startY = size.height - length, endY = size.height),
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
