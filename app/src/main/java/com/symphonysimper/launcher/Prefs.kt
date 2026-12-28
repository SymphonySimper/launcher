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

fun JSONArray.strings() = List(length()) { optString(it) }.filter { it.isNotEmpty() }

private fun JSONObject.stringValues() = keys().asSequence().mapNotNull { key -> (opt(key) as? String)?.let { key to it } }.toMap()

class Prefs(private val sp: SharedPreferences) {
    private val settings = mutableListOf<Setting<*>>()

    var initialized by bool("initialized", false)
    var welcomed by bool("welcomed", false)
    var dock by stringList("dock").setting { it.distinct().take(MAX_DOCK) }
    var hidden by stringSet("hidden").setting()
    var hiddenInSearch by bool("hidden_in_search", false).setting()
    var badges by bool(BADGES, true).setting()
    var contacts by bool("contacts", false) { on -> if (!on) contactUses.clear() }.setting()
    var contactWhatsApp by bool("contact_whatsapp", true).setting()
    var contactMessage by bool("contact_message", false).setting()
    var contactCall by bool("contact_call", true).setting()
    var engine by string("engine", DEFAULT_ENGINE).setting { if (it in ENGINES || it == CUSTOM_ENGINE) it else DEFAULT_ENGINE }
    var customUrl by string("custom_url", "").setting()
    var shortcutNames by stringMap("shortcut_names")
    var portraitOnly by bool("portrait_only", true).setting()
    var clockColor by enum("clock_color", ClockColor.Auto).setting()
    var clockApp by string("clock_app", "").setting()
    var calendarApp by string("calendar_app", "").setting()
    var themedIcons by bool("themed_icons", false).setting()
    val appUses = RecentUses("app_uses")
    val contactUses = RecentUses("contact_uses")
    var layoutScale by float("layout_scale", DEFAULT_SCALE).setting { it.coerceIn(MIN_SCALE, MAX_SCALE) }

    fun resetToDefaults() = settings.forEach { it.pref.reset() }

    // Badges start switched on, but show nothing until Android allows them.
    fun toJson(badgesOn: Boolean, leaveOut: List<RecentUses>) = JSONObject().also { json ->
        settings.forEach { it.save(json) }
        json.put(BADGES, badgesOn)
        leaveOut.forEach { json.remove(it.key) }
    }

    fun restore(json: JSONObject) {
        val leftOut = listOf(appUses, contactUses).map { it.key }.filterNot(json::has)
        settings.filter { it.pref.key !in leftOut }.forEach { it.restore(json) }
        initialized = true
    }

    inner class RecentUses(val key: String) {
        var keys by stringList(key).setting { it.take(MAX_RECENT_USES) }
            private set
        val counts by derivedStateOf { UseCounts(keys.groupingBy { it }.eachCount()) }

        fun record(useKey: String) {
            keys = (listOf(useKey) + keys).take(MAX_RECENT_USES)
        }

        fun clear() {
            keys = emptyList()
        }
    }

    private fun bool(key: String, default: Boolean, onChange: (Boolean) -> Unit = {}) =
        Pref(key, sp.getBoolean(key, default), default, fromJson = { it as? Boolean }, onChange = onChange) { putBoolean(key, it) }

    private fun float(key: String, default: Float) = Pref(key, sp.getFloat(key, default), default, fromJson = { (it as? Number)?.toFloat() }) { putFloat(key, it) }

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

    private fun stringMap(key: String) = Pref(
        key,
        sp.getString(key, null)?.let { JSONObject(it).stringValues() } ?: emptyMap(),
        emptyMap(),
        toJson = { JSONObject(it) },
        fromJson = { (it as? JSONObject)?.stringValues() },
    ) { putString(key, JSONObject(it).toString()) }

    private fun <T : Any> Pref<T>.setting(valid: (T) -> T = { it }) = also { settings += Setting(it, valid) }

    private class Setting<T : Any>(val pref: Pref<T>, private val valid: (T) -> T) {
        fun save(json: JSONObject) {
            json.put(pref.key, pref.toJson(pref.value))
        }

        fun restore(json: JSONObject) {
            pref.value = json.opt(pref.key)?.let(pref.fromJson)?.let(valid) ?: pref.default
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

        fun reset() {
            value = default
        }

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
