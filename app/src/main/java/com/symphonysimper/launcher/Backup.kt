package com.symphonysimper.launcher

import android.graphics.ImageDecoder
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

class Backup(private val app: LauncherApp) {
    private val prefs = app.prefs
    private val themes = app.themes

    suspend fun save(to: OutputStream) {
        val theme = prefs.theme
        val settings = prefs.toJson().put("theme", theme.toJson()).pretty()
        withContext(Dispatchers.IO) {
            ZipOutputStream(to).use { zip ->
                zip.putNextEntry(ZipEntry(SETTINGS))
                zip.write(settings.toByteArray())
                theme.pictures.values.toSet().forEach { stamp ->
                    zip.putNextEntry(ZipEntry("pictures/$stamp.jpg"))
                    themes.picture(stamp).inputStream().use { it.copyTo(zip) }
                }
            }
        }
    }

    suspend fun restore(from: InputStream) {
        val stream = from.buffered()
        if (!stream.isZip()) {
            val text = withContext(Dispatchers.IO) { stream.reader().readText() }
            return prefs.fromJson(JSONObject(text))
        }
        val inbox = File(app.cacheDir, "restore")
        try {
            val settings = withContext(Dispatchers.IO) { unzip(stream, inbox) }
            val json = JSONObject(requireNotNull(settings) { "No settings in the backup" })
            val theme = json.optJSONObject("theme")?.let { stored(Theme.fromJson(it), inbox) }
            prefs.fromJson(json)
            if (theme != null) {
                prefs.theme = theme
                if (theme.hasPicture) app.wallpaper.choose()
            }
        } finally {
            val kept = prefs.theme
            withContext(Dispatchers.IO) { inbox.deleteRecursively() }
            themes.prune(kept)
        }
    }

    private fun unzip(stream: InputStream, inbox: File): String? {
        inbox.deleteRecursively()
        inbox.mkdirs()
        var settings: String? = null
        ZipInputStream(stream).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val stamp = PictureName.matchEntire(entry.name)?.groupValues?.get(1)?.toIntOrNull()
                when {
                    entry.name == SETTINGS -> settings = zip.reader().readText()
                    stamp != null -> File(inbox, "$stamp").outputStream().use { zip.copyTo(it) }
                }
            }
        }
        return settings
    }

    private suspend fun stored(saved: Theme, inbox: File): Theme {
        var next = prefs.theme.serial
        val stamps = saved.pictures.values.toSet().associateWith { ++next }
        stamps.forEach { (old, new) -> themes.storePicture(new, ImageDecoder.createSource(File(inbox, "$old"))) }
        return saved.copy(serial = next, pictures = saved.pictures.mapValues { stamps.getValue(it.value) })
    }

    private fun InputStream.isZip(): Boolean {
        mark(ZipMagic.size)
        val head = ByteArray(ZipMagic.size).also { read(it) }
        reset()
        return head.contentEquals(ZipMagic)
    }

    private companion object {
        const val SETTINGS = "settings.json"
        val PictureName = Regex("pictures/(\\d+)\\.jpg")
        val ZipMagic = byteArrayOf('P'.code.toByte(), 'K'.code.toByte())
    }
}
