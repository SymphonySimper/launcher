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
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    AppListPage(stringResource(R.string.hidden_apps), onBack) { query ->
        val apps = all.filter { prefs.visibility(it.key) != Visibility.Drawer }.matching(query)
        if (apps.isNotEmpty()) {
            item(key = AllKey) {
                AllRow(apps.map { prefs.visibility(it.key) }, Modifier.animateItem().padding(bottom = 8.dp)) { visibility ->
                    prefs.setVisibility(apps.map { it.key }, visibility)
                }
            }
        }
        itemsIndexed(apps, key = { _, app -> app.key }) { i, app ->
            HiddenRow(
                app,
                prefs.visibility(app.key),
                ListItemDefaults.segmentedShapes(i, apps.size).shape,
                modifier = Modifier.animateItem(placementSpec = spring(stiffness = Spring.StiffnessMediumLow)),
            ) { prefs.setVisibility(app.key, it) }
        }
        item(key = AddKey) { AddAppButton(onAdd) }
    }
}

private const val AllKey = "all"

@Composable
private fun AllRow(visibilities: List<Visibility>, modifier: Modifier, onChange: (Visibility) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val inSearch = visibilities.count { it == Visibility.SearchOnly }
    val summary = when (inSearch) {
        visibilities.size -> stringResource(R.string.all_in_search)
        0 -> stringResource(R.string.none_in_search)
        else -> stringResource(R.string.some_in_search, inSearch, visibilities.size)
    }
    val all = when (inSearch) {
        visibilities.size -> Visibility.SearchOnly
        0 -> Visibility.Hidden
        else -> null
    }
    Row(
        modifier
            .fillMaxWidth()
            .height(Sizes.ControlLarge)
            .background(colors.surfaceBright, ListItemDefaults.segmentedShapes(0, 1).shape)
            .padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(summary, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        VisibilityToggle(all, onChange)
    }
}

@Composable
private fun HiddenRow(
    app: App,
    visibility: Visibility,
    shape: Shape,
    modifier: Modifier,
    onChange: (Visibility) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .height(Sizes.ControlLarge)
            .background(colors.surfaceBright, shape)
            .padding(start = 4.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InlineIconButton(Ic.remove, stringResource(R.string.show_in_drawer), { onChange(Visibility.Drawer) }, colors.onSurfaceVariant)
        AppIcon(app, Sizes.RowLead)
        Spacer(Modifier.width(16.dp))
        Text(app.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        VisibilityToggle(visibility, onChange)
    }
}

@Composable
private fun VisibilityToggle(selected: Visibility?, onChange: (Visibility) -> Unit) {
    SlidingToggle(
        HiddenStates,
        selected,
        Modifier.width(Sizes.MinTouch * HiddenStates.size + 8.dp),
        height = Sizes.MinTouch,
        onSelect = onChange,
    ) { option, chosen ->
        val search = option == Visibility.SearchOnly
        Icon(if (search) Ic.search else if (chosen) Ic.hideFilled else Ic.hide, stringResource(if (search) R.string.search_only else R.string.hidden), Modifier.size(Sizes.Icon))
    }
}

private val HiddenStates = listOf(Visibility.SearchOnly, Visibility.Hidden)
