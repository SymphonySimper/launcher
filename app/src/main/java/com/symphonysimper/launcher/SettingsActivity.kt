package com.symphonysimper.launcher

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.colorResource
import androidx.core.graphics.drawable.toDrawable
import androidx.core.view.WindowCompat
import com.symphonysimper.launcher.settings.Page
import com.symphonysimper.launcher.settings.Setting
import com.symphonysimper.launcher.settings.SettingsRoot
import com.symphonysimper.launcher.ui.theme.LauncherTheme
import com.symphonysimper.launcher.ui.theme.pageBackground

class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.enableEdgeToEdge(window)
        followPortraitOnly()
        val start = intent.getStringExtra(StartPage)?.let(Page::valueOf) ?: Page.Main
        setContent {
            LauncherTheme {
                WindowBackground()
                SettingsRoot(resumes, start)
            }
        }
    }

    private var resumes by mutableIntStateOf(0)

    override fun onResume() {
        super.onResume()
        resumes++
    }
}

@Composable
private fun WindowBackground() {
    val window = LocalActivity.current?.window ?: return
    val followsSystem = LauncherApp.instance.prefs.seedColor == null
    val color = if (followsSystem) colorResource(R.color.settings_page) else MaterialTheme.colorScheme.pageBackground
    LaunchedEffect(window, color) { window.setBackgroundDrawable(color.toArgb().toDrawable()) }
}

private const val StartPage = "page"

private fun Context.openSettings(page: Page) = startWithPlainSplash(
    Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK).putExtra(StartPage, page.name),
)

fun Context.openLauncherSettings() = openSettings(Page.Main)

fun Context.openDockSettings() = openSettings(Page.Dock)

fun Context.openStyleSettings() = openSettings(Page.Style)

fun Context.openWelcome() = openSettings(Page.Welcome)

fun Context.openSetting(setting: Setting) = openSettings(setting.page)

internal var welcomeWaitsForHome = false

// Android brings up the new home app as soon as it gets the role, which hides the welcome page.
fun Context.reopenWelcomeAfterHomeRole() {
    if (!welcomeWaitsForHome || !isHome()) return
    welcomeWaitsForHome = false
    openWelcome()
}

internal fun Context.isHome() = getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)
