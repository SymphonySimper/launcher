package com.symphonysimper.launcher.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.symphonysimper.launcher.GITHUB_URL
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.BuildConfig
import com.symphonysimper.launcher.copy
import com.symphonysimper.launcher.openUrl
import com.symphonysimper.launcher.ui.Ic

@Composable
internal fun MainPage(resumes: Int, open: (Page) -> Unit) {
    val context = LocalContext.current
    val prefs = LauncherApp.instance.prefs
    val access = rememberAccess(resumes)

    PageScaffold(stringResource(R.string.app_name), onBack = null) {
        if (!access.isDefault) {
            Group {
                row { NavRow(it, Ic.home, stringResource(R.string.set_default), onClick = access.askHome) }
            }
            Spacer(Modifier.height(12.dp))
        }
        Group(stringResource(R.string.home_drawer)) {
            row { NavRow(it, Ic.dock, stringResource(R.string.dock)) { open(Page.Dock) } }
            row { NavRow(it, Ic.hide, stringResource(R.string.hidden_apps)) { open(Page.Hidden) } }
            row { NavRow(it, Ic.palette, stringResource(R.string.style)) { open(Page.Style) } }
            row {
                SwitchRow(it, Ic.bell, stringResource(R.string.notification_badges), access.badgesOn, { on ->
                    prefs.badges = on
                    if (on && !access.badges) access.askBadges()
                })
            }
            row { SwitchRow(it, Ic.portrait, stringResource(R.string.portrait_only), prefs.portraitOnly, { on -> prefs.portraitOnly = on }) }
        }
        Group(stringResource(R.string.search)) {
            row { NavRow(it, Ic.globe, stringResource(R.string.search_engine)) { open(Page.Engine) } }
            row { NavRow(it, Ic.person, stringResource(R.string.contacts)) { open(Page.Contacts) } }
            row { SwitchRow(it, Ic.unhide, stringResource(R.string.show_hidden_apps), prefs.hiddenInSearch, { on -> prefs.hiddenInSearch = on }) }
        }
        Spacer(Modifier.height(24.dp))
        BackupGroup(access)
        Spacer(Modifier.height(12.dp))
        Group {
            row {
                NavRow(it, Ic.info, stringResource(R.string.version), BuildConfig.VERSION_NAME, trailing = Ic.copy) { context.copy(BuildConfig.VERSION_NAME) }
            }
            row { NavRow(it, Ic.code, stringResource(R.string.source_code), trailing = Ic.openInNew) { context.openUrl(GITHUB_URL.toUri()) } }
        }
    }
}
