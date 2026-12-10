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
private const val DEFAULT_ENGINE = "google"
const val CUSTOM_ENGINE = "custom"

// org.json escapes "/" which makes component names hard to read.
fun JSONObject.pretty(): String = toString(2).replace("\\/", "/")

class Prefs(val sp: SharedPreferences) {
    private val settings = mutableListOf<Pref<*>>()

    var initialized by bool("initialized", false)
    var welcomed by bool("welcomed", false)
    var dock by stringList("dock")
    var hidden by stringSet("hidden")
    var hiddenInSearch by bool("hidden_in_search", false).setting()
    var badges by bool("badges", true).setting()
    var contacts by bool("contacts", false) { on -> if (!on) contactUses.clear() }.setting()
    var contactWhatsApp by bool("contact_whatsapp", true).setting()
    var contactMessage by bool("contact_message", false).setting()
    var contactCall by bool("contact_call", true).setting()
    var engine by string("engine", DEFAULT_ENGINE).setting()
    var customUrl by string("custom_url", "").setting()
    var portraitOnly by bool("portrait_only", true).setting()
    var themedIcons by bool("themed_icons", false).setting()
    val appUses = RecentUses("app_uses")
    val contactUses = RecentUses("contact_uses")
    var layoutScale by float("layout_scale", DEFAULT_SCALE).setting()

    fun toJson(badgesOn: Boolean, contactsOn: Boolean): JSONObject = JSONObject()
        .put("version", Backup.Version)
        .put(
            "home",
            JSONObject()
                .put("dock", JSONArray(dock))
                .put("hiddenApps", JSONArray(hidden.sorted()))
                .put("notificationBadges", badgesOn)
                .put("portraitOnly", portraitOnly),
        )
        .put(
            "style",
            JSONObject()
                .put("size", layoutScale.toBigDecimal())
                .put("themedIcons", themedIcons),
        )
        .put(
            "search",
            JSONObject()
                .put("engine", engine)
                .put("customUrl", customUrl)
                .put("hiddenApps", hiddenInSearch)
                .put(
                    "contacts",
                    JSONObject()
                        .put("enabled", contactsOn)
                        .put("whatsApp", contactWhatsApp)
                        .put("message", contactMessage)
                        .put("call", contactCall),
                ),
        )

    fun restoreOverDefaults(json: JSONObject) {
        val home = json.getJSONObject("home")
        val style = json.optJSONObject("style") ?: JSONObject()
        val search = json.getJSONObject("search")
        val contactGroup = search.optJSONObject("contacts") ?: JSONObject()
        home.optJSONArray("dock")?.let { dock = it.strings().take(MAX_DOCK) }
        home.optJSONArray("hiddenApps")?.let { hidden = it.strings().toSet() }
        badges = home.optBoolean("notificationBadges", badges)
        portraitOnly = home.optBoolean("portraitOnly", portraitOnly)
        layoutScale = style.optDouble("size", layoutScale.toDouble()).toFloat().takeIf { it.isFinite() }?.coerceIn(MIN_SCALE, MAX_SCALE) ?: layoutScale
        themedIcons = style.optBoolean("themedIcons", themedIcons)
        engine = search.optString("engine").takeIf { it in ENGINES || it == CUSTOM_ENGINE } ?: DEFAULT_ENGINE
        customUrl = search.optString("customUrl", customUrl)
        hiddenInSearch = search.optBoolean("hiddenApps", hiddenInSearch)
        contacts = contactGroup.optBoolean("enabled", contacts)
        contactWhatsApp = contactGroup.optBoolean("whatsApp", contactWhatsApp)
        contactMessage = contactGroup.optBoolean("message", contactMessage)
        contactCall = contactGroup.optBoolean("call", contactCall)
        initialized = true
    }

    fun resetToDefaults() = settings.forEach { it.reset() }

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
        Pref(sp.getBoolean(key, default), default, onChange) { putBoolean(key, it) }

    private fun float(key: String, default: Float) =
        Pref(sp.getFloat(key, default), default) { putFloat(key, it) }

    private fun string(key: String, default: String) =
        Pref(sp.getString(key, default) ?: default, default) { putString(key, it) }

    private fun stringSet(key: String) =
        Pref(sp.getStringSet(key, null)?.toSet() ?: emptySet(), emptySet()) { putStringSet(key, it) }

    private fun stringList(key: String) =
        Pref(sp.getString(key, null)?.let { JSONArray(it).strings() } ?: emptyList(), emptyList()) {
            putString(key, JSONArray(it).toString())
        }

    private fun <T> Pref<T>.setting() = also { settings += it }

    private inner class Pref<T>(
        initial: T,
        private val default: T,
        private val onChange: (T) -> Unit = {},
        private val write: SharedPreferences.Editor.(T) -> Unit,
    ) : ReadWriteProperty<Any?, T> {
        private val state = mutableStateOf(initial)

        override fun getValue(thisRef: Any?, property: KProperty<*>): T = state.value

        override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) = set(value)

        fun reset() = set(default)

        private fun set(value: T) {
            if (state.value == value) return
            state.value = value
            sp.edit { write(value) }
            onChange(value)
        }
    }
}
