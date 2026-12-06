package com.symphonysimper.launcher.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.ThemesOnly
import com.symphonysimper.launcher.readStream
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.writeStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun BackupPage(resumes: Int, onBack: () -> Unit) {
    val access = rememberAccess(resumes)
    val context = LocalContext.current
    val notify = LocalNotify.current
    val scope = rememberCoroutineScope()
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    var resetThemes by rememberSaveable { mutableStateOf(false) }
    var restoring by rememberSaveable { mutableStateOf<Uri?>(null) }
    val themes = LauncherApp.instance.themes
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ThemeFileTypes.first())) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { context.writeStream(uri) }.use { themes.backUp(it) } }
                .onSuccess { notify(R.string.backup_saved) }
                .onFailure { notify(R.string.save_failed, failed = true) }
        }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { restoring = it }

    PageScaffold(stringResource(R.string.backup_reset), onBack) {
        Group {
            NavRow(0, 3, Ic.download, stringResource(R.string.back_up_settings)) { export.launch("launcher-backup.zip") }
            NavRow(1, 3, Ic.upload, stringResource(R.string.restore_settings)) { import.launch(ThemeFileTypes) }
            NavRow(2, 3, Ic.restore, stringResource(R.string.reset_settings)) {
                resetThemes = false
                confirmReset = true
            }
        }
    }
    if (confirmReset) {
        ConfirmSheet(
            stringResource(R.string.reset_settings_title),
            stringResource(R.string.reset_goes_back),
            stringResource(if (resetThemes) R.string.reset_goes_back_about_themes else R.string.reset_goes_back_about),
            stringResource(if (resetThemes) R.string.reset_stays_about_themes else R.string.reset_stays_about),
            stringResource(R.string.reset),
            onConfirm = {
                confirmReset = false
                LauncherApp.instance.apps.resetSettings()
                if (resetThemes) {
                    scope.launch { themes.clear() }
                    notify(R.string.settings_and_themes_reset)
                } else {
                    notify(R.string.settings_reset)
                }
            },
            onDismiss = { confirmReset = false },
        ) { SwitchRow(0, 1, Ic.palette, stringResource(R.string.also_delete_themes), resetThemes, { resetThemes = it }) }
    }
    restoring?.let { uri ->
        ConfirmSheet(
            stringResource(R.string.restore_title),
            stringResource(R.string.restore_replaces),
            stringResource(R.string.restore_replaces_about),
            stringResource(R.string.restore_stays_about),
            stringResource(R.string.restore),
            onConfirm = {
                restoring = null
                scope.launch {
                    runCatching { withContext(Dispatchers.IO) { context.readStream(uri) }.use { themes.restore(it) } }
                        .onSuccess {
                            notify(R.string.backup_restored)
                            access.askRestored()
                        }
                        .onFailure { notify(if (it is ThemesOnly) R.string.theme_file_not_backup else R.string.not_a_backup, failed = true) }
                }
            },
            onDismiss = { restoring = null },
        )
    }
}
