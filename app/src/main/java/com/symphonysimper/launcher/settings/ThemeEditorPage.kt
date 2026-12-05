package com.symphonysimper.launcher.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.ui.ControlButton
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.Look
import com.symphonysimper.launcher.Mode
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.Screen
import com.symphonysimper.launcher.Theme
import com.symphonysimper.launcher.ThemeLibrary
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.InlineIconButton
import com.symphonysimper.launcher.ui.LauncherMenu
import com.symphonysimper.launcher.ui.MenuEntry
import com.symphonysimper.launcher.ui.theme.Sizes
import kotlinx.coroutines.launch

@Composable
internal fun ThemeEditorPage(session: ThemeSession, onBack: () -> Unit, openFraming: () -> Unit, onDeleted: (ThemeLibrary.Deleted) -> Unit) {
    val app = LauncherApp.instance
    val library = app.themes
    val wallpaper = app.wallpaper
    val context = LocalContext.current
    val notify = LocalNotify.current
    val scope = rememberCoroutineScope()
    val theme = session.theme
    val mode = session.mode
    val look = theme.look(mode)
    val active = session.isActive
    val setLook = { next: Look -> session.theme = theme.withLook(mode, next) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var renaming by rememberSaveable { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        session.pickFirst(uri, onReady = openFraming, onFailed = { notify(R.string.image_failed, failed = true) })
    }
    fun share() {
        scope.launch {
            runCatching { library.shareFile(theme.id) }
                .onSuccess { uri ->
                    val send = Intent(Intent.ACTION_SEND)
                        .setType(ThemeFileTypes.first())
                        .putExtra(Intent.EXTRA_STREAM, uri)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    context.startActivity(Intent.createChooser(send, theme.name))
                }
                .onFailure { notify(R.string.save_failed, failed = true) }
        }
    }
    PageScaffold(
        theme.name,
        onBack,
        actions = {
            SlidingToggle(
                Mode.entries, mode,
                Modifier.width(Sizes.MinTouch * 2 + 8.dp),
                height = Sizes.MinTouch,
                onSelect = { session.mode = it },
            ) { option, chosen ->
                val light = option == Mode.Light
                val icon = if (light) { if (chosen) Ic.sunFilled else Ic.sun } else if (chosen) Ic.moonFilled else Ic.moon
                Icon(icon, stringResource(if (light) R.string.light else R.string.dark))
            }
            Box {
                InlineIconButton(Ic.more, stringResource(R.string.more_options), { menu = true })
                LauncherMenu(menu, arrow = true, onDismiss = { menu = false }) {
                    buildList {
                        if (!active && library.all.size > 1) {
                            add(MenuEntry(Ic.delete, stringResource(R.string.delete)) { library.delete(theme.id)?.let(onDeleted) })
                        }
                        if (theme.hasPicture) {
                            add(MenuEntry(Ic.share, stringResource(R.string.share)) { share() })
                            add(MenuEntry(Ic.copy, stringResource(R.string.duplicate)) { library.duplicate(theme.id)?.let { session.edit(it.id) } })
                        }
                        add(MenuEntry(Ic.edit, stringResource(R.string.rename)) { renaming = true })
                    }
                }
            }
        },
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            ThemePreview(theme, session.slot, look, Modifier.align(Alignment.CenterHorizontally)) {
                if (theme.hasPicture) {
                    session.frame()
                    openFraming()
                } else {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            }
            if (active && theme.hasPicture && !wallpaper.ours) {
                Button(
                    onClick = wallpaper::choose,
                    shapes = ControlButton.shapes,
                    contentPadding = ControlButton.contentPadding,
                    modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 24.dp).height(Sizes.Control),
                ) { ControlButton.Label { Text(stringResource(R.string.set_wallpaper)) } }
            }
            SlidingToggle(
                Screen.entries, session.screen,
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 16.dp),
                onSelect = { session.screen = it },
            ) { option, _ -> Text(stringResource(if (option == Screen.Home) R.string.target_home else R.string.target_lock)) }
            Group {
                val themed = look.themedDock || look.themedDrawer
                val rows = if (themed) 4 else 3
                SegmentedListItem(
                    onClick = { picking = true },
                    shapes = ListItemDefaults.segmentedShapes(0, rows),
                    colors = itemColors,
                    leadingContent = { SwatchLead(theme.seed(mode).takeIf { !active || wallpaper.ours } ?: look.seed) },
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
    if (renaming) RenameDialog(theme, onRename = { library.rename(theme.id, it) }) { renaming = false }
}

@Composable
private fun RenameDialog(theme: Theme, onRename: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(TextFieldValue(theme.name, TextRange(0, theme.name.length))) }
    val focus = remember { FocusRequester() }
    val save = {
        onRename(name.text)
        onDismiss()
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.copy(text = it.text.take(Theme.MaxName)) },
                label = { Text(stringResource(R.string.name)) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (name.text.isNotBlank()) save() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        },
        confirmButton = {
            TextButton(onClick = save, enabled = name.text.isNotBlank(), shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.cancel)) }
        },
    )
}
