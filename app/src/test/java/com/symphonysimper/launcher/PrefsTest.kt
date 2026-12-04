package com.symphonysimper.launcher

import android.content.SharedPreferences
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
            haptics = true
            layoutScale = 0.85f
            theme = theme.withLook(Mode.Dark, Look(seed = 0xFF1B6EF3.toInt(), themedDock = false, themedDrawer = true))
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
        assertEquals(from.haptics, to.haptics)
        assertEquals(from.layoutScale, to.layoutScale)
        assertEquals(from.theme.looks, to.theme.looks)
        assertEquals(true, to.initialized)
    }

    @Test fun hiddenWinsOverSearchOnly() {
        val prefs = prefs()
        prefs.fromJson(JSONObject("""{"version": 1, "hiddenApps": ["a/.A"], "searchOnlyApps": ["a/.A", "b/.B"]}"""))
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

    @Test fun systemColorRoundTrips() {
        val from = prefs()
        val to = prefs().apply { theme = theme.withLook(Mode.Light, Look(seed = 0xFF1B6EF3.toInt())) }
        to.fromJson(JSONObject(from.toJson().pretty()))
        assertEquals(null, to.theme.look(Mode.Light).seed)
    }

    @Test fun backupWithoutLooksKeepsThem() {
        val prefs = prefs().apply { theme = theme.withLook(Mode.Light, Look(seed = 0xFF1B6EF3.toInt())) }
        prefs.fromJson(JSONObject("""{"version": 1}"""))
        assertEquals(0xFF1B6EF3.toInt(), prefs.theme.look(Mode.Light).seed)
    }

    @Test fun oldBackupLooksApplyToBothModes() {
        val prefs = prefs()
        prefs.fromJson(JSONObject("""{"version": 1, "themedIcons": {"dock": false, "drawer": true}, "color": "#1B6EF3"}"""))
        val look = Look(seed = 0xFF1B6EF3.toInt(), themedDock = false, themedDrawer = true)
        assertEquals(mapOf(Mode.Light to look, Mode.Dark to look), prefs.theme.looks)
        prefs.fromJson(JSONObject("""{"version": 1, "color": "system"}"""))
        assertEquals(null, prefs.theme.look(Mode.Dark).seed)
    }

    @Test fun resetKeepsPictures() {
        val prefs = prefs().apply { theme = Theme().withPicture(Place.HomeLight, 1).withLook(Mode.Light, Look(themedDock = false)) }
        prefs.resetLooksAndSwitches()
        assertEquals(mapOf(Place.HomeLight to 1), prefs.theme.pictures)
        assertEquals(Look(), prefs.theme.look(Mode.Light))
    }

    @Test fun scaleStaysInRange() {
        val prefs = prefs()
        prefs.fromJson(JSONObject("""{"version": 1, "layoutScale": 3}"""))
        assertEquals(MAX_SCALE, prefs.layoutScale)
    }

    @Test fun rejectsUnknownVersion() {
        assertThrows(IllegalArgumentException::class.java) { prefs().fromJson(JSONObject("""{"version": 2}""")) }
    }

    @Test fun launchesKeepTheNewestFirst() {
        val prefs = prefs()
        prefs.recordLaunch("a/.A")
        prefs.recordLaunch("b/.B")
        assertEquals(listOf("b/.B", "a/.A"), prefs.launches)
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
