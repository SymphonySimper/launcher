package com.symphonysimper.launcher

import android.graphics.Point
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.MotionEvent.PointerCoords
import android.view.MotionEvent.PointerProperties
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern

private const val CHROME = "com.android.chrome/com.google.android.apps.chrome.Main"
private const val OTHER_APP = "com.google.android.youtube"

@RunWith(AndroidJUnit4::class)
class MenusTest : HomeTest() {
    private val appInfo = text(R.string.app_info)
    private val launcherSettings = text(R.string.settings_label)
    private val chrome = By.pkg(app).longClickable(true).hasDescendant(By.text("Chrome"))
    private val clock = By.pkg(app).longClickable(true).hasDescendant(By.text("Clock"))
    private val time = By.pkg(app).text(Pattern.compile("\\d{1,2}:\\d{2}"))
    private val prefs get() = LauncherApp.instance.prefs
    private val chromeInDock = By.pkg(app).desc("Chrome")

    @Before
    fun putChromeInTheDock() {
        instrumentation.runOnMainSync { prefs.dock = listOf(CHROME) }
        find(chromeInDock)
    }

    @Test
    fun backClosesADrawerMenuAndKeepsTheDrawer() {
        openDrawer()
        longPress(chrome)
        screenshot("drawer-menu")
        device.pressBack()
        assertGone(appInfo)
        find(chrome)
    }

    @Test
    fun backClosesASearchMenuAndKeepsTheKeyboard() {
        find(searchField).click()
        waitForKeyboard()
        find(searchField).text = "chr"
        longPress(chrome)
        assertTrue("Opening the menu hid the keyboard", keyboardShown())
        screenshot("search-menu")
        device.pressBack()
        assertGone(appInfo)
        assertTrue("Back hid the keyboard", keyboardShown())
        device.pressBack()
        device.pressBack()
    }

    @Test
    fun onlyTheMenuCanBeReachedWhileItIsOpen() {
        openDrawer()
        longPress(chrome)
        assertNull("Icons can be reached behind the menu", device.findObject(chrome))
        assertNull("The search field can be reached behind the menu", device.findObject(searchField))
        device.click(device.displayWidth / 2, device.displayHeight * 2 / 3)
        assertGone(appInfo)
        find(chrome)
    }

    @Test
    fun homeClosesTheMenu() {
        openDrawer()
        longPress(chrome)
        device.pressHome()
        assertGone(appInfo)
        longPressHome()
        screenshot("home-menu")
        device.pressHome()
        assertGone(launcherSettings)
    }

    @Test
    fun screenReadersOpenLauncherSettingsFromTheClock() {
        val label = context.getString(R.string.settings_label)
        val (node, action) = nodes(instrumentation.uiAutomation.rootInActiveWindow)
            .firstNotNullOf { node -> node.actionList.find { it.label == label }?.let { node to it } }
        assertTrue(node.performAction(action.id))
        find(text(R.string.style))
        find(text(R.string.hidden_in_search))
        screenshot("settings-main")
    }

    @Test
    fun theMenuIsGoneAfterOpeningAppInfo() {
        openDrawer()
        longPress(chrome)
        find(appInfo).click()
        waitForApp("com.android.settings")
        device.pressHome()
        find(searchField)
        assertFalse("The menu is still open", device.hasObject(appInfo))
    }

    @Test
    fun theMenuStaysOpenWhileAnotherAppUpdates() {
        openDrawer()
        longPress(chrome)
        try {
            reloadAppsWith("pm disable-user $OTHER_APP")
            find(appInfo)
        } finally {
            reloadAppsWith("pm enable $OTHER_APP")
        }
        find(appInfo)
        device.pressBack()
        assertGone(appInfo)
        find(chrome)
    }

    @Test
    fun anAppThatChangesLeavesTheOthersAlone() {
        val before = LauncherApp.instance.apps.all
        try {
            reloadAppsWith("pm disable-user $OTHER_APP")
            val after = LauncherApp.instance.apps.all
            assertEquals(before.filter { it.pkg != OTHER_APP }, after)
        } finally {
            reloadAppsWith("pm enable $OTHER_APP")
        }
    }

    @Test
    fun theDrawerMenuLeadsToTheAppsSwitch() {
        instrumentation.runOnMainSync { prefs.hidden = emptySet() }
        openDrawer()
        longPress(chrome)
        find(text(R.string.hide_app)).click()
        find(text(R.string.hidden_apps))
        waitUntilStill(chromeSwitch(on = false))
        screenshot("menu-to-hide")
        assertEquals(emptySet<String>(), prefs.hidden)
        val place = find(chromeSwitch(on = false)).visibleBounds
        find(chromeSwitch(on = false)).click()
        find(chromeSwitch(on = true))
        screenshot("menu-hidden")
        assertEquals(setOf(CHROME), prefs.hidden)
        assertEquals("The row moved", place, find(chromeSwitch(on = true)).visibleBounds)
        find(chromeSwitch(on = true)).click()
        find(chromeSwitch(on = false))
        assertEquals(emptySet<String>(), prefs.hidden)
    }

