package com.symphonysimper.launcher.settings

import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.Mode
import com.symphonysimper.launcher.Screen
import com.symphonysimper.launcher.Theme
import com.symphonysimper.launcher.WallpaperSlot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.json.JSONObject

@Stable
internal class ThemeSession(private val scope: CoroutineScope) {
    private val app = LauncherApp.instance
    private val library = app.themes
    private val store = app.pictures

    var mode by mutableStateOf(Mode.of(app.resources.configuration.isNightModeActive))
    var screen by mutableStateOf(Screen.Home)
    val slot get() = WallpaperSlot.of(screen, mode)

    var id by mutableIntStateOf(0)
        private set
    private var fresh by mutableStateOf(false)

    var framing by mutableStateOf<Theme?>(null)
        private set

    var theme
        get() = library.find(id) ?: Theme(id = id)
        set(value) {
            library.save(value)
        }

    val isActive get() = library.isActive(id)

    fun edit(themeId: Int, isNew: Boolean = false) {
        id = themeId
        fresh = isNew
        mode = Mode.of(app.resources.configuration.isNightModeActive)
        screen = Screen.Home
    }

    fun frame() {
        framing = theme
    }

    fun pickFirst(uri: Uri, onReady: () -> Unit, onFailed: () -> Unit) {
        storePicture(uri) { pictureId ->
            pictureId ?: return@storePicture onFailed()
            mode = Mode.Light
            screen = Screen.Home
            framing = theme.withPicture(WallpaperSlot.HomeLight, pictureId)
            onReady()
        }
    }

    fun storePicture(uri: Uri, onDone: (Int?) -> Unit) {
        val pictureId = app.prefs.newId()
        scope.launch {
            val stored = runCatching { store.storePicture(pictureId, ImageDecoder.createSource(app.contentResolver, uri)) }
            onDone(pictureId.takeIf { stored.isSuccess })
        }
    }

    fun framed(next: Theme) {
        val before = theme
        val edited = screen
        theme = next
        fresh = false
        scope.launch {
            val colored = next.copy(
                colors = Mode.entries.associateWith { mode ->
                    val home = WallpaperSlot.of(Screen.Home, mode)
                    val same = before.picture(home) == next.picture(home) && before.colors[mode] != null
                    if (same) before.colors.getValue(mode) else store.colors(next, mode)
                },
            )
            if (theme == next) theme = colored
            if (isActive) app.wallpaper.claim(edited)
        }
    }

    fun leave() {
        if (fresh) library.discardEmpty(id)
        fresh = false
        app.wallpaper.follow()
        scope.launch { library.prune() }
    }

    fun save(): String = JSONObject()
        .put("id", id)
        .put("fresh", fresh)
        .put("framing", framing?.toStoredJson())
        .put("mode", mode.name)
        .put("screen", screen.name)
        .toString()

    fun restore(saved: String) {
        val json = JSONObject(saved)
        id = json.getInt("id")
        fresh = json.getBoolean("fresh")
        framing = json.optJSONObject("framing")?.let { runCatching { Theme.fromJson(it) }.getOrNull() }
        mode = Mode.valueOf(json.getString("mode"))
        screen = Screen.valueOf(json.getString("screen"))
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
