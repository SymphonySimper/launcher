package com.symphonysimper.launcher

import android.content.SharedPreferences
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

const val MAX_DOCK = 4
const val DEFAULT_SCALE = 1f
const val MIN_SCALE = 0.75f
const val MAX_SCALE = 1.1f
private const val MAX_RECENT_USES = 100
const val DEFAULT_ENGINE = "google"
const val CUSTOM_ENGINE = "custom"
private const val BADGES = "badges"
private const val CONTACTS = "contacts"

// org.json escapes "/" which makes component names hard to read.
fun JSONObject.pretty(): String = toString(2).replace("\\/", "/")

class Prefs(private val sp: SharedPreferences) {
    private val settings = mutableListOf<Setting<*>>()

    var initialized by bool("initialized", false)
    var welcomed by bool("welcomed", false)
    var dock by stringList("dock").setting { it.take(MAX_DOCK) }
    var hidden by stringSet("hidden").setting()
    var hiddenInSearch by bool("hidden_in_search", false).setting()
    var badges by bool(BADGES, true).setting()
    var contacts by bool(CONTACTS, false) { on -> if (!on) contactUses.clear() }.setting()
    var contactWhatsApp by bool("contact_whatsapp", true).setting()
    var contactMessage by bool("contact_message", false).setting()
    var contactCall by bool("contact_call", true).setting()
    var engine by string("engine", DEFAULT_ENGINE).setting { if (it in ENGINES || it == CUSTOM_ENGINE) it else DEFAULT_ENGINE }
    var customUrl by string("custom_url", "").setting()
    var portraitOnly by bool("portrait_only", true).setting()
    var clockColor by enum("clock_color", ClockColor.Auto)
    var themedIcons by bool("themed_icons", false).setting()
    val appUses = RecentUses("app_uses")
    val contactUses = RecentUses("contact_uses")
    var layoutScale by float("layout_scale", DEFAULT_SCALE).setting { it.coerceIn(MIN_SCALE, MAX_SCALE) }

    fun toJson(badgesOn: Boolean, contactsOn: Boolean): JSONObject = JSONObject()
        .put("version", Backup.Version)
        .also { json -> settings.forEach { it.save(json) } }
        .put(BADGES, badgesOn)
        .put(CONTACTS, contactsOn)

    fun restoreOverDefaults(json: JSONObject) {
        settings.forEach { it.restore(json) }
        initialized = true
    }

    fun resetBackedUp() = settings.forEach { it.reset() }

    fun resetToDefaults() {
        resetBackedUp()
        clockColor = ClockColor.Auto
    }

    inner class RecentUses(prefKey: String) {
        var keys by stringList(prefKey)
            private set
        val counts by derivedStateOf { UseCounts(keys.groupingBy { it }.eachCount()) }

        fun record(useKey: String) {
            keys = (listOf(useKey) + keys).take(MAX_RECENT_USES)
        }

        fun clear() {
            keys = emptyList()
        }
    }

    private fun JSONArray.strings() = List(length()) { optString(it) }.filter { it.isNotEmpty() }

    private fun bool(key: String, default: Boolean, onChange: (Boolean) -> Unit = {}) =
        Pref(key, sp.getBoolean(key, default), default, fromJson = { it as? Boolean }, onChange = onChange) { putBoolean(key, it) }

    private fun float(key: String, default: Float) = Pref(
        key,
        sp.getFloat(key, default),
        default,
        toJson = { it.toBigDecimal() },
        fromJson = { json -> (json as? Number)?.toFloat()?.takeIf { it.isFinite() } },
    ) { putFloat(key, it) }

    private fun string(key: String, default: String) =
        Pref(key, sp.getString(key, default) ?: default, default, fromJson = { it as? String }) { putString(key, it) }

    private inline fun <reified T : Enum<T>> enum(key: String, default: T): Pref<T> {
        val named = { name: Any? -> enumValues<T>().find { it.name == name } }
        return Pref(key, named(sp.getString(key, null)) ?: default, default, toJson = { it.name }, fromJson = named) { putString(key, it.name) }
    }

    private fun stringSet(key: String) = Pref(
        key,
        sp.getStringSet(key, null)?.toSet() ?: emptySet(),
        emptySet(),
        toJson = { JSONArray(it.sorted()) },
        fromJson = { (it as? JSONArray)?.strings()?.toSet() },
    ) { putStringSet(key, it) }

    private fun stringList(key: String) = Pref(
        key,
        sp.getString(key, null)?.let { JSONArray(it).strings() } ?: emptyList(),
        emptyList(),
        toJson = ::JSONArray,
        fromJson = { (it as? JSONArray)?.strings() },
    ) { putString(key, JSONArray(it).toString()) }

    private fun <T : Any> Pref<T>.setting(valid: (T) -> T = { it }) = also { settings += Setting(it, valid) }

    private class Setting<T : Any>(private val pref: Pref<T>, private val valid: (T) -> T) {
        fun save(json: JSONObject) {
            json.put(pref.key, pref.toJson(pref.value))
        }

        fun restore(json: JSONObject) {
            json.opt(pref.key)?.let(pref.fromJson)?.let { pref.value = valid(it) }
        }

        fun reset() {
            pref.value = pref.default
        }
    }

    private inner class Pref<T : Any>(
        val key: String,
        initial: T,
        val default: T,
        val toJson: (T) -> Any = { it },
        val fromJson: (Any) -> T?,
        private val onChange: (T) -> Unit = {},
        private val write: SharedPreferences.Editor.(T) -> Unit,
    ) : ReadWriteProperty<Any?, T> {
        private val state = mutableStateOf(initial)

        var value: T
            get() = state.value
            set(new) {
                if (state.value == new) return
                state.value = new
                sp.edit { write(new) }
                onChange(new)
            }

        override fun getValue(thisRef: Any?, property: KProperty<*>): T = value

        override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
            this.value = value
        }
    }
}
