package com.symphonysimper.launcher.settings

import android.app.WallpaperColors
import android.app.WallpaperManager
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.WallpaperSource
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.SplitGap
import com.symphonysimper.launcher.ui.theme.Sizes
import com.symphonysimper.launcher.ui.theme.distinctSeeds
import com.symphonysimper.launcher.ui.theme.seedSwatch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class Choice(val seed: Int, val name: String)

@Composable
internal fun StylePage(resumes: Int, onBack: () -> Unit, openWallpaper: () -> Unit) {
    val prefs = LauncherApp.instance.prefs
    val context = LocalContext.current
    val wallpaper = LauncherApp.instance.wallpaper
    val source = remember(resumes, prefs.wallpaperShown) { wallpaper.source }
    val colors by produceState<WallpaperColors?>(null, resumes, prefs.wallpaperShown) {
        value = withContext(Dispatchers.IO) {
            context.getSystemService(WallpaperManager::class.java).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
        }
    }
    PageScaffold(stringResource(R.string.wallpaper_style), onBack) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Group {
                NavRow(0, 1, Ic.image, stringResource(R.string.wallpaper), stringResource(source.label), onClick = openWallpaper)
            }
            Colors(colors)
            Spacer(Modifier.height(12.dp))
            Group {
                SwitchRow(0, 2, Ic.dock, stringResource(R.string.themed_dock), prefs.themedDock, { prefs.themedDock = it })
                SwitchRow(1, 2, Ic.apps, stringResource(R.string.themed_drawer), prefs.themedDrawer, { prefs.themedDrawer = it })
            }
        }
    }
}

private val WallpaperSource.label
    @StringRes get() = when (this) {
        WallpaperSource.Pebbles -> R.string.pebbles
        WallpaperSource.Images -> R.string.my_images
        WallpaperSource.OtherApp -> R.string.other_app_wallpaper
    }

@Composable
private fun Colors(colors: WallpaperColors?) {
    val prefs = LauncherApp.instance.prefs
    val chosen = prefs.seedColor
    val choose = { seed: Int -> prefs.seedColor = seed }
    val seeds = remember(colors) { colors?.seeds().orEmpty() }
    val basic = BasicColors.map { (seed, name) -> Choice(seed, stringResource(name)) }
    val kept = chosen.takeIf { colors != null && it !in seeds && basic.none { known -> known.seed == it } }
    val fromWallpaper = seeds.mapIndexed { i, seed -> Choice(seed, stringResource(R.string.wallpaper_color, i + 1)) } +
        listOfNotNull(kept?.let { Choice(it, stringResource(R.string.chosen_color)) })
    val cards = listOf(fromWallpaper, basic).filter { it.isNotEmpty() }
    Group(stringResource(R.string.colors)) {
        SegmentedListItem(
            onClick = { prefs.seedColor = null },
            shapes = ListItemDefaults.segmentedShapes(0, cards.size + 1),
            colors = itemColors,
            leadingContent = { RadioButton(selected = chosen == null, onClick = null) },
            supportingContent = { Text(stringResource(R.string.system_colors_about)) },
        ) { Title(stringResource(R.string.system_colors)) }
        cards.forEachIndexed { i, card ->
            Swatches(card, chosen, ListItemDefaults.segmentedShapes(i + 1, cards.size + 1).shape, choose)
        }
    }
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
                val half = SplitGap.toPx() / 2
                val piece = Size(radius * 2, radius * 2)
                val at = Offset(center.x - radius, center.y - radius)
                clipRect(bottom = center.y - half) { drawArc(top, 180f, 180f, true, at, piece) }
                clipRect(top = center.y + half, right = center.x - half) { drawArc(start, 90f, 90f, true, at, piece) }
                clipRect(top = center.y + half, left = center.x + half) { drawArc(end, 0f, 90f, true, at, piece) }
            },
    )
}

private fun WallpaperColors.seeds() = distinctSeeds(listOfNotNull(primaryColor, secondaryColor, tertiaryColor).map { it.toArgb() })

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
