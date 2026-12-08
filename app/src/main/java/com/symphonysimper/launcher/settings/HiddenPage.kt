package com.symphonysimper.launcher.settings

import com.symphonysimper.launcher.ui.theme.highlight
import com.symphonysimper.launcher.ui.theme.raised
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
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
import com.symphonysimper.launcher.Visibility
import com.symphonysimper.launcher.ui.AppIcon
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.InlineIconButton
import com.symphonysimper.launcher.ui.theme.Sizes

@Composable
internal fun HiddenPage(onBack: () -> Unit, arrivals: Arrivals, onAdd: () -> Unit) {
    val prefs = LauncherApp.instance.prefs
    val all = LauncherApp.instance.apps.all
    val held by remember(all) { derivedStateOf { all.filter { prefs.visibility(it.key) != Visibility.Drawer } } }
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
                prefs.visibility(app.key),
                ListItemDefaults.segmentedShapes(i, held.size).shape,
                arrival,
                modifier = Modifier.animateItem(placementSpec = spring(stiffness = Spring.StiffnessMediumLow)),
            ) { prefs.setVisibility(app.key, it) }
        }
    }
}

@Composable
private fun HiddenRow(
    app: App,
    visibility: Visibility,
    shape: Shape,
    arrival: Arrival,
    modifier: Modifier,
    onChange: (Visibility) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    EditRow(
        app.label,
        shape,
        colors.raised,
        modifier,
        inner = Modifier.arrivalGlow(arrival, app.key, colors.highlight),
        lead = {
            InlineIconButton(Ic.remove, stringResource(R.string.show_in_drawer), { onChange(Visibility.Drawer) })
            AppIcon(app, Sizes.RowLead)
        },
    ) { VisibilityToggle(visibility, Modifier.padding(end = 4.dp), onChange) }
}

@Composable
private fun VisibilityToggle(selected: Visibility, modifier: Modifier, onChange: (Visibility) -> Unit) {
    SlidingToggle(
        HiddenStates,
        selected,
        modifier.width(Sizes.MinTouch * HiddenStates.size + 8.dp),
        height = Sizes.MinTouch,
        onSelect = onChange,
    ) { option, chosen ->
        val search = option == Visibility.SearchOnly
        Icon(if (search) Ic.search else if (chosen) Ic.hideFilled else Ic.hide, stringResource(if (search) R.string.search_only else R.string.hidden), Modifier.size(Sizes.Icon))
    }
}

private val HiddenStates = listOf(Visibility.SearchOnly, Visibility.Hidden)
