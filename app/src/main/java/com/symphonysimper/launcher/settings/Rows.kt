package com.symphonysimper.launcher.settings

import com.symphonysimper.launcher.ui.LeadGap
import com.symphonysimper.launcher.ui.PageSide
import com.symphonysimper.launcher.ui.theme.accent
import com.symphonysimper.launcher.ui.theme.highlight
import com.symphonysimper.launcher.ui.theme.onHighlight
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.InlineIconButton
import com.symphonysimper.launcher.ui.AppIcon
import com.symphonysimper.launcher.App
import com.symphonysimper.launcher.ui.Lead
import com.symphonysimper.launcher.ui.SplitGap
import com.symphonysimper.launcher.ui.theme.Sizes

internal val itemColors @Composable get() = MaterialTheme.colorScheme.raised.let { ListItemDefaults.segmentedColors(containerColor = it, disabledContainerColor = it) }

@Composable
internal fun SectionHeader(text: String, modifier: Modifier) =
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier.semantics { heading() })

@Composable
internal fun Section(header: String?, content: @Composable ColumnScope.() -> Unit) {
    if (header != null) SectionHeader(header, Modifier.padding(start = 28.dp, top = 18.dp, bottom = 8.dp))
    Column(
        Modifier.padding(horizontal = PageSide),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        content = content,
    )
}

internal class RowList {
    val rows = mutableListOf<@Composable (ListItemShapes) -> Unit>()

    fun row(content: @Composable (ListItemShapes) -> Unit) {
        rows += content
    }
}

@Composable
internal fun SegmentedRows(list: RowList.() -> Unit) {
    val rows = RowList().apply(list).rows
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        rows.forEachIndexed { i, row -> row(ListItemDefaults.segmentedShapes(i, rows.size)) }
    }
}

@Composable
internal fun Group(header: String? = null, rows: RowList.() -> Unit) = Section(header) { SegmentedRows(rows) }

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
    shapes: ListItemShapes,
    icon: ImageVector,
    title: String,
    description: String? = null,
    trailing: ImageVector = Ic.chevron,
    onClick: () -> Unit,
) = NavRow(shapes, { Lead(icon) }, title, description, trailing, onClick)

@Composable
internal fun NavRow(
    shapes: ListItemShapes,
    lead: @Composable () -> Unit,
    title: String,
    description: String?,
    trailing: ImageVector,
    onClick: () -> Unit,
) {
    SegmentedListItem(
        onClick = onClick,
        shapes = shapes,
        colors = itemColors,
        leadingContent = lead,
        supportingContent = description?.let { { Text(it) } },
        trailingContent = { Icon(trailing, null) },
    ) { Text(title) }
}

@Composable
internal fun SwitchRow(
    shapes: ListItemShapes,
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) = SwitchRow(
    shapes,
    { Box(if (enabled) Modifier else Modifier.alpha(DisabledAlpha)) { Lead(icon) } },
    title, checked, onChange, Modifier, itemColors, highlight = false, enabled,
)

private const val DisabledAlpha = 0.38f

@Composable
internal fun SwitchRow(
    shapes: ListItemShapes,
    lead: @Composable () -> Unit,
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier,
    colors: ListItemColors,
    highlight: Boolean,
    enabled: Boolean = true,
) {
    // The checked variant tints the whole row when on. The plain one needs the switch's semantics added.
    SegmentedListItem(
        onClick = { onChange(!checked) },
        enabled = enabled,
        shapes = shapes,
        modifier = modifier.semantics {
            role = Role.Switch
            toggleableState = ToggleableState(checked)
        },
        colors = colors,
        leadingContent = lead,
        trailingContent = { MonoSwitch(checked, highlight, enabled) },
    ) { Text(title) }
}

@Composable
internal fun RadioRow(
    shapes: ListItemShapes,
    title: String,
    chosen: Boolean,
    supporting: (@Composable () -> Unit)?,
    onChoose: () -> Unit,
) {
    SegmentedListItem(
        onClick = onChoose,
        shapes = shapes,
        modifier = Modifier.semantics {
            role = Role.RadioButton
            selected = chosen
        },
        colors = itemColors,
        leadingContent = { RadioButton(selected = chosen, onClick = null) },
        supportingContent = supporting,
    ) { Text(title) }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun <T> ChoiceRow(options: List<Pair<T, String>>, chosen: T, onChoose: (T) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(SplitGap)) {
        options.forEachIndexed { i, (value, label) ->
            ToggleButton(
                checked = value == chosen,
                onCheckedChange = { onChoose(value) },
                modifier = Modifier.weight(1f).heightIn(min = Sizes.Control).semantics { role = Role.RadioButton },
                shapes = when (i) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = ToggleButtonDefaults.colors(
                    containerColor = colors.raised,
                    contentColor = colors.onSurface,
                    checkedContainerColor = colors.highlight,
                    checkedContentColor = colors.onHighlight,
                ),
            ) { Text(label) }
        }
    }
}

@Composable
private fun MonoSwitch(checked: Boolean, highlight: Boolean, enabled: Boolean) = Switch(
    enabled = enabled,
    checked = checked,
    onCheckedChange = null,
    colors = SwitchDefaults.colors(uncheckedTrackColor = plateColors(highlight).first),
    thumbContent = if (checked) {
        { Icon(Ic.check, null, Modifier.size(SwitchDefaults.IconSize)) }
    } else null,
)

@Composable
internal fun EditRow(
    app: App,
    removeLabel: String,
    onRemove: () -> Unit,
    shape: Shape,
    color: Color,
    modifier: Modifier,
    inner: Modifier,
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
            InlineIconButton(Ic.remove, removeLabel, onRemove)
            AppIcon(app, Sizes.RowLead)
            Spacer(Modifier.width(LeadGap))
            Text(app.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            trailing()
        }
    }
}
