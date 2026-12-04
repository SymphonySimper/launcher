package com.symphonysimper.launcher.settings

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
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.Shuffle
import com.symphonysimper.launcher.ui.AppIcon
import com.symphonysimper.launcher.ui.AppLabel
import com.symphonysimper.launcher.ui.AppLabelGap
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.theme.Scaled
import com.symphonysimper.launcher.ui.theme.Sizes
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun StylePage(onBack: () -> Unit, openThemes: () -> Unit) {
    val prefs = LauncherApp.instance.prefs
    val wallpaper = LauncherApp.instance.wallpaper
    val active = prefs.activeTheme?.takeIf { wallpaper.ours }
    PageScaffold(stringResource(R.string.wallpaper_style), onBack) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Group {
                NavRow(
                    0, 2,
                    lead = { if (active != null) ThemeThumb(active, Sizes.RowLead, MaterialTheme.colorScheme.surfaceBright, null, null) else Lead(Ic.image) },
                    title = stringResource(R.string.themes),
                    description = active?.name ?: stringResource(R.string.other_app_wallpaper),
                    onClick = openThemes,
                )
                ShuffleCard()
            }
            LayoutSize()
        }
    }
}

@Composable
private fun ShuffleCard() {
    val prefs = LauncherApp.instance.prefs
    Column(
        Modifier
            .background(MaterialTheme.colorScheme.surfaceBright, ListItemDefaults.segmentedShapes(1, 2).shape)
            .padding(16.dp),
    ) {
        Title(stringResource(R.string.shuffle))
        Text(stringResource(R.string.shuffle_about), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        ConnectedToggles(Shuffle.entries, prefs.shuffle, Modifier.fillMaxWidth(), onSelect = { prefs.shuffle = it }) {
            Text(stringResource(it.label), maxLines = 1)
        }
    }
}

private val Shuffle.label get() = when (this) {
    Shuffle.Off -> R.string.shuffle_off
    Shuffle.Hourly -> R.string.shuffle_hourly
    Shuffle.Daily -> R.string.shuffle_daily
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
