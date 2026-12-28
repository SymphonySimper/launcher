package com.symphonysimper.launcher.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import com.symphonysimper.launcher.ui.theme.highlight
import com.symphonysimper.launcher.ui.theme.onHighlight
import com.symphonysimper.launcher.ui.theme.raised
import com.symphonysimper.launcher.ui.theme.onMainAction
import com.symphonysimper.launcher.ui.theme.mainAction
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ListItemColors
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.App
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.rankApps
import com.symphonysimper.launcher.ui.AppIcon
import com.symphonysimper.launcher.ui.ControlButton
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.Lead
import com.symphonysimper.launcher.ui.SearchField
import com.symphonysimper.launcher.ui.theme.Sizes

internal class AppGroup(val header: String?, val apps: List<App>)

internal class AppRowLook(val shapes: ListItemShapes, val modifier: Modifier, val colors: ListItemColors, val best: Boolean)

@Composable
internal fun AppListPage(
    title: String,
    onBack: () -> Unit,
    groups: List<AppGroup>,
    onEnter: (App) -> Unit,
    arrivals: Arrivals? = null,
    first: (@Composable (AppRowLook) -> Unit)? = null,
    browse: LazyListState = rememberLazyListState(),
    actions: @Composable RowScope.() -> Unit = {},
    row: @Composable (App, AppRowLook) -> Unit,
) {
    val prefs = LauncherApp.instance.prefs
    val search = rememberTextFieldState()
    val query by remember { derivedStateOf { search.text.toString() } }
    val browsing = query.isBlank()
    val uses = prefs.appUses.counts
    val results = remember(groups, query, uses) { if (query.isBlank()) emptyList() else rankApps(groups.flatMap { it.apps }, query, uses) }
    val found = rememberLazyListState()
    val arrival = arrivals?.let { rememberArrival(it, browse) { key -> groups.placeOf(key) } }
    LaunchedEffect(query) { found.requestScrollToItem(0) }
    val motion = MaterialTheme.motionScheme
    val colors = MaterialTheme.colorScheme
    val plain = itemColors
    val best = ListItemDefaults.segmentedColors(containerColor = colors.highlight, contentColor = colors.onHighlight)
    val glowing = ListItemDefaults.segmentedColors(containerColor = Color.Transparent)
    ListPageScaffold(
        title,
        onBack,
        bottom = { SearchField(search, Modifier.weight(1f), onSearch = { results.firstOrNull()?.let(onEnter) }) },
        state = if (browsing) browse else found,
        fromBottom = !browsing,
        actions = actions,
    ) {
        if (browsing) {
            val above = if (first == null) 0 else 1
            if (first != null) item(key = FIRST) { first(AppRowLook(ListItemDefaults.segmentedShapes(0, groups.sumOf { it.apps.size } + 1), Modifier, plain, best = false)) }
            groups.forEach { group ->
                if (group.header != null) item(key = group.header) { SectionHeader(group.header, Modifier.animateItem(placementSpec = motion.defaultSpatialSpec()).padding(start = 16.dp, top = 18.dp, bottom = 8.dp)) }
                itemsIndexed(group.apps, key = { _, app -> app.key }) { i, app ->
                    val shapes = ListItemDefaults.segmentedShapes(i + above, group.apps.size + above)
                    val moves = Modifier.animateItem(placementSpec = motion.defaultSpatialSpec())
                    if (arrival != null && app.key == arrival.key) {
                        val glow = moves.clip(shapes.shape).background(colors.raised).arrivalGlow(arrival, app.key, colors.highlight)
                        row(app, AppRowLook(shapes, glow, glowing, best = false))
                    } else {
                        row(app, AppRowLook(shapes, moves, plain, best = false))
                    }
                }
            }
        } else {
            itemsIndexed(results, key = { _, app -> app.key }) { i, app ->
                val shapes = ListItemDefaults.segmentedShapes(results.lastIndex - i, results.size)
                val moves = Modifier.animateItem(motion.fastEffectsSpec(), motion.defaultSpatialSpec(), motion.fastEffectsSpec())
                row(app, AppRowLook(shapes, moves, if (i == 0) best else plain, best = i == 0))
            }
        }
    }
}

private fun List<AppGroup>.placeOf(key: Any): Int =
    flatMap { group -> listOfNotNull(group.header) + group.apps.map { it.key } }.indexOf(key)

private const val FIRST = "first"

@Composable
internal fun PickAppPage(
    title: String,
    onBack: () -> Unit,
    offer: (App) -> Boolean,
    onDefault: (() -> Unit)? = null,
    onPick: (App) -> Unit,
) {
    val all = LauncherApp.instance.apps.all
    val offered by remember(all, offer) { derivedStateOf { listOf(AppGroup(header = null, all.filter(offer))) } }
    fun pick(app: App) {
        onPick(app)
        onBack()
    }
    AppListPage(
        title,
        onBack,
        offered,
        onEnter = ::pick,
        first = onDefault?.let { choose ->
            { look -> PickRow(stringResource(R.string.system_default), look, { choose(); onBack() }) { Lead(Ic.restore) } }
        },
    ) { app, look ->
        PickRow(app.label, look, { pick(app) }) { AppIcon(app, Sizes.RowLead, highlight = look.best) }
    }
}

internal val mainButtonColors @Composable get() = MaterialTheme.colorScheme.run { ButtonDefaults.buttonColors(mainAction, onMainAction) }

@Composable
internal fun RowScope.BottomButton(icon: ImageVector?, label: String, enabled: Boolean = true, onClick: () -> Unit) =
    ControlButton(label, mainButtonColors, icon, enabled = enabled, onClick = onClick)

@Composable
private fun PickRow(label: String, look: AppRowLook, onClick: () -> Unit, lead: @Composable () -> Unit) {
    SegmentedListItem(
        onClick = onClick,
        shapes = look.shapes,
        modifier = look.modifier.heightIn(min = Sizes.ControlLarge),
        colors = look.colors,
        leadingContent = lead,
    ) { Text(label) }
}
