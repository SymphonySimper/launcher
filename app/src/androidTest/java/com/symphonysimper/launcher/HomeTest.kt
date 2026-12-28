package com.symphonysimper.launcher

import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.platform.io.PlatformTestStorageRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Assert.assertTrue
import org.junit.Before

private const val TIMEOUT = 10_000L

abstract class HomeTest {
    protected val instrumentation = checkNotNull(InstrumentationRegistry.getInstrumentation())
    protected val device: UiDevice = UiDevice.getInstance(instrumentation)
    protected val context = checkNotNull(instrumentation.targetContext)
    protected val app: String = context.packageName
    protected val searchField: BySelector = By.pkg(app).clazz("android.widget.EditText")

    @Before
    fun openHome() {
        check(Build.HARDWARE == "ranchu") { "This test changes the home app, so it only runs on an emulator" }
        shell("cmd package set-home-activity $app/${MainActivity::class.java.name}")
        instrumentation.runOnMainSync {
            LauncherApp.instance.prefs.apply {
                initialized = true
                welcomed = true
            }
        }
        device.wakeUp()
        shell("wm dismiss-keyguard")
        goHome()
    }

    protected fun goHome() {
        device.pressHome()
        waitUntilStill(searchField)
    }

    protected fun swipeUp() {
        val x = device.displayWidth / 2
        device.swipe(x, device.displayHeight * 3 / 4, x, device.displayHeight / 6, 30)
    }

    protected fun waitUntilStill(selector: BySelector) {
        var last: Rect? = null
        waitFor("$selector to stay still") {
            val now = boundsOf(selector)
            (now != null && now == last).also { last = now }
        }
    }

    private fun boundsOf(selector: BySelector): Rect? = try {
        device.findObject(selector)?.visibleBounds
    } catch (_: StaleObjectException) {
        null
    }

    protected fun waitForKeyboard() {
        // Android calls the keyboard shown before it slides in, so this waits for the search field to rise with it.
        waitFor("the keyboard") { keyboardShown() && boundsOf(searchField).let { it != null && it.bottom < device.displayHeight * 3 / 4 } }
        waitUntilStill(searchField)
    }

    protected fun keyboardShown() = "mInputShown=true" in shell("dumpsys input_method")

    protected fun waitFor(what: String, condition: () -> Boolean) =
        assertTrue("Still waiting for $what", device.wait({ condition() }, TIMEOUT))

    protected fun waitForApp(pkg: String) =
        assertTrue("$pkg didn't open", device.wait(Until.hasObject(By.pkg(pkg)), TIMEOUT))

    protected fun assertGone(selector: BySelector) =
        assertTrue("$selector is still on the screen", device.wait(Until.gone(selector), TIMEOUT))

    protected fun find(selector: BySelector): UiObject2 =
        checkNotNull(device.wait(Until.findObject(selector), TIMEOUT)) { "$selector isn't on the screen" }

    protected fun text(id: Int): BySelector = By.pkg(app).text(context.getString(id))

    protected fun screenshot(name: String) {
        PlatformTestStorageRegistry.getInstance().openOutputFile("$name.png").use {
            instrumentation.uiAutomation.takeScreenshot().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    protected fun shell(command: String): String = device.executeShellCommand(command)
}
