package com.symphonysimper.launcher.settings

import androidx.compose.foundation.layout.heightIn
import com.symphonysimper.launcher.ui.theme.highlight
import com.symphonysimper.launcher.ui.theme.onHighlight
import com.symphonysimper.launcher.ui.theme.onMainAction
import com.symphonysimper.launcher.ui.theme.mainAction
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.symphonysimper.launcher.App
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.rankApps
import com.symphonysimper.launcher.ui.AppIcon
import com.symphonysimper.launcher.ui.ControlButton
import com.symphonysimper.launcher.ui.SearchField
import com.symphonysimper.launcher.ui.theme.Sizes

@Composable
internal fun AddAppPage(onBack: () -> Unit, offer: (App) -> Boolean, onPick: (App) -> Unit) {
    val prefs = LauncherApp.instance.prefs
    val all = LauncherApp.instance.apps.all
    val search = rememberTextFieldState()
    val query by remember { derivedStateOf { search.text.toString() } }
    val browsing = query.isBlank()
    val uses = prefs.appUses.counts
    val offered by remember(all, offer) { derivedStateOf { all.filter(offer) } }
    val apps = remember(offered, query, uses) { if (query.isBlank()) offered else rankApps(offered, query, uses) }
    val browse = rememberLazyListState()
    val results = rememberLazyListState()
    LaunchedEffect(query) { results.requestScrollToItem(0) }
    val motion = MaterialTheme.motionScheme
    fun pick(app: App) {
        onPick(app)
        onBack()
    }
    ListPageScaffold(
        stringResource(R.string.add_app),
        onBack,
        bottom = { SearchField(search, Modifier.weight(1f), onSearch = { apps.firstOrNull()?.takeIf { !browsing }?.let(::pick) }) },
        state = if (browsing) browse else results,
        fromBottom = !browsing,
    ) {
        itemsIndexed(apps, key = { _, app -> app.key }) { i, app ->
            val best = !browsing && i == 0
            val shapes = ListItemDefaults.segmentedShapes(if (browsing) i else apps.lastIndex - i, apps.size)
            val placed = if (browsing) Modifier else Modifier.animateItem(motion.fastEffectsSpec(), motion.defaultSpatialSpec(), motion.fastEffectsSpec())
            AppRow(app, shapes, best, placed) { pick(app) }
        }
    }
}

internal val mainButtonColors @Composable get() = MaterialTheme.colorScheme.run { ButtonDefaults.buttonColors(mainAction, onMainAction) }

@Composable
internal fun RowScope.BottomButton(icon: ImageVector?, label: String, onClick: () -> Unit) =
    ControlButton(label, mainButtonColors, icon, onClick = onClick)

@Composable
private fun AppRow(app: App, shapes: ListItemShapes, best: Boolean, modifier: Modifier, onClick: () -> Unit) {
    SegmentedListItem(
        onClick = onClick,
        shapes = shapes,
        modifier = modifier.heightIn(min = Sizes.ControlLarge),
        colors = if (best) MaterialTheme.colorScheme.run { ListItemDefaults.segmentedColors(containerColor = highlight, contentColor = onHighlight) } else itemColors,
        leadingContent = { AppIcon(app, Sizes.RowLead, highlight = best) },
    ) { Text(app.label) }
}
