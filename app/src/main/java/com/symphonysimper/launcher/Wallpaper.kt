package com.symphonysimper.launcher

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.app.WallpaperManager.FLAG_SYSTEM
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Tone { Dark, Light }

enum class ClockColor(val tone: Tone?) { Auto(null), Light(Tone.Light), Dark(Tone.Dark) }

class Wallpaper(private val context: Context, private val prefs: Prefs) {
    private val manager = context.getSystemService(WallpaperManager::class.java)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))
    private val main = Handler(Looper.getMainLooper())

    var tone by mutableStateOf(unknownTone())
        private set
    val clockTone get() = prefs.clockColor.tone ?: tone

    private val colorsListener = WallpaperManager.OnColorsChangedListener { colors, which ->
        if (which and FLAG_SYSTEM != 0) readTone(colors)
    }

    fun watchColors(): () -> Unit {
        scope.launch { manager.addOnColorsChangedListener(colorsListener, main) }
        readTone(null)
        return { scope.launch { manager.removeOnColorsChangedListener(colorsListener) } }
    }

    private fun readTone(changed: WallpaperColors?) {
        scope.launch {
            val read = (changed ?: manager.getWallpaperColors(FLAG_SYSTEM)).tone()
            withContext(Dispatchers.Main) { tone = read }
        }
    }

    private fun unknownTone() = if (context.isDarkMode()) Tone.Light else Tone.Dark

    // Android sets neither hint on most mid-tone photos, so those fall back to the colors' brightness.
    private fun WallpaperColors?.tone() = when {
        this == null -> unknownTone()
        colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0 -> Tone.Dark
        colorHints and WallpaperColors.HINT_SUPPORTS_DARK_THEME != 0 -> Tone.Light
        meanLuminance() > LIGHT_PICTURE_LUMINANCE -> Tone.Dark
        else -> Tone.Light
    }
}

private const val LIGHT_PICTURE_LUMINANCE = 0.38

private fun WallpaperColors.meanLuminance() =
    listOfNotNull(primaryColor, secondaryColor, tertiaryColor).map { it.luminance().toDouble() }.average()

fun Context.isDarkMode() = resources.configuration.isNightModeActive
