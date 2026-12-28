package com.symphonysimper.launcher.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.Shortcut
import com.symphonysimper.launcher.ui.theme.highlight
import com.symphonysimper.launcher.ui.theme.raised

@Composable
internal fun ShortcutsPage(onBack: () -> Unit, arrivals: Arrivals) {
    val repo = LauncherApp.instance.apps
    val shortcuts = remember(repo.all) { repo.all.filterIsInstance<Shortcut>() }
    val list = rememberLazyListState()
    val arrival = rememberArrival(arrivals, list) { key -> shortcuts.indexOfFirst { it.key == key } }
    ListPageScaffold(stringResource(R.string.shortcuts), onBack, bottom = null, state = list) {
        if (shortcuts.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.shortcuts_empty),
                    Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        itemsIndexed(shortcuts, key = { _, shortcut -> shortcut.key }) { i, shortcut ->
            EditRow(
                shortcut,
                stringResource(R.string.remove_app, shortcut.label),
                { repo.remove(shortcut) },
                ListItemDefaults.segmentedShapes(i, shortcuts.size).shape,
                MaterialTheme.colorScheme.raised,
                Modifier.animateItem(placementSpec = MaterialTheme.motionScheme.defaultSpatialSpec()),
                inner = Modifier.arrivalGlow(arrival, shortcut.key, MaterialTheme.colorScheme.highlight),
            ) { Spacer(Modifier.width(12.dp)) }
        }
    }
}
