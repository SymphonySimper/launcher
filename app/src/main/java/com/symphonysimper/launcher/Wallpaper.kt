package com.symphonysimper.launcher

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.app.WallpaperManager.FLAG_LOCK
import android.app.WallpaperManager.FLAG_SYSTEM
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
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
import kotlin.math.roundToInt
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
        val photo = now.photo
        val measured = when (photo) {
            null -> pebblesTones(now.dark)
            else -> runCatching { measure(photo, now.framing) }.getOrDefault(unknownTones(now.dark))
        }
        return measured.also { store(it, now.key) }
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
        val measured: WallpaperTones
        val image = if (photo == null) {
            measured = pebblesTones(now.dark)
            pebbles(now.dark)
        } else {
            val framed = render(photo, now.framing)
            try {
                measured = framed.measureTones()
                framed.save(Bitmap.CompressFormat.JPEG, PhotoQuality)
            } finally {
                framed.recycle()
            }
        }
        // The system forgets the old wallpaper's colors as soon as a set starts. If anyone asks for
        // them before the new image is in, it reads them from the old image again. So hand it a
        // finished file. It's already screen sized, so the system has nothing to crop. Android 13
        // fails to apply a crop that's a fraction of a pixel narrower than the screen.
        val id = try {
            image.inputStream().use { manager.setStream(it, null, true, which) }
        } finally {
            image.delete()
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
        try {
            return bitmap.save(Bitmap.CompressFormat.PNG, 100)
        } finally {
            bitmap.recycle()
        }
    }

    private fun Bitmap.save(format: Bitmap.CompressFormat, quality: Int): File {
        val file = File(context.cacheDir, "wallpaper_set")
        file.outputStream().use { compress(format, quality, it) }
        return file
    }

    private fun render(photo: File, framing: Framing): Bitmap {
        val screen = screenSize()
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(photo)) { decoder, info, _ ->
            val image = info.size
            val scale = max(screen.width / image.width.toFloat(), screen.height / image.height.toFloat()) * framing.zoom
            val width = ceil(image.width * scale).toInt().coerceAtLeast(screen.width)
            val height = ceil(image.height * scale).toInt().coerceAtLeast(screen.height)
            val left = ((width - screen.width) * framing.x).roundToInt()
            val top = ((height - screen.height) * framing.y).roundToInt()
            decoder.setTargetSize(width, height)
            decoder.crop = Rect(left, top, left + screen.width, top + screen.height)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    }

    private fun measure(photo: File, framing: Framing): WallpaperTones {
        val framed = render(photo, framing)
        try {
            return framed.measureTones()
        } finally {
            framed.recycle()
        }
    }

    private fun Bitmap.measureTones(): WallpaperTones {
        val text = tones(context, prefs.seedColor)
        val clock = luminanceBehind(ClockArea)
        val clockTone = clock.bestTone(text)
        val scrim = clock.contrastWith(clockTone, text, ignoring = ScrimOutliers) < ReadableContrast
        return WallpaperTones(
            clock = clockTone,
            statusBar = if (scrim) clockTone else luminanceBehind(StatusBarArea).bestTone(text),
            navigationBar = luminanceBehind(NavigationBarArea).bestTone(text),
            clockScrim = scrim,
        )
    }

    private fun Bitmap.luminanceBehind(onScreen: RectF): FloatArray {
        fun zoomed(f: Float) = 0.5f + (f - 0.5f) / SystemZoom
        val left = (width * zoomed(onScreen.left)).toInt()
        val top = (height * zoomed(onScreen.top)).toInt()
        val areaWidth = (width * zoomed(onScreen.right)).toInt() - left
        val areaHeight = (height * zoomed(onScreen.bottom)).toInt() - top
        val pixels = IntArray(areaWidth * areaHeight)
        getPixels(pixels, 0, areaWidth, left, top, areaWidth, areaHeight)
        val step = max(1, areaWidth / AreaSamples)
        val samples = ArrayList<Float>()
        for (y in 0 until areaHeight step step) for (x in 0 until areaWidth step step) samples += Color.luminance(pixels[y * areaWidth + x])
        return samples.toFloatArray().apply { sort() }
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
        const val PhotoQuality = 95
    }
}

// The system draws a still wallpaper zoomed in on home (Android's default, 110%) and
// zooms out only while the shade is open.
const val SystemZoom = 1.1f

enum class WallpaperSource { Pebbles, Images, OtherApp }

enum class Tone { Dark, Light }

data class WallpaperTones(val clock: Tone, val statusBar: Tone, val navigationBar: Tone, val clockScrim: Boolean)

fun Context.isDarkMode() = resources.configuration.isNightModeActive

fun decodeCovering(file: File, w: Int, h: Int): Bitmap? {
    if (!file.exists()) return null
    return runCatching {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
            val scale = max(w / info.size.width.toFloat(), h / info.size.height.toFloat())
            if (scale < 1f) decoder.setTargetSize(ceil(info.size.width * scale).toInt(), ceil(info.size.height * scale).toInt())
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    }.getOrNull()
}
