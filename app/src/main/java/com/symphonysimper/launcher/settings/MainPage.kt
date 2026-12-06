package com.symphonysimper.launcher.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.versionName
import com.symphonysimper.launcher.ui.Ic

@Composable
internal fun MainPage(resumes: Int, open: (Page) -> Unit) {
    val context = LocalContext.current
    val prefs = LauncherApp.instance.prefs
    val access = rememberAccess(resumes)
    val version = remember { context.versionName }

    PageScaffold(stringResource(R.string.app_name), onBack = null) {
        if (!access.isDefault) {
            Group {
                NavRow(0, 1, Ic.home, stringResource(R.string.set_default), onClick = access.askHome)
            }
            Spacer(Modifier.height(12.dp))
        }
        Group {
            NavRow(0, 1, Ic.palette, stringResource(R.string.wallpaper_style)) { open(Page.Style) }
        }
        Group(stringResource(R.string.home_drawer)) {
            NavRow(0, 4, Ic.dock, stringResource(R.string.dock)) { open(Page.Dock) }
            NavRow(1, 4, Ic.hide, stringResource(R.string.hidden_apps)) { open(Page.Hidden) }
            SwitchRow(2, 4, Ic.bell, stringResource(R.string.notification_badges), access.badgesOn, { on ->
                prefs.badges = on
                if (on && !access.badges) access.askBadges()
            })
            SwitchRow(3, 4, Ic.portrait, stringResource(R.string.portrait_only), prefs.portraitOnly, { prefs.portraitOnly = it })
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
