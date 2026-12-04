package com.symphonysimper.launcher

import android.annotation.SuppressLint
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.app.WallpaperManager.FLAG_LOCK
import android.app.WallpaperManager.FLAG_SYSTEM
import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Bitmap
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
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class Wallpaper(private val context: Context, private val prefs: Prefs) : SharedPreferences.OnSharedPreferenceChangeListener {
    private val manager = context.getSystemService(WallpaperManager::class.java)
    private val worker = Dispatchers.Default.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + worker)

    init {
        forgetPebbles()
        prefs.sp.registerOnSharedPreferenceChangeListener(this)
    }

    private fun forgetPebbles() {
        if (!prefs.home.shown.startsWith("pebbles:")) return
        prefs.home.id = 0
        prefs.home.shown = ""
    }

    override fun onSharedPreferenceChanged(sp: SharedPreferences?, key: String?) {
        if (key == prefs.home.sameImageKey || key == prefs.lock.sameImageKey) follow()
    }

    var tones by mutableStateOf(if (prefs.tonesFor == prefs.home.shown) storedTones() else unknownTones(context.isDarkMode()))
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
            val read = if (isOurs(Screen.Home)) ourTones() else (changed ?: manager.getWallpaperColors(FLAG_SYSTEM)).tones()
            withContext(Dispatchers.Main) { tones = read }
        }
    }

    private fun ourTones(): WallpaperTones {
        if (prefs.tonesFor == prefs.home.shown) return storedTones()
        val now = current(Screen.Home) ?: return unknownTones(context.isDarkMode())
        if (now.key != prefs.home.shown) return unknownTones(now.dark)
        val measured = runCatching { measure(now) }.getOrDefault(unknownTones(now.dark))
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

    private fun unknownTones(dark: Boolean) = tone(!dark).let { WallpaperTones(it, it, it, clockScrim = true) }

    private fun WallpaperColors?.tones() = when {
        this == null -> unknownTones(context.isDarkMode())
        colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0 -> WallpaperTones(Tone.Dark, Tone.Dark, Tone.Dark, clockScrim = false)
        else -> WallpaperTones(Tone.Light, Tone.Light, Tone.Light, clockScrim = true)
    }

    private val Screen.prefs get() = if (this == Screen.Home) this@Wallpaper.prefs.home else this@Wallpaper.prefs.lock

    fun isOurs(screen: Screen) = manager.getWallpaperId(screen.flag) == screen.prefs.id

    private fun lockSharesHome() = manager.getWallpaperId(FLAG_LOCK) < 0

    private fun lockMirrorsHome() = lockSharesHome() || (isOurs(Screen.Lock) && prefs.lock.shown.startsWith(MIRROR))

    val lockScreen get() = if (lockMirrorsHome()) LockScreen.MatchesHome else LockScreen.Separate

    fun photo(screen: Screen, dark: Boolean) = File(context.filesDir, "${screen.file}_${if (dark) "dark" else "light"}")

    private fun draft(screen: Screen, dark: Boolean) = File(context.filesDir, "${photo(screen, dark).name}.draft")

    fun draftOrPhoto(screen: Screen, dark: Boolean) = draft(screen, dark).takeIf { it.exists() } ?: photo(screen, dark)

    fun saveDraft(screen: Screen, dark: Boolean, image: InputStream) = draft(screen, dark).outputStream().use { image.copyTo(it) }

    fun hasDrafts() = Screen.entries.any { screen -> draft(screen, false).exists() || draft(screen, true).exists() }

    fun discardDrafts() {
        scope.launch { for (screen in Screen.entries) for (dark in listOf(false, true)) draft(screen, dark).delete() }
    }

    fun follow() {
        scope.launch {
            val mirror = lockMirrorsHome()
            val _ = runCatching { followHome(mirror) }
            if (!mirror) {
                val _ = runCatching { followLock() }
            }
        }
    }

    private var placing: Job? = null

    fun placeClock(time: RectF, date: RectF) {
        val placed = listOf(time, date).joinToString(";") { r -> listOf(r.left, r.top, r.right, r.bottom).joinToString(",") { "%.3f".format(Locale.ROOT, it) } }
        placing?.cancel()
        if (placed == prefs.clockPlace) return
        placing = scope.launch {
            delay(ClockSettle)
            prefs.clockPlace = placed
            follow()
        }
    }

    private fun clockPlace(): List<RectF> {
        val numbers = prefs.clockPlace.split(';', ',').mapNotNull { it.toFloatOrNull() }
        if (numbers.size != 8) return listOf(DefaultTimeArea, DefaultDateArea)
        return numbers.chunked(4).map { RectF(it[0], it[1], it[2], it[3]) }
    }

    private var darkMode = context.isDarkMode()

    fun onConfigurationChanged(config: Configuration) {
        if (config.isNightModeActive == darkMode) return
        darkMode = config.isNightModeActive
        follow()
    }

    private fun followHome(mirror: Boolean) {
        val now = current(Screen.Home) ?: return
        if (!isOurs(Screen.Home)) return
        val lockBehind = mirror && prefs.lock.shown != mirrorKey(now)
        if (now.key != prefs.home.shown || lockBehind) showHome(now, mirror)
    }

    private fun followLock() {
        val now = current(Screen.Lock) ?: return
        if (now.key == prefs.lock.shown || !isOurs(Screen.Lock)) return
        showLock(now)
    }

    fun set(lockScreen: LockScreen, home: WallpaperChoice, lock: WallpaperChoice) {
        scope.launch {
            install(lockScreen, home, lock).onFailure {
                withContext(Dispatchers.Main) { context.toast(R.string.wallpaper_failed) }
            }
        }
    }

    private fun install(lockScreen: LockScreen, home: WallpaperChoice, lock: WallpaperChoice) =
        runCatching {
            val homeChanged = keep(Screen.Home, home)
            keep(Screen.Lock, lock)
            val homeNow = current(Screen.Home)
            if (lockScreen == LockScreen.MatchesHome) {
                homeNow?.let { showHome(it, mirror = true) }
                return@runCatching
            }
            // Setting only the home wallpaper while the lock screen shares it moves the old image to
            // the lock screen. So the lock screen stays as it was.
            val homeStale = homeChanged || !isOurs(Screen.Home) || lockSharesHome()
            if (homeStale) homeNow?.let { showHome(it, mirror = false) }
            current(Screen.Lock)?.let { showLock(it) }
        }

    private fun keep(screen: Screen, choice: WallpaperChoice): Boolean {
        val stored = screen.prefs
        val picked = listOf(false, true).count { draft(screen, it).renameTo(photo(screen, it)) }
        val moved = choice.light != stored.lightFraming || choice.dark != stored.darkFraming
        val changed = picked > 0 || moved || choice.sameImage != stored.sameImage
        stored.lightFraming = choice.light
        stored.darkFraming = choice.dark
        if (picked > 0 || moved) stored.version++
        stored.sameImage = choice.sameImage
        return changed
    }

    private class Shown(val photoKey: String, val key: String, val photo: File, val framing: Framing, val dark: Boolean)

    private fun current(screen: Screen): Shown? {
        val dark = context.isDarkMode()
        val stored = screen.prefs
        val wanted = dark && !stored.sameImage
        val slot = if (photo(screen, wanted).exists()) wanted else !wanted
        val photo = photo(screen, slot).takeIf { it.exists() } ?: return null
        val photoKey = "${photo.name}:${stored.version}"
        val key = if (screen == Screen.Home) "$photoKey:${prefs.clockPlace}" else photoKey
        return Shown(photoKey, key, photo, stored.framing(slot), dark)
    }

    private fun mirrorKey(home: Shown) = MIRROR + home.photoKey

    private fun showHome(now: Shown, mirror: Boolean) {
        val framed = render(now.photo, now.framing)
        try {
            if (mirror) {
                prefs.lock.id = framed.setAs(FLAG_LOCK)
                prefs.lock.shown = mirrorKey(now)
            }
            val tones = framed.makeLegible(bake = true)
            val id = framed.setAs(FLAG_SYSTEM)
            store(tones, now.key)
            prefs.home.id = id
            prefs.home.shown = now.key
        } finally {
            framed.recycle()
        }
    }

    private fun showLock(now: Shown) {
        val framed = render(now.photo, now.framing)
        try {
            prefs.lock.id = framed.setAs(FLAG_LOCK)
            prefs.lock.shown = now.key
        } finally {
            framed.recycle()
        }
    }

    // The system forgets the old wallpaper's colors as soon as a set starts. If anyone asks for
    // them before the new image is in, it reads them from the old image again. So hand it a
    // finished file. It's already screen sized, so the system has nothing to crop. Android 13
    // fails to apply a crop that's a fraction of a pixel narrower than the screen.
    private fun Bitmap.setAs(which: Int): Int {
        val image = save(Bitmap.CompressFormat.JPEG, PhotoQuality)
        val id = try {
            image.inputStream().use { manager.setStream(it, null, true, which) }
        } finally {
            image.delete()
        }
        check(id > 0)
        return id
    }

    private fun Bitmap.save(format: Bitmap.CompressFormat, quality: Int): File {
        val file = File(context.cacheDir, "wallpaper_set")
        file.outputStream().use { compress(format, quality, it) }
        return file
    }

    @SuppressLint("SoftwareBitmap")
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
            decoder.isMutableRequired = true
        }
    }

    private fun measure(now: Shown): WallpaperTones {
        val framed = render(now.photo, now.framing)
        try {
            return framed.makeLegible(bake = false)
        } finally {
            framed.recycle()
        }
    }

    private fun Bitmap.makeLegible(bake: Boolean): WallpaperTones {
        val text = tones(context, prefs.seedColor)
        val dark = text.neutral10.luminance()
        val light = text.neutral90.luminance()
        val pxPerDp = context.resources.displayMetrics.run { density * width / min(widthPixels, heightPixels) } / SystemZoom
        val (time, date) = clockPlace().map { onBitmap(it) }
        val reach = (Legibility.ReachDp * pxPerDp).roundToInt()
        val area = Rect(min(time.left, date.left) - reach, min(time.top, date.top) - reach, max(time.right, date.right) + reach, max(time.bottom, date.bottom) + reach)
        check(area.intersect(0, 0, width, height))
        val pixels = IntArray(area.width() * area.height())
        getPixels(pixels, 0, area.width(), area.left, area.top, area.width(), area.height())
        fun Rect.inArea(contrast: Float) = TextBox(
            (left - area.left).coerceIn(0, area.width()),
            (top - area.top).coerceIn(0, area.height()),
            (right - area.left).coerceIn(0, area.width()),
            (bottom - area.top).coerceIn(0, area.height()),
            contrast,
        )
        val boxes = listOf(time.inArea(TimeContrast), date.inArea(DateContrast))
        val legibility = Legibility(pixels, area.width(), area.height(), boxes, pxPerDp)
        val clock = legibility.bestTone(dark, light)
        if (bake) {
            legibility.clear(clock, if (clock == Tone.Dark) dark else light)
            setPixels(pixels, 0, area.width(), area.left, area.top, area.width(), area.height())
        }
        return WallpaperTones(
            clock = clock,
            statusBar = luminanceBehind(StatusBarArea).bestTone(text),
            navigationBar = luminanceBehind(NavigationBarArea).bestTone(text),
            clockScrim = false,
        )
    }

    private fun Bitmap.onBitmap(onScreen: RectF): Rect {
        fun zoomed(f: Float) = 0.5f + (f - 0.5f) / SystemZoom
        return Rect(
            (width * zoomed(onScreen.left)).toInt(),
            (height * zoomed(onScreen.top)).toInt(),
            ceil(width * zoomed(onScreen.right)).toInt(),
            ceil(height * zoomed(onScreen.bottom)).toInt(),
        )
    }

    private fun Bitmap.luminanceBehind(onScreen: RectF): FloatArray {
        val area = onBitmap(onScreen)
        val left = area.left
        val top = area.top
        val areaWidth = area.width()
        val areaHeight = area.height()
        val pixels = IntArray(areaWidth * areaHeight)
        getPixels(pixels, 0, areaWidth, left, top, areaWidth, areaHeight)
        val step = max(1, areaWidth / AreaSamples)
        val samples = ArrayList<Float>()
        for (y in 0 until areaHeight step step) for (x in 0 until areaWidth step step) samples += Color.luminance(pixels[y * areaWidth + x])
        return samples.toFloatArray().apply { sort() }
    }

    private fun FloatArray.bestTone(text: Tones) =
        if (contrastWith(Tone.Dark, text) > contrastWith(Tone.Light, text)) Tone.Dark else Tone.Light

    private fun FloatArray.contrastWith(tone: Tone, text: Tones): Float {
        val skipped = (size * ToneOutliers).toInt()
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

    private companion object {
        const val MIRROR = "home:"
        val DefaultTimeArea = RectF(0.05f, 0.095f, 0.5f, 0.15f)
        val DefaultDateArea = RectF(0.055f, 0.17f, 0.6f, 0.195f)
        val StatusBarArea = RectF(0f, 0f, 1f, 0.045f)
        val NavigationBarArea = RectF(0.1f, 0.945f, 0.9f, 1f)
        const val AreaSamples = 96
        const val ToneOutliers = 0.1f
        const val TimeContrast = 3f
        const val DateContrast = 4.5f
        const val PhotoQuality = 95
        val ClockSettle = 1.seconds
    }
}

// The system draws a still wallpaper zoomed in on home, 110% by Android's default.
// It zooms out only while the shade is open.
const val SystemZoom = 1.1f

enum class Screen(val file: String, val flag: Int) { Home("wallpaper", FLAG_SYSTEM), Lock("lock", FLAG_LOCK) }

enum class LockScreen { MatchesHome, Separate }

data class WallpaperChoice(val sameImage: Boolean, val light: Framing, val dark: Framing)

enum class Tone { Dark, Light }

data class WallpaperTones(val clock: Tone, val statusBar: Tone, val navigationBar: Tone, val clockScrim: Boolean)

fun Context.isDarkMode() = resources.configuration.isNightModeActive

@SuppressLint("SoftwareBitmap")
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
