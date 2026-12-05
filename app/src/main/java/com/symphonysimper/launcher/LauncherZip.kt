package com.symphonysimper.launcher

import android.graphics.ImageDecoder
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * The one file format for backups and shared themes:
 * `settings.json` (backups only), then `themes/<folder>/theme.json` and one `<slot>.jpg` per picture.
 */
class LauncherZip(app: LauncherApp) {
    private val prefs = app.prefs
    private val pictures = app.pictures
    private val inbox = File(app.cacheDir, "unzip")

    class Contents(val settings: JSONObject?, val themes: Map<String, Theme>)

    suspend fun write(to: OutputStream, settings: JSONObject?, themes: List<Theme>) = withContext(Dispatchers.IO) {
        ZipOutputStream(to).use { zip ->
            if (settings != null) zip.entry(SETTINGS) { it.write(settings.pretty().toByteArray()) }
            themes.forEach { theme ->
                val folder = "$THEMES/${theme.id}"
                zip.entry("$folder/$THEME") { it.write(theme.toSharedJson().pretty().toByteArray()) }
                theme.pictures.forEach { (slot, id) ->
                    zip.entry("$folder/${slot.key}.jpg") { out -> pictures.picture(id).inputStream().use { it.copyTo(out) } }
                }
            }
        }
    }

    /** Stores the pictures under new ids, so the themes are ready to add. */
    suspend fun read(from: InputStream): Contents {
        try {
            val unzipped = withContext(Dispatchers.IO) { unzip(from) }
            val themes = LinkedHashMap<String, Theme>()
            unzipped.folders.forEach { folder ->
                val dir = File(inbox, folder)
                val json = File(dir, THEME).takeIf { it.exists() } ?: return@forEach
                themes[folder] = stored(Theme.fromJson(JSONObject(json.readText())), dir)
            }
            return Contents(unzipped.settings?.let(::JSONObject), themes)
        } finally {
            withContext(Dispatchers.IO) { inbox.deleteRecursively() }
        }
    }

    private suspend fun stored(shared: Theme, dir: File): Theme {
        val files = WallpaperSlot.entries.mapNotNull { slot -> File(dir, slot.key).takeIf { it.exists() }?.let { slot to it } }.toMap()
        val owned = if (WallpaperSlot.HomeLight in files) files else emptyMap()
        val ids = owned.mapValues { (_, file) -> prefs.newId().also { pictures.storePicture(it, ImageDecoder.createSource(file)) } }
        val theme = shared.copy(id = prefs.newId(), pictures = ids)
        if (theme.colors.isNotEmpty() || !theme.hasPicture) return theme
        return theme.copy(colors = Mode.entries.associateWith { pictures.colors(theme, it) })
    }

    private class Unzipped(val settings: String?, val folders: Set<String>)

    private fun unzip(stream: InputStream): Unzipped {
        inbox.deleteRecursively()
        inbox.mkdirs()
        var settings: String? = null
        val folders = LinkedHashSet<String>()
        var entries = 0
        var total = 0L
        ZipInputStream(stream).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                check(++entries <= MaxEntries) { "Too many files" }
                val theme = ThemeEntry.matchEntire(entry.name)
                val picture = PictureEntry.matchEntire(entry.name)
                when {
                    entry.name == SETTINGS -> settings = zip.readCapped(MaxJsonBytes).decodeToString()
                    theme != null -> {
                        val folder = theme.groupValues[1]
                        folders += folder
                        File(inbox, folder).apply { mkdirs() }.resolve(THEME).writeBytes(zip.readCapped(MaxJsonBytes))
                    }
                    picture != null -> {
                        val (folder, slot) = picture.destructured
                        val file = File(inbox, folder).apply { mkdirs() }.resolve(slot)
                        total += file.outputStream().use { zip.copyCapped(it, MaxPictureBytes) }
                        check(total <= MaxTotalBytes) { "Too big" }
                    }
                }
            }
        }
        return Unzipped(settings, folders)
    }

    private inline fun ZipOutputStream.entry(name: String, write: (OutputStream) -> Unit) {
        putNextEntry(ZipEntry(name))
        write(this)
        closeEntry()
    }

    private fun InputStream.readCapped(limit: Long) = ByteArrayOutputStream().also { copyCapped(it, limit) }.toByteArray()

    private fun InputStream.copyCapped(to: OutputStream, limit: Long): Long {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var copied = 0L
        while (true) {
            val read = read(buffer)
            if (read < 0) return copied
            copied += read
            check(copied <= limit) { "File too big" }
            to.write(buffer, 0, read)
        }
    }

    private companion object {
        const val SETTINGS = "settings.json"
        const val THEMES = "themes"
        const val THEME = "theme.json"
        const val Folder = "([A-Za-z0-9_-]{1,64})"
        val ThemeEntry = Regex("$THEMES/$Folder/${Regex.escape(THEME)}")
        val PictureEntry = Regex("$THEMES/$Folder/(${WallpaperSlot.entries.joinToString("|") { it.key }})\\.(?:jpe?g|png|webp)")
        const val MaxEntries = 4_000
        const val MaxJsonBytes = 1L shl 20
        const val MaxPictureBytes = 64L shl 20
        const val MaxTotalBytes = 2L shl 30
    }
}
