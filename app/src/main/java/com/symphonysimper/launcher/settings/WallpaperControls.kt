package com.symphonysimper.launcher.settings

import android.app.Activity
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.core.view.WindowCompat
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.theme.Sizes

private val JointCorner = 4.dp

internal fun splitPill(start: Boolean = true, end: Boolean = true): Shape {
    val round = CornerSize(50)
    val joint = CornerSize(JointCorner)
    return RoundedCornerShape(
        topStart = if (start) round else joint,
        topEnd = if (end) round else joint,
        bottomEnd = if (end) round else joint,
        bottomStart = if (start) round else joint,
    )
}

private val FloatShadow = 3.dp

@Composable
internal fun RoundButton(
    icon: ImageVector,
    label: String,
    size: Dp,
    shape: Shape = CircleShape,
    containerColor: Color = MaterialTheme.colorScheme.surfaceBright,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    FilledIconButton(
        onClick = onClick,
        shape = shape,
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = containerColor, contentColor = contentColor),
        modifier = Modifier.size(size).shadow(FloatShadow, shape),
    ) { Icon(icon, label, Modifier.size(Sizes.Icon)) }
}

private val PillPadding = 4.dp

internal enum class Source(val icon: ImageVector, @StringRes val label: Int) {
    Pebbles(Ic.shapes, R.string.pebbles),
    Images(Ic.image, R.string.my_images),
}

@Composable
internal fun SourcePicker(selected: Source, modifier: Modifier, onSelect: (Source) -> Unit) {
    val position = animateFloatAsState(selected.ordinal.toFloat(), MaterialTheme.motionScheme.defaultSpatialSpec())
    val highlight = MaterialTheme.colorScheme.secondaryContainer
    Row(
        modifier
            .shadow(FloatShadow, CircleShape)
            .background(MaterialTheme.colorScheme.surfaceBright)
            .drawBehind {
                val gap = PillPadding.toPx()
                val count = Source.entries.size
                val item = (size.width - gap * (count + 1)) / count
                val start = gap + position.value.coerceIn(0f, count - 1f) * (item + gap)
                val left = if (layoutDirection == LayoutDirection.Ltr) start else size.width - start - item
                val height = size.height - 2 * gap
                drawRoundRect(highlight, Offset(left, gap), Size(item, height), CornerRadius(height / 2))
            }
            .padding(PillPadding),
        horizontalArrangement = Arrangement.spacedBy(PillPadding),
    ) {
        Source.entries.forEach { source ->
            SourceButton(stringResource(source.label), source.icon, checked = source == selected) { onSelect(source) }
        }
    }
}

internal enum class Slot(val icon: ImageVector, @StringRes val label: Int) {
    Light(Ic.sun, R.string.light),
    Same(Ic.link, R.string.same_image),
    Dark(Ic.moon, R.string.dark),
}

@Composable
internal fun SlotPicker(slots: List<Slot>, selected: Slot, joinedEnd: Boolean, onSelect: (Slot) -> Unit) {
    val shape = splitPill(end = !joinedEnd)
    val position = animateFloatAsState(slots.indexOf(selected).toFloat(), MaterialTheme.motionScheme.defaultSpatialSpec())
    val highlight = MaterialTheme.colorScheme.secondaryContainer
    val path = remember { Path() }
    Row(
        Modifier
            .height(Sizes.ControlLarge)
            .shadow(FloatShadow, shape)
            .background(MaterialTheme.colorScheme.surfaceBright)
            .drawBehind {
                val last = slots.lastIndex.toFloat()
                val at = position.value.coerceIn(0f, last)
                val gap = PillPadding.toPx()
                val item = Sizes.Control.toPx()
                val start = gap + at * (item + gap)
                val left = if (layoutDirection == LayoutDirection.Ltr) start else size.width - start - item
                val round = CornerRadius(item / 2)
                val end = if (joinedEnd) CornerRadius(lerp(item / 2, JointCorner.toPx(), (at - last + 1).coerceIn(0f, 1f))) else round
                val (leftCorner, rightCorner) = if (layoutDirection == LayoutDirection.Ltr) round to end else end to round
                path.reset()
                path.addRoundRect(
                    RoundRect(left, gap, left + item, size.height - gap, leftCorner, rightCorner, rightCorner, leftCorner),
                )
                drawPath(path, highlight)
            }
            .padding(PillPadding),
        horizontalArrangement = Arrangement.spacedBy(PillPadding),
    ) {
        slots.forEach { slot -> PillToggle(slot.icon, stringResource(slot.label), checked = slot == selected) { onSelect(slot) } }
    }
}

@Composable
internal fun SystemBarIcons(lightIcons: Boolean) {
    val view = LocalView.current
    DisposableEffect(lightIcons) {
        val window = (view.context as Activity).window
        val bars = WindowCompat.getInsetsController(window, view)
        val status = bars.isAppearanceLightStatusBars
        val navigation = bars.isAppearanceLightNavigationBars
        bars.isAppearanceLightStatusBars = !lightIcons
        bars.isAppearanceLightNavigationBars = !lightIcons
        onDispose {
            bars.isAppearanceLightStatusBars = status
            bars.isAppearanceLightNavigationBars = navigation
        }
    }
}

private val PillShapes @Composable get() = ToggleButtonShapes(CircleShape, ToggleButtonDefaults.pressedShape, CircleShape)

@Composable
private fun pillColors() = ToggleButtonDefaults.colors(
    containerColor = Color.Transparent,
    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    checkedContainerColor = Color.Transparent,
    checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
)

@Composable
private fun RowScope.SourceButton(text: String, icon: ImageVector, checked: Boolean, onClick: () -> Unit) {
    ToggleButton(
        checked = checked,
        onCheckedChange = { onClick() },
        shapes = PillShapes,
        colors = pillColors(),
        modifier = Modifier.weight(1f).fillMaxHeight().semantics { role = Role.RadioButton },
    ) {
        Icon(icon, null, Modifier.size(ToggleButtonDefaults.IconSize))
        Spacer(Modifier.width(ToggleButtonDefaults.IconSpacing))
        Text(text, maxLines = 1)
    }
}

@Composable
private fun PillToggle(icon: ImageVector, label: String, checked: Boolean, onClick: () -> Unit) {
    ToggleButton(
        checked = checked,
        onCheckedChange = { onClick() },
        shapes = PillShapes,
        colors = pillColors(),
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier.width(Sizes.Control).fillMaxHeight().semantics { role = Role.RadioButton },
    ) { Icon(icon, label, Modifier.size(Sizes.Icon)) }
}
