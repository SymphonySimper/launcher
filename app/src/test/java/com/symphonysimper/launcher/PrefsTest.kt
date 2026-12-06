package com.symphonysimper.launcher

import android.content.SharedPreferences
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PrefsTest {
    private fun prefs() = Prefs(FakePreferences())

    @Test fun roundTrip() {
        val beach = Theme(id = 5, name = "Beach")
        val from = prefs().apply {
            dock = listOf("a/.A", "b/.B")
            hidden = setOf("c/.C")
            searchOnly = setOf("d/.D")
            contacts = true
            contactWhatsApp = false
            contactMessage = true
            contactCall = false
            engine = CUSTOM_ENGINE
            customUrl = "https://example.com/?q=%s"
            portraitOnly = false
            layoutScale = 0.85f
            themedDock = false
            themedDrawer = true
            shuffle = Shuffle.Daily
            themes = listOf(beach)
            activeThemeId = beach.id
        }
        val json = LauncherZip.parseSettings(from.toJson(badgesOn = true, contactsOn = true).pretty())
        requireBackup(json)
        val restored = beach.copy(id = 9)
        val to = prefs().apply { restoreOverDefaults(json, mapOf("5" to restored)) }
        assertEquals(from.dock, to.dock)
        assertEquals(from.hidden, to.hidden)
        assertEquals(from.searchOnly, to.searchOnly)
        assertEquals(true, to.badges)
        assertEquals(true, to.contacts)
        assertEquals(from.contactWhatsApp, to.contactWhatsApp)
        assertEquals(from.contactMessage, to.contactMessage)
        assertEquals(from.contactCall, to.contactCall)
        assertEquals(from.engine, to.engine)
        assertEquals(from.customUrl, to.customUrl)
        assertEquals(from.portraitOnly, to.portraitOnly)
        assertEquals(from.layoutScale, to.layoutScale)
        assertEquals(from.themedDock, to.themedDock)
        assertEquals(from.themedDrawer, to.themedDrawer)
        assertEquals(from.shuffle, to.shuffle)
        assertEquals(restored, to.activeTheme)
        assertEquals(true, to.initialized)
    }

    @Test fun sampleBackupAlwaysRestores() {
        val sample = """
            {
              "version": 3,
              "home": {
                "dock": ["com.android.dialer/.Main", "com.android.camera/.Camera#10"],
                "hiddenApps": ["com.android.stk/.Stk"],
                "searchOnlyApps": ["com.example.bank/.Main"],
                "notificationBadges": true,
                "portraitOnly": false
              },
              "style": { "size": 0.9, "themedDock": false, "themedDrawer": true },
              "themes": { "active": "37", "shuffle": "daily" },
              "search": {
                "engine": "duckduckgo",
                "customUrl": "",
                "contacts": { "enabled": true, "whatsApp": false, "message": true, "call": false }
              }
            }
        """
        val json = LauncherZip.parseSettings(sample)
        requireBackup(json)
        val beach = Theme(id = 2, name = "Beach")
        val prefs = prefs().apply { restoreOverDefaults(json, mapOf("12" to Theme(id = 1), "37" to beach)) }
        assertEquals(listOf("com.android.dialer/.Main", "com.android.camera/.Camera#10"), prefs.dock)
        assertEquals(setOf("com.android.stk/.Stk"), prefs.hidden)
        assertEquals(setOf("com.example.bank/.Main"), prefs.searchOnly)
        assertEquals(true, prefs.badges)
        assertEquals(false, prefs.portraitOnly)
        assertEquals(0.9f, prefs.layoutScale)
        assertEquals(false, prefs.themedDock)
        assertEquals(true, prefs.themedDrawer)
        assertEquals(beach, prefs.activeTheme)
        assertEquals(Shuffle.Daily, prefs.shuffle)
        assertEquals("duckduckgo", prefs.engine)
        assertEquals(true, prefs.contacts)
        assertEquals(false, prefs.contactWhatsApp)
        assertEquals(true, prefs.contactMessage)
        assertEquals(false, prefs.contactCall)
    }

    @Test fun missingKeysKeepDefaults() {
        val prefs = prefs().apply {
            dock = listOf("phone/.Default")
            hidden = setOf("self/.Main")
            resetToDefaults()
            restoreOverDefaults(JSONObject("""{"version": 3, "home": {}, "search": {}}"""), emptyMap())
        }
        assertEquals(listOf("phone/.Default"), prefs.dock)
        assertEquals(setOf("self/.Main"), prefs.hidden)
        assertEquals(emptySet<String>(), prefs.searchOnly)
        assertEquals(false, prefs.badges)
        assertEquals(true, prefs.portraitOnly)
        assertEquals(DEFAULT_SCALE, prefs.layoutScale)
        assertEquals(true, prefs.themedDock)
        assertEquals(false, prefs.themedDrawer)
        assertEquals(Shuffle.Off, prefs.shuffle)
        assertEquals("google", prefs.engine)
        assertEquals(false, prefs.contacts)
        assertEquals(true, prefs.contactWhatsApp)
        assertEquals(false, prefs.contactMessage)
        assertEquals(true, prefs.contactCall)
    }

    @Test fun unknownValuesFallBack() {
        val json = JSONObject("""{"version": 3, "home": {}, "themes": {"shuffle": "hourly"}, "search": {"engine": "bing"}, "extra": 1}""")
        val prefs = prefs().apply { restoreOverDefaults(json, emptyMap()) }
        assertEquals(Shuffle.Off, prefs.shuffle)
        assertEquals("google", prefs.engine)
    }

    @Test fun backupHoldsWhatTheTogglesShow() {
        val prefs = prefs().apply { contacts = true }
        val json = prefs.toJson(badgesOn = false, contactsOn = false)
        assertEquals(false, json.getJSONObject("home").getBoolean("notificationBadges"))
        assertEquals(false, json.getJSONObject("search").getJSONObject("contacts").getBoolean("enabled"))
    }

    @Test fun themeFilesAreNotBackups() {
        val json = LauncherZip.parseSettings(LauncherZip.settings().toString())
        assertThrows(ThemesOnly::class.java) { requireBackup(json) }
    }

    @Test fun rejectsOtherVersions() {
        listOf("""{"version": 2}""", """{"version": 4}""", "{}").forEach { text ->
            assertThrows(IllegalArgumentException::class.java) { LauncherZip.parseSettings(text) }
        }
        assertThrows(IllegalArgumentException::class.java) { LauncherZip.parseSettings(null) }
    }

    @Test fun turningContactsOffForgetsContactUses() {
        val prefs = prefs()
        prefs.contacts = true
        prefs.contactUses.record("lookup")
        prefs.appUses.record("a/.A")
        prefs.contacts = false
        assertEquals(emptyList<String>(), prefs.contactUses.keys)
        assertEquals(listOf("a/.A"), prefs.appUses.keys)
    }

    @Test fun hiddenWinsOverSearchOnly() {
        val json = JSONObject("""{"version": 3, "home": {"hiddenApps": ["a/.A"], "searchOnlyApps": ["a/.A", "b/.B"]}, "search": {}}""")
        val prefs = prefs().apply { restoreOverDefaults(json, emptyMap()) }
        assertEquals(setOf("b/.B"), prefs.searchOnly)
    }

    @Test fun dockKeepsFourApps() {
        val json = JSONObject("""{"version": 3, "home": {"dock": ["a", "b", "c", "d", "e"]}, "search": {}}""")
        assertEquals(listOf("a", "b", "c", "d"), prefs().apply { restoreOverDefaults(json, emptyMap()) }.dock)
    }

    @Test fun setVisibilityMovesEveryKey() {
        val prefs = prefs()
        prefs.hidden = setOf("a/.A")
        prefs.searchOnly = setOf("b/.B", "c/.C")
        prefs.setVisibility(listOf("a/.A", "b/.B"), Visibility.SearchOnly)
        assertEquals(emptySet<String>(), prefs.hidden)
        assertEquals(setOf("a/.A", "b/.B", "c/.C"), prefs.searchOnly)
        prefs.setVisibility(listOf("a/.A", "c/.C"), Visibility.Hidden)
        assertEquals(setOf("a/.A", "c/.C"), prefs.hidden)
        assertEquals(setOf("b/.B"), prefs.searchOnly)
    }

    @Test fun themesRoundTripThroughStorage() {
        val store = FakePreferences()
        val beach = Theme(id = 3, name = "Beach").withPicture(WallpaperSlot.HomeLight, 1).withSeed(Mode.Dark, 0xFF1B6EF3.toInt())
        val city = Theme(id = 4, name = "City").withPicture(WallpaperSlot.HomeLight, 2)
        Prefs(store).apply {
            themes = listOf(beach, city)
            activeThemeId = city.id
        }
        val read = Prefs(store)
        assertEquals(listOf(beach, city), read.themes)
        assertEquals(city, read.activeTheme)
    }

    @Test fun activeThemeFallsBackToFirst() {
        val first = Theme(id = 1, name = "First")
        val prefs = prefs().apply {
            themes = listOf(first, Theme(id = 2))
            activeThemeId = 9
        }
        assertEquals(first, prefs.activeTheme)
    }

    @Test fun newIdsCountUp() {
        val store = FakePreferences()
        assertEquals(1, Prefs(store).newId())
        assertEquals(2, Prefs(store).newId())
    }

    @Test fun resetKeepsThemes() {
        val beach = Theme(id = 1, name = "Beach").withPicture(WallpaperSlot.HomeLight, 2).withSeed(Mode.Light, 0xFF1B6EF3.toInt())
        val prefs = prefs().apply {
            themes = listOf(beach)
            shuffle = Shuffle.Daily
            themedDrawer = true
        }
        prefs.resetToDefaults()
        assertEquals(listOf(beach), prefs.themes)
        assertEquals(Shuffle.Off, prefs.shuffle)
        assertEquals(false, prefs.themedDrawer)
    }

    @Test fun scaleStaysInRange() {
        val json = JSONObject("""{"version": 3, "home": {}, "style": {"size": 3}, "search": {}}""")
        assertEquals(MAX_SCALE, prefs().apply { restoreOverDefaults(json, emptyMap()) }.layoutScale)
    }

    @Test fun recentUsesKeepTheNewestFirstAndCount() {
        val uses = prefs().appUses
        uses.record("a")
        uses.record("b")
        uses.record("a")
        assertEquals(listOf("a", "b", "a"), uses.keys)
        assertEquals(2, uses.counts[item("a")])
        assertEquals(0, uses.counts[item("c")])
    }

    private fun item(key: String) = object : SearchItem {
        override val searchName = SearchName(key)
        override val useKey = key
    }
}

