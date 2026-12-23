package com.symphonysimper.launcher

import android.Manifest
import android.app.ActivityOptions
import android.app.StatusBarManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Rect
import android.net.Uri
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.Settings
import android.util.Patterns
import android.view.View
import android.widget.Toast
import android.window.SplashScreen
import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.runtime.snapshotFlow
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import java.net.URLEncoder
import kotlinx.coroutines.launch

class SearchEngine(val name: String, val template: String)

val ENGINES = linkedMapOf(
    "google" to SearchEngine("Google", "https://www.google.com/search?q=%s"),
    "brave" to SearchEngine("Brave", "https://search.brave.com/search?q=%s"),
    "duckduckgo" to SearchEngine("DuckDuckGo", "https://duckduckgo.com/?q=%s"),
)

private const val WHATSAPP = "com.whatsapp"
const val WHATSAPP_MIME = "vnd.android.cursor.item/vnd.com.whatsapp.profile"

fun Context.toast(@StringRes text: Int, vararg args: Any) = Toast.makeText(this, getString(text, *args), Toast.LENGTH_SHORT).show()

fun Context.start(intent: Intent, options: Bundle? = null) = startInTask(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), options)

// In a new task, a Settings screen joins the Settings task already open. Back then shows that task's old screen.
fun Context.startInTask(intent: Intent, options: Bundle? = null): Boolean {
    try {
        startActivity(intent, options)
        return true
    } catch (_: ActivityNotFoundException) {
        toast(R.string.no_app)
    } catch (_: SecurityException) {
        toast(R.string.not_allowed)
    }
    return false
}

fun Context.startWithPlainSplash(intent: Intent) =
    start(intent, ActivityOptions.makeBasic().setSplashScreenStyle(SplashScreen.SPLASH_SCREEN_STYLE_SOLID_COLOR).toBundle())

private fun clipReveal(view: View, bounds: Rect): Bundle =
    ActivityOptions.makeClipRevealAnimation(view, bounds.left, bounds.top, bounds.width(), bounds.height()).toBundle()

fun Context.launch(app: App, view: View? = null, bounds: Rect? = null) {
    var options: Bundle? = null
    var source: Rect? = null
    if (view != null && bounds != null) {
        options = clipReveal(view, bounds)
        val origin = IntArray(2).also(view::getLocationOnScreen)
        source = Rect(bounds).apply { offset(origin[0], origin[1]) }
    }
    if (openWithLauncherApps(app) { startMainActivity(app.component, app.user, source, options) }) {
        LauncherApp.instance.prefs.appUses.record(app.useKey)
    }
}

fun Context.appInfo(app: App) {
    openWithLauncherApps(app) { startAppDetailsActivity(app.component, app.user, null, null) }
}

// LauncherApps runs in the system server, which OEMs change. It can throw types the SDK doesn't list.
private fun Context.openWithLauncherApps(app: App, open: LauncherApps.() -> Unit): Boolean {
    try {
        getSystemService(LauncherApps::class.java).open()
        return true
    } catch (_: Exception) {
        toast(R.string.cant_open, app.label)
        return false
    }
}

fun Context.open(candidates: Sequence<Intent>, view: View?, bounds: Rect?) {
    val options = if (view != null && bounds != null) clipReveal(view, bounds) else null
    for (candidate in candidates) {
        try {
            startActivity(candidate.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), options)
            return
        } catch (_: ActivityNotFoundException) {
        } catch (_: SecurityException) {
        }
    }
    toast(R.string.no_app)
}

fun Context.clockIntents() =
    sequenceOf(Intent(AlarmClock.ACTION_SHOW_ALARMS)) +
        appsFor(Intent(AlarmClock.ACTION_SET_ALARM), Intent(AlarmClock.ACTION_SET_TIMER))

fun Context.calendarIntents(time: Long) =
    sequenceOf(
        Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI.buildUpon().appendPath("time").appendPath(time.toString()).build()),
        Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR),
    ) + appsFor(Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI))

private fun Context.appsFor(vararg probes: Intent): Sequence<Intent> {
    val pm = packageManager
    return probes.asSequence()
        .flatMap { pm.queryIntentActivities(it, 0) }
        .map { it.activityInfo.packageName }
        .distinct()
        .mapNotNull(pm::getLaunchIntentForPackage)
}

fun Context.copy(text: String) =
    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(text, text))

