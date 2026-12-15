package com.symphonysimper.launcher.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until

val PACKAGE: String = InstrumentationRegistry.getArguments().getString("targetAppId")!!

// Installing the app makes Android forget the default home app. Home then shows a picker.
fun MacrobenchmarkScope.goHome() {
    device.executeShellCommand("cmd package set-home-activity $PACKAGE/com.symphonysimper.launcher.MainActivity")
    pressHome()
}

/** Goes through the welcome page, which opens the first time the launcher runs. */
fun turnOnContactSearch() {
    val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    device.executeShellCommand("pm grant $PACKAGE android.permission.READ_CONTACTS")
    device.executeShellCommand("pm grant $PACKAGE android.permission.CALL_PHONE")
    device.executeShellCommand("am start -W -n $PACKAGE/com.symphonysimper.launcher.MainActivity")
    fun find(selector: BySelector) =
        checkNotNull(device.wait(Until.findObject(selector), 30_000)) { "$selector isn't on the welcome page" }
    find(By.pkg(PACKAGE).text("Contacts in search")).click()
    find(By.pkg(PACKAGE).desc("Done"))
    find(By.pkg(PACKAGE).text("Done")).click()
    device.waitForIdle()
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
    searchField().click()
    device.waitForIdle()
}

fun MacrobenchmarkScope.enter(text: String) {
    searchField().text = text
    device.waitForIdle()
}

fun MacrobenchmarkScope.search() {
    openSearch()
    for (typed in listOf("cal", "2+2", "example.com")) {
        for (end in 1..typed.length) enter(typed.take(end))
        enter("")
    }
    val x = device.displayWidth / 2
    device.swipe(x, device.displayHeight / 2, x, device.displayHeight / 10, 4)
    device.waitForIdle()
    device.pressBack()
    device.pressBack()
    device.waitForIdle()
}

private fun MacrobenchmarkScope.searchField() =
    checkNotNull(device.wait(Until.findObject(By.clazz("android.widget.EditText")), 10_000)) { "There's no search field" }
