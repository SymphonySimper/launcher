package com.symphonysimper.launcher.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import com.symphonysimper.launcher.ClockColor
import com.symphonysimper.launcher.LAWNICONS_URL
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.launch
import com.symphonysimper.launcher.openUrl
import com.symphonysimper.launcher.ui.Ic

@Composable
internal fun StylePage(onBack: () -> Unit) {
    val prefs = LauncherApp.instance.prefs
    PageScaffold(stringResource(R.string.style), onBack) {
        Group(stringResource(R.string.icons)) {
            SwitchRow(0, 2, Ic.apps, stringResource(R.string.themed_icons), prefs.themedIcons, { prefs.themedIcons = it })
            Lawnicons(1, 2)
        }
        Group(stringResource(R.string.clock_color)) {
            ClockColors.forEachIndexed { i, (color, name) ->
                RadioRow(i, ClockColors.size, stringResource(name), chosen = prefs.clockColor == color) { prefs.clockColor = color }
            }
        }
        SizeGroup()
    }
}

private val ClockColors = listOf(
    ClockColor.Auto to R.string.clock_color_auto,
    ClockColor.Light to R.string.clock_color_light,
    ClockColor.Dark to R.string.clock_color_dark,
)

@Composable
private fun Lawnicons(i: Int, n: Int) {
    val context = LocalContext.current
    val apps = LauncherApp.instance.apps
    val installed = apps.iconPack != null
    NavRow(i, n, { BadgeLead(Ic.lawnicons, Ic.check.takeIf { installed }, stringResource(R.string.installed)) }, stringResource(R.string.lawnicons), stringResource(R.string.lawnicons_about), Ic.openInNew) {
        apps.ofPackage(apps.iconPack)?.let { context.launch(it) } ?: context.openUrl(LAWNICONS_URL.toUri())
    }
}