private class FakePreferences : SharedPreferences {
    private val values = mutableMapOf<String, Any?>()

    override fun getAll(): Map<String, *> = values
    override fun getString(key: String, defValue: String?) = values[key] as String? ?: defValue
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, defValues: Set<String>?) = values[key] as Set<String>? ?: defValues
    override fun getInt(key: String, defValue: Int) = values[key] as Int? ?: defValue
    override fun getLong(key: String, defValue: Long) = values[key] as Long? ?: defValue
    override fun getFloat(key: String, defValue: Float) = values[key] as Float? ?: defValue
    override fun getBoolean(key: String, defValue: Boolean) = values[key] as Boolean? ?: defValue
    override fun contains(key: String) = key in values
    override fun edit(): SharedPreferences.Editor = Editor()
    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) = Unit

    private inner class Editor : SharedPreferences.Editor {
        private val changes = mutableMapOf<String, Any?>()
        override fun putString(key: String, value: String?) = apply { changes[key] = value }
        override fun putStringSet(key: String, values: Set<String>?) = apply { changes[key] = values }
        override fun putInt(key: String, value: Int) = apply { changes[key] = value }
        override fun putLong(key: String, value: Long) = apply { changes[key] = value }
        override fun putFloat(key: String, value: Float) = apply { changes[key] = value }
        override fun putBoolean(key: String, value: Boolean) = apply { changes[key] = value }
        override fun remove(key: String) = apply { changes[key] = null }
        override fun clear() = apply { values.clear() }
        override fun commit() = true.also { apply() }
        override fun apply() {
            changes.forEach { (key, value) -> if (value == null) values.remove(key) else values[key] = value }
        }
    }
}
