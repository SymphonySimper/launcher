package com.symphonysimper.launcher.settings

import android.app.WallpaperColors
import android.app.WallpaperManager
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.symphonysimper.launcher.App
import com.symphonysimper.launcher.DEFAULT_SCALE
import com.symphonysimper.launcher.LAWNICONS_URL
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.Screen
import com.symphonysimper.launcher.launch
import com.symphonysimper.launcher.openUrl
import com.symphonysimper.launcher.ui.AppIcon
import com.symphonysimper.launcher.ui.AppLabel
import com.symphonysimper.launcher.ui.AppLabelGap
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.SplitGap
import com.symphonysimper.launcher.ui.theme.Scaled
import com.symphonysimper.launcher.ui.theme.Sizes
import com.symphonysimper.launcher.ui.theme.distinctSeeds
import com.symphonysimper.launcher.ui.theme.hueRainbow
import com.symphonysimper.launcher.ui.theme.hueSeed
import com.symphonysimper.launcher.ui.theme.seedHue
import com.symphonysimper.launcher.ui.theme.seedSwatch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class Choice(val seed: Int, val name: String)

@Composable
internal fun StylePage(resumes: Int, onBack: () -> Unit, openWallpaper: () -> Unit) {
    val prefs = LauncherApp.instance.prefs
    val context = LocalContext.current
    val wallpaper = LauncherApp.instance.wallpaper
    val ours = remember(resumes, prefs.home.id) { wallpaper.isOurs(Screen.Home) }
    val seeds by produceState<List<Int>?>(null, resumes, prefs.home.shown) {
        value = withContext(Dispatchers.IO) {
            context.getSystemService(WallpaperManager::class.java).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)?.seeds().orEmpty()
        }
    }
    PageScaffold(stringResource(R.string.wallpaper_style), onBack) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Group {
                NavRow(0, 1, Ic.image, stringResource(R.string.wallpaper), stringResource(if (ours) R.string.my_images else R.string.other_app_wallpaper), onClick = openWallpaper)
            }
            Colors(seeds)
            Spacer(Modifier.height(12.dp))
            Group {
                val themed = prefs.themedDock || prefs.themedDrawer
                val rows = if (themed) 3 else 2
                SwitchRow(0, rows, Ic.dock, stringResource(R.string.themed_dock), prefs.themedDock, { prefs.themedDock = it })
                SwitchRow(1, rows, Ic.apps, stringResource(R.string.themed_drawer), prefs.themedDrawer, { prefs.themedDrawer = it })
                if (themed) Lawnicons()
            }
            LayoutSize()
        }
    }
}

@Composable
private fun Lawnicons() {
    val context = LocalContext.current
    val apps = LauncherApp.instance.apps
    val installed = stringResource(R.string.installed).takeIf { apps.iconPack != null }
    NavRow(2, 3, { BadgeLead(Ic.lawnicons, installed) }, stringResource(R.string.lawnicons), stringResource(R.string.lawnicons_about), Ic.openInNew) {
        apps.ofPackage(apps.iconPack)?.let { context.launch(it) } ?: context.openUrl(LAWNICONS_URL.toUri())
    }
}

