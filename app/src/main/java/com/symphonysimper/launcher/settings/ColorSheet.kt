package com.symphonysimper.launcher.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.ui.SplitGap
import com.symphonysimper.launcher.ui.theme.Sizes
import com.symphonysimper.launcher.ui.theme.hueRainbow
import com.symphonysimper.launcher.ui.theme.hueSeed
import com.symphonysimper.launcher.ui.theme.pageBackground
import com.symphonysimper.launcher.ui.theme.seedHue
import com.symphonysimper.launcher.ui.theme.seedSwatch
import kotlin.math.roundToInt

private class Choice(val seed: Int, val name: String)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ColorSheet(pictureColors: List<Int>, chosen: Int?, onChoose: (Int) -> Unit, onDismiss: () -> Unit) {
    val shown = chosen ?: pictureColors.firstOrNull()
    val basic = BasicColors.map { (seed, name) -> Choice(seed, stringResource(name)) }
    val fromPicture = pictureColors.mapIndexed { i, seed -> Choice(seed, stringResource(R.string.wallpaper_color, i + 1)) }
    val custom = shown != null && shown !in pictureColors && basic.none { it.seed == shown }
    val cards = listOf(fromPicture, basic).filter { it.isNotEmpty() }
    val rows = cards.size + 1
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.pageBackground) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 12.dp, end = 12.dp, bottom = Sizes.ThumbLift)) {
            Text(
                stringResource(R.string.color),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(start = 16.dp, bottom = 20.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                cards.forEachIndexed { i, card ->
                    Swatches(card, shown, ListItemDefaults.segmentedShapes(i, rows).shape, onChoose)
                }
                CustomColor(shown, custom, ListItemDefaults.segmentedShapes(rows - 1, rows).shape, onChoose)
            }
        }
    }
}

@Composable
private fun CustomColor(chosen: Int?, selected: Boolean, shape: Shape, choose: (Int) -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    val hue = remember(chosen, primary) { seedHue(chosen ?: primary.toArgb()) }
    val state = remember { SliderState(hue, trackRange = 0f..FullCircle) }
    LaunchedEffect(hue) { if (!state.isDragging) state.value = hue }
    val swatches = remember { arrayOfNulls<List<Color>>(FullCircle.toInt()) }
    val name = stringResource(R.string.custom_color)
    Row(
        Modifier
            .background(MaterialTheme.colorScheme.surfaceBright, shape)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f).padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
            Swatch(
                name,
                selected,
                pieces = {
                    val at = state.value.roundToInt().mod(FullCircle.toInt())
                    swatches[at] ?: seedSwatch(hueSeed(at.toFloat())).also { swatches[at] = it }
                },
                onClick = { choose(hueSeed(state.value)) },
            )
        }
        Slider(
            state,
            onValueChange = { state.value = it },
            onValueChangeFinished = { choose(hueSeed(state.value)) },
            modifier = Modifier
                .weight(SwatchColumns - 1f)
                .padding(end = 8.dp)
                .semantics { contentDescription = name },
            track = { HueTrack(it) },
        )
    }
}

@Composable
private fun HueTrack(state: SliderState) {
    val rainbow = remember { hueRainbow() }
    Spacer(
        Modifier
            .fillMaxWidth()
            .height(TrackHeight)
            .drawWithCache {
                val rtl = layoutDirection == LayoutDirection.Rtl
                val brush = Brush.horizontalGradient(if (rtl) rainbow.asReversed() else rainbow)
                val path = Path()
                val outer = CornerRadius(size.height / 2)
                val inner = CornerRadius(TrackInsideCorner.toPx())
                val gap = ThumbGap.toPx()
                onDrawBehind {
                    val fraction = state.coercedValueAsFraction
                    val x = size.width * if (rtl) 1 - fraction else fraction
                    path.rewind()
                    if (x - gap > 0f) {
                        path.addRoundRect(RoundRect(0f, 0f, x - gap, size.height, outer, inner, inner, outer))
                    }
                    if (x + gap < size.width) {
                        path.addRoundRect(RoundRect(x + gap, 0f, size.width, size.height, inner, outer, outer, inner))
                    }
                    drawPath(path, brush)
                }
            },
    )
}

@Composable
private fun Swatches(choices: List<Choice>, chosen: Int?, shape: Shape, choose: (Int) -> Unit) {
    Column(
        Modifier
            .background(MaterialTheme.colorScheme.surfaceBright, shape)
            .padding(8.dp),
    ) {
        choices.chunked(SwatchColumns).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { choice ->
                    Box(Modifier.weight(1f).padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        val pieces = remember(choice.seed) { seedSwatch(choice.seed) }
                        Swatch(choice.name, choice.seed == chosen, { pieces }) { choose(choice.seed) }
                    }
                }
                repeat(SwatchColumns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Swatch(name: String, selected: Boolean, pieces: () -> List<Color>, onClick: () -> Unit) {
    val ring = MaterialTheme.colorScheme.primary
    val selection by animateFloatAsState(if (selected) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec())
    Box(
        Modifier
            .size(Sizes.Control)
            .clip(CircleShape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name }
            .drawBehind {
                val s = selection
                val outer = size.minDimension / 2
                val stroke = RingWidth.toPx()
                if (s > 0f) drawCircle(ring, outer - stroke / 2, style = Stroke(stroke * s))
                drawSwatch(pieces(), outer - (stroke + RingGap.toPx()) * s)
            },
    )
}

@Composable
internal fun SwatchLead(seed: Int?, size: Dp) {
    val fallback = MaterialTheme.colorScheme.primary
    val pieces = remember(seed, fallback) { seedSwatch(seed ?: fallback.toArgb()) }
    Spacer(Modifier.size(size).drawBehind { drawSwatch(pieces, this.size.minDimension / 2) })
}

private fun DrawScope.drawSwatch(pieces: List<Color>, radius: Float) {
    val (top, start, end) = pieces
    val half = SplitGap.toPx() / 2
    val piece = Size(radius * 2, radius * 2)
    val at = Offset(center.x - radius, center.y - radius)
    clipRect(bottom = center.y - half) { drawArc(top, 180f, 180f, true, at, piece) }
    clipRect(top = center.y + half, right = center.x - half) { drawArc(start, 90f, 90f, true, at, piece) }
    clipRect(top = center.y + half, left = center.x + half) { drawArc(end, 0f, 90f, true, at, piece) }
}

private const val SwatchColumns = 4
private const val FullCircle = 360f
private val RingWidth = 3.dp
private val RingGap = 3.dp
private val TrackHeight = 16.dp
private val TrackInsideCorner = 2.dp
private val ThumbGap = 8.dp

private val BasicColors: List<Pair<Int, Int>> = listOf(
    0xFFD32F2F.toInt() to R.string.color_red,
    0xFFF57C00.toInt() to R.string.color_orange,
    0xFFFBC02D.toInt() to R.string.color_yellow,
    0xFF757D01.toInt() to R.string.color_olive,
    0xFF388E3C.toInt() to R.string.color_green,
    0xFF00897B.toInt() to R.string.color_teal,
    0xFF00829C.toInt() to R.string.color_cyan,
    0xFF1E88E5.toInt() to R.string.color_blue,
    0xFF746CC7.toInt() to R.string.color_indigo,
    0xFF8E24AA.toInt() to R.string.color_purple,
    0xFFB05992.toInt() to R.string.color_magenta,
    0xFFD81B60.toInt() to R.string.color_pink,
)
