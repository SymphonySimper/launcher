package com.symphonysimper.launcher.settings

import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.CENTERED
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.goHome
import com.symphonysimper.launcher.isDarkMode
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.SplitGap
import com.symphonysimper.launcher.ui.theme.Sizes
import com.symphonysimper.launcher.ui.theme.isDark
import kotlinx.coroutines.launch

@Composable
internal fun WallpaperPage(resumes: Int, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = LauncherApp.instance.prefs
    val notify = LocalNotify.current
    val wallpaper = LauncherApp.instance.wallpaper
    val ours = remember(resumes, prefs.wallpaperId) { wallpaper.isOurs }
    var showDark by rememberSaveable { mutableStateOf(context.isDarkMode()) }
    var images by rememberSaveable { mutableStateOf(prefs.wallpaperImages) }
    var sameImage by rememberSaveable { mutableStateOf(prefs.sameImage) }
    var picks by rememberSaveable { mutableIntStateOf(0) }
    val lightPan = rememberSaveable { mutableFloatStateOf(prefs.lightPan) }
    val darkPan = rememberSaveable { mutableFloatStateOf(prefs.darkPan) }
    val panOf = { dark: Boolean -> if (dark) darkPan else lightPan }
    val moved by remember { derivedStateOf { lightPan.floatValue != prefs.lightPan || darkPan.floatValue != prefs.darkPan } }
    val linked = images && sameImage
    val slotDark = showDark && !linked

    val activity = LocalActivity.current
    DisposableEffect(Unit) {
        onDispose { if (activity?.isChangingConfigurations != true) wallpaper.discardDrafts() }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openInputStream(uri)!!.use { wallpaper.saveDraft(slotDark, it) }
        }.onSuccess {
            panOf(slotDark).floatValue = CENTERED
            picks++
        }.onFailure { notify(R.string.image_failed) }
    }
    val pick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    val window = LocalWindowInfo.current.containerSize
    val version = prefs.wallpaperVersion
    val lightImage = rememberWallpaperImage(dark = false, version, picks, window)
    val darkImage = rememberWallpaperImage(dark = true, version, picks, window)
    val shown = if (images) Preview.Photo(slotDark, if (slotDark) darkImage else lightImage) else Preview.Pebbles(showDark)
    val previewDark = when (shown) {
        is Preview.Pebbles -> shown.dark
        is Preview.Photo -> shown.image?.darkUnderStatusBar ?: MaterialTheme.colorScheme.isDark
    }
    SystemBarIcons(lightIcons = previewDark)

    val hasDrafts = remember(picks, version) { wallpaper.hasDrafts() }
    val changed = images != prefs.wallpaperImages || images && (sameImage != prefs.sameImage || hasDrafts || moved)
    val ready = shown !is Preview.Photo || shown.image != null

    Box(Modifier.fillMaxSize()) {
        WallpaperArt(shown, panOf, onChoose = pick, Modifier.fillMaxSize())

        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundButton(Ic.back, stringResource(R.string.back), size = Sizes.Control, onClick = onBack)
            SourcePicker(if (images) Source.Images else Source.Pebbles, Modifier.weight(1f).height(Sizes.Control)) {
                images = it == Source.Images
            }
        }

        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(start = 12.dp, end = 12.dp, bottom = Sizes.ThumbLift),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(SplitGap)) {
                SlotPicker(
                    slots = if (images) Slot.entries else listOf(Slot.Light, Slot.Dark),
                    selected = when {
                        linked -> Slot.Same
                        showDark -> Slot.Dark
                        else -> Slot.Light
                    },
                    joinedEnd = images,
                ) { slot ->
                    if (images) sameImage = slot == Slot.Same
                    if (slot != Slot.Same) showDark = slot == Slot.Dark
                }
                if (images) {
                    val choose = shown is Preview.Photo && shown.image == null
                    val label = when {
                        linked -> if (choose) R.string.choose_image else R.string.change_image
                        slotDark -> if (choose) R.string.choose_dark_image else R.string.change_dark_image
                        else -> if (choose) R.string.choose_light_image else R.string.change_light_image
                    }
                    RoundButton(Ic.edit, stringResource(label), size = Sizes.ControlLarge, shape = splitPill(start = false), onClick = pick)
                }
            }
            if ((!ours || changed) && ready) {
                RoundButton(
                    Ic.check, stringResource(R.string.set_wallpaper),
                    size = Sizes.ControlLarge,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    wallpaper.set(images, sameImage, lightPan.floatValue, darkPan.floatValue)
                    context.goHome()
                    activity?.finish()
                }
            }
        }
    }
}
