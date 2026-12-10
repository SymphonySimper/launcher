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

data class Look(val tone: Tone)

data class WallpaperTones(val clock: Look, val statusBar: Tone, val navigationBar: Tone)

class Wallpaper(private val context: Context) {
    private val manager = context.getSystemService(WallpaperManager::class.java)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))
    private val main = Handler(Looper.getMainLooper())

    var tones by mutableStateOf(unknownTones())
        private set

    private val colorsListener = WallpaperManager.OnColorsChangedListener { colors, which ->
        if (which and FLAG_SYSTEM != 0) readTones(colors)
    }

    fun watchColors(): () -> Unit {
        scope.launch { manager.addOnColorsChangedListener(colorsListener, main) }
        readTones(null)
        return { scope.launch { manager.removeOnColorsChangedListener(colorsListener) } }
    }

    private fun readTones(changed: WallpaperColors?) {
        scope.launch {
            val read = (changed ?: manager.getWallpaperColors(FLAG_SYSTEM)).tones()
            withContext(Dispatchers.Main) { tones = read }
        }
    }

    private fun unknownTones() = tonesFor(if (context.isDarkMode()) Tone.Light else Tone.Dark)

    private fun tonesFor(tone: Tone) = WallpaperTones(Look(tone), tone, tone)

    // Android sets neither hint on most mid-tone photos, so those fall back to the colors' brightness.
    private fun WallpaperColors?.tones() = when {
        this == null -> unknownTones()
        colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0 -> tonesFor(Tone.Dark)
        colorHints and WallpaperColors.HINT_SUPPORTS_DARK_THEME != 0 -> tonesFor(Tone.Light)
        meanLuminance() > LIGHT_PICTURE_LUMINANCE -> tonesFor(Tone.Dark)
        else -> tonesFor(Tone.Light)
    }
}

private const val LIGHT_PICTURE_LUMINANCE = 0.38

private fun WallpaperColors.meanLuminance() =
    listOfNotNull(primaryColor, secondaryColor, tertiaryColor).map { it.luminance().toDouble() }.average()

fun Context.isDarkMode() = resources.configuration.isNightModeActive
