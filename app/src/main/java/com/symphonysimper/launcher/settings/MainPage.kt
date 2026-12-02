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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.reportBug
import com.symphonysimper.launcher.ui.Ic
import kotlinx.coroutines.launch

@Composable
internal fun MainPage(resumes: Int, open: (Page) -> Unit) {
    val context = LocalContext.current
    val prefs = LauncherApp.instance.prefs
    val notify = LocalNotify.current
    val access = rememberAccess(resumes)
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching { context.contentResolver.openOutputStream(uri)!!.use { it.write(prefs.toJson().toByteArray()) } }
            .onSuccess { notify("Settings saved") }
            .onFailure { notify("Couldn't save the file") }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching { prefs.fromJson(context.contentResolver.openInputStream(uri)!!.use { it.reader().readText() }) }
            .onSuccess { notify("Settings restored") }
            .onFailure { notify("That isn't a launcher backup") }
    }

    PageScaffold("Launcher", onBack = null) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            if (!access.isDefault) {
                Group {
                    NavRow(0, 1, Ic.home, "Set as default launcher", onClick = access.askHome)
                }
                Spacer(Modifier.height(12.dp))
            }
            Group("Wallpaper & style") {
                NavRow(0, 3, Ic.image, "Wallpaper") { open(Page.Wallpaper) }
                SwitchRow(1, 3, Ic.dock, "Themed dock icons", prefs.themedDock, { prefs.themedDock = it })
                SwitchRow(2, 3, Ic.bell, "Notification badges", access.badgesOn, { on ->
                    prefs.badges = on
                    if (on && !access.badges) access.askBadges()
                })
            }
            Group("Home & drawer") {
                NavRow(0, 3, Ic.dock, "Dock") { open(Page.Dock) }
                NavRow(1, 3, Ic.hide, "Hidden apps") { open(Page.Hidden) }
                SwitchRow(2, 3, Ic.portrait, "Portrait only", prefs.portraitOnly, { prefs.portraitOnly = it })
            }
            Group("Search") {
                NavRow(0, 2, Ic.globe, "Search engine") { open(Page.Engine) }
                SwitchRow(1, 2, Ic.person, "Contacts", access.contactsOn, { on ->
                    if (on && !access.contacts) {
                        access.askContacts()
                    } else {
                        prefs.contacts = on
                    }
                })
            }
            Group("Backup") {
                NavRow(0, 2, Ic.download, "Back up settings") { export.launch("launcher-backup.json") }
                NavRow(1, 2, Ic.upload, "Restore settings") { import.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
            }
            Spacer(Modifier.height(24.dp))
            Group {
                NavRow(0, 1, Ic.bug, "Report a bug") { context.reportBug() }
            }
        }
    }
}
