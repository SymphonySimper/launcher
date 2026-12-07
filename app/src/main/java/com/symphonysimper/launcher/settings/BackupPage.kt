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
import com.symphonysimper.launcher.Backup
import com.symphonysimper.launcher.R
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
    var restoring by rememberSaveable { mutableStateOf<Uri?>(null) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BackupTypes.first())) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { context.writeStream(uri) }.use { Backup.write(LauncherApp.instance, it) } }
                .onSuccess { notify(R.string.backup_saved) }
                .onFailure { notify(R.string.save_failed, failed = true) }
        }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { restoring = it }

    PageScaffold(stringResource(R.string.backup_reset), onBack) {
        Group {
            NavRow(0, 3, Ic.download, stringResource(R.string.back_up_settings)) { export.launch("launcher-backup.json") }
            NavRow(1, 3, Ic.upload, stringResource(R.string.restore_settings)) { import.launch(BackupTypes) }
            NavRow(2, 3, Ic.restore, stringResource(R.string.reset_settings)) { confirmReset = true }
        }
    }
    if (confirmReset) {
        ConfirmSheet(
            stringResource(R.string.reset_settings_title),
            stringResource(R.string.reset_goes_back),
            stringResource(R.string.reset_goes_back_about),
            stringResource(R.string.reset_stays_about),
            stringResource(R.string.reset),
            onConfirm = {
                confirmReset = false
                LauncherApp.instance.apps.resetSettings()
                notify(R.string.settings_reset)
            },
            onDismiss = { confirmReset = false },
        )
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
                    runCatching { withContext(Dispatchers.IO) { context.readStream(uri) }.use { Backup.restore(LauncherApp.instance, it) } }
                        .onSuccess {
                            notify(R.string.backup_restored)
                            access.askRestored()
                        }
                        .onFailure { notify(R.string.not_a_backup, failed = true) }
                }
            },
            onDismiss = { restoring = null },
        )
    }
}

private val BackupTypes = arrayOf("application/json", "application/octet-stream")