@Composable
private fun Colors(seeds: List<Int>?) {
    val prefs = LauncherApp.instance.prefs
    val chosen = prefs.seedColor
    val choose = { seed: Int -> prefs.seedColor = seed }
    val basic = BasicColors.map { (seed, name) -> Choice(seed, stringResource(name)) }
    val fromWallpaper = seeds.orEmpty().mapIndexed { i, seed -> Choice(seed, stringResource(R.string.wallpaper_color, i + 1)) }
    val custom = seeds != null && chosen != null && chosen !in seeds && basic.none { it.seed == chosen }
    val cards = listOf(fromWallpaper, basic).filter { it.isNotEmpty() }
    val rows = cards.size + 2
    Group(stringResource(R.string.colors)) {
        SegmentedListItem(
            onClick = { prefs.seedColor = null },
            shapes = ListItemDefaults.segmentedShapes(0, rows),
            colors = itemColors,
            leadingContent = { RadioButton(selected = chosen == null, onClick = null) },
            supportingContent = { Text(stringResource(R.string.system_colors_about)) },
        ) { Title(stringResource(R.string.system_colors)) }
        cards.forEachIndexed { i, card ->
            Swatches(card, chosen, ListItemDefaults.segmentedShapes(i + 1, rows).shape, choose)
        }
        CustomColor(chosen, custom, ListItemDefaults.segmentedShapes(rows - 1, rows).shape, choose)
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
                val (top, start, end) = pieces()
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

@Composable
private fun LayoutSize() {
    val prefs = LauncherApp.instance.prefs
    val repo = LauncherApp.instance.apps
    val chosen = prefs.layoutScale
    val state = remember { SliderState(chosen, steps = ScaleSteps, trackRange = MinScale..MaxScale) }
    LaunchedEffect(chosen) { if (!state.isDragging) state.value = chosen }
    val shown = animateFloatAsState(state.value, MaterialTheme.motionScheme.fastSpatialSpec())
    val apps = remember(repo.all, prefs.dock) { prefs.dock.mapNotNull(repo::find).ifEmpty { repo.all }.take(PreviewApps) }
    val name = stringResource(R.string.layout_size)
    Group(name) {
        Column(
            Modifier
                .background(MaterialTheme.colorScheme.surfaceBright, ListItemDefaults.segmentedShapes(0, 1).shape)
                .padding(8.dp),
        ) {
            Scaled(MaxScale) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                        .graphicsLayer {
                            scaleX = shown.value / MaxScale
                            scaleY = scaleX
                        },
                    horizontalArrangement = Arrangement.SpaceAround,
                ) { apps.forEach { PreviewCell(it, prefs.themedDock, Modifier.weight(1f, fill = false)) } }
            }
            val percent = (state.value * 100).roundToInt()
            val described = if (percent == DefaultPercent) stringResource(R.string.size_default, percent) else stringResource(R.string.size_percent, percent)
            Slider(
                state,
                onValueChange = { state.value = it },
                onValueChangeFinished = { prefs.layoutScale = (state.value * ScaleStepsPerUnit).roundToInt() / ScaleStepsPerUnit },
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .semantics {
                        contentDescription = name
                        stateDescription = described
                    },
                track = { DefaultMarkedTrack(it) },
            )
        }
    }
}

@Composable
private fun DefaultMarkedTrack(state: SliderState) {
    SliderDefaults.Track(
        state,
        drawTick = { offset, color ->
            val inset = size.height / 2
            val along = inset + (size.width - inset * 2) * DefaultFraction
            val mark = if (layoutDirection == LayoutDirection.Rtl) size.width - along else along
            if (abs(offset.x - mark) < 1f) {
                val half = DefaultMarkHeight.toPx() / 2
                drawLine(color, Offset(offset.x, center.y - half), Offset(offset.x, center.y + half), DefaultMarkWidth.toPx(), StrokeCap.Round)
            } else {
                drawCircle(color, TickSize.toPx() / 2, offset)
            }
        },
    )
}

@Composable
private fun PreviewCell(app: App, themed: Boolean, modifier: Modifier) {
    Column(modifier.width(PreviewCellWidth), horizontalAlignment = Alignment.CenterHorizontally) {
        AppIcon(app, Sizes.AppIcon, themed = themed)
        Spacer(Modifier.height(AppLabelGap))
        AppLabel(app.label)
    }
}

private fun WallpaperColors.seeds() = distinctSeeds(listOfNotNull(primaryColor, secondaryColor, tertiaryColor).map { it.toArgb() })

private const val SwatchColumns = 4
private const val MinScale = 0.75f
private const val MaxScale = 1.1f
private const val ScaleStepsPerUnit = 20f
private const val ScaleSteps = 6
private const val DefaultPercent = 100
private const val DefaultFraction = (DEFAULT_SCALE - MinScale) / (MaxScale - MinScale)
private val DefaultMarkHeight = 10.dp
private val DefaultMarkWidth = 3.dp
private val TickSize = 4.dp
private const val PreviewApps = 4
private val PreviewCellWidth = 84.dp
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
