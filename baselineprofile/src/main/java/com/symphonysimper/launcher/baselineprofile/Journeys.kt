package com.symphonysimper.launcher.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.Until

val PACKAGE: String = InstrumentationRegistry.getArguments().getString("targetAppId")!!

// Installing the app makes Android forget the default home app. Home then shows a picker.
fun MacrobenchmarkScope.goHome() {
    device.executeShellCommand("cmd package set-home-activity $PACKAGE/com.symphonysimper.launcher.MainActivity")
    pressHome()
}

fun MacrobenchmarkScope.useLauncher() {
    openAndScrollDrawer()
    search()
    openHomeMenu()
}

fun MacrobenchmarkScope.openHomeMenu() {
    val x = device.displayWidth / 2
    val y = device.displayHeight / 2
    device.swipe(x, y, x, y, 200)
    device.waitForIdle()
    device.pressBack()
    device.waitForIdle()
}

fun MacrobenchmarkScope.openAndScrollDrawer() {
    val x = device.displayWidth / 2
    device.swipe(x, device.displayHeight * 3 / 4, x, device.displayHeight / 6, 30)
    device.waitForIdle()
    device.findObjects(By.longClickable(true)).first { it.visibleCenter.y < device.displayHeight / 2 }.longClick()
    device.waitForIdle()
    device.pressBack()
    device.waitForIdle()
    repeat(2) {
        device.swipe(x, device.displayHeight * 3 / 4, x, device.displayHeight / 4, 8)
        device.waitForIdle()
    }
    repeat(2) {
        device.swipe(x, device.displayHeight / 4, x, device.displayHeight * 3 / 4, 8)
        device.waitForIdle()
    }
    device.pressBack()
    device.waitForIdle()
}

fun MacrobenchmarkScope.search() {
    val field = device.wait(Until.findObject(By.clazz("android.widget.EditText")), 2_000) ?: return
    field.click()
    device.waitForIdle()
    for (typed in listOf("cal", "2+2", "example.com")) {
        for (end in 1..typed.length) {
            device.findObject(By.clazz("android.widget.EditText"))?.text = typed.take(end)
            device.waitForIdle()
        }
        device.findObject(By.clazz("android.widget.EditText"))?.text = ""
        device.waitForIdle()
    }
    val x = device.displayWidth / 2
    device.swipe(x, device.displayHeight / 2, x, device.displayHeight / 10, 4)
    device.waitForIdle()
    device.pressBack()
    device.pressBack()
    device.waitForIdle()
}
