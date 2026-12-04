package com.symphonysimper.launcher.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.Framing
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.Mode
import com.symphonysimper.launcher.Place
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.Screen
import com.symphonysimper.launcher.Theme
import com.symphonysimper.launcher.Tone
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.IconLabel
import com.symphonysimper.launcher.ui.SplitGap
import com.symphonysimper.launcher.ui.splitPill
import com.symphonysimper.launcher.ui.theme.Sizes
import com.symphonysimper.launcher.ui.theme.isDark
import org.json.JSONObject

@Composable
internal fun FramingPage(session: ThemeSession, onBack: () -> Unit, onDone: (Theme) -> Unit) {
    val start = session.framing ?: return
    val notify = LocalNotify.current
    val place = session.place
    var local by rememberSaveable(stateSaver = ThemeSaver) { mutableStateOf(start) }
    val framing = rememberSaveable { mutableStateOf(local.framing(place)) }
    val moved by remember { derivedStateOf { framing.value != local.framing(place) } }
    val resettable by remember { derivedStateOf { place != Place.HomeLight && (local.hasOwn(place) || moved) } }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        val stamp = local.nextStamp()
        session.storePicture(stamp, uri) { stored ->
            if (!stored) return@storePicture notify(R.string.image_failed)
            local = local.withPicture(place, stamp)
            framing.value = Framing()
        }
    }

    val window = LocalWindowInfo.current.containerSize
    val photo = LauncherApp.instance.themes.picture(local, place) ?: return
    val seed = local.seed(place.mode)
    val image = rememberPicture(photo, window)
    val clock = rememberClockTone(photo, framing, seed, place.screen)
    SystemBarIcons(lightIcons = image?.darkUnderStatusBar ?: MaterialTheme.colorScheme.isDark)

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        if (image != null) {
            FramedImage(image.bitmap, framing)
            ModeTheme(seed, place.mode == Mode.Dark) {
                MiniClock(
                    place.screen,
                    clock?.let { it == Tone.Light } ?: image.darkUnderStatusBar,
                    Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(top = Sizes.Control + ClockBelowBar),
                )
            }
        }

        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundButton(Ic.back, stringResource(R.string.back), size = Sizes.Control, onClick = onBack)
            Chip(stringResource(R.string.place_tag, stringResource(place.mode.label), stringResource(place.screen.label)))
            Spacer(Modifier.weight(1f))
            if (resettable) {
                val use = if (local.fallback(place)?.screen == place.screen) R.string.use_light else R.string.use_home
                FloatPill(Ic.undo, stringResource(use), CircleShape, primary = false, Modifier.height(Sizes.MinTouch)) {
                    local = local.withoutOwn(place)
                    framing.value = local.framing(place)
                }
            }
        }

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(start = 12.dp, end = 12.dp, bottom = Sizes.ThumbLift),
        ) {
            val borrowed = !local.owns(place) && !local.hasOwn(place) && !moved
            val hint = when {
                !borrowed -> R.string.framing_hint
                local.fallback(place)?.screen == place.screen -> R.string.same_as_light
                else -> R.string.same_as_home
            }
            Chip(stringResource(hint), Modifier.align(Alignment.CenterHorizontally))
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(SplitGap)) {
                val labels = listOf(stringResource(R.string.change), stringResource(R.string.done))
                FloatPill(Ic.image, labels[0], splitPill(end = false), primary = false, Modifier.weight(1f).height(Sizes.ControlLarge), labels) {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                FloatPill(Ic.check, labels[1], splitPill(start = false), primary = true, Modifier.weight(1f).height(Sizes.ControlLarge), labels) {
                    val now = framing.value
                    onDone(if (now == local.framing(place)) local else local.withFraming(place, now))
                }
            }
        }
    }
}

@Composable
private fun Chip(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        modifier = modifier
            .shadow(FloatShadow, CircleShape)
            .background(MaterialTheme.colorScheme.surfaceBright, CircleShape)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

@Composable
private fun FloatPill(
    icon: ImageVector,
    text: String,
    shape: Shape,
    primary: Boolean,
    modifier: Modifier,
    group: List<String> = listOf(text),
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (primary) colors.primary else colors.surfaceBright,
            contentColor = if (primary) colors.onPrimary else colors.onSurface,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp),
        modifier = modifier.shadow(FloatShadow, shape),
    ) { IconLabel(icon, text, group) }
}

private val ClockBelowBar = 32.dp

private val ThemeSaver = Saver<Theme, String>(
    save = { it.toJson().toString() },
    restore = { Theme.fromJson(JSONObject(it)) },
)

private val Mode.label get() = if (this == Mode.Light) R.string.light else R.string.dark

private val Screen.label get() = if (this == Screen.Home) R.string.target_home else R.string.target_lock
