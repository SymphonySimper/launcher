package com.symphonysimper.launcher

import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject
import com.symphonysimper.launcher.Storage.BackedUp
import com.symphonysimper.launcher.Storage.Local
import java.io.Serializable
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

const val MAX_DOCK = 4
const val DEFAULT_TIMEOUT = 60_000
const val CENTERED = 0.5f
const val MIN_ZOOM = 1f
const val MAX_ZOOM = 4f
const val DEFAULT_SCALE = 1f
private const val MAX_LAUNCHES = 100
private const val DEFAULT_ENGINE = "google"

enum class Visibility { Drawer, SearchOnly, Hidden }

data class Framing(val x: Float = CENTERED, val y: Float = CENTERED, val zoom: Float = MIN_ZOOM) : Serializable

private enum class Storage { Local, BackedUp }

class Prefs(val sp: SharedPreferences, private val backedUpChanged: () -> Unit) {

    var initialized by bool("initialized", false)
    var welcomed by bool("welcomed", initialized)
    var restoredFromAccount by bool("restored_from_account", false)
    var dock by stringList("dock", BackedUp)
    var hidden by stringSet("hidden", BackedUp)
    var searchOnly by stringSet("search_only", BackedUp)
    var badges by bool("badges", true, BackedUp)
    var contacts by bool("contacts", false, BackedUp)
    var contactWhatsApp by bool("contact_whatsapp", true, BackedUp)
    var contactMessage by bool("contact_message", false, BackedUp)
    var contactCall by bool("contact_call", true, BackedUp)
    var engine by string("engine", DEFAULT_ENGINE, BackedUp)
    var customUrl by string("custom_url", "", BackedUp)
    val home = ScreenWallpaper("wallpaper")
    val lock = ScreenWallpaper("lock_wallpaper")
    var theme by theme("theme")
    var themesMigrated by bool("themes_migrated", false)
    var clockDarkText by bool("clock_dark_text", true)
    var statusBarDarkIcons by bool("status_bar_dark_icons", true)
    var navigationBarDarkIcons by bool("navigation_bar_dark_icons", true)
    var clockScrim by bool("clock_scrim", true)
    var tonesFor by string("tones_measured_for", "")
    var clockPlace by string("clock_place", "")
    var stayAwake by bool("stay_awake", false)
    var savedTimeout by int("saved_timeout", DEFAULT_TIMEOUT)
    var stayAwakeTileOffered by bool("stay_awake_tile_offered", false)
    var stayAwakeTileAdded by bool("stay_awake_tile_added", false)
    var stayAwakeNotificationsAsked by bool("stay_awake_notifications_asked", false)
    var portraitOnly by bool("portrait_only", true, BackedUp)
    var haptics by bool("haptics", false, BackedUp)
    var launches by stringList("launches", Local)
    var layoutScale by float("layout_scale", DEFAULT_SCALE)
    var backedUpAt by long("backed_up_at", 0L)
    var backedUpHash by int("backed_up_hash", 0)

    init {
        if (!sp.contains("welcomed")) sp.edit { putBoolean("welcomed", welcomed) }
    }

    fun toJson(): String {
        val json = JSONObject()
            .put("version", 1)
            .put("dock", JSONArray(dock))
            .put("hiddenApps", JSONArray(hidden.sorted()))
            .put("searchOnlyApps", JSONArray(searchOnly.sorted()))
            .put("notificationBadges", badges)
            .put("portraitOnly", portraitOnly)
            .put("haptics", haptics)
            .put("looks", theme.looksJson())
            .put(
                "search",
                JSONObject()
                    .put("engine", engine)
                    .put("customUrl", customUrl)
                    .put("contacts", contacts)
                    .put("contactWhatsApp", contactWhatsApp)
                    .put("contactMessage", contactMessage)
                    .put("contactCall", contactCall),
            )
        // org.json escapes "/" which makes component names hard to read.
        return json.toString(2).replace("\\/", "/")
    }

    fun backupHash() = toJson().toByteArray().contentHashCode()

