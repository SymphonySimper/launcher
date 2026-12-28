package com.symphonysimper.launcher.settings

import androidx.compose.material3.ListItemShapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.symphonysimper.launcher.App
import com.symphonysimper.launcher.ClockColor
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.ui.AppIcon
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.Lead
import com.symphonysimper.launcher.ui.theme.Sizes

@Composable
internal fun ClockPage(onBack: () -> Unit, open: (Page) -> Unit) {
    val prefs = LauncherApp.instance.prefs
    val apps = LauncherApp.instance.apps
    PageScaffold(stringResource(R.string.clock_date), onBack) {
        Group(stringResource(R.string.opens_on_tap)) {
            row { OpensRow(it, Ic.clock, stringResource(R.string.clock_app), apps.find(prefs.clockApp)) { open(Page.ClockApp) } }
            row { OpensRow(it, Ic.calendar, stringResource(R.string.calendar_app), apps.find(prefs.calendarApp)) { open(Page.CalendarApp) } }
        }
        Section(stringResource(R.string.clock_color)) {
            ChoiceRow(ClockColors.map { (color, name) -> color to stringResource(name) }, prefs.clockColor) { prefs.clockColor = it }
        }
    }
}

private val ClockColors = listOf(
    ClockColor.Auto to R.string.clock_color_auto,
    ClockColor.Light to R.string.clock_color_light,
    ClockColor.Dark to R.string.clock_color_dark,
)

@Composable
private fun OpensRow(shapes: ListItemShapes, icon: ImageVector, title: String, chosen: App?, onClick: () -> Unit) = NavRow(
    shapes,
    { if (chosen == null) Lead(icon) else AppIcon(chosen, Sizes.RowLead, iconModifier = Modifier.semantics { contentDescription = chosen.label }) },
    title,
    description = null,
    Ic.chevron,
    onClick,
)
