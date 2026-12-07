package com.symphonysimper.launcher.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.core.view.WindowCompat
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
