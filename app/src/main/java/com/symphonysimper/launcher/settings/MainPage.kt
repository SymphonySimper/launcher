package com.symphonysimper.launcher.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.symphonysimper.launcher.LAWNICONS_URL
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.launch
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.openUrl
import com.symphonysimper.launcher.versionName
import com.symphonysimper.launcher.ui.Ic
import androidx.compose.material3.MaterialTheme
import com.symphonysimper.launcher.ui.fadingEdges
import com.symphonysimper.launcher.ui.theme.pageBackground

@Composable
internal fun MainPage(resumes: Int, open: (Page) -> Unit) {
    val context = LocalContext.current
    val prefs = LauncherApp.instance.prefs
    val access = rememberAccess(resumes)
    val version = remember { context.versionName }

    PageScaffold(stringResource(R.string.app_name), onBack = null) {
        val scroll = rememberScrollState()
        Column(Modifier.fadingEdges(scroll, MaterialTheme.colorScheme.pageBackground).verticalScroll(scroll).padding(bottom = 24.dp)) {
            if (!access.isDefault) {
                Group {
                    NavRow(0, 1, Ic.home, stringResource(R.string.set_default), onClick = access.askHome)
                }
                Spacer(Modifier.height(12.dp))
            }
            Group {
                NavRow(0, 1, Ic.palette, stringResource(R.string.themes)) {
                    open(Page.Themes)
                }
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
                Lawnicons(5, 6)
            }
            Group(stringResource(R.string.search)) {
                NavRow(0, 2, Ic.globe, stringResource(R.string.search_engine)) { open(Page.Engine) }
                NavRow(1, 2, Ic.person, stringResource(R.string.contacts)) { open(Page.Contacts) }
            }
            Group(stringResource(R.string.quick_settings)) {
                StayAwakeTileRow(0, 1)
            }
            Spacer(Modifier.height(24.dp))
            Group {
                NavRow(0, 2, Ic.restore, stringResource(R.string.backup_reset)) { open(Page.Backup) }
                NavRow(1, 2, Ic.info, stringResource(R.string.about), version) { open(Page.About) }
            }
        }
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
