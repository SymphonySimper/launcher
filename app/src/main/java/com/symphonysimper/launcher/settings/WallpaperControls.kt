package com.symphonysimper.launcher.settings

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.symphonysimper.launcher.ui.theme.Sizes
import kotlin.math.abs

@Composable
internal fun RoundButton(
    icon: ImageVector,
    label: String,
    size: Dp,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceBright,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    FilledIconButton(
        onClick = onClick,
        shape = CircleShape,
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = containerColor, contentColor = contentColor),
        modifier = modifier.size(size),
    ) { Icon(icon, label, Modifier.size(Sizes.Icon)) }
}

@Composable
internal fun SystemBarIcons(lightIcons: Boolean) {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window, lightIcons) {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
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

@Composable
internal fun <T> SlidingToggle(
    options: List<T>,
    selected: T,
    modifier: Modifier = Modifier,
    height: Dp = Sizes.Control,
    onSelect: (T) -> Unit,
    content: @Composable (T) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val position = animateFloatAsState(options.indexOf(selected).toFloat(), MaterialTheme.motionScheme.defaultSpatialSpec())
    Row(
        modifier
            .height(height)
            .background(colors.surfaceContainerHighest, CircleShape)
            .drawBehind {
                val inset = SlideInset.toPx()
                val segment = size.width / options.size
                val start = segment * position.value + inset
                val pill = Size(segment - inset * 2, size.height - inset * 2)
                val x = if (layoutDirection == LayoutDirection.Rtl) size.width - start - pill.width else start
                drawRoundRect(colors.primary, Offset(x, inset), pill, CornerRadius(pill.height / 2))
            }
            .selectableGroup(),
    ) {
        options.forEachIndexed { i, option ->
            val covered by remember(i) { derivedStateOf { abs(position.value - i) < 0.5f } }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .selectable(option == selected, interactionSource = null, indication = null, role = Role.RadioButton) { onSelect(option) }
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                CompositionLocalProvider(LocalContentColor provides if (covered) colors.onPrimary else colors.onSurfaceVariant) {
                    ProvideTextStyle(MaterialTheme.typography.labelLarge) { content(option) }
                }
            }
        }
    }
}

private val SlideInset = 4.dp

@Composable
internal fun windowSize(): DpSize {
    val size = LocalWindowInfo.current.containerSize
    return with(LocalDensity.current) { DpSize(size.width.toDp(), size.height.toDp()) }
}
