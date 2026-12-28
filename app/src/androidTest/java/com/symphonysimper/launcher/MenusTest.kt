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

private const val OTHER_APP = "com.google.android.youtube"

@RunWith(AndroidJUnit4::class)
class MenusTest : HomeTest() {
    private val appInfo = text(R.string.app_info)
    private val launcherSettings = text(R.string.settings_label)
    private val chrome = By.pkg(app).longClickable(true).hasDescendant(By.text("Chrome"))
    private val clock = By.pkg(app).longClickable(true).hasDescendant(By.text("Clock"))
    private val chromeInDock = By.pkg(app).desc("Chrome")

    @Before
    fun putChromeInTheDock() {
        instrumentation.runOnMainSync { LauncherApp.instance.prefs.dock = listOf("com.android.chrome/com.google.android.apps.chrome.Main") }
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
