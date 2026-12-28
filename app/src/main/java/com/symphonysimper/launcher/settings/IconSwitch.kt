package com.symphonysimper.launcher.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.ui.theme.Sizes
import com.symphonysimper.launcher.ui.theme.highlight
import com.symphonysimper.launcher.ui.theme.onHighlight
import com.symphonysimper.launcher.ui.theme.raised
import kotlin.math.abs

@Composable
internal fun <T> IconSwitch(
    options: List<T>,
    chosen: T,
    icon: (T) -> ImageVector,
    label: @Composable (T) -> String,
    onChoose: (T) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val thumb = colors.highlight
    val position = animateFloatAsState(options.indexOf(chosen).toFloat(), MaterialTheme.motionScheme.fastSpatialSpec(), label = "thumb")
    Row(
        Modifier
            .background(colors.raised, CircleShape)
            .drawBehind {
                val x = size.height * (position.value + 0.5f)
                val center = Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - x else x, size.height / 2)
                drawCircle(thumb, size.height / 2 - ThumbInset.toPx(), center)
            }
            .selectableGroup(),
    ) {
        options.forEachIndexed { i, option ->
            val covered by remember(i) { derivedStateOf { abs(position.value - i) < 0.5f } }
            Box(
                Modifier
                    .size(Sizes.MinTouch)
                    .selectable(option == chosen, interactionSource = null, indication = null, role = Role.RadioButton) { onChoose(option) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon(option), label(option), tint = if (covered) colors.onHighlight else colors.onSurfaceVariant)
            }
        }
    }
}

private val ThumbInset = 4.dp
