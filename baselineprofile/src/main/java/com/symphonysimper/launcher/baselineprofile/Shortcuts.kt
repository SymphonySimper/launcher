package com.symphonysimper.launcher.baselineprofile

import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.Icon
import android.provider.Settings
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until

private const val ICON_PX = 432
private const val HUES = 360
private const val HUE_STEP = 47
private const val SHEET_TIMEOUT = 30_000L

/** Asks the launcher to pin made-up chats, the way a chat app does. Only the launcher can pin, so this taps Add on its sheet. */
fun pinShortcuts(count: Int) {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val device = UiDevice.getInstance(instrumentation)
    val context = instrumentation.context
    val manager = context.getSystemService(ShortcutManager::class.java)
    val add = By.pkg(PACKAGE).text("Add")
    setAsHome(device)
    repeat(count) { n ->
        val picture = Bitmap.createBitmap(ICON_PX, ICON_PX, Bitmap.Config.ARGB_8888)
        picture.eraseColor(Color.HSVToColor(floatArrayOf((n * HUE_STEP % HUES).toFloat(), 0.7f, 0.8f)))
        val chat = ShortcutInfo.Builder(context, "chat$n")
            .setShortLabel("Chat $n")
            .setIcon(Icon.createWithAdaptiveBitmap(picture))
            .setIntent(Intent(Settings.ACTION_SETTINGS))
            .build()
        check(manager.requestPinShortcut(chat, null)) { "The launcher can't pin shortcuts" }
        checkNotNull(device.wait(Until.findObject(add), SHEET_TIMEOUT)) { "The sheet for shortcut $n didn't open" }.click()
        check(device.wait(Until.gone(add), SHEET_TIMEOUT)) { "The sheet for shortcut $n didn't close" }
    }
    val pinned = manager.getShortcuts(ShortcutManager.FLAG_MATCH_PINNED).size
    check(pinned >= count) { "Expected $count pinned shortcuts, found $pinned" }
}
