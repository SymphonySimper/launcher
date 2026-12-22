package com.symphonysimper.launcher

import android.graphics.Bitmap
import android.graphics.Point
import android.graphics.Rect
import android.os.Build
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.MotionEvent.PointerCoords
import android.view.MotionEvent.PointerProperties
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.platform.io.PlatformTestStorageRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val TIMEOUT = 10_000L
private const val OTHER_APP = "com.google.android.youtube"

@RunWith(AndroidJUnit4::class)
class MenusTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context = instrumentation.targetContext
    private val app = context.packageName
    private val searchField = By.pkg(app).clazz("android.widget.EditText")
    private val appInfo = text(R.string.app_info)
    private val launcherSettings = text(R.string.settings_label)
    private val chrome = By.pkg(app).longClickable(true).hasDescendant(By.text("Chrome"))
    private val clock = By.pkg(app).longClickable(true).hasDescendant(By.text("Clock"))
    private val chromeInDock = By.pkg(app).desc("Chrome")

    @Before
    fun openHome() {
        check(Build.HARDWARE == "ranchu") { "This test changes the home app, so it only runs on an emulator" }
        shell("cmd package set-home-activity $app/${MainActivity::class.java.name}")
        instrumentation.runOnMainSync {
            LauncherApp.instance.prefs.apply {
                initialized = true
                welcomed = true
                dock = listOf("com.android.chrome/com.google.android.apps.chrome.Main")
            }
        }
        device.wakeUp()
        shell("wm dismiss-keyguard")
        device.pressHome()
        find(searchField)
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

    private fun nodes(node: AccessibilityNodeInfo): Sequence<AccessibilityNodeInfo> = sequence {
        yield(node)
        for (i in 0 until node.childCount) node.getChild(i)?.let { yieldAll(nodes(it)) }
    }

    @Test
    fun theMenuIsGoneAfterOpeningAppInfo() {
        openDrawer()
        longPress(chrome)
        find(appInfo).click()
        assertTrue("App info didn't open", device.wait(Until.hasObject(By.pkg("com.android.settings")), TIMEOUT))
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
        assertTrue("The apps didn't reload", device.wait({ LauncherApp.instance.apps.all !== before }, TIMEOUT))
        device.waitForIdle()
    }

    private fun openDrawer() {
        val x = device.displayWidth / 2
        device.swipe(x, device.displayHeight * 3 / 4, x, device.displayHeight / 6, 30)
        find(chrome)
    }

    private fun longPress(icon: BySelector) {
        waitUntilStill(icon)
        find(icon).longClick()
        find(appInfo)
        device.waitForIdle()
    }

    private fun waitUntilStill(selector: BySelector) {
        var last: Rect? = null
        val still = device.wait({
            val now = boundsOf(selector)
            (now != null && now == last).also { last = now }
        }, TIMEOUT)
        assertTrue("$selector is missing or still moving", still)
    }

    private fun boundsOf(selector: BySelector): Rect? = try {
        device.findObject(selector)?.visibleBounds
    } catch (_: StaleObjectException) {
        null
    }

    private fun longPressHome() {
        val x = device.displayWidth / 2
        val y = device.displayHeight / 2
        device.swipe(x, y, x, y, 200)
        find(launcherSettings)
        device.waitForIdle()
    }

    private fun waitForKeyboard() {
        assertTrue("The keyboard didn't open", device.wait({ keyboardShown() }, TIMEOUT))
        device.waitForIdle()
    }

    private fun keyboardShown() = "mInputShown=true" in shell("dumpsys input_method")

    private fun assertGone(selector: BySelector) =
        assertTrue("$selector is still on the screen", device.wait(Until.gone(selector), TIMEOUT))

    private fun find(selector: BySelector): UiObject2 =
        checkNotNull(device.wait(Until.findObject(selector), TIMEOUT)) { "$selector isn't on the screen" }

    private fun text(id: Int): BySelector = By.pkg(app).text(context.getString(id))

    private fun screenshot(name: String) {
        PlatformTestStorageRegistry.getInstance().openOutputFile("$name.png").use {
            instrumentation.uiAutomation.takeScreenshot().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun shell(command: String) = device.executeShellCommand(command)
}
