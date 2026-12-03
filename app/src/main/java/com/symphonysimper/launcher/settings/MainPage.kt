package com.symphonysimper.launcher.settings

import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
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
import com.symphonysimper.launcher.LauncherApp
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
    val version = remember { context.versionName }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        val json = prefs.toJson()
        scope.launch {
            withContext(Dispatchers.IO) { runCatching { context.writeStream(uri).use { it.write(json.toByteArray()) } } }
                .onSuccess { notify(R.string.settings_saved) }
                .onFailure { notify(R.string.save_failed) }
        }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            withContext(Dispatchers.IO) { runCatching { context.readStream(uri).use { it.reader().readText() } } }
                .mapCatching(prefs::fromJson)
                .onSuccess { notify(R.string.settings_restored) }
                .onFailure { notify(R.string.not_a_backup) }
        }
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
                val rows = if (access.contactsOn) 4 else 2
                NavRow(0, rows, Ic.globe, stringResource(R.string.search_engine)) { open(Page.Engine) }
                SwitchRow(1, rows, Ic.person, stringResource(R.string.contacts), access.contactsOn, { on ->
                    if (on && !access.contacts) {
                        access.askContacts()
                    } else {
                        prefs.contacts = on
                    }
                })
                if (access.contactsOn) {
                    SwitchRow(2, rows, Ic.chat, stringResource(R.string.whatsapp_button), prefs.contactWhatsApp, { prefs.contactWhatsApp = it })
                    SwitchRow(3, rows, Ic.sms, stringResource(R.string.message_button), prefs.contactMessage, { prefs.contactMessage = it })
                }
            }
            Group(stringResource(R.string.quick_settings)) {
                StayAwakeTileRow(0, 1)
            }
            Group(stringResource(R.string.backup)) {
                GoogleBackupRow(resumes, 0, 3)
                NavRow(1, 3, Ic.download, stringResource(R.string.back_up_settings)) { export.launch("launcher-backup.json") }
                NavRow(2, 3, Ic.upload, stringResource(R.string.restore_settings)) { import.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
            }
            Group(stringResource(R.string.about)) {
                NavRow(0, 4, Ic.info, stringResource(R.string.version), version, trailing = Ic.copy) { context.copy(version) }
                NavRow(1, 4, Ic.shop, stringResource(R.string.google_play), trailing = Ic.openInNew) { context.openUrl(PLAY_URL.toUri()) }
                NavRow(2, 4, Ic.code, stringResource(R.string.github), trailing = Ic.openInNew) { context.openUrl(GITHUB_URL.toUri()) }
                NavRow(3, 4, Ic.bug, stringResource(R.string.report_bug), trailing = Ic.openInNew) { context.reportBug() }
            }
            Spacer(Modifier.height(24.dp))
            Group {
                NavRow(0, 1, Ic.restore, stringResource(R.string.reset_settings)) { confirmReset = true }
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

@Composable
private fun GoogleBackupRow(resumes: Int, i: Int, n: Int) {
    val prefs = LauncherApp.instance.prefs
    val current by remember { derivedStateOf { prefs.backupHash() } }
    val at = prefs.backedUpAt
    val now = remember(resumes, at) { System.currentTimeMillis() }
    val upToDate = at != 0L && prefs.backedUpHash == current
    val title = when {
        upToDate -> R.string.backed_up
        at == 0L -> R.string.not_backed_up
        else -> R.string.changes_waiting
    }
    val about = if (upToDate) {
        val ago = if (now - at < DateUtils.MINUTE_IN_MILLIS) {
            stringResource(R.string.just_now)
        } else {
            DateUtils.getRelativeTimeSpanString(at, now, DateUtils.MINUTE_IN_MILLIS).toString()
        }
        stringResource(R.string.last_backup, ago)
    } else {
        stringResource(R.string.backs_up_while_charging)
    }
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(i, n),
        colors = itemColors,
        leadingContent = { Lead(if (upToDate) Ic.cloudDone else Ic.cloudUpload) },
        supportingContent = { Text(about) },
    ) { Title(stringResource(title)) }
}
