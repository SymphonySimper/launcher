package com.symphonysimper.launcher.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.Theme
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.InlineIconButton
import com.symphonysimper.launcher.ui.LauncherMenu
import com.symphonysimper.launcher.ui.MenuEntry
import com.symphonysimper.launcher.ui.theme.Sizes

@Composable
internal fun ThemesPage(session: ThemeSession, onBack: () -> Unit, openEditor: () -> Unit, openFraming: () -> Unit) {
    val app = LauncherApp.instance
    val notify = LocalNotify.current
    val resources = LocalResources.current
    LaunchedEffect(Unit) { session.load() }
    val themes = session.themes
    val active = app.prefs.activeTheme?.id?.takeIf { app.wallpaper.ours }

    var exporting by rememberSaveable { mutableStateOf<List<String>?>(null) }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ZipType)) { uri ->
        val ids = exporting
        exporting = null
        if (uri == null || ids == null) return@rememberLauncherForActivityResult
        session.export(themes.orEmpty().filter { it.id in ids }, uri, notify)
    }
    fun export(chosen: List<Theme>, name: String) {
        exporting = chosen.map { it.id }
        exporter.launch("$name.zip")
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let { session.import(it, notify) }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        val name = resources.getString(R.string.theme_number, themes.orEmpty().size + 1)
        session.startNew(uri, name, onReady = openFraming, onFailed = { notify(R.string.image_failed) })
    }

    var pageMenu by remember { mutableStateOf(false) }
    var rowMenu by remember { mutableStateOf<String?>(null) }
    var renaming by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }

    PageScaffold(
        stringResource(R.string.themes),
        onBack,
        actions = {
            Box {
                InlineIconButton(Ic.more, stringResource(R.string.more_options), { pageMenu = true })
                LauncherMenu(pageMenu, arrow = true, onDismiss = { pageMenu = false }) {
                    listOfNotNull(
                        themes?.takeIf { it.isNotEmpty() }?.let { all ->
                            val name = stringResource(R.string.themes)
                            MenuEntry(Ic.download, stringResource(R.string.export_all)) { export(all, name) }
                        },
                        MenuEntry(Ic.upload, stringResource(R.string.import_themes)) { importer.launch(ZipTypes) },
                    )
                }
            }
        },
    ) {
        if (session.busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 12.dp))
        Box(Modifier.fillMaxSize()) {
            if (themes != null) {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = FabSpace),
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                ) {
                    itemsIndexed(themes, key = { _, theme -> theme.id }) { i, theme ->
                        ThemeRow(
                            theme, i, themes.size, session, active = theme.id == active,
                            menuOpen = rowMenu == theme.id,
                            openMenu = { rowMenu = theme.id },
                            closeMenu = { rowMenu = null },
                            entries = {
                                listOf(
                                    MenuEntry(Ic.delete, stringResource(R.string.delete)) { deleting = theme.id },
                                    MenuEntry(Ic.download, stringResource(R.string.export)) { export(listOf(theme), theme.name) },
                                    MenuEntry(Ic.copy, stringResource(R.string.duplicate)) { session.duplicate(theme) },
                                    MenuEntry(Ic.rename, stringResource(R.string.rename)) { renaming = theme.id },
                                    MenuEntry(Ic.edit, stringResource(R.string.edit)) {
                                        session.edit(theme)
                                        openEditor()
                                    },
                                )
                            },
                        )
                    }
                }
            }
            ExtendedFloatingActionButton(
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                icon = { Icon(Ic.add, stringResource(R.string.new_theme)) },
                text = { Text(stringResource(R.string.new_theme)) },
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = Sizes.ThumbLift),
            )
        }
    }

    themes?.firstOrNull { it.id == renaming }?.let { theme ->
        RenameDialog(theme.name, onDismiss = { renaming = null }) {
            session.rename(theme, it)
            renaming = null
        }
    }
    themes?.firstOrNull { it.id == deleting }?.let { theme ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.delete_theme, theme.name)) },
            text = { Text(stringResource(R.string.delete_theme_about)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        session.delete(theme)
                        deleting = null
                    },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun ThemeRow(
    theme: Theme,
    i: Int,
    n: Int,
    session: ThemeSession,
    active: Boolean,
    menuOpen: Boolean,
    openMenu: () -> Unit,
    closeMenu: () -> Unit,
    entries: @Composable () -> List<MenuEntry>,
) {
    val container = if (active) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceBright
    SegmentedListItem(
        onClick = { session.apply(theme) },
        shapes = ListItemDefaults.segmentedShapes(i, n),
        colors = ListItemDefaults.segmentedColors(containerColor = container),
        leadingContent = {
            ThemeThumb(theme, ThumbSize, container, stringResource(R.string.in_use).takeIf { active }, session.thumbs)
        },
        trailingContent = {
            Box {
                InlineIconButton(Ic.more, stringResource(R.string.theme_options, theme.name), openMenu)
                LauncherMenu(menuOpen, arrow = true, onDismiss = closeMenu, entries = entries)
            }
        },
    ) { Title(theme.name) }
}

@Composable
private fun RenameDialog(name: String, onDismiss: () -> Unit, onRename: (String) -> Unit) {
    val text = rememberTextFieldState(name, TextRange(0, name.length))
    val focus = remember { FocusRequester() }
    val valid = text.text.isNotBlank()
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename)) },
        text = {
            OutlinedTextField(
                state = text,
                inputTransformation = InputTransformation.maxLengthTrim(Theme.MaxNameLength),
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                onKeyboardAction = { if (valid) onRename(text.text.toString()) },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        },
        confirmButton = {
            TextButton(onClick = { onRename(text.text.toString()) }, enabled = valid, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.done))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.cancel)) } },
    )
}

private val ThumbSize = 56.dp
private val FabSpace = 120.dp
private const val ZipType = "application/zip"
private val ZipTypes = arrayOf(ZipType, "application/x-zip-compressed", "application/octet-stream")
