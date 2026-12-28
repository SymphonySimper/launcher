package com.symphonysimper.launcher

import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Assert.assertTrue
import org.junit.Before

abstract class EmulatorTest {
    protected companion object {
        const val TIMEOUT = 10_000L
        const val OTHER_APP = "com.google.android.youtube"
    }

    protected val instrumentation = checkNotNull(InstrumentationRegistry.getInstrumentation())
    protected val device: UiDevice = UiDevice.getInstance(instrumentation)
    protected val context = checkNotNull(instrumentation.targetContext)
    protected val app: String = context.packageName
    protected val prefs get() = LauncherApp.instance.prefs

    @Before
    fun wakeTheEmulator() {
        check(Build.HARDWARE == "ranchu") { "This test changes the phone's settings, so it only runs on an emulator" }
        instrumentation.runOnMainSync { prefs.welcomed = true }
        // Play Store updates its apps on a new emulator. That slows it enough to break gestures.
        shell("pm disable-user com.android.vending")
        device.wakeUp()
        shell("wm dismiss-keyguard")
    }

    protected fun waitFor(what: String, condition: () -> Boolean) =
        assertTrue("Still waiting for $what", device.wait({ condition() }, TIMEOUT))

    protected fun find(selector: BySelector): UiObject2 =
        checkNotNull(device.wait(Until.findObject(selector), TIMEOUT)) { "$selector isn't on the screen" }

    protected fun text(id: Int): BySelector = By.pkg(app).text(context.getString(id))

    protected fun nodes(node: AccessibilityNodeInfo = instrumentation.uiAutomation.rootInActiveWindow): Sequence<AccessibilityNodeInfo> = sequence {
        yield(node)
        for (i in 0 until node.childCount) node.getChild(i)?.let { yieldAll(nodes(it)) }
    }

    protected fun shell(command: String): String = device.executeShellCommand(command)
}