    @Test
    fun aHiddenAppsMenuLeadsToItsRow() {
        instrumentation.runOnMainSync {
            prefs.hidden = setOf(CHROME)
            prefs.hiddenInSearch = true
        }
        find(searchField).click()
        waitForKeyboard()
        find(searchField).text = "chr"
        longPress(chrome)
        find(text(R.string.unhide_app)).click()
        waitUntilStill(chromeSwitch(on = true))
        assertFalse("The apps start out grouped", device.hasObject(text(R.string.hidden)))
        screenshot("hidden-list")
        find(By.pkg(app).desc(context.getString(R.string.hidden_first))).click()
        waitUntilStill(text(R.string.hidden))
        screenshot("hidden-group")
        assertTrue(find(chromeSwitch(on = true)).visibleBounds.bottom <= find(text(R.string.other_apps)).visibleBounds.top)
        find(By.pkg(app).desc(context.getString(R.string.one_list))).click()
        assertGone(text(R.string.hidden))
        assertEquals(setOf(CHROME), prefs.hidden)
        find(searchField).click()
        find(searchField).text = "chr"
        waitUntilStill(chromeSwitch(on = true))
        screenshot("hidden-search")
        find(chromeSwitch(on = true)).click()
        find(chromeSwitch(on = false))
        assertEquals(emptySet<String>(), prefs.hidden)
        instrumentation.runOnMainSync {
            prefs.hidden = emptySet()
            prefs.hiddenInSearch = false
        }
    }

    @Test
    fun theDockMenuLeadsToTheDockPage() {
        longPress(chromeInDock)
        find(text(R.string.edit_dock)).click()
        waitUntilStill(By.pkg(app).desc(context.getString(R.string.remove_app, "Chrome")))
        screenshot("menu-dock-page")
        assertEquals(listOf(CHROME), prefs.dock)
    }

    @Test
    fun holdingTheClockLeadsToChoosingItsApp() {
        waitUntilStill(time)
        find(time).longClick()
        find(text(R.string.clock_settings))
        device.waitForIdle()
        screenshot("clock-menu")
        find(text(R.string.clock_settings)).click()
        find(text(R.string.clock_app)).click()
        find(By.pkg(app).clickable(true).hasDescendant(By.text("Chrome"))).click()
        waitUntilStill(By.pkg(app).desc("Chrome"))
        screenshot("clock-page")
        assertEquals(CHROME, prefs.clockApp)
        find(text(R.string.clock_app)).click()
        waitUntilStill(text(R.string.system_default))
        screenshot("clock-app-picker")
        goHome()
        find(time).click()
        waitForApp("com.android.chrome")
        goHome()
        instrumentation.runOnMainSync { prefs.clockApp = "gone/.App" }
        find(time).click()
        waitForApp("com.google.android.deskclock")
        instrumentation.runOnMainSync { prefs.clockApp = "" }
    }

    @Test
    fun holdingTheDateOpensItsMenu() {
        val date = By.pkg(app).text(Pattern.compile(".*day.*"))
        waitUntilStill(date)
        find(date).longClick()
        find(text(R.string.clock_settings))
        device.waitForIdle()
        screenshot("date-menu")
        device.pressBack()
        assertGone(text(R.string.clock_settings))
    }

    @Test
    fun aDockIconHasAMenu() {
        longPress(chromeInDock)
        screenshot("dock-menu")
        device.pressBack()
        assertGone(appInfo)
        find(chromeInDock)
    }

    @Test
    fun holdingTwoIconsLeavesBothWorking() {
        openDrawer()
        waitUntilStill(chrome)
        hold(find(chrome).visibleCenter, find(clock).visibleCenter)
        find(appInfo)
        device.pressBack()
        assertGone(appInfo)
        longPress(chrome)
    }

    private fun hold(vararg fingers: Point) {
        val start = SystemClock.uptimeMillis()
        val ids = fingers.indices.map { PointerProperties().apply { id = it; toolType = MotionEvent.TOOL_TYPE_FINGER } }.toTypedArray()
        val places = fingers.map { PointerCoords().apply { x = it.x.toFloat(); y = it.y.toFloat(); pressure = 1f; size = 1f } }.toTypedArray()
        fun send(action: Int, finger: Int) {
            val event = MotionEvent.obtain(
                start, SystemClock.uptimeMillis(), action or (finger shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), finger + 1,
                ids, places, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0,
            )
            check(instrumentation.uiAutomation.injectInputEvent(event, true)) { "The touch wasn't delivered" }
            event.recycle()
        }
        send(MotionEvent.ACTION_DOWN, 0)
        for (finger in 1..fingers.lastIndex) {
            SystemClock.sleep(100)
            send(MotionEvent.ACTION_POINTER_DOWN, finger)
        }
        SystemClock.sleep(1_000)
        for (finger in fingers.lastIndex downTo 1) send(MotionEvent.ACTION_POINTER_UP, finger)
        send(MotionEvent.ACTION_UP, 0)
    }

    private fun reloadAppsWith(command: String) {
        val before = LauncherApp.instance.apps.all
        shell(command)
        waitFor("the apps to reload") { LauncherApp.instance.apps.all !== before }
        device.waitForIdle()
    }

    private fun chromeSwitch(on: Boolean) = By.pkg(app).checkable(true).checked(on).hasDescendant(By.text("Chrome"))

    private fun openDrawer() {
        swipeUp()
        find(chrome)
    }

    private fun longPress(icon: BySelector) {
        waitUntilStill(icon)
        find(icon).longClick()
        find(appInfo)
        device.waitForIdle()
    }

    private fun longPressHome() {
        val x = device.displayWidth / 2
        val y = device.displayHeight / 2
        device.swipe(x, y, x, y, 200)
        find(launcherSettings)
        device.waitForIdle()
    }
}

internal fun nodes(node: AccessibilityNodeInfo): Sequence<AccessibilityNodeInfo> = sequence {
    yield(node)
    for (i in 0 until node.childCount) node.getChild(i)?.let { yieldAll(nodes(it)) }
}
