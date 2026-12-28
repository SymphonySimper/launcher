package com.symphonysimper.launcher

import android.content.SharedPreferences
import org.json.JSONException
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PrefsTest {
    private fun prefs() = Prefs(FakePreferences())

    @Test fun settingsSurviveAReload() {
        val stored = FakePreferences()
        Prefs(stored).apply {
            dock = listOf("a/.A", "b/.B")
            hidden = setOf("c/.C")
            hiddenInSearch = true
            badges = false
            contacts = true
            contactWhatsApp = false
            contactMessage = true
            contactCall = false
            engine = CUSTOM_ENGINE
            customUrl = "https://example.com/?q=%s"
            portraitOnly = false
            clockColor = ClockColor.Dark
            clockApp = "clock/.A"
            calendarApp = "calendar/.A"
            themedIcons = true
            layoutScale = 0.85f
            shortcutNames = mapOf("a/shortcut:1" to "News")
        }
        val prefs = Prefs(stored)
        assertEquals(listOf("a/.A", "b/.B"), prefs.dock)
        assertEquals(setOf("c/.C"), prefs.hidden)
        assertEquals(true, prefs.hiddenInSearch)
        assertEquals(false, prefs.badges)
        assertEquals(true, prefs.contacts)
        assertEquals(false, prefs.contactWhatsApp)
        assertEquals(true, prefs.contactMessage)
        assertEquals(false, prefs.contactCall)
        assertEquals(CUSTOM_ENGINE, prefs.engine)
        assertEquals("https://example.com/?q=%s", prefs.customUrl)
        assertEquals(false, prefs.portraitOnly)
        assertEquals(ClockColor.Dark, prefs.clockColor)
        assertEquals("clock/.A", prefs.clockApp)
        assertEquals("calendar/.A", prefs.calendarApp)
        assertEquals(true, prefs.themedIcons)
        assertEquals(0.85f, prefs.layoutScale)
        assertEquals(mapOf("a/shortcut:1" to "News"), prefs.shortcutNames)
    }

    @Test fun storedSettingsKeepTheirKeysAndFormat() {
        val stored = FakePreferences()
        Prefs(stored).apply {
            initialized = true
            welcomed = true
            dock = listOf("dock app")
            hidden = setOf("hidden app")
            hiddenInSearch = true
            badges = false
            contacts = true
            contactWhatsApp = false
            contactMessage = true
            contactCall = false
            engine = "duckduckgo"
            customUrl = "custom url"
            portraitOnly = false
            clockColor = ClockColor.Light
            clockApp = "clock app"
            calendarApp = "calendar app"
            themedIcons = true
            appUses.record("used app")
            contactUses.record("used contact")
            layoutScale = 0.85f
            shortcutNames = mapOf("shortcut" to "Name")
        }
        assertEquals(
            "Phones keep settings from older versions. Keep reading them, or add a migration.",
            mapOf(
                "initialized" to true,
                "welcomed" to true,
                "dock" to """["dock app"]""",
                "hidden" to setOf("hidden app"),
                "hidden_in_search" to true,
                "badges" to false,
                "contacts" to true,
                "contact_whatsapp" to false,
                "contact_message" to true,
                "contact_call" to false,
                "engine" to "duckduckgo",
                "custom_url" to "custom url",
                "portrait_only" to false,
                "clock_color" to "Light",
                "clock_app" to "clock app",
                "calendar_app" to "calendar app",
                "themed_icons" to true,
                "app_uses" to """["used app"]""",
                "contact_uses" to """["used contact"]""",
                "layout_scale" to 0.85f,
                "shortcut_names" to """{"shortcut":"Name"}""",
            ),
            stored.all,
        )
        assertEquals(true, ENGINES.keys.containsAll(listOf("google", "brave", "duckduckgo")))
        assertEquals(true, ClockColor.entries.map { it.name }.containsAll(listOf("Auto", "Light", "Dark")))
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

    @Test fun resetGoesBackToDefaults() {
        val prefs = prefs().apply {
            themedIcons = true
            clockColor = ClockColor.Dark
            clockApp = "clock/.A"
            calendarApp = "calendar/.A"
            layoutScale = MIN_SCALE
            hiddenInSearch = true
            badges = false
            contacts = true
            contactUses.record("lookup")
            appUses.record("a/.A")
            dock = listOf("a/.A")
            hidden = setOf("b/.B")
        }
        prefs.resetToDefaults()
        assertEquals(true, prefs.badges)
        assertEquals(false, prefs.contacts)
        assertEquals(emptyList<String>(), prefs.contactUses.keys)
        assertEquals(emptyList<String>(), prefs.appUses.keys)
        assertEquals(emptyList<String>(), prefs.dock)
        assertEquals(emptySet<String>(), prefs.hidden)
        assertEquals(false, prefs.hiddenInSearch)
        assertEquals(false, prefs.themedIcons)
        assertEquals(ClockColor.Auto, prefs.clockColor)
        assertEquals("", prefs.clockApp)
        assertEquals("", prefs.calendarApp)
        assertEquals(DEFAULT_SCALE, prefs.layoutScale)
    }

    @Test fun shortcutNamesStayWithTheirShortcuts() {
        val prefs = prefs().apply { shortcutNames = mapOf("a/shortcut:1" to "News") }
        assertEquals(false, prefs.toJson(badgesOn = true, leaveOut = emptyList()).has("shortcut_names"))
        prefs.restore(JSONObject())
        prefs.resetToDefaults()
        assertEquals(mapOf("a/shortcut:1" to "News"), prefs.shortcutNames)
    }

    @Test fun restoringBringsEverythingBack() {
        val stored = FakePreferences()
        val from = Prefs(stored).apply {
            dock = listOf("a/.A", "b/.B#10")
            hidden = setOf("c/.C", "d/.D")
            hiddenInSearch = true
            badges = false
            contacts = true
            contactWhatsApp = false
            contactMessage = true
            contactCall = false
            engine = CUSTOM_ENGINE
            customUrl = "https://example.com/?q=%s"
            portraitOnly = false
            clockColor = ClockColor.Dark
            clockApp = "clock/.A"
            calendarApp = "calendar/.A"
            themedIcons = true
            appUses.record("a/.A")
            appUses.record("a/.A")
            contactUses.record("lookup")
            layoutScale = 0.9f
        }
        val text = Backup("Google Pixel 8", from.toJson(badgesOn = false, leaveOut = emptyList())).toString()
        assertEquals(true, "\"a/.A\"" in text)
        val backup = Backup.parse(text)
        assertEquals("Google Pixel 8", backup.phone)
        assertEquals(setOf("a/.A", "b/.B#10", "c/.C", "d/.D", "clock/.A", "calendar/.A"), backup.apps)
        val restored = FakePreferences()
        Prefs(restored).restore(backup.settings)
        assertEquals(stored.all + ("initialized" to true), restored.all)
    }

    @Test fun backupsKeepOpening() {
        val prefs = prefs().apply { restore(Backup.parse(SAVED_BACKUP).settings) }
        assertEquals(listOf("com.android.dialer/.Main"), prefs.dock)
        assertEquals(setOf("com.android.stk/.Stk"), prefs.hidden)
        assertEquals(true, prefs.hiddenInSearch)
        assertEquals(false, prefs.badges)
        assertEquals(true, prefs.contacts)
        assertEquals(false, prefs.contactWhatsApp)
        assertEquals(true, prefs.contactMessage)
        assertEquals(false, prefs.contactCall)
        assertEquals("duckduckgo", prefs.engine)
        assertEquals("https://example.com/?q=%s", prefs.customUrl)
        assertEquals(false, prefs.portraitOnly)
        assertEquals(ClockColor.Dark, prefs.clockColor)
        assertEquals(true, prefs.themedIcons)
        assertEquals(listOf("com.whatsapp/.Main"), prefs.appUses.keys)
        assertEquals(listOf("0r1-2A3B"), prefs.contactUses.keys)
        assertEquals(0.9f, prefs.layoutScale)
    }

    @Test fun backupsNoteBadgesOnlyWhenTheyShow() {
        assertEquals(false, prefs().toJson(badgesOn = false, leaveOut = emptyList()).getBoolean("badges"))
    }

    @Test fun restoringResetsWhatTheFileLacks() {
        val prefs = prefs().apply {
            dock = listOf("a/.A")
            themedIcons = true
            restore(JSONObject())
        }
        assertEquals(emptyList<String>(), prefs.dock)
        assertEquals(false, prefs.themedIcons)
    }

    @Test fun restoringKeepsTheRecentUsesTheFileLeavesOut() {
        val from = prefs().apply {
            contacts = true
            appUses.record("a/.A")
            contactUses.record("lookup")
        }
        val json = from.toJson(badgesOn = true, leaveOut = listOf(from.contactUses))
        val prefs = prefs().apply {
            contacts = true
            appUses.record("b/.B")
            contactUses.record("mine")
            restore(json)
        }
        assertEquals(listOf("a/.A"), prefs.appUses.keys)
        assertEquals(listOf("mine"), prefs.contactUses.keys)
    }

    @Test fun restoringFixesBadValues() {
        val json = """{"engine": "bing", "badges": "no", "layout_scale": 9, "clock_color": "Pink", "dock": ["a", "a", "b", "c", "d", "e"], "hidden": 1}"""
        val prefs = prefs().apply { restore(JSONObject(json)) }
        assertEquals(DEFAULT_ENGINE, prefs.engine)
        assertEquals(true, prefs.badges)
        assertEquals(MAX_SCALE, prefs.layoutScale)
        assertEquals(ClockColor.Auto, prefs.clockColor)
        assertEquals(listOf("a", "b", "c", "d"), prefs.dock)
        assertEquals(emptySet<String>(), prefs.hidden)
    }

    @Test fun otherFilesAreNotBackups() {
        assertThrows(IllegalArgumentException::class.java) { Backup.parse("""{"version": 6, "engine": "google"}""") }
        assertThrows(IllegalArgumentException::class.java) { Backup.parse("{}") }
        assertThrows(JSONException::class.java) { Backup.parse("""{"version": 7}""") }
        assertThrows(JSONException::class.java) { Backup.parse("PK") }
    }

    @Test fun phonesNameTheirBrandOnlyWhenItDiffers() {
        assertEquals("Google Pixel 8", phoneName("Google", "google", "Pixel 8"))
        assertEquals("Xiaomi POCO 2201117PG", phoneName("Xiaomi", "POCO", "2201117PG"))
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

private const val SAVED_BACKUP = """
{
  "version": 7,
  "phone": "Google Pixel 8",
  "settings": {
    "dock": ["com.android.dialer/.Main"],
    "hidden": ["com.android.stk/.Stk"],
    "hidden_in_search": true,
    "badges": false,
    "contacts": true,
    "contact_whatsapp": false,
    "contact_message": true,
    "contact_call": false,
    "engine": "duckduckgo",
    "custom_url": "https://example.com/?q=%s",
    "portrait_only": false,
    "clock_color": "Dark",
    "themed_icons": true,
    "app_uses": ["com.whatsapp/.Main"],
    "contact_uses": ["0r1-2A3B"],
    "layout_scale": 0.9
  }
}
"""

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
