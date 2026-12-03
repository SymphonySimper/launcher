package com.symphonysimper.launcher

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PrefsTest {
    private var backups = 0
    private fun prefs() = Prefs(FakePreferences()) { backups++ }

    @Test fun roundTrip() {
        val from = prefs().apply {
            dock = listOf("a/.A", "b/.B")
            hidden = setOf("c/.C")
            searchOnly = setOf("d/.D")
            badges = false
            contacts = true
            contactWhatsApp = false
            contactMessage = true
            engine = "custom"
            customUrl = "https://example.com/?q=%s"
            home.sameImage = true
            lock.sameImage = true
            portraitOnly = false
            haptics = true
            themedDock = false
            themedDrawer = true
            themedContacts = false
            seedColor = 0xFF1B6EF3.toInt()
        }
        val to = prefs()
        to.fromJson(from.toJson())
        assertEquals(from.dock, to.dock)
        assertEquals(from.hidden, to.hidden)
        assertEquals(from.searchOnly, to.searchOnly)
        assertEquals(from.badges, to.badges)
        assertEquals(from.contacts, to.contacts)
        assertEquals(from.contactWhatsApp, to.contactWhatsApp)
        assertEquals(from.contactMessage, to.contactMessage)
        assertEquals(from.engine, to.engine)
        assertEquals(from.customUrl, to.customUrl)
        assertEquals(from.home.sameImage, to.home.sameImage)
        assertEquals(from.lock.sameImage, to.lock.sameImage)
        assertEquals(from.portraitOnly, to.portraitOnly)
        assertEquals(from.haptics, to.haptics)
        assertEquals(from.themedDock, to.themedDock)
        assertEquals(from.themedDrawer, to.themedDrawer)
        assertEquals(from.themedContacts, to.themedContacts)
        assertEquals(from.seedColor, to.seedColor)
        assertEquals(true, to.initialized)
    }

    @Test fun hiddenWinsOverSearchOnly() {
        val prefs = prefs()
        prefs.fromJson("""{"version": 1, "hiddenApps": ["a/.A"], "searchOnlyApps": ["a/.A", "b/.B"]}""")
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
        val to = prefs().apply { seedColor = 0xFF1B6EF3.toInt() }
        to.fromJson(from.toJson())
        assertEquals(null, to.seedColor)
    }

    @Test fun oldBackupKeepsColor() {
        val prefs = prefs().apply { seedColor = 0xFF1B6EF3.toInt() }
        prefs.fromJson("""{"version": 1}""")
        assertEquals(0xFF1B6EF3.toInt(), prefs.seedColor)
    }

    @Test fun rejectsUnknownVersion() {
        assertThrows(IllegalArgumentException::class.java) { prefs().fromJson("""{"version": 2}""") }
    }

    @Test fun onlyBackedUpSettingsAskForBackup() {
        val prefs = prefs()
        prefs.recordLaunch("a/.A")
        prefs.home.lightFraming = Framing(x = 0.2f)
        prefs.lock.darkFraming = Framing(x = 0.2f)
        assertEquals(0, backups)
        prefs.badges = false
        assertEquals(1, backups)
        prefs.badges = false
        assertEquals(1, backups)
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
