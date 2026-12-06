package com.symphonysimper.launcher

import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

class ThemesOnly : IllegalArgumentException("A theme file, not a backup")

fun requireBackup(settings: JSONObject) {
    if (settings.optJSONObject("home") == null || settings.optJSONObject("search") == null) throw ThemesOnly()
}

class ThemeLibrary(private val app: LauncherApp) {
    private val prefs = app.prefs
    private val zip = LauncherZip(app)

    val all get() = prefs.themes

    fun find(id: Int) = prefs.themes.firstOrNull { it.id == id }

    fun isActive(id: Int) = prefs.activeTheme.id == id

    fun ensureOne() {
        if (prefs.themes.isNotEmpty()) return
        val first = Theme(id = prefs.newId(), name = app.getString(R.string.first_theme_name))
        prefs.themes = listOf(first)
        prefs.activeThemeId = first.id
    }

    fun save(theme: Theme) {
        prefs.themes = prefs.themes.map { if (it.id == theme.id) theme else it }
    }

    fun create(): Theme {
        val name = uniqueName(app.getString(R.string.new_theme_name, prefs.themes.size + 1))
        return Theme(id = prefs.newId(), name = name).also { prefs.themes += it }
    }

    fun duplicate(id: Int): Theme? {
        val source = find(id) ?: return null
        val copy = source.copy(id = prefs.newId(), name = uniqueName(source.name))
        prefs.themes = prefs.themes.flatMap { if (it.id == id) listOf(it, copy) else listOf(it) }
        return copy
    }

    fun rename(id: Int, name: String) {
        val trimmed = name.trim().take(Theme.MaxName).ifEmpty { return }
        find(id)?.let { save(it.copy(name = trimmed)) }
    }

    class Deleted(val themes: List<IndexedValue<Theme>>)

    private var undoable: Deleted? = null

    fun deletable(id: Int) = !isActive(id) && prefs.themes.size > 1

    fun delete(ids: Set<Int>): Deleted? {
        val gone = prefs.themes.withIndex().filter { it.value.id in ids && deletable(it.value.id) }
        if (gone.isEmpty()) return null
        val goneIds = gone.mapTo(HashSet()) { it.value.id }
        return Deleted(gone).also {
            prefs.themes = prefs.themes.filterNot { theme -> theme.id in goneIds }
            undoable = it
        }
    }

    fun setArchived(ids: Set<Int>, archived: Boolean) {
        prefs.themes = prefs.themes.map { if (it.id in ids) it.copy(archived = archived) else it }
    }

    fun discardEmpty(id: Int) {
        if (find(id)?.hasPicture == false && !isActive(id)) prefs.themes = prefs.themes.filterNot { it.id == id }
    }

    fun undo(deleted: Deleted) {
        if (undoable != deleted) return
        undoable = null
        val list = prefs.themes.toMutableList()
        deleted.themes.forEach { (index, theme) -> list.add(index.coerceAtMost(list.size), theme) }
        prefs.themes = list
    }

    fun use(id: Int) {
        val theme = find(id) ?: return
        prefs.show(id)
        if (theme.hasPicture) app.wallpaper.choose()
    }

    suspend fun clear() {
        undoable = null
        prefs.themes = emptyList()
        prefs.clearRecentThemes()
        ensureOne()
        prune()
    }

    suspend fun prune() = app.pictures.keepOnly(prefs.themes + undoable?.themes.orEmpty().map { it.value })

    suspend fun shareFile(ids: Set<Int>): Uri {
        val themes = prefs.themes.filter { it.id in ids && it.hasPicture }
        require(themes.isNotEmpty()) { "Nothing to share" }
        val name = themes.singleOrNull()?.name ?: app.getString(R.string.themes)
        val folder = File(app.cacheDir, "shared")
        val file = File(folder, "${name.replace(UnsafeInName, "_")}.zip")
        val out = withContext(Dispatchers.IO) {
            folder.deleteRecursively()
            folder.mkdirs()
            file.outputStream()
        }
        out.use { zip.write(it, LauncherZip.settings(), themes.map { theme -> theme.copy(archived = false) }) }
        return FileProvider.getUriForFile(app, "${app.packageName}.files", file)
    }

    suspend fun import(from: InputStream): List<Theme> {
        val read = zip.read(from) {}.themes.values.filter { it.hasPicture }
        require(read.isNotEmpty()) { "No themes" }
        val added = read.fold(emptyList<Theme>()) { done, theme ->
            val taken = (prefs.themes + done).map { it.name }
            done + theme.copy(archived = false, name = uniqueName(theme.name.ifBlank { app.getString(R.string.imported_theme_name) }, taken))
        }
        prefs.themes += added
        return added
    }

    suspend fun backUp(to: OutputStream) =
        zip.write(to, prefs.toJson(badgesOn = prefs.badges && app.hasBadgeAccess(), contactsOn = prefs.contacts && app.hasContactsPermission()), prefs.themes)

    suspend fun restore(from: InputStream) {
        val read = zip.read(from, ::requireBackup)
        app.apps.resetSettings()
        prefs.restoreOverDefaults(read.settings, read.themes)
        ensureOne()
        if (prefs.activeTheme.hasPicture) app.wallpaper.choose()
        prune()
    }

    private fun uniqueName(wanted: String, taken: List<String> = prefs.themes.map { it.name }): String {
        if (wanted !in taken) return wanted
        val root = wanted.replace(NumberSuffix, "")
        return generateSequence(2) { it + 1 }.map { "$root $it" }.first { it !in taken }
    }

    private companion object {
        val NumberSuffix = Regex(" \\d+$")
        val UnsafeInName = Regex("[\\\\/:*?\"<>|\\x00-\\x1F]")
    }
}
