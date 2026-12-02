package com.symphonysimper.launcher.settings

import android.app.WallpaperManager
import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.ui.theme.Sizes
import com.symphonysimper.launcher.ui.theme.distinctSeeds
import com.symphonysimper.launcher.ui.theme.seedSwatch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class Choice(val seed: Int, val name: String)

@Composable
internal fun ColorsPage(onBack: () -> Unit) {
    val prefs = LauncherApp.instance.prefs
    val context = LocalContext.current
    val wallpaperSeeds by produceState(emptyList<Int>()) { value = withContext(Dispatchers.IO) { wallpaperSeeds(context) } }
    val wallpaper = wallpaperSeeds.mapIndexed { i, seed -> Choice(seed, stringResource(R.string.wallpaper_color, i + 1)) }
    val basic = BasicColors.map { (seed, name) -> Choice(seed, stringResource(name)) }
    PageScaffold(stringResource(R.string.colors), onBack) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Group {
                SegmentedListItem(
                    onClick = { prefs.seedColor = null },
                    shapes = ListItemDefaults.segmentedShapes(0, 1),
                    colors = itemColors,
                    leadingContent = { RadioButton(selected = prefs.seedColor == null, onClick = null) },
                    supportingContent = { Text(stringResource(R.string.system_colors_about)) },
                ) { Title(stringResource(R.string.system_colors)) }
            }
            if (wallpaper.isNotEmpty()) {
                Group(stringResource(R.string.wallpaper_colors)) { Swatches(wallpaper, prefs.seedColor) { prefs.seedColor = it } }
            }
            Group(stringResource(R.string.basic_colors)) { Swatches(basic, prefs.seedColor) { prefs.seedColor = it } }
        }
    }
}

@Composable
private fun Swatches(choices: List<Choice>, chosen: Int?, choose: (Int) -> Unit) {
    Column(
        Modifier
            .clip(ListItemDefaults.segmentedShapes(0, 1).shape)
            .background(MaterialTheme.colorScheme.surfaceBright)
            .padding(8.dp),
    ) {
        choices.chunked(SwatchColumns).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { choice ->
                    Box(Modifier.weight(1f).padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Swatch(choice, choice.seed == chosen) { choose(choice.seed) }
                    }
                }
                repeat(SwatchColumns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Swatch(choice: Choice, selected: Boolean, onClick: () -> Unit) {
    val (top, start, end) = remember(choice.seed) { seedSwatch(choice.seed) }
    val ring = MaterialTheme.colorScheme.primary
    val selection by animateFloatAsState(if (selected) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec())
    Box(
        Modifier
            .size(Sizes.Control)
            .clip(CircleShape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = choice.name }
            .drawBehind {
                val s = selection
                val outer = size.minDimension / 2
                val stroke = RingWidth.toPx()
                if (s > 0f) drawCircle(ring, outer - stroke / 2, style = Stroke(stroke * s))
                val radius = outer - (stroke + RingGap.toPx()) * s
                val corner = Offset(center.x - radius, center.y - radius)
                val box = Size(radius * 2, radius * 2)
                drawArc(top, 180f, 180f, true, corner, box)
                drawArc(start, 90f, 90f, true, corner, box)
                drawArc(end, 0f, 90f, true, corner, box)
            },
    )
}

private fun wallpaperSeeds(context: Context): List<Int> {
    val colors = context.getSystemService(WallpaperManager::class.java).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
        ?: return emptyList()
    return distinctSeeds(listOfNotNull(colors.primaryColor, colors.secondaryColor, colors.tertiaryColor).map { it.toArgb() })
}

private const val SwatchColumns = 4
private val RingWidth = 3.dp
private val RingGap = 3.dp

private val BasicColors: List<Pair<Int, Int>> = listOf(
    0xFFD32F2F.toInt() to R.string.color_red,
    0xFFF57C00.toInt() to R.string.color_orange,
    0xFFFBC02D.toInt() to R.string.color_yellow,
    0xFF388E3C.toInt() to R.string.color_green,
    0xFF00897B.toInt() to R.string.color_teal,
    0xFF1E88E5.toInt() to R.string.color_blue,
    0xFF8E24AA.toInt() to R.string.color_purple,
    0xFFD81B60.toInt() to R.string.color_pink,
)