private fun encode(query: String) = URLEncoder.encode(query.trim(), "UTF-8")

enum class SearchUrlProblem(@StringRes val message: Int) {
    Missing(R.string.url_missing),
    NoPlaceholder(R.string.url_needs_placeholder),
    NotWeb(R.string.url_needs_https),
}

fun searchUrlProblem(template: String): SearchUrlProblem? {
    val uri = template.toUri()
    return when {
        template.isBlank() -> SearchUrlProblem.Missing
        "%s" !in template -> SearchUrlProblem.NoPlaceholder
        uri.scheme !in setOf("http", "https") || uri.host.isNullOrBlank() -> SearchUrlProblem.NotWeb
        else -> null
    }
}

fun Prefs.knownEngine(): SearchEngine? {
    if (engine == CUSTOM_ENGINE && searchUrlProblem(customUrl) == null) return null
    return ENGINES[engine] ?: ENGINES.getValue(DEFAULT_ENGINE)
}

fun Context.webSearch(query: String) {
    val prefs = LauncherApp.instance.prefs
    val template = prefs.knownEngine()?.template ?: prefs.customUrl
    openUrl(template.replace("%s", encode(query)).toUri())
}

private val WEB_SCHEME = Regex("^https?://", RegexOption.IGNORE_CASE)

fun webUrl(query: String): Uri? {
    val text = query.trim()
    if (!Patterns.WEB_URL.matcher(text).matches()) return null
    return when {
        WEB_SCHEME.containsMatchIn(text) -> text.toUri()
        "://" in text -> null
        else -> "https://$text".toUri()
    }
}

fun Context.openUrl(url: Uri) = start(Intent(Intent.ACTION_VIEW, url))

private fun Context.startAndRecordUse(contact: Contact, intent: Intent) {
    if (start(intent)) LauncherApp.instance.prefs.contactUses.record(contact.lookupKey)
}

fun Context.openContact(contact: Contact) =
    startAndRecordUse(contact, Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.getLookupUri(contact.id, contact.lookupKey)))

fun Context.call(contact: Contact) {
    val number = contact.phone ?: return
    val canCall = checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
    startAndRecordUse(contact, Intent(if (canCall) Intent.ACTION_CALL else Intent.ACTION_DIAL, "tel:${Uri.encode(number)}".toUri()))
}

fun Context.message(contact: Contact) {
    val number = contact.phone ?: return
    startAndRecordUse(contact, Intent(Intent.ACTION_SENDTO, "smsto:${Uri.encode(number)}".toUri()))
}

fun Context.whatsApp(contact: Contact) {
    val number = contact.whatsAppNumber ?: return
    // WhatsApp's contact profile intent often brings back the last open chat instead.
    // Its whatsapp://send link shows a loading picker first. smsto opens the chat directly.
    // Clear top replaces an open chat, so chats don't pile up behind Back.
    startAndRecordUse(
        contact,
        Intent(Intent.ACTION_SENDTO, "smsto:+$number".toUri())
            .setPackage(WHATSAPP)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
    )
}

fun Context.openSystemSettings() = start(Intent(Settings.ACTION_SETTINGS))

fun Context.openWallpaperPicker() = start(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), null))

const val GITHUB_URL = "https://github.com/SymphonySimper/launcher"
const val PLAY_STORE = "com.android.vending"
const val PLAY_URL = "https://play.google.com/store/apps/details?id=com.symphonysimper.launcher"
const val LAWNICONS_URL = "https://play.google.com/store/apps/details?id=app.lawnchair.lawnicons.play"

/**
 * Pulls down the notification shade. There's no public API for this, so it calls the hidden
 * StatusBarManager.expandNotificationsPanel(), the way other launchers do. It needs EXPAND_STATUS_BAR.
 */
fun Context.expandNotifications() {
    val _ = runCatching {
        val manager = getSystemService(StatusBarManager::class.java)
        StatusBarManager::class.java.getMethod("expandNotificationsPanel").invoke(manager)
    }
}

fun ComponentActivity.followPortraitOnly() {
    val prefs = LauncherApp.instance.prefs
    fun follow(portrait: Boolean) {
        requestedOrientation = if (portrait) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
    follow(prefs.portraitOnly)
    lifecycleScope.launch { snapshotFlow { prefs.portraitOnly }.collect(::follow) }
}
