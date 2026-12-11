package com.symphonysimper.launcher.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.ui.theme.raised

@Composable
internal fun ShortcutsPage(onBack: () -> Unit) {
    val repo = LauncherApp.instance.apps
    val held = repo.shortcuts
    ListPageScaffold(stringResource(R.string.shortcuts), onBack, bottom = null) {
        if (held.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.shortcuts_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
        itemsIndexed(held, key = { _, app -> app.key }) { i, app ->
            EditRow(
                app,
                stringResource(R.string.remove),
                { repo.unpin(app) },
                ListItemDefaults.segmentedShapes(i, held.size).shape,
                MaterialTheme.colorScheme.raised,
                Modifier.animateItem(placementSpec = MaterialTheme.motionScheme.defaultSpatialSpec()),
            ) { Spacer(Modifier.width(12.dp)) }
        }
    }
}
