package com.symphonysimper.launcher.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.App
import com.symphonysimper.launcher.InstalledApp
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.ui.AppIcon
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.theme.Sizes

private enum class HiddenView(val icon: () -> ImageVector, @param:StringRes val label: Int) {
    List(Ic::list, R.string.one_list),
    Grouped(Ic::topGroup, R.string.hidden_first),
}

@Composable
internal fun HiddenPage(onBack: () -> Unit, arrivals: Arrivals) {
    val prefs = LauncherApp.instance.prefs
    val all = LauncherApp.instance.apps.all
    var view by rememberSaveable { mutableStateOf(HiddenView.List) }
    val list = rememberLazyListState()
    val hiddenFirst = remember(view) { if (view == HiddenView.Grouped) prefs.hidden else emptySet() }
    val hiddenHeader = stringResource(R.string.hidden)
    val otherHeader = stringResource(R.string.other_apps)
    val groups = remember(all, hiddenFirst, hiddenHeader, otherHeader) {
        val (hidden, others) = all.filterIsInstance<InstalledApp>().partition { it.key in hiddenFirst }
        if (hidden.isEmpty()) listOf(AppGroup(header = null, others)) else listOf(AppGroup(hiddenHeader, hidden), AppGroup(otherHeader, others))
    }
    fun hide(app: App, on: Boolean) {
        if (on) prefs.hidden += app.key else prefs.hidden -= app.key
    }
    AppListPage(
        stringResource(R.string.hidden_apps),
        onBack,
        groups,
        onEnter = { hide(it, it.key !in prefs.hidden) },
        arrivals,
        browse = list,
        actions = {
            IconSwitch(HiddenView.entries, view, { it.icon() }, { stringResource(it.label) }) {
                view = it
                list.requestScrollToItem(0)
            }
            Spacer(Modifier.width(8.dp))
        },
    ) { app, look ->
        SwitchRow(
            look.shapes,
            { AppIcon(app, Sizes.RowLead, highlight = look.best) },
            app.label,
            app.key in prefs.hidden,
            { hide(app, it) },
            look.modifier.heightIn(min = Sizes.ControlLarge),
            look.colors,
            look.best,
        )
    }
}
