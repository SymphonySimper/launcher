package com.symphonysimper.launcher.settings

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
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
internal fun HiddenPage(onBack: () -> Unit, onAdd: () -> Unit) {
    val prefs = LauncherApp.instance.prefs
    val all = LauncherApp.instance.apps.all
    val held by remember(all) { derivedStateOf { all.filter { prefs.visibility(it.key) != Visibility.Drawer } } }
    val selection = rememberSelection(held.mapTo(HashSet()) { it.key })
    val search = rememberTextFieldState()
    val query by remember { derivedStateOf { search.text.toString() } }
    val apps = held.matching(query)
    val targets = if (selection.active) held.filter { it.key in selection } else apps
    AppListPage(
        stringResource(R.string.hidden_apps),
        onBack,
        search,
        selection,
        actions = {
            if (selection.active) {
                InlineIconButton(Ic.remove, stringResource(R.string.show_in_drawer), { prefs.setVisibility(selection.keys, Visibility.Drawer) })
            }
            if (targets.isNotEmpty()) {
                val states = targets.mapTo(HashSet()) { prefs.visibility(it.key) }
                VisibilityToggle(states.singleOrNull(), Modifier.padding(end = 8.dp)) { visibility ->
                    prefs.setVisibility(targets.map { it.key }, visibility)
                }
            }
        },
        fab = { AddFab(stringResource(R.string.add_app), !selection.active, bottom = 16.dp, onAdd) },
    ) {
        itemsIndexed(apps, key = { _, app -> app.key }) { i, app ->
            HiddenRow(
                app,
                prefs.visibility(app.key),
                selection,
                ListItemDefaults.segmentedShapes(i, apps.size).shape,
                modifier = Modifier.animateItem(placementSpec = spring(stiffness = Spring.StiffnessMediumLow)),
            ) { prefs.setVisibility(app.key, it) }
        }
    }
}

@Composable
private fun HiddenRow(
    app: App,
    visibility: Visibility,
    selection: Selection<String>,
    shape: Shape,
    modifier: Modifier,
    onChange: (Visibility) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val chosen = app.key in selection
    Row(
        modifier
            .fillMaxWidth()
            .height(Sizes.ControlLarge)
            .clip(shape)
            .background(if (chosen) colors.secondaryContainer else colors.surfaceBright)
            .selectableRow(selection, app.key, stringResource(R.string.select)) { selection.toggle(app.key) }
            .padding(start = 4.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InlineIconButton(Ic.remove, stringResource(R.string.show_in_drawer), { onChange(Visibility.Drawer) }, colors.onSurfaceVariant)
        if (chosen) SelectedMark(CircleShape, Modifier.size(Sizes.RowLead)) else AppIcon(app, Sizes.RowLead)
        Spacer(Modifier.width(16.dp))
        Text(app.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        VisibilityToggle(visibility, Modifier, onChange)
    }
}

@Composable
private fun VisibilityToggle(selected: Visibility?, modifier: Modifier, onChange: (Visibility) -> Unit) {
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
