package com.symphonysimper.launcher

import android.content.Intent
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.service.notification.NotificationListenerService
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

private const val TIMEOUT = 10_000L
private const val OTHER_APP = "com.google.android.youtube"

@RunWith(AndroidJUnit4::class)
class SettingsTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context = instrumentation.targetContext
    private val app = context.packageName
    private val listener = "$app/${BadgeService::class.java.name}"
    private val prefs get() = LauncherApp.instance.prefs

    @Before
    fun startOnAnEmulator() {
        check(Build.HARDWARE == "ranchu") { "This test changes settings, so it only runs on an emulator" }
        instrumentation.runOnMainSync { prefs.welcomed = true }
        device.wakeUp()
        shell("wm dismiss-keyguard")
        waitFor("the apps") { LauncherApp.instance.apps.all.size > 3 }
    }

    @After
    fun takeBadgeAccessBack() {
        shell("cmd notification disallow_listener $listener")
    }

    @Test
    fun screenReadersReorderTheDock() {
        val (first, second, third) = LauncherApp.instance.apps.all
        instrumentation.runOnMainSync { prefs.dock = listOf(first.key, second.key, third.key) }
        open("Dock")
        assertEquals(listOf(down), movesOf(first))
        assertEquals(listOf(up, down), movesOf(second))
        assertEquals(listOf(up), movesOf(third))
        val (row, action) = checkNotNull(moves(third).find { it.second.label == up })
        assertTrue(row.performAction(action.id))
        waitFor("the new order") { prefs.dock == listOf(first.key, third.key, second.key) }
        assertTrue(device.hasObject(By.pkg(app).desc(context.getString(R.string.remove_app, first.label))))
    }

    @Test
    fun draggingTheDockWorksAfterTheAppsChange() {
        val (first, second) = LauncherApp.instance.apps.all
        val installed = LauncherApp.instance.apps.all.map { it.pkg }
        assertTrue("$OTHER_APP isn't in $installed", OTHER_APP in installed)
        instrumentation.runOnMainSync { prefs.dock = listOf(first.key, second.key) }
        open("Dock")
        drag(first, rows = 1)
        waitFor("the first drag") { movesOf(first) == listOf(up) }
        try {
            shell("pm disable-user $OTHER_APP")
            waitFor("the apps to change") { LauncherApp.instance.apps.all.none { it.pkg == OTHER_APP } }
            device.waitForIdle()
            drag(first, rows = -1)
            waitFor("the second drag") { movesOf(first) == listOf(down) }
        } finally {
            shell("pm enable $OTHER_APP")
        }
    }

    @Test
    fun missingDockAppsMakeRoomForNewOnes() {
        val (first, second) = LauncherApp.instance.apps.all
        instrumentation.runOnMainSync {
            prefs.dock = listOf("gone/.A", first.key, "gone/.B", "gone/.C")
            LauncherApp.instance.apps.dock += second.key
        }
        assertEquals(listOf(first.key, second.key, "gone/.A", "gone/.B"), prefs.dock)
        assertEquals(listOf(first.key, second.key), LauncherApp.instance.apps.dock)
    }

    @Test
    fun resettingBringsTheDefaultDockBack() {
        val first = LauncherApp.instance.apps.all.first()
        instrumentation.runOnMainSync {
            prefs.dock = listOf(first.key)
            prefs.themedIcons = true
            LauncherApp.instance.apps.resetSettings()
        }
        waitFor("the default dock") { prefs.dock.size > 1 && first.key !in prefs.dock }
        assertFalse(prefs.themedIcons)
    }

    @Test
    fun backupsReplaceAnOlderFile() {
        val file = File(context.cacheDir, "backup.json").apply { writeText("x".repeat(100_000)) }
        try {
            val first = LauncherApp.instance.apps.all.first().key
            instrumentation.runOnMainSync { prefs.dock = listOf(first) }
            val backup = runBlocking {
                context.saveBackup(Uri.fromFile(file), Backup(thisPhone, prefs.toJson(badgesOn = true, leaveOut = emptyList())))
                context.readBackup(Uri.fromFile(file))
            }
            instrumentation.runOnMainSync {
                prefs.dock = emptyList()
                prefs.restore(backup.settings)
            }
            assertEquals(thisPhone, backup.phone)
            assertEquals(listOf(first), prefs.dock)
        } finally {
            file.delete()
        }
    }

    @Test
    fun turningThemedIconsOffDeletesTheirList() {
        open("Main")
        instrumentation.runOnMainSync { prefs.themedIcons = true }
        waitFor("themed icons") { LauncherApp.instance.apps.all.any { it.picture?.kind == Picture.Kind.Monochrome } }
        val list = File(context.noBackupFilesDir, ThemedIconPack.CACHE).apply { writeText("") }
        instrumentation.runOnMainSync { prefs.themedIcons = false }
        waitFor("the list to go") { !list.exists() }
    }

    @Test
    fun screenReadersFindTheSections() {
        open("Main")
        val headings = nodes(instrumentation.uiAutomation.rootInActiveWindow).filter { it.isHeading }.map { it.text.toString() }.toList()
        assertTrue("$headings", headings.contains(context.getString(R.string.home_drawer)))
    }

    @Test
    fun contactButtonsAreDisabledWhileContactsAreOff() {
        shell("pm grant $app android.permission.READ_CONTACTS")
        instrumentation.runOnMainSync { prefs.contacts = false }
        open("Contacts")
        val call = By.pkg(app).checkable(true).hasDescendant(By.text(context.getString(R.string.call)))
        val before = prefs.contactCall
        assertFalse(device.findObject(call).isEnabled)
        device.findObject(call).click()
        device.waitForIdle()
        assertEquals(before, prefs.contactCall)
        instrumentation.runOnMainSync { prefs.contacts = true }
        waitFor("the button to be enabled") { device.findObject(call)?.isEnabled == true }
        device.findObject(call).click()
        waitFor("the button to change") { prefs.contactCall == !before }
        instrumentation.runOnMainSync {
            prefs.contactCall = before
            prefs.contacts = false
        }
    }

    @Test
    fun aFullDockDisablesAddApp() {
        val apps = LauncherApp.instance.apps.all.take(MAX_DOCK)
        instrumentation.runOnMainSync { prefs.dock = apps.map { it.key } }
        open("Dock")
        val disabled = By.pkg(app).enabled(false).hasDescendant(By.text(context.getString(R.string.add_app)))
        assertTrue(device.hasObject(disabled))
        device.findObject(By.pkg(app).desc(context.getString(R.string.remove_app, apps.first().label))).click()
        assertTrue("Add app is still disabled", device.wait(Until.gone(disabled), TIMEOUT))
    }

    @Test
    fun backupsOfferContactsOnlyWhileTheyAreOn() {
        instrumentation.runOnMainSync { prefs.contacts = false }
        open("Backup")
        device.findObject(By.pkg(app).text(context.getString(R.string.back_up_settings))).click()
        val contacts = By.pkg(app).checkable(true).hasDescendant(By.text(context.getString(R.string.most_used_contacts)))
        val row = checkNotNull(device.wait(Until.findObject(contacts), TIMEOUT))
        assertFalse(row.isEnabled)
        assertFalse(row.isChecked)
        device.pressBack()
    }

    @Test
    fun turningBadgesOffDisconnectsFromNotifications() {
        open("Main")
        instrumentation.runOnMainSync { prefs.badges = true }
        shell("cmd notification allow_listener $listener")
        waitFor("the listener to connect") { connected() }
        instrumentation.runOnMainSync { prefs.badges = false }
        waitFor("the listener to disconnect") { !connected() }
        instrumentation.runOnMainSync { prefs.badges = true }
        waitFor("the listener to connect again") { connected() }
    }

    // Android remembers that a listener disconnected, even after an uninstall.
    @Test
    @SdkSuppress(minSdkVersion = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    fun allowingNotificationsConnectsAfterAnOldDisconnect() {
        open("Main")
        instrumentation.runOnMainSync { prefs.badges = true }
        shell("cmd notification allow_listener $listener")
        waitFor("the listener to connect") { connected() }
        NotificationListenerService.requestUnbind(context.badgeService())
        waitFor("the listener to disconnect") { !connected() }
        shell("cmd notification disallow_listener $listener")

        open("Main")
        device.findObject(By.pkg(app).text(context.getString(R.string.notification_badges))).click()
        assertTrue("Android's settings didn't open", device.wait(Until.gone(By.pkg(app)), TIMEOUT))
        shell("cmd notification allow_listener $listener")
        device.pressBack()
        waitFor("the listener to connect again") { connected() }
    }

    private fun connected() = "ServiceRecord" in shell("dumpsys activity services $listener")

    private val up = context.getString(R.string.move_up)
    private val down = context.getString(R.string.move_down)

    private fun movesOf(app: App) = moves(app).map { (_, action) -> action.label }

    private fun drag(app: App, rows: Int) {
        val row = Rect().also { checkNotNull(rowOf(app)).getBoundsInScreen(it) }
        val handle = row.right - row.height() / 2
        device.swipe(handle, row.centerY(), handle, row.centerY() + rows * row.height(), 30)
    }

    private fun rowOf(app: App): AccessibilityNodeInfo? = nodes(instrumentation.uiAutomation.rootInActiveWindow).firstOrNull { node ->
        node.stateDescription != null && nodes(node).any { it.text?.toString() == app.label }
    }

    private fun moves(app: App): List<Pair<AccessibilityNodeInfo, AccessibilityNodeInfo.AccessibilityAction>> {
        val row = rowOf(app) ?: return emptyList()
        return row.actionList.filter { it.label == up || it.label == down }.map { row to it }
    }

    private fun open(page: String) {
        context.startActivity(
            Intent(context, SettingsActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra("page", page),
        )
        val title = context.getString(
            when (page) {
                "Main" -> R.string.app_name
                "Contacts" -> R.string.contacts
                "Backup" -> R.string.backup_reset
                else -> R.string.dock
            },
        )
        checkNotNull(device.wait(Until.findObject(By.pkg(app).text(title)), TIMEOUT)) { "$page didn't open" }
        device.waitForIdle()
    }

    private fun waitFor(what: String, condition: () -> Boolean) =
        assertTrue("Still waiting for $what", device.wait({ condition() }, TIMEOUT))

    private fun shell(command: String) = device.executeShellCommand(command)
}
