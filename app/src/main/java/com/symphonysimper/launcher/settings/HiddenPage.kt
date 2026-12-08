package com.symphonysimper.launcher.settings

import com.symphonysimper.launcher.ui.theme.highlight
import com.symphonysimper.launcher.ui.theme.raised
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.App
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.ui.AppIcon
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.InlineIconButton
import com.symphonysimper.launcher.ui.theme.Sizes

@Composable
internal fun HiddenPage(onBack: () -> Unit, arrivals: Arrivals, onAdd: () -> Unit) {
    val prefs = LauncherApp.instance.prefs
    val all = LauncherApp.instance.apps.all
    val held by remember(all) { derivedStateOf { all.filter { it.key in prefs.hidden } } }
    val list = rememberLazyListState()
    val arrival = rememberArrival(arrivals, list) { key -> held.indexOfFirst { it.key == key } }
    ListPageScaffold(
        stringResource(R.string.hidden_apps),
        onBack,
        bottom = { BottomButton(Ic.add, stringResource(R.string.add_app), onClick = onAdd) },
        state = list,
    ) {
        itemsIndexed(held, key = { _, app -> app.key }) { i, app ->
            HiddenRow(
                app,
                ListItemDefaults.segmentedShapes(i, held.size).shape,
                arrival,
                modifier = Modifier.animateItem(placementSpec = spring(stiffness = Spring.StiffnessMediumLow)),
            ) { prefs.hidden -= app.key }
        }
    }
}

@Composable
private fun HiddenRow(app: App, shape: Shape, arrival: Arrival, modifier: Modifier, onUnhide: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    EditRow(
        app.label,
        shape,
        colors.raised,
        modifier,
        inner = Modifier.arrivalGlow(arrival, app.key, colors.highlight),
        lead = {
            InlineIconButton(Ic.remove, stringResource(R.string.unhide), onUnhide)
            AppIcon(app, Sizes.RowLead)
        },
    ) { Spacer(Modifier.width(12.dp)) }
}
