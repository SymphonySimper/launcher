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
import android.graphics.Color
import android.graphics.Canvas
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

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

    var clockText by mutableStateOf(if (prefs.clockTextFor == prefs.wallpaperShown) storedClockText() else modeClockText())
        private set

    private val main = Handler(Looper.getMainLooper())

    private val colorsListener = WallpaperManager.OnColorsChangedListener { colors, which ->
        if (which and FLAG_SYSTEM != 0) readClockText(colors)
    }

    fun watchColors(): () -> Unit {
        scope.launch { manager.addOnColorsChangedListener(colorsListener, main) }
        readClockText(null)
        return { scope.launch { manager.removeOnColorsChangedListener(colorsListener) } }
    }

    private fun readClockText(changed: WallpaperColors?) {
        scope.launch {
            val text = if (isOurs) ourClockText() else (changed ?: manager.getWallpaperColors(FLAG_SYSTEM)).clockText()
            withContext(Dispatchers.Main) { clockText = text }
        }
    }

    private fun ourClockText(): ClockText {
        if (prefs.clockTextFor == prefs.wallpaperShown) return storedClockText()
        val now = current()
        if (now.key != prefs.wallpaperShown) return modeClockText()
        return measureClockText(now, now.photo?.let(::centerCrop)).also { store(it, now.key) }
    }

    private fun storedClockText() = if (prefs.clockDarkText) ClockText.Dark else ClockText.Light

    private fun store(text: ClockText, key: String) {
        prefs.clockDarkText = text == ClockText.Dark
        prefs.clockTextFor = key
    }

    private fun modeClockText() = if (context.isDarkMode()) ClockText.Light else ClockText.Dark

    private fun WallpaperColors?.clockText() = when {
        this == null -> modeClockText()
        colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0 -> ClockText.Dark
        else -> ClockText.Light
    }

    val isOurs get() = manager.getWallpaperId(FLAG_SYSTEM) == prefs.wallpaperId

    fun showsPebbles(dark: Boolean) = prefs.wallpaperShown == pebblesKey(dark)

    private fun pebblesKey(dark: Boolean) = "pebbles:$dark"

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

    suspend fun set(images: Boolean, sameImage: Boolean) = withContext(worker) {
        runCatching {
            val picked = listOf(false, true).count { draft(it).renameTo(photo(it)) }
            if (picked > 0) prefs.wallpaperVersion++
            prefs.wallpaperImages = images
            prefs.sameImage = sameImage
            show(Takeover.Always)
        }.isSuccess
    }

    private class Shown(val key: String, val photo: File?, val dark: Boolean)

    private fun current(): Shown {
        val dark = context.isDarkMode()
        val photo = photo(dark && !prefs.sameImage).takeIf { prefs.wallpaperImages && it.exists() }
        return Shown(if (photo != null) "${photo.name}:${prefs.wallpaperVersion}" else pebblesKey(dark), photo, dark)
    }

    private fun show(takeover: Takeover) {
        val now = current()
        val photo = now.photo
        if (takeover == Takeover.OnlyIfOurs && (now.key == prefs.wallpaperShown || !isOurs)) return
        val which = if (manager.getWallpaperId(FLAG_LOCK) < 0) FLAG_SYSTEM or FLAG_LOCK else FLAG_SYSTEM
        val image = photo ?: pebbles(now.dark)
        val crop = photo?.let(::centerCrop)
        val text = measureClockText(now, crop)
        // The system forgets the old wallpaper's colors as soon as a set starts. If anyone asks for
        // them before the new image is in, it reads them from the old image again. So hand it a
        // finished file.
        val id = try {
            image.inputStream().use { manager.setStream(it, crop, true, which) }
        } finally {
            if (photo == null) image.delete()
        }
        check(id > 0)
        store(text, now.key)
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

    private fun measureClockText(shown: Shown, crop: Rect?): ClockText {
        val mode = if (shown.dark) ClockText.Light else ClockText.Dark
        if (shown.photo == null || crop == null) return mode
        return runCatching { clockTextBehind(shown.photo, crop) }.getOrDefault(mode)
    }

    private fun clockTextBehind(photo: File, crop: Rect): ClockText {
        fun onScreen(f: Float) = 0.5f + (f - 0.5f) / SystemZoom
        val area = Rect(
            crop.left + (crop.width() * onScreen(ClockArea.left)).toInt(),
            crop.top + (crop.height() * onScreen(ClockArea.top)).toInt(),
            crop.left + (crop.width() * onScreen(ClockArea.right)).toInt(),
            crop.top + (crop.height() * onScreen(ClockArea.bottom)).toInt(),
        )
        val decoder = BitmapRegionDecoder.newInstance(photo.path)
        val bitmap = try {
            val sample = max(1, area.width() / ClockSamples)
            decoder.decodeRegion(area, BitmapFactory.Options().apply { inSampleSize = sample })
        } finally {
            decoder.recycle()
        }
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        bitmap.recycle()
        val dark = Color.luminance(context.getColor(android.R.color.system_neutral1_900))
        val light = Color.luminance(context.getColor(android.R.color.system_neutral1_100))
        val behind = FloatArray(pixels.size) { Color.luminance(pixels[it]) }.apply { sort() }
        val darkest = behind[behind.size / 10]
        val lightest = behind[behind.size - 1 - behind.size / 10]
        return if (contrast(darkest, dark) > contrast(light, lightest)) ClockText.Dark else ClockText.Light
    }

    private fun contrast(lighter: Float, darker: Float) = (lighter + 0.05f) / (darker + 0.05f)

    private fun centerCrop(file: File): Rect {
        val image = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, image)
        val screen = screenSize()
        val scale = min(image.outWidth / screen.width.toFloat(), image.outHeight / screen.height.toFloat())
        val width = (screen.width * scale).toInt()
        val height = (screen.height * scale).toInt()
        val left = (image.outWidth - width) / 2
        val top = (image.outHeight - height) / 2
        return Rect(left, top, left + width, top + height)
    }

    private fun screenSize(): Size {
        val mode = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY).mode
        return Size(min(mode.physicalWidth, mode.physicalHeight), max(mode.physicalWidth, mode.physicalHeight))
    }

    private enum class Takeover { Always, OnlyIfOurs }

    private companion object {
        val SOURCE_KEYS = setOf("wallpaper_images", "same_image")
        val ClockArea = RectF(0.03f, 0.08f, 0.6f, 0.2f)
        const val ClockSamples = 96
    }
}

// The system draws a still wallpaper zoomed in on home (Android's default, 110%) and
// zooms out only while the shade is open.
const val SystemZoom = 1.1f

enum class ClockText { Dark, Light }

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
