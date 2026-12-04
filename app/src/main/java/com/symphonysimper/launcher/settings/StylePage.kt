package com.symphonysimper.launcher.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.SegmentedListItem
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.symphonysimper.launcher.Look
import com.symphonysimper.launcher.Mode
import com.symphonysimper.launcher.Screen
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.App
import com.symphonysimper.launcher.DEFAULT_SCALE
import com.symphonysimper.launcher.MAX_SCALE
import com.symphonysimper.launcher.MIN_SCALE
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.ui.AppIcon
import com.symphonysimper.launcher.ui.AppLabel
import com.symphonysimper.launcher.ui.AppLabelGap
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.theme.Scaled
import com.symphonysimper.launcher.ui.theme.Sizes
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun StylePage(session: ThemeSession, onBack: () -> Unit, openFraming: () -> Unit) {
    val wallpaper = LauncherApp.instance.wallpaper
    val notify = LocalNotify.current
    val theme = session.theme
    val mode = session.mode
    val look = theme.look(mode)
    val setLook = { next: Look -> session.theme = theme.withLook(mode, next) }
    var picking by rememberSaveable { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        session.pickFirst(uri, onReady = openFraming, onFailed = { notify(R.string.image_failed) })
    }
    PageScaffold(
        stringResource(R.string.wallpaper_style),
        onBack,
        actions = {
            ConnectedToggles(
                Mode.entries, mode,
                Modifier.width(Sizes.MinTouch * 2 + 8.dp).padding(end = 8.dp),
                height = Sizes.MinTouch,
                onSelect = { session.mode = it },
            ) { Icon(if (it == Mode.Light) Ic.sun else Ic.moon, stringResource(if (it == Mode.Light) R.string.light else R.string.dark)) }
        },
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            ThemePreview(theme, session.place, look, Modifier.align(Alignment.CenterHorizontally)) {
                if (theme.hasPicture) {
                    session.frame()
                    openFraming()
                } else {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            }
            if (theme.hasPicture && !wallpaper.ours) {
                Button(
                    onClick = wallpaper::choose,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 24.dp).height(Sizes.Control),
                ) { Text(stringResource(R.string.set_wallpaper)) }
            }
            ConnectedToggles(
                Screen.entries, session.screen,
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 16.dp),
                onSelect = { session.screen = it },
            ) { Text(stringResource(if (it == Screen.Home) R.string.target_home else R.string.target_lock)) }
            Group {
                val themed = look.themedDock || look.themedDrawer
                val rows = if (themed) 4 else 3
                SegmentedListItem(
                    onClick = { picking = true },
                    shapes = ListItemDefaults.segmentedShapes(0, rows),
                    colors = itemColors,
                    leadingContent = { SwatchLead(theme.seed(mode).takeIf { wallpaper.ours } ?: look.seed, Sizes.RowLead) },
                    trailingContent = { Icon(Ic.chevron, null) },
                ) { Title(stringResource(R.string.color)) }
                SwitchRow(1, rows, Ic.dock, stringResource(R.string.themed_dock), look.themedDock, { setLook(look.copy(themedDock = it)) })
                SwitchRow(2, rows, Ic.apps, stringResource(R.string.themed_drawer), look.themedDrawer, { setLook(look.copy(themedDrawer = it)) })
                if (themed) Lawnicons(3, rows)
            }
            LayoutSize()
        }
    }
    if (picking) {
        val colors = theme.colors[mode].orEmpty()
        ColorSheet(colors, look.seed, onChoose = { setLook(look.copy(seed = it.takeUnless { seed -> seed == colors.firstOrNull() })) }) { picking = false }
    }
}

@Composable
private fun LayoutSize() {
    val prefs = LauncherApp.instance.prefs
    val repo = LauncherApp.instance.apps
    val chosen = prefs.layoutScale
    val state = remember { SliderState(chosen, steps = ScaleSteps, trackRange = MIN_SCALE..MAX_SCALE) }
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
            Scaled(MAX_SCALE) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                        .graphicsLayer {
                            scaleX = shown.value / MAX_SCALE
                            scaleY = scaleX
                        },
                    horizontalArrangement = Arrangement.SpaceAround,
                ) { apps.forEach { PreviewCell(it, LauncherApp.instance.wallpaper.look.themedDock, Modifier.weight(1f, fill = false)) } }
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

private const val ScaleStepsPerUnit = 20f
private const val ScaleSteps = 6
private const val DefaultPercent = 100
private const val DefaultFraction = (DEFAULT_SCALE - MIN_SCALE) / (MAX_SCALE - MIN_SCALE)
private val DefaultMarkHeight = 10.dp
private val DefaultMarkWidth = 3.dp
private val TickSize = 4.dp
private const val PreviewApps = 4
private val PreviewCellWidth = 84.dp
