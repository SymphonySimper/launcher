package com.symphonysimper.launcher

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.app.WallpaperManager.FLAG_LOCK
import android.app.WallpaperManager.FLAG_SYSTEM
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.graphics.RectF
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.util.Size
import android.view.Display
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.luminance
import com.symphonysimper.launcher.ui.theme.Tones
import com.symphonysimper.launcher.ui.theme.tones
import java.io.File
import java.io.InputStream
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class Wallpaper(private val context: Context, private val prefs: Prefs) : SharedPreferences.OnSharedPreferenceChangeListener {
    private val manager = context.getSystemService(WallpaperManager::class.java)
    private val worker = Dispatchers.Default.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + worker)

    init {
        prefs.sp.registerOnSharedPreferenceChangeListener(this)
    }

    override fun onSharedPreferenceChanged(sp: SharedPreferences?, key: String?) {
        if (key in SOURCE_KEYS) follow()
    }

    var tones by mutableStateOf(if (prefs.tonesFor == prefs.wallpaperShown) storedTones() else unknownTones(context.isDarkMode()))
        private set

    private val main = Handler(Looper.getMainLooper())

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
            val read = if (isOurs) ourTones() else (changed ?: manager.getWallpaperColors(FLAG_SYSTEM)).tones()
            withContext(Dispatchers.Main) { tones = read }
        }
    }

    private fun ourTones(): WallpaperTones {
        if (prefs.tonesFor == prefs.wallpaperShown) return storedTones()
        val now = current()
        if (now.key != prefs.wallpaperShown) return unknownTones(now.dark)
        return measureTones(now, now.photo?.let { crop(it, now.framing) }).also { store(it, now.key) }
    }

    private fun storedTones() =
        WallpaperTones(tone(prefs.clockDarkText), tone(prefs.statusBarDarkIcons), tone(prefs.navigationBarDarkIcons), prefs.clockScrim)

    private fun tone(dark: Boolean) = if (dark) Tone.Dark else Tone.Light

    private fun store(tones: WallpaperTones, key: String) {
        prefs.clockDarkText = tones.clock == Tone.Dark
        prefs.statusBarDarkIcons = tones.statusBar == Tone.Dark
        prefs.navigationBarDarkIcons = tones.navigationBar == Tone.Dark
        prefs.clockScrim = tones.clockScrim
        prefs.tonesFor = key
    }

    private fun pebblesTones(dark: Boolean) = tone(!dark).let { WallpaperTones(it, it, it, clockScrim = false) }

    private fun unknownTones(dark: Boolean) = tone(!dark).let { WallpaperTones(it, it, it, clockScrim = true) }

    private fun WallpaperColors?.tones() = when {
        this == null -> unknownTones(context.isDarkMode())
        colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0 -> WallpaperTones(Tone.Dark, Tone.Dark, Tone.Dark, clockScrim = false)
        else -> WallpaperTones(Tone.Light, Tone.Light, Tone.Light, clockScrim = true)
    }

    val source
        get() = when {
            !isOurs -> WallpaperSource.OtherApp
            prefs.wallpaperShown.startsWith(PEBBLES) -> WallpaperSource.Pebbles
            else -> WallpaperSource.Images
        }

    val isOurs get() = manager.getWallpaperId(FLAG_SYSTEM) == prefs.wallpaperId

    fun showsPebbles(dark: Boolean) = prefs.wallpaperShown == pebblesKey(dark)

    private fun pebblesKey(dark: Boolean) = "$PEBBLES$dark"

    fun photo(dark: Boolean) = File(context.filesDir, if (dark) "wallpaper_dark" else "wallpaper_light")

    private fun draft(dark: Boolean) = File(context.filesDir, "${photo(dark).name}.draft")

    fun draftOrPhoto(dark: Boolean) = draft(dark).takeIf { it.exists() } ?: photo(dark)

    fun saveDraft(dark: Boolean, image: InputStream) = draft(dark).outputStream().use { image.copyTo(it) }

    fun hasDrafts() = draft(false).exists() || draft(true).exists()

    fun discardDrafts() {
        scope.launch { for (dark in listOf(false, true)) draft(dark).delete() }
    }

    fun follow() {
        scope.launch { runCatching { show(Takeover.OnlyIfOurs) } }
    }

    fun framing(dark: Boolean) = if (dark) prefs.darkFraming else prefs.lightFraming

    fun set(images: Boolean, sameImage: Boolean, light: Framing, dark: Framing) {
        scope.launch {
            install(images, sameImage, light, dark).onFailure {
                withContext(Dispatchers.Main) { context.toast(R.string.wallpaper_failed) }
            }
        }
    }

    private fun install(images: Boolean, sameImage: Boolean, light: Framing, dark: Framing) =
        runCatching {
            val picked = listOf(false, true).count { draft(it).renameTo(photo(it)) }
            val moved = light != prefs.lightFraming || dark != prefs.darkFraming
            prefs.lightFraming = light
            prefs.darkFraming = dark
            if (picked > 0 || moved) prefs.wallpaperVersion++
            prefs.wallpaperImages = images
            prefs.sameImage = sameImage
            show(Takeover.Always)
        }

    private class Shown(val key: String, val photo: File?, val framing: Framing, val dark: Boolean)

    private fun current(): Shown {
        val dark = context.isDarkMode()
        val slot = dark && !prefs.sameImage
        val photo = photo(slot).takeIf { prefs.wallpaperImages && it.exists() }
        return Shown(if (photo != null) "${photo.name}:${prefs.wallpaperVersion}" else pebblesKey(dark), photo, framing(slot), dark)
    }

    private fun show(takeover: Takeover) {
        val now = current()
        val photo = now.photo
        if (takeover == Takeover.OnlyIfOurs && (now.key == prefs.wallpaperShown || !isOurs)) return
        val which = if (manager.getWallpaperId(FLAG_LOCK) < 0) FLAG_SYSTEM or FLAG_LOCK else FLAG_SYSTEM
        val image = photo ?: pebbles(now.dark)
        val crop = photo?.let { crop(it, now.framing) }
        val measured = measureTones(now, crop)
        // The system forgets the old wallpaper's colors as soon as a set starts. If anyone asks for
        // them before the new image is in, it reads them from the old image again. So hand it a
        // finished file.
        val id = try {
            image.inputStream().use { manager.setStream(it, crop, true, which) }
        } finally {
            if (photo == null) image.delete()
        }
        check(id > 0)
        store(measured, now.key)
        prefs.wallpaperId = id
        prefs.wallpaperShown = now.key
    }

    private fun pebbles(dark: Boolean): File {
        val screen = screenSize()
        val bitmap = Bitmap.createBitmap(screen.width, screen.height, Bitmap.Config.ARGB_8888)
        Pebbles.draw(Canvas(bitmap), screen.width.toFloat(), screen.height.toFloat(), dark)
        val file = File(context.cacheDir, "pebbles.png")
        try {
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } finally {
            bitmap.recycle()
        }
        return file
    }

    private fun measureTones(shown: Shown, crop: Rect?): WallpaperTones {
        if (shown.photo == null || crop == null) return pebblesTones(shown.dark)
        return runCatching {
            val decoder = BitmapRegionDecoder.newInstance(shown.photo.path)
            try {
                val text = tones(context, prefs.seedColor)
                val clock = luminanceBehind(decoder, crop, ClockArea)
                val clockTone = clock.bestTone(text)
                val scrim = clock.contrastWith(clockTone, text, ignoring = ScrimOutliers) < ReadableContrast
                WallpaperTones(
                    clock = clockTone,
                    statusBar = if (scrim) clockTone else luminanceBehind(decoder, crop, StatusBarArea).bestTone(text),
                    navigationBar = luminanceBehind(decoder, crop, NavigationBarArea).bestTone(text),
                    clockScrim = scrim,
                )
            } finally {
                decoder.recycle()
            }
        }.getOrDefault(unknownTones(shown.dark))
    }

    private fun luminanceBehind(decoder: BitmapRegionDecoder, crop: Rect, onScreen: RectF): FloatArray {
        fun zoomed(f: Float) = 0.5f + (f - 0.5f) / SystemZoom
        val area = Rect(
            crop.left + (crop.width() * zoomed(onScreen.left)).toInt(),
            crop.top + (crop.height() * zoomed(onScreen.top)).toInt(),
            crop.left + (crop.width() * zoomed(onScreen.right)).toInt(),
            crop.top + (crop.height() * zoomed(onScreen.bottom)).toInt(),
        )
        val sample = max(1, area.width() / AreaSamples)
        val bitmap = decoder.decodeRegion(area, BitmapFactory.Options().apply { inSampleSize = sample })
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        bitmap.recycle()
        return FloatArray(pixels.size) { Color.luminance(pixels[it]) }.apply { sort() }
    }

    private fun FloatArray.bestTone(text: Tones) =
        if (contrastWith(Tone.Dark, text, ToneOutliers) > contrastWith(Tone.Light, text, ToneOutliers)) Tone.Dark else Tone.Light

    private fun FloatArray.contrastWith(tone: Tone, text: Tones, ignoring: Float): Float {
        val skipped = (size * ignoring).toInt()
        return if (tone == Tone.Dark) {
            contrast(this[skipped], text.neutral10.luminance())
        } else {
            contrast(text.neutral90.luminance(), this[size - 1 - skipped])
        }
    }

    private fun contrast(lighter: Float, darker: Float) = (lighter + 0.05f) / (darker + 0.05f)

    private fun crop(file: File, framing: Framing): Rect {
        val image = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, image)
        val screen = screenSize()
        val scale = min(image.outWidth / screen.width.toFloat(), image.outHeight / screen.height.toFloat()) / framing.zoom
        val width = (screen.width * scale).toInt()
        val height = (screen.height * scale).toInt()
        val left = ((image.outWidth - width) * framing.x).toInt()
        val top = ((image.outHeight - height) * framing.y).toInt()
        return Rect(left, top, left + width, top + height)
    }

    private fun screenSize(): Size {
        val mode = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY).mode
        return Size(min(mode.physicalWidth, mode.physicalHeight), max(mode.physicalWidth, mode.physicalHeight))
    }

    private enum class Takeover { Always, OnlyIfOurs }

    private companion object {
        const val PEBBLES = "pebbles:"
        val SOURCE_KEYS = setOf("wallpaper_images", "same_image")
        val ClockArea = RectF(0.03f, 0.08f, 0.6f, 0.2f)
        val StatusBarArea = RectF(0f, 0f, 1f, 0.045f)
        val NavigationBarArea = RectF(0.1f, 0.945f, 0.9f, 1f)
        const val AreaSamples = 96
        const val ToneOutliers = 0.1f
        const val ScrimOutliers = 0.01f
        const val ReadableContrast = 4.5f
    }
}

// The system draws a still wallpaper zoomed in on home (Android's default, 110%) and
// zooms out only while the shade is open.
const val SystemZoom = 1.1f

enum class WallpaperSource { Pebbles, Images, OtherApp }

enum class Tone { Dark, Light }

data class WallpaperTones(val clock: Tone, val statusBar: Tone, val navigationBar: Tone, val clockScrim: Boolean)

fun Context.isDarkMode() = resources.configuration.isNightModeActive

fun decodeSampled(file: File, w: Int, h: Int): Bitmap? {
    if (!file.exists()) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= w && bounds.outHeight / (sample * 2) >= h) sample *= 2
    val decoded = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
    val scale = max(w / decoded.width.toFloat(), h / decoded.height.toFloat())
    if (scale >= 1f) return decoded
    val scaled = Bitmap.createScaledBitmap(decoded, ceil(decoded.width * scale).toInt(), ceil(decoded.height * scale).toInt(), true)
    if (scaled !== decoded) decoded.recycle()
    return scaled
}
