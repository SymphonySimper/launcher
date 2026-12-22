package com.symphonysimper.launcher

import android.content.Intent
import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val TIMEOUT = 10_000L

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
    fun screenReadersFindTheSections() {
        open("Main")
        val headings = nodes(instrumentation.uiAutomation.rootInActiveWindow).filter { it.isHeading }.map { it.text.toString() }.toList()
        assertTrue("$headings", headings.contains(context.getString(R.string.home_drawer)))
    }

    @Test
    fun turningBadgesOffDisconnectsFromNotifications() {
        instrumentation.runOnMainSync { prefs.badges = true }
        shell("cmd notification allow_listener $listener")
        waitFor("the listener to connect") { connected() }
        instrumentation.runOnMainSync { prefs.badges = false }
        waitFor("the listener to disconnect") { !connected() }
        instrumentation.runOnMainSync { prefs.badges = true }
        waitFor("the listener to connect again") { connected() }
    }

    private fun connected() = "ServiceRecord" in shell("dumpsys activity services $listener")

    private val up = context.getString(R.string.move_up)
    private val down = context.getString(R.string.move_down)

    private fun movesOf(app: App) = moves(app).map { (_, action) -> action.label }

    private fun moves(app: App): List<Pair<AccessibilityNodeInfo, AccessibilityNodeInfo.AccessibilityAction>> {
        val row = nodes(instrumentation.uiAutomation.rootInActiveWindow).first { node ->
            node.stateDescription != null && nodes(node).any { it.text?.toString() == app.label }
        }
        return row.actionList.filter { it.label == up || it.label == down }.map { row to it }
    }

    private fun open(page: String) {
        context.startActivity(
            Intent(context, SettingsActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra("page", page),
        )
        val title = context.getString(if (page == "Main") R.string.app_name else R.string.dock)
        checkNotNull(device.wait(Until.findObject(By.pkg(app).text(title)), TIMEOUT)) { "$page didn't open" }
        device.waitForIdle()
    }

    private fun waitFor(what: String, condition: () -> Boolean) =
        assertTrue("Still waiting for $what", device.wait({ condition() }, TIMEOUT))

    private fun shell(command: String) = device.executeShellCommand(command)
}
