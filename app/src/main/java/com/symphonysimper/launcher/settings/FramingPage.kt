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
import androidx.compose.material3.ProvideTextStyle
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.BarLook
import com.symphonysimper.launcher.Framing
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.Mode
import com.symphonysimper.launcher.WallpaperSlot
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.Screen
import com.symphonysimper.launcher.Theme
import com.symphonysimper.launcher.Tone
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.BarScrims
import com.symphonysimper.launcher.ui.IconLabel
import com.symphonysimper.launcher.ui.SystemBarIcons
import com.symphonysimper.launcher.ui.bottomGap
import com.symphonysimper.launcher.ui.theme.Elevation
import com.symphonysimper.launcher.ui.theme.Sizes
import com.symphonysimper.launcher.ui.theme.isDark
import org.json.JSONObject

@Composable
internal fun FramingPage(session: ThemeSession, onBack: () -> Unit, onDone: (Theme) -> Unit) {
    val start = session.framing ?: return
    val notify = LocalNotify.current
    val slot = session.slot
    var local by rememberSaveable(stateSaver = ThemeSaver) { mutableStateOf(start) }
    val framing = rememberSaveable { mutableStateOf(local.framing(slot)) }
    val moved by remember { derivedStateOf { framing.value != local.framing(slot) } }
    val resettable by remember { derivedStateOf { slot != WallpaperSlot.HomeLight && (local.hasOwn(slot) || moved) } }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        session.storePicture(uri) { pictureId ->
            pictureId ?: return@storePicture notify(R.string.image_failed, failed = true)
            local = local.withPicture(slot, pictureId)
            framing.value = Framing()
        }
    }

    val window = LocalWindowInfo.current.containerSize
    val photo = LauncherApp.instance.pictures.picture(local, slot) ?: return
    val seed = local.seed(slot.mode)
    val image = rememberPicture(photo, window)
    val tones = rememberPreviewTones(photo, framing, seed, slot.screen)
    val statusBar = tones?.statusBar ?: image?.statusBar ?: BarLook(if (MaterialTheme.colorScheme.isDark) Tone.Light else Tone.Dark)
    val navigationBar = tones?.navigationBar ?: BarLook(statusBar.tone)
    val clock = tones?.clock?.takeIf { slot.screen == Screen.Home } ?: statusBar.tone
    SystemBarIcons(statusBar.tone, navigationBar.tone)

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        if (image != null) {
            FramedImage(image.bitmap, framing)
            ModeTheme(seed, slot.mode == Mode.Dark) {
                BarScrims(statusBar, navigationBar)
                MiniClock(
                    slot.screen,
                    clock == Tone.Light,
                    Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(top = Sizes.Control + ClockBelowBar),
                )
            }
        }

        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundButton(Ic.back, stringResource(R.string.back), size = Sizes.Control, modifier = Modifier.shadow(Elevation.Level2, CircleShape), onClick = onBack)
            Chip(stringResource(R.string.place_tag, stringResource(slot.mode.label), stringResource(slot.screen.label)))
            Spacer(Modifier.weight(1f))
            if (resettable) {
                val use = if (local.fallback(slot)?.screen == slot.screen) R.string.use_light else R.string.use_home
                FloatPill(Ic.undo, stringResource(use), Modifier.height(Sizes.MinTouch)) {
                    local = local.withoutOwn(slot)
                    framing.value = local.framing(slot)
                }
            }
        }

        SnackbarAnchor(Modifier.align(Alignment.BottomCenter)) {
            Column(
                Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = 12.dp, end = 12.dp, bottom = bottomGap()),
            ) {
                val borrowed = !local.owns(slot) && !local.hasOwn(slot) && !moved
                val hint = when {
                    !borrowed -> R.string.framing_hint
                    local.fallback(slot)?.screen == slot.screen -> R.string.same_as_light
                    else -> R.string.same_as_home
                }
                Chip(stringResource(hint), Modifier.align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FloatPill(Ic.image, stringResource(R.string.change), Modifier.weight(1f).height(Sizes.ControlLarge)) {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                    RoundButton(
                        Ic.check,
                        stringResource(R.string.done),
                        size = Sizes.ControlLarge,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.shadow(Elevation.Level2, CircleShape),
                    ) {
                        val now = framing.value
                        onDone(if (now == local.framing(slot)) local else local.withFraming(slot, now))
                    }
                }
            }
        }
    }
}

@Composable
private fun Chip(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        modifier = modifier
            .shadow(Elevation.Level2, CircleShape)
            .background(MaterialTheme.colorScheme.surfaceBright, CircleShape)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

@Composable
private fun FloatPill(
    icon: ImageVector,
    text: String,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceBright, contentColor = MaterialTheme.colorScheme.onSurface),
        contentPadding = PaddingValues(horizontal = 16.dp),
        modifier = modifier.shadow(Elevation.Level2, CircleShape),
    ) { ProvideTextStyle(MaterialTheme.typography.bodyMedium) { IconLabel(icon, text) } }
}

private val ClockBelowBar = 32.dp

private val ThemeSaver = Saver<Theme, String>(
    save = { it.toStoredJson().toString() },
    restore = { Theme.fromStoredJson(JSONObject(it)) },
)

private val Mode.label get() = if (this == Mode.Light) R.string.light else R.string.dark

private val Screen.label get() = if (this == Screen.Home) R.string.target_home else R.string.target_lock
