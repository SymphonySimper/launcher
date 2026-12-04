package com.symphonysimper.launcher.settings

import android.graphics.ImageDecoder
import android.net.Uri
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.Mode
import com.symphonysimper.launcher.Place
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.Screen
import com.symphonysimper.launcher.Theme
import com.symphonysimper.launcher.readStream
import com.symphonysimper.launcher.uniqueName
import com.symphonysimper.launcher.writeStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

@Stable
internal class ThemeSession(private val scope: CoroutineScope) {
    private val app = LauncherApp.instance
    private val store = app.themes

    var themes by mutableStateOf<List<Theme>?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var draft by mutableStateOf<Theme?>(null)
    var original by mutableStateOf<Theme?>(null)
        private set
    var mode by mutableStateOf(Mode.of(app.resources.configuration.isNightModeActive))
    var screen by mutableStateOf(Screen.Home)
    val place get() = Place.of(screen, mode)

    val thumbs = LruCache<String, ImageBitmap>(ThumbCache)

    private var pruned = false

    fun load() {
        if (themes != null) return
        scope.launch {
            val loaded = store.load()
            themes = loaded
            if (!pruned) {
                pruned = true
                store.pruneThemes(loaded)
            }
        }
    }

    fun release() {
        themes = null
        thumbs.evictAll()
    }

    private fun update(next: List<Theme>) {
        themes = next
        scope.launch { store.save(next) }
    }

    private fun replace(theme: Theme) {
        themes?.let { list -> update(list.map { if (it.id == theme.id) theme else it }) }
        val active = app.prefs.activeTheme
        if (active?.id == theme.id && active != theme) {
            app.prefs.activeTheme = theme
            app.wallpaper.follow()
        }
    }

    fun apply(theme: Theme) = app.wallpaper.choose(theme)

    fun startNew(uri: Uri, name: String, onReady: () -> Unit, onFailed: () -> Unit) {
        scope.launch {
            val id = store.startNew()
            runCatching { store.storePicture(id, 1, ImageDecoder.createSource(app.contentResolver, uri)) }
                .onSuccess {
                    val taken = themes.orEmpty().map { it.name }
                    draft = Theme(id, uniqueName(name, taken), 1, mapOf(Place.HomeLight to 1), emptyMap(), emptyMap(), emptyMap())
                    original = null
                    screen = Screen.Home
                    mode = Mode.Light
                    onReady()
                }
                .onFailure {
                    store.discardNew()
                    onFailed()
                }
        }
    }

    fun storePicture(theme: Theme, stamp: Int, uri: Uri, onDone: (Boolean) -> Unit) {
        scope.launch {
            val stored = runCatching { store.storePicture(theme.id, stamp, ImageDecoder.createSource(app.contentResolver, uri)) }
            onDone(stored.isSuccess)
        }
    }

    fun picture(theme: Theme, place: Place) = store.picture(theme, place)

    fun framed(theme: Theme) {
        val before = draft
        draft = theme
        scope.launch {
            val colored = theme.copy(
                colors = Mode.entries.associateWith { mode ->
                    val home = Place.of(Screen.Home, mode)
                    val same = before != null && before.picture(home) == theme.picture(home) && before.colors[mode] != null
                    if (same) before.colors.getValue(mode) else store.colors(theme, mode)
                },
            )
            if (draft == theme) draft = colored
        }
    }

    fun keepNew(theme: Theme, onKept: () -> Unit) {
        scope.launch {
            val kept = store.withColors(store.keepNew(theme))
            update(themes.orEmpty() + kept)
            draft = kept
            original = kept
            onKept()
        }
    }

    fun discardNew() {
        draft = null
        scope.launch { store.discardNew() }
    }

    fun edit(theme: Theme) {
        draft = theme
        original = theme
        mode = Mode.of(app.resources.configuration.isNightModeActive)
        screen = Screen.Home
    }

    fun closeEditor() {
        val theme = draft ?: return
        draft = null
        if (theme != original) replace(theme)
        original = null
        scope.launch { store.prune(theme) }
    }

    fun rename(theme: Theme, name: String) {
        val clean = name.trim().take(Theme.MaxNameLength)
        if (clean.isEmpty() || clean == theme.name) return
        replace(theme.copy(name = uniqueName(clean, themes.orEmpty().filter { it.id != theme.id }.map { it.name })))
    }

    fun duplicate(theme: Theme) {
        scope.launch {
            val list = themes ?: return@launch
            val copy = store.duplicate(theme, uniqueName(theme.name, list.map { it.name }))
            val now = themes ?: return@launch
            val at = now.indexOfFirst { it.id == theme.id } + 1
            update(now.take(at) + copy + now.drop(at))
        }
    }

    fun delete(theme: Theme) {
        themes?.let { list -> update(list.filter { it.id != theme.id }) }
        if (app.prefs.activeTheme?.id == theme.id) app.prefs.activeTheme = null
        scope.launch { store.delete(theme) }
    }

    fun export(themes: List<Theme>, uri: Uri, notify: (Int) -> Unit) {
        scope.launch {
            busy = true
            val done = runCatching { withContext(Dispatchers.IO) { app.writeStream(uri).use { store.export(themes, it) } } }
            busy = false
            notify(if (done.isSuccess) R.string.themes_saved else R.string.save_failed)
        }
    }

    fun import(uri: Uri, notify: (Int) -> Unit) {
        scope.launch {
            busy = true
            val list = themes.orEmpty()
            val added = runCatching { withContext(Dispatchers.IO) { app.readStream(uri).use { store.import(it, list.map { t -> t.name }) } } }
                .getOrDefault(emptyList())
            busy = false
            if (added.isEmpty()) {
                notify(R.string.no_themes_found)
                return@launch
            }
            update(themes.orEmpty() + added)
            notify(R.string.themes_added)
        }
    }

    fun save(): String = JSONObject()
        .put("draft", draft?.toJson())
        .put("original", original?.toJson())
        .put("mode", mode.name)
        .put("screen", screen.name)
        .toString()

    fun restore(saved: String) {
        val json = JSONObject(saved)
        fun theme(key: String) = json.optJSONObject(key)?.let { runCatching { Theme.fromJson(it) }.getOrNull() }
        draft = theme("draft")
        original = theme("original")
        mode = Mode.valueOf(json.getString("mode"))
        screen = Screen.valueOf(json.getString("screen"))
    }

    private companion object {
        const val ThumbCache = 64
    }
}

@Composable
internal fun rememberThemeSession(): ThemeSession {
    val scope = rememberCoroutineScope()
    return rememberSaveable(
        saver = Saver<ThemeSession, String>(
            save = { it.save() },
            restore = { saved -> ThemeSession(scope).apply { restore(saved) } },
        ),
    ) { ThemeSession(scope) }
}
