package com.symphonysimper.launcher.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.reportBug
import com.symphonysimper.launcher.ui.Ic
import kotlinx.coroutines.launch

@Composable
internal fun MainPage(resumes: Int, open: (Page) -> Unit) {
    val context = LocalContext.current
    val prefs = LauncherApp.instance.prefs
    val notify = LocalNotify.current
    val access = rememberAccess(resumes)
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching { context.contentResolver.openOutputStream(uri)!!.use { it.write(prefs.toJson().toByteArray()) } }
            .onSuccess { notify(R.string.settings_saved) }
            .onFailure { notify(R.string.save_failed) }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching { prefs.fromJson(context.contentResolver.openInputStream(uri)!!.use { it.reader().readText() }) }
            .onSuccess { notify(R.string.settings_restored) }
            .onFailure { notify(R.string.not_a_backup) }
    }

    PageScaffold(stringResource(R.string.app_name), onBack = null) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            if (!access.isDefault) {
                Group {
                    NavRow(0, 1, Ic.home, stringResource(R.string.set_default), onClick = access.askHome)
                }
                Spacer(Modifier.height(12.dp))
            }
            Group {
                NavRow(0, 1, Ic.palette, stringResource(R.string.wallpaper_style), stringResource(R.string.wallpaper_style_about)) {
                    open(Page.Style)
                }
            }
            Group(stringResource(R.string.home_drawer)) {
                NavRow(0, 5, Ic.dock, stringResource(R.string.dock)) { open(Page.Dock) }
                NavRow(1, 5, Ic.hide, stringResource(R.string.hidden_apps)) { open(Page.Hidden) }
                SwitchRow(2, 5, Ic.bell, stringResource(R.string.notification_badges), access.badgesOn, { on ->
                    prefs.badges = on
                    if (on && !access.badges) access.askBadges()
                })
                SwitchRow(3, 5, Ic.portrait, stringResource(R.string.portrait_only), prefs.portraitOnly, { prefs.portraitOnly = it })
                SwitchRow(4, 5, Ic.vibration, stringResource(R.string.haptics), prefs.haptics, { prefs.haptics = it })
            }
            Group(stringResource(R.string.search)) {
                NavRow(0, 2, Ic.globe, stringResource(R.string.search_engine)) { open(Page.Engine) }
                SwitchRow(1, 2, Ic.person, stringResource(R.string.contacts), access.contactsOn, { on ->
                    if (on && !access.contacts) {
                        access.askContacts()
                    } else {
                        prefs.contacts = on
                    }
                })
            }
            Group(stringResource(R.string.quick_settings)) {
                StayAwakeTileRow(0, 1)
            }
            Group(stringResource(R.string.backup)) {
                NavRow(0, 2, Ic.download, stringResource(R.string.back_up_settings)) { export.launch("launcher-backup.json") }
                NavRow(1, 2, Ic.upload, stringResource(R.string.restore_settings)) { import.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
            }
            Spacer(Modifier.height(24.dp))
            Group {
                NavRow(0, 2, Ic.restore, stringResource(R.string.reset_settings)) { confirmReset = true }
                NavRow(1, 2, Ic.bug, stringResource(R.string.report_bug)) { context.reportBug() }
            }
        }
    }
    if (confirmReset) {
        ResetSheet(
            onReset = {
                confirmReset = false
                LauncherApp.instance.apps.resetSettings()
                notify(R.string.settings_reset)
            },
            onDismiss = { confirmReset = false },
        )
    }
}
