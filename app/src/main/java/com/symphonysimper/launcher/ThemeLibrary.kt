package com.symphonysimper.launcher

import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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

    class Deleted(val theme: Theme, val index: Int)

    private var undoable: Deleted? = null

    fun delete(id: Int): Deleted? {
        val index = prefs.themes.indexOfFirst { it.id == id }
        if (index < 0 || prefs.themes.size < 2 || isActive(id)) return null
        return Deleted(prefs.themes[index], index).also {
            prefs.themes -= it.theme
            undoable = it
        }
    }

    fun discardEmpty(id: Int) {
        if (find(id)?.hasPicture == false && !isActive(id)) prefs.themes = prefs.themes.filterNot { it.id == id }
    }

    fun undo(deleted: Deleted) {
        if (undoable != deleted) return
        undoable = null
        val list = prefs.themes.toMutableList()
        list.add(deleted.index.coerceAtMost(list.size), deleted.theme)
        prefs.themes = list
    }

    fun use(id: Int) {
        val theme = find(id) ?: return
        prefs.activeThemeId = id
        if (theme.hasPicture) app.wallpaper.choose()
    }

    suspend fun clear() {
        undoable = null
        prefs.themes = emptyList()
        prefs.shuffleBag = emptyList()
        ensureOne()
        prune()
    }

    suspend fun prune() = app.pictures.keepOnly(prefs.themes + listOfNotNull(undoable?.theme))

    suspend fun shareFile(id: Int): Uri {
        val theme = requireNotNull(find(id))
        val folder = File(app.cacheDir, "shared")
        val file = File(folder, "${theme.name.replace(UnsafeInName, "_")}.zip")
        val out = withContext(Dispatchers.IO) {
            folder.deleteRecursively()
            folder.mkdirs()
            file.outputStream()
        }
        out.use { zip.write(it, settings = null, listOf(theme)) }
        return FileProvider.getUriForFile(app, "${app.packageName}.files", file)
    }

    suspend fun import(from: InputStream): List<Theme> {
        val read = zip.read(from).themes.values.filter { it.hasPicture }
        require(read.isNotEmpty()) { "No themes" }
        val added = read.fold(emptyList<Theme>()) { done, theme ->
            val taken = (prefs.themes + done).map { it.name }
            done + theme.copy(name = uniqueName(theme.name.ifBlank { app.getString(R.string.imported_theme_name) }, taken))
        }
        prefs.themes += added
        return added
    }

    suspend fun backUp(to: OutputStream) =
        zip.write(to, prefs.toJson().put(ActiveKey, prefs.activeTheme.id.toString()), prefs.themes)

    suspend fun restore(from: InputStream) {
        val read = zip.read(from)
        val settings = requireNotNull(read.settings) { "No settings" }
        prefs.fromJson(settings)
        prefs.themes = read.themes.values.toList()
        prefs.shuffleBag = emptyList()
        prefs.activeThemeId = read.themes[settings.optString(ActiveKey)]?.id ?: 0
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
        const val ActiveKey = "activeTheme"
        val NumberSuffix = Regex(" \\d+$")
        val UnsafeInName = Regex("[\\\\/:*?\"<>|\\x00-\\x1F]")
    }
}
