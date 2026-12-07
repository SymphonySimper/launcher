package com.symphonysimper.launcher.settings

import com.symphonysimper.launcher.ui.theme.accent
import com.symphonysimper.launcher.ui.theme.onAccent
import com.symphonysimper.launcher.ui.theme.plateColors
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.ui.theme.Sizes
import kotlin.math.abs

@Composable
internal fun <T> SlidingToggle(
    options: List<T>,
    selected: T?,
    modifier: Modifier = Modifier,
    height: Dp = Sizes.Control,
    onSelect: (T) -> Unit,
    content: @Composable (option: T, chosen: Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val track = plateColors().first
    val motion = MaterialTheme.motionScheme
    val index = options.indexOf(selected)
    val position = remember { Animatable(index.coerceAtLeast(0).toFloat()) }
    val shown = animateFloatAsState(if (index < 0) 0f else 1f, motion.fastEffectsSpec())
    val slide = motion.defaultSpatialSpec<Float>()
    LaunchedEffect(index) {
        when {
            index < 0 -> Unit
            shown.value < 0.5f -> position.snapTo(index.toFloat())
            else -> position.animateTo(index.toFloat(), slide)
        }
    }
    Row(
        modifier
            .height(height)
            .background(track, CircleShape)
            .drawBehind {
                val inset = SlideInset.toPx()
                val segment = size.width / options.size
                val start = segment * position.value + inset
                val pill = Size(segment - inset * 2, size.height - inset * 2)
                val x = if (layoutDirection == LayoutDirection.Rtl) size.width - start - pill.width else start
                drawRoundRect(colors.accent, Offset(x, inset), pill, CornerRadius(pill.width.coerceAtMost(pill.height) / 2), alpha = shown.value)
            }
            .selectableGroup(),
    ) {
        options.forEachIndexed { i, option ->
            val near by remember(i) { derivedStateOf { abs(position.value - i) < 0.5f } }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .selectable(option == selected, interactionSource = null, indication = null, role = Role.RadioButton) { onSelect(option) }
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                val covered = index >= 0 && near
                CompositionLocalProvider(LocalContentColor provides if (covered) colors.onAccent else colors.onSurfaceVariant) {
                    ProvideTextStyle(MaterialTheme.typography.labelLarge) { content(option, covered) }
                }
            }
        }
    }
}

private val SlideInset = 4.dp
