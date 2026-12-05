package com.symphonysimper.launcher.settings

import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.Mode
import com.symphonysimper.launcher.WallpaperSlot
import com.symphonysimper.launcher.Screen
import com.symphonysimper.launcher.Theme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.json.JSONObject

@Stable
internal class ThemeSession(private val scope: CoroutineScope) {
    private val app = LauncherApp.instance
    private val store = app.pictures

    var mode by mutableStateOf(Mode.of(app.resources.configuration.isNightModeActive))
    var screen by mutableStateOf(Screen.Home)
    val slot get() = WallpaperSlot.of(screen, mode)

    var framing by mutableStateOf<Theme?>(null)
        private set

    var theme
        get() = app.prefs.theme
        set(value) {
            app.prefs.theme = value
        }

    fun frame() {
        framing = theme
    }

    fun pickFirst(uri: Uri, onReady: () -> Unit, onFailed: () -> Unit) {
        val stamp = theme.nextStamp()
        storePicture(stamp, uri) { stored ->
            if (!stored) return@storePicture onFailed()
            mode = Mode.Light
            screen = Screen.Home
            framing = theme.withPicture(WallpaperSlot.HomeLight, stamp)
            onReady()
        }
    }

    fun storePicture(stamp: Int, uri: Uri, onDone: (Boolean) -> Unit) {
        scope.launch {
            val stored = runCatching { store.storePicture(stamp, ImageDecoder.createSource(app.contentResolver, uri)) }
            onDone(stored.isSuccess)
        }
    }

    fun framed(next: Theme) {
        val before = theme
        val edited = screen
        theme = next
        scope.launch {
            val colored = next.copy(
                colors = Mode.entries.associateWith { mode ->
                    val home = WallpaperSlot.of(Screen.Home, mode)
                    val same = before.picture(home) == next.picture(home) && before.colors[mode] != null
                    if (same) before.colors.getValue(mode) else store.colors(next, mode)
                },
            )
            if (theme == next) theme = colored
            app.wallpaper.claim(edited)
        }
    }

    fun leave() {
        app.wallpaper.follow()
        val kept = theme
        scope.launch { store.prune(kept) }
    }

    fun save(): String = JSONObject()
        .put("framing", framing?.toJson())
        .put("mode", mode.name)
        .put("screen", screen.name)
        .toString()

    fun restore(saved: String) {
        val json = JSONObject(saved)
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
