package com.symphonysimper.launcher.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.App
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.searchQuery
import com.symphonysimper.launcher.ui.AppIcon
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.SearchField
import com.symphonysimper.launcher.ui.theme.Sizes

@Composable
internal fun AppListPage(
    title: String,
    onBack: () -> Unit,
    list: LazyListScope.(query: String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    PageScaffold(
        title, onBack,
        bottom = {
            SearchField(query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp))
        },
    ) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) { list(query) }
    }
}

internal fun List<App>.matching(query: String): List<App> {
    val q = searchQuery(query)
    return if (q.isEmpty()) this else filter { it.name.match(q) != null }
}

@Composable
internal fun AddAppPage(onBack: () -> Unit, offer: (App) -> Boolean, onPick: (App) -> Unit) {
    val all = LauncherApp.instance.apps.all
    AppListPage(stringResource(R.string.add_app), onBack) { query ->
        val apps = all.filter(offer).matching(query)
        itemsIndexed(apps, key = { _, app -> app.key }) { i, app ->
            AppRow(app, ListItemDefaults.segmentedShapes(i, apps.size)) {
                onPick(app)
                onBack()
            }
        }
    }
}

@Composable
internal fun LazyItemScope.AddAppButton(onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.animateItem().fillMaxWidth().padding(vertical = 12.dp).height(Sizes.Control),
    ) {
        Icon(Ic.add, null)
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.add_app))
    }
}

internal const val AddKey = "add"

@Composable
private fun AppRow(app: App, shapes: ListItemShapes, onClick: () -> Unit) {
    SegmentedListItem(
        onClick = onClick,
        shapes = shapes,
        colors = itemColors,
        leadingContent = { AppIcon(app, 40.dp) },
    ) { Title(app.label) }
}
