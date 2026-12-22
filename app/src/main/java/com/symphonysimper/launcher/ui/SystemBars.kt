package com.symphonysimper.launcher.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.core.view.WindowCompat
import com.symphonysimper.launcher.Tone

@Composable
fun SystemBarIcons(status: Tone, navigation: Tone) {
    val window = LocalActivity.current?.window ?: return
    SideEffect {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        bars.isAppearanceLightStatusBars = status == Tone.Dark
        bars.isAppearanceLightNavigationBars = navigation == Tone.Dark
    }
}
