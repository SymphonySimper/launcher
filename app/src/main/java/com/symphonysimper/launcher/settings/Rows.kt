package com.symphonysimper.launcher.settings

import com.symphonysimper.launcher.ui.theme.accent
import com.symphonysimper.launcher.ui.theme.onAccent
import com.symphonysimper.launcher.ui.theme.plateColors
import com.symphonysimper.launcher.ui.theme.raised
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.Lead
import com.symphonysimper.launcher.ui.theme.Sizes

internal val itemColors @Composable get() = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.raised)

@Composable
private fun SectionHeader(text: String, modifier: Modifier) =
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)

@Composable
internal fun Group(header: String? = null, content: @Composable ColumnScope.() -> Unit) {
    if (header != null) SectionHeader(header, Modifier.padding(start = 28.dp, top = 18.dp, bottom = 8.dp))
    Column(
        Modifier.padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        content = content,
    )
}

@Composable
internal fun BadgeLead(icon: ImageVector, badge: ImageVector?, label: String?) = Box {
    Lead(icon)
    if (badge != null) {
        val colors = MaterialTheme.colorScheme
        Box(
            Modifier.align(Alignment.BottomEnd).offset(4.dp, 4.dp).size(18.dp).clip(CircleShape)
                .background(colors.raised).padding(2.dp).clip(CircleShape)
                .background(colors.accent),
            contentAlignment = Alignment.Center,
        ) { Icon(badge, label, Modifier.size(12.dp), tint = colors.onAccent) }
    }
}

@Composable
internal fun NavRow(
    i: Int,
    n: Int,
    icon: ImageVector,
    title: String,
    description: String? = null,
    trailing: ImageVector = Ic.chevron,
    onClick: () -> Unit,
) = NavRow(i, n, { Lead(icon) }, title, description, trailing, onClick)

@Composable
internal fun NavRow(
    i: Int,
    n: Int,
    lead: @Composable () -> Unit,
    title: String,
    description: String? = null,
    trailing: ImageVector = Ic.chevron,
    onClick: () -> Unit,
) {
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(i, n),
        colors = itemColors,
        leadingContent = lead,
        supportingContent = description?.let { { Text(it) } },
        trailingContent = { Icon(trailing, null) },
    ) { Text(title) }
}

@Composable
internal fun SwitchRow(
    i: Int,
    n: Int,
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    description: String? = null,
    enabled: Boolean = true,
) = SwitchRow(i, n, { Lead(icon) }, title, checked, onChange, description, enabled)

@Composable
internal fun SwitchRow(
    i: Int,
    n: Int,
    lead: @Composable () -> Unit,
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    description: String? = null,
    enabled: Boolean = true,
) {
    // Plain onClick, not the checked variant: that one tints the whole row when on.
    SegmentedListItem(
        onClick = { onChange(!checked) },
        shapes = ListItemDefaults.segmentedShapes(i, n),
        enabled = enabled,
        colors = itemColors,
        leadingContent = lead,
        supportingContent = description?.let { { Text(it) } },
        trailingContent = { MonoSwitch(checked, enabled) },
    ) { Text(title) }
}

@Composable
private fun MonoSwitch(checked: Boolean, enabled: Boolean) = Switch(
    checked = checked,
    onCheckedChange = null,
    enabled = enabled,
    colors = SwitchDefaults.colors(uncheckedTrackColor = plateColors().first),
    thumbContent = if (checked) {
        { Icon(Ic.check, null, Modifier.size(SwitchDefaults.IconSize)) }
    } else null,
)

@Composable
internal fun EditRow(
    title: String,
    shape: Shape,
    color: Color,
    modifier: Modifier = Modifier,
    inner: Modifier = Modifier,
    lead: @Composable RowScope.() -> Unit,
    trailing: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier
            .fillMaxWidth()
            .height(Sizes.ControlLarge)
            .clip(shape)
            .background(color)
            .then(inner)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant) {
            lead()
            Spacer(Modifier.width(12.dp))
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            trailing()
        }
    }
}
