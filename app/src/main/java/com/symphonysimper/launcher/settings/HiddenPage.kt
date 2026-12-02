package com.symphonysimper.launcher.settings

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.App
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.Visibility
import com.symphonysimper.launcher.ui.AppIcon
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.SplitGap
import com.symphonysimper.launcher.ui.splitShape
import com.symphonysimper.launcher.ui.theme.Sizes

@Composable
internal fun HiddenPage(onBack: () -> Unit, onAdd: () -> Unit) {
    val prefs = LauncherApp.instance.prefs
    val all = LauncherApp.instance.apps.all
    AppListPage(stringResource(R.string.hidden_apps), onBack) { query ->
        val apps = all.filter { prefs.visibility(it.key) != Visibility.Drawer }.matching(query)
        itemsIndexed(apps, key = { _, app -> app.key }) { i, app ->
            HiddenRow(
                app,
                prefs.visibility(app.key),
                top = i == 0,
                bottom = i == apps.lastIndex,
                modifier = Modifier.animateItem(placementSpec = spring(stiffness = Spring.StiffnessMediumLow)),
            ) { prefs.setVisibility(app.key, it) }
        }
        item(key = AddKey) { AddAppButton(onAdd) }
    }
}

@Composable
private fun HiddenRow(
    app: App,
    visibility: Visibility,
    top: Boolean,
    bottom: Boolean,
    modifier: Modifier,
    onChange: (Visibility) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().height(Sizes.ControlLarge), horizontalArrangement = Arrangement.spacedBy(SplitGap)) {
        Row(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(splitShape(top, bottom, end = false))
                .background(colors.surfaceBright)
                .padding(start = 4.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { onChange(Visibility.Drawer) },
                shapes = IconButtonDefaults.shapes(),
                modifier = Modifier.size(Sizes.MinTouch),
            ) {
                Icon(Ic.remove, stringResource(R.string.show_in_drawer), tint = colors.onSurfaceVariant)
            }
            AppIcon(app, 40.dp)
            Spacer(Modifier.width(16.dp))
            Text(app.label, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        VisibilityToggle(Ic.search, stringResource(R.string.search_only), visibility == Visibility.SearchOnly, splitShape(top, bottom, start = false, end = false)) {
            onChange(Visibility.SearchOnly)
        }
        VisibilityToggle(Ic.hide, stringResource(R.string.hidden), visibility == Visibility.Hidden, splitShape(top, bottom, start = false)) {
            onChange(Visibility.Hidden)
        }
    }
}

@Composable
private fun VisibilityToggle(icon: ImageVector, label: String, checked: Boolean, shape: Shape, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    ToggleButton(
        checked = checked,
        onCheckedChange = { onClick() },
        shapes = ToggleButtonShapes(shape, splitShape(), splitShape()),
        colors = ToggleButtonDefaults.colors(
            containerColor = colors.surfaceBright,
            contentColor = colors.onSurfaceVariant,
            checkedContainerColor = colors.secondaryContainer,
            checkedContentColor = colors.onSecondaryContainer,
        ),
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier.width(Sizes.Control).fillMaxHeight().semantics { role = Role.RadioButton },
    ) { Icon(icon, label, Modifier.size(Sizes.Icon)) }
}
