package com.symphonysimper.launcher.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Stable
internal class Arrivals {
    private var next: Any? = null

    fun land(key: Any) {
        next = key
    }

    fun take(): Any? = next.also { next = null }
}

@Stable
internal class Arrival(val key: Any?) {
    val glow = Animatable(0f)
}

@Composable
internal fun rememberArrival(arrivals: Arrivals, list: LazyListState, indexOf: (Any) -> Int): Arrival {
    val arrival = remember { Arrival(arrivals.take()) }
    val find by rememberUpdatedState(indexOf)
    val motion = MaterialTheme.motionScheme
    val rise = motion.defaultEffectsSpec<Float>()
    val fall = motion.slowEffectsSpec<Float>()
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    LaunchedEffect(arrival) {
        val index = arrival.key?.let(find)?.takeIf { it >= 0 } ?: return@LaunchedEffect
        snapshotFlow { ime.getBottom(density) }.first { it == 0 }
        val scroll = launch { list.reveal(index) }
        arrival.glow.animateTo(1f, rise)
        scroll.join()
        delay(GlowHold)
        arrival.glow.animateTo(0f, fall)
    }
    return arrival
}

internal fun Modifier.arrivalGlow(arrival: Arrival, key: Any, color: Color): Modifier =
    if (key != arrival.key) this else drawBehind { drawRect(color, alpha = arrival.glow.value) }

private const val GlowHold = 2000L
