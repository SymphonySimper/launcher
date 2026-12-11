package com.symphonysimper.launcher.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import com.symphonysimper.launcher.GITHUB_URL
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.copy
import com.symphonysimper.launcher.openUrl
import com.symphonysimper.launcher.reportBug
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.BuildConfig

@Composable
internal fun AboutPage(onBack: () -> Unit) {
    val context = LocalContext.current
    PageScaffold(stringResource(R.string.about), onBack) {
        Group {
            NavRow(0, 3, Ic.info, stringResource(R.string.version), BuildConfig.VERSION_NAME, trailing = Ic.copy) { context.copy(BuildConfig.VERSION_NAME) }
            NavRow(1, 3, Ic.code, stringResource(R.string.source_code), trailing = Ic.openInNew) { context.openUrl(GITHUB_URL.toUri()) }
            NavRow(2, 3, Ic.bug, stringResource(R.string.report_bug), trailing = Ic.openInNew) { context.reportBug() }
        }
    }
}
