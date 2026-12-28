package com.symphonysimper.launcher

import android.content.Context
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.FileNotFoundException

val thisPhone get() = phoneName(Build.MANUFACTURER, Build.BRAND, Build.MODEL)
private const val VERSION = 7
private const val MAX_BYTES = 1 shl 20

fun phoneName(maker: String, brand: String, model: String) =
    if (maker.equals(brand, ignoreCase = true)) "$maker $model" else "$maker $brand $model"

class Backup(val phone: String, val settings: JSONObject) {
    val apps get() = listOf("dock", "hidden").flatMapTo(mutableSetOf()) { settings.optJSONArray(it)?.strings().orEmpty() } +
        listOf("clock_app", "calendar_app").map(settings::optString).filter { it.isNotEmpty() }

    fun holds(uses: Prefs.RecentUses) = settings.has(uses.key)

    // org.json escapes every slash, which makes app names hard to read.
    override fun toString(): String =
        JSONObject().put("version", VERSION).put("phone", phone).put("settings", settings).toString(2).replace("\\/", "/")

    companion object {
        fun parse(text: String): Backup {
            val json = JSONObject(text)
            require(json.opt("version") == VERSION) { "Not a backup" }
            return Backup(json.optString("phone"), json.getJSONObject("settings"))
        }
    }
}

suspend fun Context.saveBackup(to: Uri, backup: Backup) = withContext(Dispatchers.IO) {
    val file = contentResolver.openOutputStream(to, "wt") ?: throw FileNotFoundException()
    file.use { it.write(backup.toString().toByteArray()) }
}

suspend fun Context.readBackup(from: Uri): Backup = withContext(Dispatchers.IO) {
    val file = contentResolver.openInputStream(from) ?: throw FileNotFoundException()
    val bytes = file.use { it.readNBytes(MAX_BYTES + 1) }
    require(bytes.size <= MAX_BYTES) { "Too big" }
    Backup.parse(bytes.decodeToString())
}
