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
const val DEFAULT_TIMEOUT = 60_000
const val DEFAULT_SCALE = 1f
const val MIN_SCALE = 0.75f
const val MAX_SCALE = 1.1f
private const val MAX_RECENT_USES = 100
private const val DEFAULT_ENGINE = "google"
const val CUSTOM_ENGINE = "custom"

// org.json escapes "/" which makes component names hard to read.
fun JSONObject.pretty(): String = toString(2).replace("\\/", "/")

enum class Visibility { Drawer, SearchOnly, Hidden }

class Prefs(val sp: SharedPreferences) {

    var initialized by bool("initialized", false)
    var welcomed by bool("welcomed", false)
    var dock by stringList("dock")
    var hidden by stringSet("hidden")
    var searchOnly by stringSet("search_only")
    var badges by bool("badges", true)
    private var contactsPref by bool("contacts", false)
    var contacts: Boolean
        get() = contactsPref
        set(on) {
            contactsPref = on
            if (!on) contactUses.clear()
        }
    var contactWhatsApp by bool("contact_whatsapp", true)
    var contactMessage by bool("contact_message", false)
    var contactCall by bool("contact_call", true)
    var engine by string("engine", DEFAULT_ENGINE)
    var customUrl by string("custom_url", "")
    var stayAwake by bool("stay_awake", false)
    var savedTimeout by int("saved_timeout", DEFAULT_TIMEOUT)
    var stayAwakeTileOffered by bool("stay_awake_tile_offered", false)
    var stayAwakeTileAdded by bool("stay_awake_tile_added", false)
    var stayAwakeNotificationsAsked by bool("stay_awake_notifications_asked", false)
    var portraitOnly by bool("portrait_only", true)
    var themedIcons by bool("themed_icons", false)
    val appUses = RecentUses("app_uses")
    val contactUses = RecentUses("contact_uses")
    var layoutScale by float("layout_scale", DEFAULT_SCALE)

    fun toJson(badgesOn: Boolean, contactsOn: Boolean): JSONObject = JSONObject()
        .put("version", Backup.Version)
        .put(
            "home",
            JSONObject()
                .put("dock", JSONArray(dock))
                .put("hiddenApps", JSONArray(hidden.sorted()))
                .put("searchOnlyApps", JSONArray(searchOnly.sorted()))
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
        searchOnly = home.optJSONArray("searchOnlyApps")?.strings().orEmpty().toSet() - hidden
        badges = home.optBoolean("notificationBadges", false)
        portraitOnly = home.optBoolean("portraitOnly", portraitOnly)
        layoutScale = style.optDouble("size", layoutScale.toDouble()).toFloat().takeIf { it.isFinite() }?.coerceIn(MIN_SCALE, MAX_SCALE) ?: layoutScale
        themedIcons = style.optBoolean("themedIcons", themedIcons)
        engine = search.optString("engine").takeIf { it in ENGINES || it == CUSTOM_ENGINE } ?: DEFAULT_ENGINE
        customUrl = search.optString("customUrl", customUrl)
        contacts = contactGroup.optBoolean("enabled", contacts)
        contactWhatsApp = contactGroup.optBoolean("whatsApp", contactWhatsApp)
        contactMessage = contactGroup.optBoolean("message", contactMessage)
        contactCall = contactGroup.optBoolean("call", contactCall)
        initialized = true
    }

    fun resetToDefaults() {
        searchOnly = emptySet()
        badges = true
        contacts = false
        contactWhatsApp = true
        contactMessage = false
        contactCall = true
        engine = DEFAULT_ENGINE
        customUrl = ""
        portraitOnly = true
        themedIcons = false
        layoutScale = DEFAULT_SCALE
    }

    fun visibility(key: String) = when (key) {
        in hidden -> Visibility.Hidden
        in searchOnly -> Visibility.SearchOnly
        else -> Visibility.Drawer
    }

    fun setVisibility(key: String, visibility: Visibility) = setVisibility(listOf(key), visibility)

    fun setVisibility(keys: Collection<String>, visibility: Visibility) {
        hidden = if (visibility == Visibility.Hidden) hidden + keys else hidden - keys
        searchOnly = if (visibility == Visibility.SearchOnly) searchOnly + keys else searchOnly - keys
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

    private fun bool(key: String, default: Boolean) =
        pref(sp.getBoolean(key, default)) { putBoolean(key, it) }

    private fun int(key: String, default: Int) =
        pref(sp.getInt(key, default)) { putInt(key, it) }

    private fun float(key: String, default: Float) =
        pref(sp.getFloat(key, default)) { putFloat(key, it) }

    private fun string(key: String, default: String) =
        pref(sp.getString(key, default) ?: default) { putString(key, it) }

    private fun stringSet(key: String) =
        pref(sp.getStringSet(key, null)?.toSet() ?: emptySet()) { putStringSet(key, it) }

    private fun stringList(key: String) =
        pref(sp.getString(key, null)?.let { JSONArray(it).strings() } ?: emptyList()) {
            putString(key, JSONArray(it).toString())
        }

    private fun <T> pref(
        initial: T,
        write: SharedPreferences.Editor.(T) -> Unit,
    ) = object : ReadWriteProperty<Any?, T> {
        val state = mutableStateOf(initial)
        override fun getValue(thisRef: Any?, property: KProperty<*>): T = state.value
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
            if (state.value == value) return
            state.value = value
            sp.edit { write(value) }
        }
    }
}
