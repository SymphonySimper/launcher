package com.symphonysimper.launcher

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PrefsTest {
    private fun prefs() = Prefs(FakePreferences())

    @Test fun roundTrip() {
        val from = prefs().apply {
            dock = listOf("a/.A", "b/.B")
            hidden = setOf("c/.C")
            searchOnly = setOf("d/.D")
            badges = false
            contacts = true
            contactWhatsApp = false
            contactMessage = true
            contactCall = false
            engine = "custom"
            customUrl = "https://example.com/?q=%s"
            portraitOnly = false
            layoutScale = 0.85f
            shuffle = Shuffle.Daily
        }
        val to = prefs()
        to.fromJson(JSONObject(from.toJson().pretty()))
        assertEquals(from.dock, to.dock)
        assertEquals(from.hidden, to.hidden)
        assertEquals(from.searchOnly, to.searchOnly)
        assertEquals(from.badges, to.badges)
        assertEquals(from.contacts, to.contacts)
        assertEquals(from.contactWhatsApp, to.contactWhatsApp)
        assertEquals(from.contactMessage, to.contactMessage)
        assertEquals(from.contactCall, to.contactCall)
        assertEquals(from.engine, to.engine)
        assertEquals(from.customUrl, to.customUrl)
        assertEquals(from.portraitOnly, to.portraitOnly)
        assertEquals(from.layoutScale, to.layoutScale)
        assertEquals(from.shuffle, to.shuffle)
        assertEquals(true, to.initialized)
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
        val prefs = prefs()
        prefs.fromJson(prefs().toJson().put("hiddenApps", JSONArray(listOf("a/.A"))).put("searchOnlyApps", JSONArray(listOf("a/.A", "b/.B"))))
        assertEquals(setOf("b/.B"), prefs.searchOnly)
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
        val prefs = prefs()
        prefs.fromJson(prefs().toJson().put("layoutScale", 3))
        assertEquals(MAX_SCALE, prefs.layoutScale)
    }

    @Test fun rejectsOtherVersions() {
        listOf(1, 3).forEach { version ->
            assertThrows(IllegalArgumentException::class.java) { prefs().fromJson(prefs().toJson().put("version", version)) }
        }
    }

    @Test fun rejectsIncompleteBackupWithoutChangingAnything() {
        val prefs = prefs()
        val json = prefs().apply { badges = false }.toJson().apply { remove("search") }
        assertThrows(JSONException::class.java) { prefs.fromJson(json) }
        assertEquals(true, prefs.badges)
        assertEquals(false, prefs.initialized)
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
