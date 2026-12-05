package com.symphonysimper.launcher.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFloatingActionButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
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
    search: TextFieldState?,
    selection: Selection<*>? = null,
    actions: @Composable RowScope.() -> Unit = {},
    fab: (@Composable BoxScope.() -> Unit)? = null,
    list: LazyListScope.() -> Unit,
) {
    PageScaffold(
        title, onBack,
        bottom = search?.let {
            { SearchField(it, Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp)) }
        },
        selection = selection,
        actions = actions,
    ) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = if (fab != null) FabRoom else 4.dp),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                content = list,
            )
            fab?.invoke(this)
        }
    }
}

internal fun List<App>.matching(query: String): List<App> {
    val q = searchQuery(query)
    return if (q.isEmpty()) this else filter { it.searchName.match(q) != null }
}

@Composable
internal fun AddAppPage(onBack: () -> Unit, offer: (App) -> Boolean, onPick: (App) -> Unit) {
    val all = LauncherApp.instance.apps.all
    val search = rememberTextFieldState()
    val query by remember { derivedStateOf { search.text.toString() } }
    AppListPage(stringResource(R.string.add_app), onBack, search) {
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
internal fun BoxScope.AddFab(label: String, visible: Boolean, onClick: () -> Unit) {
    FabVisibility(visible, Modifier.padding(end = 16.dp, bottom = Sizes.ThumbLift)) {
        MediumFloatingActionButton(onClick = onClick) {
            Icon(Ic.add, label, Modifier.size(FloatingActionButtonDefaults.MediumIconSize))
        }
    }
}

@Composable
internal fun BoxScope.FabVisibility(visible: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible,
        Modifier.align(Alignment.BottomEnd).then(modifier),
        enter = scaleIn(motion.fastSpatialSpec()) + fadeIn(motion.fastEffectsSpec()),
        exit = scaleOut(motion.fastEffectsSpec()) + fadeOut(motion.fastEffectsSpec()),
    ) { content() }
}

internal val FabRoom = 136.dp

@Composable
private fun AppRow(app: App, shapes: ListItemShapes, onClick: () -> Unit) {
    SegmentedListItem(
        onClick = onClick,
        shapes = shapes,
        colors = itemColors,
        leadingContent = { AppIcon(app, Sizes.RowLead) },
    ) { Text(app.label) }
}
