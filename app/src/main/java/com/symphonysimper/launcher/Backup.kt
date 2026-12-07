package com.symphonysimper.launcher

import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

object Backup {
    const val Version = 4
    private const val MaxBytes = 1 shl 20

    fun parse(text: String): JSONObject {
        val settings = JSONObject(text)
        require(settings.opt("version") == Version && settings.optJSONObject("home") != null && settings.optJSONObject("search") != null) { "Not a backup" }
        return settings
    }

    suspend fun write(app: LauncherApp, to: OutputStream) {
        val prefs = app.prefs
        val json = prefs.toJson(badgesOn = prefs.badges && app.hasBadgeAccess(), contactsOn = prefs.contacts && app.hasContactsPermission())
        withContext(Dispatchers.IO) { to.write(json.pretty().toByteArray()) }
    }

    suspend fun restore(app: LauncherApp, from: InputStream) {
        val bytes = withContext(Dispatchers.IO) { from.readNBytes(MaxBytes + 1) }
        require(bytes.size <= MaxBytes) { "Too big" }
        val settings = parse(bytes.decodeToString())
        app.apps.resetSettings()
        app.prefs.restoreOverDefaults(settings)
    }
}
