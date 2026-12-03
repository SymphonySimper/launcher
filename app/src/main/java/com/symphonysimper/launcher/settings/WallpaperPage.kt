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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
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
import com.symphonysimper.launcher.Framing
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.LockScreen
import com.symphonysimper.launcher.Prefs
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.Screen
import com.symphonysimper.launcher.WallpaperChoice
import com.symphonysimper.launcher.goHome
import com.symphonysimper.launcher.isDarkMode
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.splitPill
import com.symphonysimper.launcher.ui.SplitGap
import com.symphonysimper.launcher.ui.theme.Sizes
import com.symphonysimper.launcher.ui.theme.isDark
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.symphonysimper.launcher.readStream

@Composable
internal fun WallpaperPage(resumes: Int, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = LauncherApp.instance.prefs
    val notify = LocalNotify.current
    val scope = rememberCoroutineScope()
    val wallpaper = LauncherApp.instance.wallpaper
    var target by rememberSaveable { mutableStateOf(if (wallpaper.lockScreen == LockScreen.MatchesHome) Target.Both else Target.Home) }
    val screen = if (target == Target.Lock) Screen.Lock else Screen.Home
    val lockNow = remember(resumes, prefs.home.id, prefs.lock.id) { wallpaper.lockScreen }
    val ours = remember(resumes, prefs.home.id, prefs.lock.id, screen) { wallpaper.isOurs(screen) }
    var showDark by rememberSaveable { mutableStateOf(context.isDarkMode()) }
    var picks by rememberSaveable { mutableIntStateOf(0) }
    val home = rememberEdit(prefs.home)
    val lock = rememberEdit(prefs.lock)
    val edit = if (screen == Screen.Home) home else lock
    val framingOf = { of: Screen, dark: Boolean -> (if (of == Screen.Home) home else lock).framing(dark) }
    val edited by remember { derivedStateOf { home.edited || lock.edited } }
    val sameImage = edit.sameImage.value
    val slotDark = showDark && !sameImage

    val activity = LocalActivity.current
    DisposableEffect(Unit) {
        onDispose { if (activity?.isChangingConfigurations != true) wallpaper.discardDrafts() }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            withContext(Dispatchers.IO) { runCatching { context.readStream(uri).use { wallpaper.saveDraft(screen, slotDark, it) } } }
                .onSuccess {
                    edit.framing(slotDark).value = Framing()
                    picks++
                }
                .onFailure { notify(R.string.image_failed) }
        }
    }
    val pick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    val window = LocalWindowInfo.current.containerSize
    val version = edit.stored.version
    val lightImage = rememberWallpaperImage(screen, dark = false, version, picks, window)
    val darkImage = rememberWallpaperImage(screen, dark = true, version, picks, window)
    val shown = Preview(screen, slotDark, if (slotDark) darkImage else lightImage)
    SystemBarIcons(lightIcons = shown.image?.darkUnderStatusBar ?: MaterialTheme.colorScheme.isDark)

    val hasDrafts = remember(picks, prefs.home.version, prefs.lock.version) { wallpaper.hasDrafts() }
    val lockScreen = if (target == Target.Both) LockScreen.MatchesHome else LockScreen.Separate
    val changed = edited || hasDrafts || lockScreen != lockNow

    Box(Modifier.fillMaxSize()) {
        WallpaperArt(shown, framingOf, onChoose = pick, Modifier.fillMaxSize())

        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundButton(Ic.back, stringResource(R.string.back), size = Sizes.Control, onClick = onBack)
            TargetPicker(target, Modifier.weight(1f).height(Sizes.Control)) { target = it }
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
                    selected = when {
                        sameImage -> Slot.Same
                        showDark -> Slot.Dark
                        else -> Slot.Light
                    },
                ) { slot ->
                    edit.sameImage.value = slot == Slot.Same
                    if (slot != Slot.Same) showDark = slot == Slot.Dark
                }
                val choose = shown.image == null
                val label = when {
                    sameImage -> if (choose) R.string.choose_image else R.string.change_image
                    slotDark -> if (choose) R.string.choose_dark_image else R.string.change_dark_image
                    else -> if (choose) R.string.choose_light_image else R.string.change_light_image
                }
                RoundButton(Ic.edit, stringResource(label), size = Sizes.ControlLarge, shape = splitPill(start = false), onClick = pick)
            }
            if ((!ours || changed) && shown.image != null) {
                RoundButton(
                    Ic.check, stringResource(R.string.set_wallpaper),
                    size = Sizes.ControlLarge,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    wallpaper.set(lockScreen, home.choice(), lock.choice())
                    context.goHome()
                    activity?.finish()
                }
            }
        }
    }
}

private class Edit(
    val stored: Prefs.ScreenWallpaper,
    val sameImage: MutableState<Boolean>,
    private val light: MutableState<Framing>,
    private val dark: MutableState<Framing>,
) {
    fun framing(dark: Boolean) = if (dark) this.dark else light

    val edited get() = sameImage.value != stored.sameImage || light.value != stored.lightFraming || dark.value != stored.darkFraming

    fun choice() = WallpaperChoice(sameImage.value, light.value, dark.value)
}

@Composable
private fun rememberEdit(stored: Prefs.ScreenWallpaper): Edit {
    val sameImage = rememberSaveable { mutableStateOf(stored.sameImage) }
    val light = rememberSaveable { mutableStateOf(stored.lightFraming) }
    val dark = rememberSaveable { mutableStateOf(stored.darkFraming) }
    return remember(stored) { Edit(stored, sameImage, light, dark) }
}
