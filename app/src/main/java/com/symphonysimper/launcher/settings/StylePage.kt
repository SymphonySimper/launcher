package com.symphonysimper.launcher.settings

import androidx.compose.material3.ListItemShapes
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
            row { SwitchRow(it, Ic.apps, stringResource(R.string.themed_icons), prefs.themedIcons, { on -> prefs.themedIcons = on }) }
            row { Lawnicons(it) }
        }
        Section(stringResource(R.string.clock_color)) {
            ChoiceRow(ClockColors.map { (color, name) -> color to stringResource(name) }, prefs.clockColor) { prefs.clockColor = it }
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
private fun Lawnicons(shapes: ListItemShapes) {
    val context = LocalContext.current
    val apps = LauncherApp.instance.apps
    val installed = apps.iconPack != null
    NavRow(shapes, { BadgeLead(Ic.lawnicons, Ic.check.takeIf { installed }, stringResource(R.string.installed)) }, stringResource(R.string.lawnicons), stringResource(R.string.lawnicons_about), Ic.openInNew) {
        apps.ofPackage(apps.iconPack)?.let { context.launch(it) } ?: context.openUrl(LAWNICONS_URL.toUri())
    }
}
