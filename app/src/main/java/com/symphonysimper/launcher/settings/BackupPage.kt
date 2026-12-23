package com.symphonysimper.launcher.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.symphonysimper.launcher.Backup
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.thisPhone
import com.symphonysimper.launcher.readBackup
import com.symphonysimper.launcher.saveBackup
import com.symphonysimper.launcher.ui.Ic
import kotlinx.coroutines.launch

@Composable
internal fun BackupPage(resumes: Int, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = LauncherApp.instance.prefs
    val repo = LauncherApp.instance.apps
    val access = rememberAccess(resumes)
    val notify = LocalNotify.current
    val scope = rememberCoroutineScope()
    var confirmBackup by rememberSaveable { mutableStateOf(false) }
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    var chosen by rememberSaveable { mutableStateOf<Uri?>(null) }
    val backup by produceState<Backup?>(null, chosen) {
        value = null
        value = chosen?.let { file ->
            runCatching { context.readBackup(file) }.onFailure {
                chosen = null
                notify(R.string.not_a_backup, failed = true)
            }.getOrNull()
        }
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { file ->
        if (file != null) scope.launch {
            runCatching { context.saveBackup(file, Backup(thisPhone, prefs.toJson(access.badgesOn))) }
                .onSuccess { notify(R.string.backup_saved) }
                .onFailure { notify(R.string.backup_not_saved, failed = true) }
        }
    }
    val choose = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { chosen = it }

    PageScaffold(stringResource(R.string.backup_reset), onBack) {
        Group {
            row { NavRow(it, Ic.download, stringResource(R.string.back_up_settings)) { confirmBackup = true } }
            row { NavRow(it, Ic.upload, stringResource(R.string.restore_settings)) { choose.launch(arrayOf("*/*")) } }
            row { NavRow(it, Ic.restore, stringResource(R.string.reset_settings)) { confirmReset = true } }
        }
    }
    if (confirmBackup) {
        ActionSheet(
            stringResource(R.string.back_up_settings_title),
            stringResource(R.string.back_up),
            mainButtonColors,
            onConfirm = {
                confirmBackup = false
                save.launch("launcher-backup.json")
            },
            onDismiss = { confirmBackup = false },
        ) {
            row { InfoRow(it, Ic.hide, stringResource(R.string.keep_private), stringResource(R.string.keep_private_about)) }
        }
    }
    if (confirmReset) {
        ConfirmSheet(
            stringResource(R.string.reset_settings_title),
            stringResource(R.string.reset_goes_back),
            stringResource(R.string.reset_goes_back_about),
            stringResource(R.string.stays_about),
            stringResource(R.string.reset),
            onConfirm = {
                confirmReset = false
                repo.resetSettings()
                notify(R.string.settings_reset)
            },
            onDismiss = { confirmReset = false },
        )
    }
    backup?.takeIf { repo.all.isNotEmpty() }?.let {
        RestoreSheet(
            it,
            onConfirm = {
                chosen = null
                prefs.restore(it.settings)
                notify(R.string.settings_restored)
                access.askRestored()
            },
            onDismiss = { chosen = null },
        )
    }
}

@Composable
private fun RestoreSheet(backup: Backup, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val missing = backup.apps.count { LauncherApp.instance.apps.find(it) == null }
    ConfirmSheet(
        stringResource(R.string.restore_title),
        stringResource(R.string.restore_replaces),
        stringResource(R.string.restore_replaces_about),
        stringResource(R.string.stays_about),
        stringResource(R.string.restore),
        onConfirm,
        onDismiss,
    ) {
        if (backup.phone != thisPhone) {
            row { InfoRow(it, Ic.download, stringResource(R.string.other_phone, backup.phone), stringResource(R.string.other_phone_about)) }
        }
        if (missing > 0) {
            row { InfoRow(it, Ic.info, pluralStringResource(R.plurals.apps_missing, missing, missing), stringResource(R.string.apps_missing_about)) }
        }
    }
}
