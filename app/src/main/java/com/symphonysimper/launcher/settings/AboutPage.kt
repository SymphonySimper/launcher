package com.symphonysimper.launcher.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import com.symphonysimper.launcher.BuildConfig
import com.symphonysimper.launcher.GITHUB_URL
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.PLAY_STORE
import com.symphonysimper.launcher.PLAY_URL
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.copy
import com.symphonysimper.launcher.openUrl
import com.symphonysimper.launcher.ui.Ic

@Composable
internal fun AboutPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val hasPlayStore = LauncherApp.instance.apps.ofPackage(PLAY_STORE) != null
    PageScaffold(stringResource(R.string.about), onBack) {
        Group {
            if (hasPlayStore) {
                row { NavRow(it, Ic.googlePlay, stringResource(R.string.google_play), trailing = Ic.openInNew) { context.openUrl(PLAY_URL.toUri()) } }
            }
            row { NavRow(it, Ic.code, stringResource(R.string.source_code), trailing = Ic.openInNew) { context.openUrl(GITHUB_URL.toUri()) } }
            row {
                NavRow(it, Ic.info, stringResource(R.string.version), BuildConfig.VERSION_NAME, trailing = Ic.copy) { context.copy(BuildConfig.VERSION_NAME) }
            }
        }
    }
}
