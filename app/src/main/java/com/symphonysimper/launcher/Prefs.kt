package com.symphonysimper.launcher

import android.content.SharedPreferences
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.edit
import org.json.JSONArray
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

const val MAX_DOCK = 4
const val DEFAULT_SCALE = 1f
const val MIN_SCALE = 0.75f
const val MAX_SCALE = 1.1f
private const val MAX_RECENT_USES = 100
const val DEFAULT_ENGINE = "google"
const val CUSTOM_ENGINE = "custom"

class Prefs(private val sp: SharedPreferences) {
    private val settings = mutableListOf<Pref<*>>()

    var initialized by bool("initialized", false)
    var welcomed by bool("welcomed", false)
    var dock by stringList("dock").setting()
    var hidden by stringSet("hidden").setting()
    var hiddenInSearch by bool("hidden_in_search", false).setting()
    var badges by bool("badges", true).setting()
    var contacts by bool("contacts", false) { on -> if (!on) contactUses.clear() }.setting()
    var contactWhatsApp by bool("contact_whatsapp", true).setting()
    var contactMessage by bool("contact_message", false).setting()
    var contactCall by bool("contact_call", true).setting()
    var engine by string("engine", DEFAULT_ENGINE).setting()
    var customUrl by string("custom_url", "").setting()
    var portraitOnly by bool("portrait_only", true).setting()
    var clockColor by enum("clock_color", ClockColor.Auto).setting()
    var themedIcons by bool("themed_icons", false).setting()
    val appUses = RecentUses("app_uses")
    val contactUses = RecentUses("contact_uses")
    var layoutScale by float("layout_scale", DEFAULT_SCALE).setting()

    fun resetToDefaults() = settings.forEach { it.reset() }

    inner class RecentUses(prefKey: String) {
        var keys by stringList(prefKey).setting()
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
        Pref(sp.getBoolean(key, default), default, onChange) { putBoolean(key, it) }

    private fun float(key: String, default: Float) = Pref(sp.getFloat(key, default), default) { putFloat(key, it) }

    private fun string(key: String, default: String) = Pref(sp.getString(key, default) ?: default, default) { putString(key, it) }

    private inline fun <reified T : Enum<T>> enum(key: String, default: T): Pref<T> {
        val name = sp.getString(key, null)
        val stored = enumValues<T>().find { it.name == name }
        return Pref(stored ?: default, default) { putString(key, it.name) }
    }

    private fun stringSet(key: String) = Pref(sp.getStringSet(key, null)?.toSet() ?: emptySet(), emptySet()) { putStringSet(key, it) }

    private fun stringList(key: String) = Pref(
        sp.getString(key, null)?.let { JSONArray(it).strings() } ?: emptyList(),
        emptyList(),
    ) { putString(key, JSONArray(it).toString()) }

    private fun <T : Any> Pref<T>.setting() = also { settings += it }

    private inner class Pref<T : Any>(
        initial: T,
        private val default: T,
        private val onChange: (T) -> Unit = {},
        private val write: SharedPreferences.Editor.(T) -> Unit,
    ) : ReadWriteProperty<Any?, T> {
        private val state = mutableStateOf(initial)

        fun reset() {
            value = default
        }

        private var value: T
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
