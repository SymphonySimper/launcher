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
        WindowCompat.setDecorFitsSystemWindows(window, false)
        followPortraitOnly()
        val start = intent.getStringExtra(StartPage).let { name -> Page.entries.find { it.name == name } } ?: Page.Main
        val held = intent.getStringExtra(HeldApp).takeIf { savedInstanceState == null }
        setContent {
            LauncherTheme {
                SettingsRoot(resumes, start, held)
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
private const val HeldApp = "app"

private fun Context.openSettings(page: Page, held: App? = null) = startWithPlainSplash(
    Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK).putExtra(StartPage, page.name).putExtra(HeldApp, held?.key),
)

fun Context.openLauncherSettings() = openSettings(Page.Main)

fun Context.openClockSettings() = openSettings(Page.Clock)

fun Context.openDockSettings(app: App) = openSettings(Page.Dock, app)

fun Context.openShortcutSettings(app: App) = openSettings(Page.Shortcuts, app)

fun Context.openHiddenSettings(app: App) = openSettings(Page.Hidden, app)

fun Context.openWelcome() = openSettings(Page.Welcome)

internal var welcomeWaitsForHome = false

// Android brings up the new home app as soon as it gets the role, which hides the welcome page.
fun Context.reopenWelcomeAfterHomeRole() {
    if (!welcomeWaitsForHome || !isHome()) return
    welcomeWaitsForHome = false
    openWelcome()
}

internal fun Context.isHome() = getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)
