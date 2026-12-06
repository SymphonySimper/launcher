package com.symphonysimper.launcher.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import com.symphonysimper.launcher.LAWNICONS_URL
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.launch
import com.symphonysimper.launcher.openUrl
import com.symphonysimper.launcher.ui.Ic

@Composable
internal fun StylePage(onBack: () -> Unit, open: (Page) -> Unit) {
    val prefs = LauncherApp.instance.prefs
    PageScaffold(stringResource(R.string.wallpaper_style), onBack) {
        Group {
            NavRow(0, 1, Ic.image, stringResource(R.string.themes), prefs.activeTheme.name) { open(Page.Themes) }
        }
        Group(stringResource(R.string.icons)) {
            SwitchRow(0, 3, Ic.dock, stringResource(R.string.themed_dock), prefs.themedDock, { prefs.themedDock = it })
            SwitchRow(1, 3, Ic.apps, stringResource(R.string.themed_drawer), prefs.themedDrawer, { prefs.themedDrawer = it })
            Lawnicons(2, 3)
        }
        Group(stringResource(R.string.layout)) {
            NavRow(0, 1, Ic.resize, stringResource(R.string.layout_size)) { open(Page.Size) }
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
