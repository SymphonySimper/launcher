package com.symphonysimper.launcher.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.Look
import com.symphonysimper.launcher.Mode
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.Screen
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.theme.Sizes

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
        session.pickFirst(uri, onReady = openFraming, onFailed = { notify(R.string.image_failed, failed = true) })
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
                    leadingContent = { SwatchLead(theme.seed(mode).takeIf { wallpaper.ours } ?: look.seed) },
                    trailingContent = { Icon(Ic.chevron, null) },
                ) { Text(stringResource(R.string.color)) }
                SwitchRow(1, rows, Ic.dock, stringResource(R.string.themed_dock), look.themedDock, { setLook(look.copy(themedDock = it)) })
                SwitchRow(2, rows, Ic.apps, stringResource(R.string.themed_drawer), look.themedDrawer, { setLook(look.copy(themedDrawer = it)) })
                if (themed) Lawnicons(3, rows)
            }
        }
    }
    if (picking) {
        val colors = theme.colors[mode].orEmpty()
        ColorSheet(colors, look.seed, onChoose = { setLook(look.copy(seed = it.takeUnless { seed -> seed == colors.firstOrNull() })) }) { picking = false }
    }
}