    fun fromJson(text: String) {
        val json = JSONObject(text)
        require(json.optInt("version") == 1) { "Unknown backup version" }
        json.optJSONArray("dock")?.let { dock = it.strings().take(MAX_DOCK) }
        json.optJSONArray("hiddenApps")?.let { hidden = it.strings().toSet() }
        json.optJSONArray("searchOnlyApps")?.let { searchOnly = it.strings().toSet() }
        searchOnly -= hidden
        if (json.has("notificationBadges")) badges = json.getBoolean("notificationBadges")
        if (json.has("portraitOnly")) portraitOnly = json.getBoolean("portraitOnly")
        if (json.has("haptics")) haptics = json.getBoolean("haptics")
        oldLook(json)?.let { look -> theme = theme.copy(looks = Mode.entries.associateWith { look }) }
        json.optJSONObject("looks")?.let { theme = theme.copy(looks = Theme.looksFrom(it)) }
        json.optJSONObject("search")?.let { s ->
            engine = s.optString("engine", engine)
            customUrl = s.optString("customUrl", customUrl)
            contacts = s.optBoolean("contacts", contacts)
            contactWhatsApp = s.optBoolean("contactWhatsApp", contactWhatsApp)
            contactMessage = s.optBoolean("contactMessage", contactMessage)
            contactCall = s.optBoolean("contactCall", contactCall)
        }
        initialized = true
    }

    fun resetLooksAndSwitches() {
        searchOnly = emptySet()
        badges = true
        contacts = false
        contactWhatsApp = true
        contactMessage = false
        contactCall = true
        engine = DEFAULT_ENGINE
        customUrl = ""
        portraitOnly = true
        haptics = false
        theme = theme.copy(looks = emptyMap())
        layoutScale = DEFAULT_SCALE
    }

    private fun oldLook(json: JSONObject): Look? {
        val icons = json.optJSONObject("themedIcons")
        val color = json.optString("color")
        if (icons == null && color.isEmpty()) return null
        val default = Look()
        return Look(
            seed = Theme.parseHex(color),
            themedDock = icons?.optBoolean("dock", default.themedDock) ?: default.themedDock,
            themedDrawer = icons?.optBoolean("drawer", default.themedDrawer) ?: default.themedDrawer,
        )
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

    fun recordLaunch(key: String) {
        launches = (listOf(key) + launches).take(MAX_LAUNCHES)
    }

    inner class ScreenWallpaper(key: String) {
        var id by int("${key}_id", 0)
        var shown by string("${key}_shown", "")
    }

    fun forgetOldWallpaperKeys() = sp.edit {
        OldWallpaperKeys.forEach(::remove)
        for (slot in listOf("light", "dark", "lock_light", "lock_dark")) for (end in listOf("_pan", "_pan_y", "_zoom")) remove(slot + end)
        putBoolean("themes_migrated", true)
    }

    private companion object {
        val OldWallpaperKeys = listOf(
            "same_image", "lock_same_image", "wallpaper_version", "lock_wallpaper_version",
            "seed_color", "themed_dock", "themed_drawer",
        )
    }

    private fun JSONArray.strings() = List(length()) { getString(it) }

    private fun bool(key: String, default: Boolean, storage: Storage = Local) =
        pref(storage, sp.getBoolean(key, default)) { putBoolean(key, it) }

    private fun int(key: String, default: Int) =
        pref(Local, sp.getInt(key, default)) { putInt(key, it) }

    private fun long(key: String, default: Long) =
        pref(Local, sp.getLong(key, default)) { putLong(key, it) }

    private fun float(key: String, default: Float) =
        pref(Local, sp.getFloat(key, default)) { putFloat(key, it) }

    private fun theme(key: String) =
        pref(BackedUp, sp.getString(key, null)?.let { runCatching { Theme.fromJson(JSONObject(it)) }.getOrNull() } ?: Theme()) {
            putString(key, it.toJson().toString())
        }

    private fun string(key: String, default: String, storage: Storage = Local) =
        pref(storage, sp.getString(key, default) ?: default) { putString(key, it) }

    private fun stringSet(key: String, storage: Storage) =
        pref(storage, sp.getStringSet(key, null)?.toSet() ?: emptySet()) { putStringSet(key, it) }

    private fun stringList(key: String, storage: Storage) =
        pref(storage, sp.getString(key, null)?.let { JSONArray(it).strings() } ?: emptyList()) {
            putString(key, JSONArray(it).toString())
        }

    private fun <T> pref(
        storage: Storage,
        initial: T,
        write: SharedPreferences.Editor.(T) -> Unit,
    ) = object : ReadWriteProperty<Any?, T> {
        val state = mutableStateOf(initial)
        override fun getValue(thisRef: Any?, property: KProperty<*>): T = state.value
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
            if (state.value == value) return
            state.value = value
            sp.edit { write(value) }
            if (storage == BackedUp) backedUpChanged()
        }
    }
}
