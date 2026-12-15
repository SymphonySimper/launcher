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
    openDrawer()
    openAndCloseAppMenu()
    scrollDrawer()
    device.pressBack()
    device.waitForIdle()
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

fun MacrobenchmarkScope.openDrawer() {
    val x = device.displayWidth / 2
    device.swipe(x, device.displayHeight * 3 / 4, x, device.displayHeight / 6, 30)
    device.waitForIdle()
}

fun MacrobenchmarkScope.openAndCloseAppMenu() {
    device.findObjects(By.longClickable(true)).first { it.visibleCenter.y < device.displayHeight / 2 }.longClick()
    device.waitForIdle()
    device.pressBack()
    device.waitForIdle()
}

fun MacrobenchmarkScope.scrollDrawer() {
    val x = device.displayWidth / 2
    repeat(2) {
        device.swipe(x, device.displayHeight * 3 / 4, x, device.displayHeight / 4, 8)
        device.waitForIdle()
    }
    repeat(2) {
        device.swipe(x, device.displayHeight / 4, x, device.displayHeight * 3 / 4, 8)
        device.waitForIdle()
    }
}

fun MacrobenchmarkScope.openSearch() {
    device.wait(Until.findObject(SearchField), 2_000)?.click()
    device.waitForIdle()
}

fun MacrobenchmarkScope.type(text: String) {
    device.findObject(SearchField)?.text = text
    device.waitForIdle()
}

fun MacrobenchmarkScope.search() {
    openSearch()
    for (typed in listOf("cal", "2+2", "example.com")) {
        for (end in 1..typed.length) type(typed.take(end))
        type("")
    }
    val x = device.displayWidth / 2
    device.swipe(x, device.displayHeight / 2, x, device.displayHeight / 10, 4)
    device.waitForIdle()
    device.pressBack()
    device.pressBack()
    device.waitForIdle()
}

private val SearchField = By.clazz("android.widget.EditText")
