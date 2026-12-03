package com.symphonysimper.launcher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import kotlinx.coroutines.launch

sealed interface MenuInteraction : Interaction {
    data object Open : MenuInteraction
    data object Close : MenuInteraction
}

@Stable
class IconMenu {
    val press = MutableInteractionSource()
    var open by mutableStateOf(false)
        private set

    fun show() {
        open = true
        press.tryEmit(MenuInteraction.Open)
    }

    fun dismiss() {
        open = false
        press.tryEmit(MenuInteraction.Close)
    }
}

@Composable
fun rememberIconMenu() = remember { IconMenu() }

fun Modifier.launchOrShowMenu(menu: IconMenu, onLaunch: () -> Unit) =
    combinedClickable(menu.press, indication = null, onLongClick = menu::show, onClick = onLaunch)

class Squish(private val spec: FiniteAnimationSpec<Float>) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = SquishNode(interactionSource, spec)

    override fun equals(other: Any?) = other is Squish && other.spec == spec

    override fun hashCode() = spec.hashCode()
}

@Composable
fun rememberSquish(): Squish {
    val spec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    return remember(spec) { Squish(spec) }
}

private const val Pressed = 0.9f
private const val Lifted = 1.1f
private const val HalfPressed = (1f + Pressed) / 2

private const val TapKick = 5f

private class SquishNode(
    private val interactions: InteractionSource,
    private val spec: FiniteAnimationSpec<Float>,
) : Modifier.Node(), DrawModifierNode {
    private val scale = Animatable(1f)
    private var pressed = false
    private var menuOpen = false

    override fun onAttach() {
        coroutineScope.launch {
            interactions.interactions.collect {
                when (it) {
                    is PressInteraction.Press -> pressed = true
                    is PressInteraction.Release, is PressInteraction.Cancel -> pressed = false
                    MenuInteraction.Open -> menuOpen = true
                    MenuInteraction.Close -> menuOpen = false
                    else -> return@collect
                }
                launch { settle() }
            }
        }
    }

    private suspend fun settle() {
        val target = when {
            menuOpen -> Lifted
            pressed -> Pressed
            else -> 1f
        }
        // In a scrolling list Compose holds a tap's press back until the finger lifts.
        // Then the press and release arrive together, so the icon gets a kick inward instead.
        val tapped = target == 1f && scale.value in HalfPressed..1f
        scale.animateTo(target, spec, if (tapped) -TapKick else scale.velocity)
    }

    override fun ContentDrawScope.draw() {
        val s = scale.value
        if (s == 1f) drawContent() else scale(s) { this@draw.drawContent() }
    }
}
