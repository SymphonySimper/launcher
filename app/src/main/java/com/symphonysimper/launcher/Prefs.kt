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
const val DEFAULT_SCALE = 1f
private const val MAX_LAUNCHES = 100
private const val SYSTEM_COLOR = "system"
private const val DEFAULT_ENGINE = "google"
private const val OPAQUE = 0xFF shl 24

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
    val home = ScreenWallpaper(sameImageKey = "same_image", key = "wallpaper", framingKey = "")
    val lock = ScreenWallpaper(sameImageKey = "lock_same_image", key = "lock_wallpaper", framingKey = "lock_")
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
    var themedDock by bool("themed_dock", true, BackedUp)
    var themedDrawer by bool("themed_drawer", false, BackedUp)
    var phoneIconTheme by bool("phone_icon_theme", false)
    var seedColor by optionalInt("seed_color", BackedUp)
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
            .put("themedIcons", JSONObject().put("dock", themedDock).put("drawer", themedDrawer))
            .put("color", seedColor?.let { "#%06X".format(it and 0xFFFFFF) } ?: SYSTEM_COLOR)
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
            .put(
                "wallpaper",
                JSONObject()
                    .put("sameImageForBoth", home.sameImage)
                    .put("lockSameImageForBoth", lock.sameImage),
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
        json.optJSONObject("themedIcons")?.let { t ->
            themedDock = t.optBoolean("dock", themedDock)
            themedDrawer = t.optBoolean("drawer", themedDrawer)
        }
        when (val color = json.optString("color")) {
            "" -> Unit
            SYSTEM_COLOR -> seedColor = null
            else -> color.removePrefix("#").toIntOrNull(16)?.let { seedColor = it or OPAQUE }
        }
        json.optJSONObject("search")?.let { s ->
            engine = s.optString("engine", engine)
            customUrl = s.optString("customUrl", customUrl)
            contacts = s.optBoolean("contacts", contacts)
            contactWhatsApp = s.optBoolean("contactWhatsApp", contactWhatsApp)
            contactMessage = s.optBoolean("contactMessage", contactMessage)
            contactCall = s.optBoolean("contactCall", contactCall)
        }
        json.optJSONObject("wallpaper")?.let { w ->
            home.sameImage = w.optBoolean("sameImageForBoth", home.sameImage)
            lock.sameImage = w.optBoolean("lockSameImageForBoth", lock.sameImage)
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
        themedDock = true
        themedDrawer = false
        phoneIconTheme = false
        seedColor = null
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

    fun recordLaunch(key: String) {
        launches = (listOf(key) + launches).take(MAX_LAUNCHES)
    }

    inner class ScreenWallpaper(val sameImageKey: String, key: String, framingKey: String) {
        var sameImage by bool(sameImageKey, false, BackedUp)
        var version by int("${key}_version", 0)
        var lightFraming by framingPref("${framingKey}light")
        var darkFraming by framingPref("${framingKey}dark")
        var id by int("${key}_id", 0)
        var shown by string("${key}_shown", "")

        fun framing(dark: Boolean) = if (dark) darkFraming else lightFraming
    }

    private fun JSONArray.strings() = List(length()) { getString(it) }

    private fun bool(key: String, default: Boolean, storage: Storage = Local) =
        pref(key, storage, sp.getBoolean(key, default)) { putBoolean(key, it) }

    private fun int(key: String, default: Int) =
        pref(key, Local, sp.getInt(key, default)) { putInt(key, it) }

    private fun long(key: String, default: Long) =
        pref(key, Local, sp.getLong(key, default)) { putLong(key, it) }

    private fun float(key: String, default: Float) =
        pref(key, Local, sp.getFloat(key, default)) { putFloat(key, it) }

    private fun optionalInt(key: String, storage: Storage) =
        pref(key, storage, if (sp.contains(key)) sp.getInt(key, 0) else null) { if (it == null) remove(key) else putInt(key, it) }

    private fun framingPref(slot: String): ReadWriteProperty<Any?, Framing> {
        val x = "${slot}_pan"
        val y = "${slot}_pan_y"
        val zoom = "${slot}_zoom"
        val stored = Framing(sp.getFloat(x, CENTERED), sp.getFloat(y, CENTERED), sp.getFloat(zoom, MIN_ZOOM))
        return pref(x, Local, stored) {
            putFloat(x, it.x)
            putFloat(y, it.y)
            putFloat(zoom, it.zoom)
        }
    }

    private fun string(key: String, default: String, storage: Storage = Local) =
        pref(key, storage, sp.getString(key, default) ?: default) { putString(key, it) }

    private fun stringSet(key: String, storage: Storage) =
        pref(key, storage, sp.getStringSet(key, null)?.toSet() ?: emptySet()) { putStringSet(key, it) }

    private fun stringList(key: String, storage: Storage) =
        pref(key, storage, sp.getString(key, null)?.let { JSONArray(it).strings() } ?: emptyList()) {
            putString(key, JSONArray(it).toString())
        }

    private fun <T> pref(
        key: String,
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
