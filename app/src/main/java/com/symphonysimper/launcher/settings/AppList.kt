package com.symphonysimper.launcher.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.App
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.searchQuery
import com.symphonysimper.launcher.ui.AppIcon
import com.symphonysimper.launcher.ui.ControlButton
import com.symphonysimper.launcher.ui.SearchField
import com.symphonysimper.launcher.ui.theme.Sizes

@Composable
internal fun AppListPage(
    title: String,
    onBack: () -> Unit,
    bottom: @Composable () -> Unit,
    selection: Selection<*>? = null,
    actions: @Composable RowScope.() -> Unit = {},
    list: LazyListScope.() -> Unit,
) {
    PageScaffold(title, onBack, bottom, selection, actions) {
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            content = list,
        )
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
    AppListPage(
        stringResource(R.string.add_app),
        onBack,
        bottom = { SearchField(search, Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp)) },
    ) {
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
internal fun BottomButtons(visible: Boolean = true, content: @Composable RowScope.() -> Unit) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible,
        enter = expandVertically(motion.fastEffectsSpec()) + fadeIn(motion.fastEffectsSpec()),
        exit = shrinkVertically(motion.fastEffectsSpec()) + fadeOut(motion.fastEffectsSpec()),
    ) {
        Row(
            Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = Sizes.ThumbLift),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

@Composable
internal fun RowScope.BottomButton(icon: ImageVector, label: String, kind: BottomButtonKind = BottomButtonKind.Main, onClick: () -> Unit = {}) {
    val colors = MaterialTheme.colorScheme
    val modifier = Modifier.weight(1f).height(Sizes.Control)
    val content: @Composable RowScope.() -> Unit = {
        Icon(icon, null, Modifier.size(ButtonDefaults.iconSizeFor(Sizes.Control)))
        Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(Sizes.Control)))
        ControlButton.Label { Text(label) }
    }
    when (kind) {
        BottomButtonKind.Main -> Button(
            onClick = onClick,
            modifier = modifier,
            shapes = ControlButton.shapes,
            colors = ButtonDefaults.buttonColors(colors.primaryContainer, colors.onPrimaryContainer),
            contentPadding = ControlButton.contentPadding,
            content = content,
        )
        BottomButtonKind.Other -> OutlinedButton(
            onClick = onClick,
            modifier = modifier,
            shapes = ControlButton.shapes,
            contentPadding = ControlButton.contentPadding,
            content = content,
        )
        BottomButtonKind.State -> Button(
            onClick = onClick,
            modifier = modifier,
            enabled = false,
            shapes = ControlButton.shapes,
            colors = ButtonDefaults.buttonColors(disabledContainerColor = colors.secondaryContainer, disabledContentColor = colors.onSecondaryContainer),
            contentPadding = ControlButton.contentPadding,
            content = content,
        )
    }
}

internal enum class BottomButtonKind { Main, Other, State }

@Composable
private fun AppRow(app: App, shapes: ListItemShapes, onClick: () -> Unit) {
    SegmentedListItem(
        onClick = onClick,
        shapes = shapes,
        colors = itemColors,
        leadingContent = { AppIcon(app, Sizes.RowLead) },
    ) { Text(app.label) }
}
