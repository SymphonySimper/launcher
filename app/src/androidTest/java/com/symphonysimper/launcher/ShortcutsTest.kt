package com.symphonysimper.launcher

import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.Color
import android.graphics.drawable.Icon
import android.provider.Settings
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val LABEL = "Zebra crossing"

@RunWith(AndroidJUnit4::class)
class ShortcutsTest : HomeTest() {
    private val apps get() = LauncherApp.instance.apps
    private val prefs get() = LauncherApp.instance.prefs
    private val shortcuts get() = apps.all.filterIsInstance<Shortcut>()
    private val manager = context.getSystemService(ShortcutManager::class.java)
    private val cell = By.pkg(app).longClickable(true).hasDescendant(By.text(LABEL))
    private val inDock = By.pkg(app).desc(LABEL)

    @Before
    fun pinAShortcut() {
        instrumentation.runOnMainSync { prefs.dock = emptyList() }
        pin(LABEL)
    }

    private fun pin(name: String) {
        val info = ShortcutInfo.Builder(context, "zebra")
            .setShortLabel("Zebra cro…")
            .setLongLabel(LABEL)
            .setIcon(Icon.createWithAdaptiveBitmap(createBitmap(432, 432).apply { eraseColor(Color.rgb(40, 110, 220)) }))
            .setIntent(Intent(Settings.ACTION_SETTINGS))
            .build()
        instrumentation.runOnMainSync { manager.requestPinShortcut(info, null) }
        waitUntilStill(text(R.string.add))
        screenshot("shortcut-sheet")
        find(searchField).text = name
        find(text(R.string.add)).click()
        waitFor("the shortcut called $name") { shortcuts.singleOrNull()?.label == name.ifEmpty { LABEL } }
    }

    @After
    fun removeAll() {
        instrumentation.runOnMainSync { shortcuts.forEach(apps::remove) }
        waitFor("the shortcut to go") { manager.pinnedShortcuts.isEmpty() }
    }

    @Test
    fun aShortcutOpensFromSearch() {
        find(searchField).click()
        waitForKeyboard()
        find(searchField).text = "zebra"
        opens(cell, "shortcut-search")
    }

    @Test
    fun aShortcutOpensFromTheDrawer() {
        waitUntilStill(searchField)
        swipeUp()
        opens(cell, "shortcut-drawer")
    }

    @Test
    fun aShortcutOpensFromTheDock() {
        putInDock()
        opens(inDock, "shortcut-dock")
    }

    @Test
    fun theSettingsPageRemovesAShortcutEverywhere() {
        putInDock()
        context.startActivity(Intent(context, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        find(text(R.string.shortcuts)).click()
        val remove = By.pkg(app).desc(context.getString(R.string.remove_app, LABEL))
        waitUntilStill(remove)
        screenshot("shortcut-settings")
        find(remove).click()
        find(text(R.string.shortcuts_empty))
        screenshot("shortcut-settings-empty")
        assertEquals(emptyList<String>(), prefs.dock)
        goHome()
        assertFalse("The shortcut is still in the dock", device.hasObject(inDock))
        assertEquals(emptyList<Shortcut>(), shortcuts)
    }

    @Test
    fun theMenuLeadsToTheShortcutsPage() {
        waitUntilStill(searchField)
        swipeUp()
        waitUntilStill(cell)
        find(cell).longClick()
        find(text(R.string.remove_shortcut))
        device.waitForIdle()
        screenshot("shortcut-menu")
        find(text(R.string.remove_shortcut)).click()
        waitUntilStill(By.pkg(app).desc(context.getString(R.string.remove_app, LABEL)))
        screenshot("shortcut-menu-page")
        assertEquals(1, shortcuts.size)
    }

    @Test
    fun aShortcutKeepsTheNameItIsGiven() {
        pin("Stripes")
        assertEquals(listOf("Stripes"), prefs.shortcutNames.values.toList())
        goHome()
        find(searchField).click()
        waitForKeyboard()
        find(searchField).text = "stripes"
        find(By.pkg(app).longClickable(true).hasDescendant(By.text("Stripes")))
        instrumentation.runOnMainSync { apps.remove(shortcuts.single()) }
        assertEquals(emptyMap<String, String>(), prefs.shortcutNames)
    }

    @Test
    fun anEmptyNameKeepsTheShortcutsOwn() {
        pin("Stripes")
        pin("")
        assertEquals(emptyMap<String, String>(), prefs.shortcutNames)
    }

    private fun putInDock() = instrumentation.runOnMainSync { apps.dock = listOf(shortcuts.single().key) }

    private fun opens(icon: BySelector, name: String) {
        waitUntilStill(icon)
        screenshot(name)
        find(icon).click()
        waitForApp("com.android.settings")
    }
}
