package com.symphonysimper.launcher

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import com.symphonysimper.launcher.settings.Page
import com.symphonysimper.launcher.settings.SettingsRoot
import com.symphonysimper.launcher.ui.theme.LauncherTheme

class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.enableEdgeToEdge(window)
        followPortraitOnly()
        val start = intent.getStringExtra(StartPage)?.let(Page::valueOf) ?: Page.Main
        setContent {
            LauncherTheme {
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

private const val StartPage = "page"

private fun Context.openSettings(page: Page) = startWithPlainSplash(
    Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK).putExtra(StartPage, page.name),
)

fun Context.openLauncherSettings() = openSettings(Page.Main)

fun Context.openDockSettings() = openSettings(Page.Dock)

fun Context.openWelcome() = openSettings(Page.Welcome)

internal var welcomeWaitsForHome = false

// Android brings up the new home app as soon as it gets the role, which hides the welcome page.
fun Context.reopenWelcomeAfterHomeRole() {
    if (!welcomeWaitsForHome || !isHome()) return
    welcomeWaitsForHome = false
    openWelcome()
}

internal fun Context.isHome() = getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)
