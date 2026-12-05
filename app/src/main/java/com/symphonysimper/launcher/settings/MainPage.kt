package com.symphonysimper.launcher.settings

import android.net.Uri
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.symphonysimper.launcher.GITHUB_URL
import com.symphonysimper.launcher.LAWNICONS_URL
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.launch
import com.symphonysimper.launcher.PLAY_URL
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.copy
import com.symphonysimper.launcher.openUrl
import com.symphonysimper.launcher.reportBug
import com.symphonysimper.launcher.versionName
import com.symphonysimper.launcher.ui.Ic
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.symphonysimper.launcher.readStream
import com.symphonysimper.launcher.writeStream

@Composable
internal fun MainPage(resumes: Int, open: (Page) -> Unit) {
    val context = LocalContext.current
    val prefs = LauncherApp.instance.prefs
    val notify = LocalNotify.current
    val scope = rememberCoroutineScope()
    val access = rememberAccess(resumes)
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    var resetThemes by rememberSaveable { mutableStateOf(false) }
    var restoring by rememberSaveable { mutableStateOf<Uri?>(null) }
    val version = remember { context.versionName }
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

    PageScaffold(stringResource(R.string.app_name), onBack = null) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            if (!access.isDefault) {
                Group {
                    NavRow(0, 1, Ic.home, stringResource(R.string.set_default), onClick = access.askHome)
                }
                Spacer(Modifier.height(12.dp))
            }
            Group {
                NavRow(0, 2, Ic.palette, stringResource(R.string.themes)) {
                    open(Page.Themes)
                }
                Lawnicons(1, 2)
            }
            Group(stringResource(R.string.home_drawer)) {
                NavRow(0, 6, Ic.dock, stringResource(R.string.dock)) { open(Page.Dock) }
                NavRow(1, 6, Ic.hide, stringResource(R.string.hidden_apps)) { open(Page.Hidden) }
                NavRow(2, 6, Ic.resize, stringResource(R.string.layout_size)) { open(Page.Size) }
                SwitchRow(3, 6, Ic.bell, stringResource(R.string.notification_badges), access.badgesOn, { on ->
                    prefs.badges = on
                    if (on && !access.badges) access.askBadges()
                })
                SwitchRow(4, 6, Ic.portrait, stringResource(R.string.portrait_only), prefs.portraitOnly, { prefs.portraitOnly = it })
                SwitchRow(5, 6, Ic.vibration, stringResource(R.string.haptics), prefs.haptics, { prefs.haptics = it })
            }
            Group(stringResource(R.string.search)) {
                NavRow(0, 2, Ic.globe, stringResource(R.string.search_engine)) { open(Page.Engine) }
                NavRow(1, 2, Ic.person, stringResource(R.string.contacts)) { open(Page.Contacts) }
            }
            Group(stringResource(R.string.quick_settings)) {
                StayAwakeTileRow(0, 1)
            }
            Group(stringResource(R.string.backup)) {
                NavRow(0, 2, Ic.download, stringResource(R.string.back_up_settings)) { export.launch("launcher-backup.zip") }
                NavRow(1, 2, Ic.upload, stringResource(R.string.restore_settings)) { import.launch(ThemeFileTypes) }
            }
            Group(stringResource(R.string.about)) {
                NavRow(0, 4, Ic.info, stringResource(R.string.version), version, trailing = Ic.copy) { context.copy(version) }
                NavRow(1, 4, Ic.googlePlay, stringResource(R.string.google_play), trailing = Ic.openInNew) { context.openUrl(PLAY_URL.toUri()) }
                NavRow(2, 4, Ic.github, stringResource(R.string.github), trailing = Ic.openInNew) { context.openUrl(GITHUB_URL.toUri()) }
                NavRow(3, 4, Ic.bug, stringResource(R.string.report_bug), trailing = Ic.openInNew) { context.reportBug() }
            }
            Spacer(Modifier.height(24.dp))
            Group {
                NavRow(0, 1, Ic.restore, stringResource(R.string.reset_settings)) {
                    resetThemes = false
                    confirmReset = true
                }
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
                        .onSuccess { notify(R.string.backup_restored) }
                        .onFailure { notify(R.string.not_a_backup, failed = true) }
                }
            },
            onDismiss = { restoring = null },
        )
    }
}

@Composable
private fun Lawnicons(i: Int, n: Int) {
    val context = LocalContext.current
    val apps = LauncherApp.instance.apps
    val installed = apps.iconPack != null
    NavRow(i, n, { BadgeLead(Ic.lawnicons, Ic.check.takeIf { installed }, stringResource(R.string.installed)) }, stringResource(R.string.lawnicons), stringResource(R.string.lawnicons_about), Ic.openInNew) {
        apps.ofPackage(apps.iconPack)?.let { context.launch(it) } ?: context.openUrl(LAWNICONS_URL.toUri())
    }
}
