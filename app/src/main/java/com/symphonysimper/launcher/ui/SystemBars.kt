package com.symphonysimper.launcher.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.core.view.WindowCompat
import com.symphonysimper.launcher.BarLook
import com.symphonysimper.launcher.Tone

@Composable
fun SystemBarIcons(status: Tone, navigation: Tone) {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window, status, navigation) {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        val statusBefore = bars.isAppearanceLightStatusBars
        val navigationBefore = bars.isAppearanceLightNavigationBars
        bars.isAppearanceLightStatusBars = status == Tone.Dark
        bars.isAppearanceLightNavigationBars = navigation == Tone.Dark
        onDispose {
            bars.isAppearanceLightStatusBars = statusBefore
            bars.isAppearanceLightNavigationBars = navigationBefore
        }
    }
}

@Composable
fun BarScrims(status: BarLook, navigation: BarLook, modifier: Modifier = Modifier) {
    if (!status.scrim && !navigation.scrim) return
    val density = LocalDensity.current
    val color = MaterialTheme.colorScheme.scrim
    Box(modifier.fillMaxSize()) {
        if (status.scrim) {
            val reach = with(density) { (WindowInsets.statusBars.getTop(this) * BarScrimReach).toDp() }
            Box(Modifier.fillMaxWidth().height(reach).softScrim(color, VerticalEdge.Top, BarScrimFade))
        }
        if (navigation.scrim) {
            val reach = with(density) { (WindowInsets.navigationBars.getBottom(this) * BarScrimReach).toDp() }
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(reach).softScrim(color, VerticalEdge.Bottom, BarScrimFade))
        }
    }
}

private const val BarScrimReach = 2.5f

private val BarScrimFade = listOf(0f to 0.45f, 0.4f to 0.45f, 0.7f to 0.16f, 0.88f to 0.04f, 1f to 0f)
