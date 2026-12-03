package com.symphonysimper.launcher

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
        val measured = runCatching { measure(now.photo, now.framing) }.getOrDefault(unknownTones(now.dark))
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

    val lockScreen get() = if (lockSharesHome()) LockScreen.MatchesHome else LockScreen.Separate

    fun photo(screen: Screen, dark: Boolean) = File(context.filesDir, "${screen.file}_${if (dark) "dark" else "light"}")

    private fun draft(screen: Screen, dark: Boolean) = File(context.filesDir, "${photo(screen, dark).name}.draft")

    fun draftOrPhoto(screen: Screen, dark: Boolean) = draft(screen, dark).takeIf { it.exists() } ?: photo(screen, dark)

    fun saveDraft(screen: Screen, dark: Boolean, image: InputStream) = draft(screen, dark).outputStream().use { image.copyTo(it) }

    fun hasDrafts() = Screen.entries.any { screen -> draft(screen, false).exists() || draft(screen, true).exists() }

    fun discardDrafts() {
        scope.launch { for (screen in Screen.entries) for (dark in listOf(false, true)) draft(screen, dark).delete() }
    }

    fun follow() {
        scope.launch { for (screen in Screen.entries) runCatching { follow(screen) } }
    }

    private var darkMode = context.isDarkMode()

    fun onConfigurationChanged(config: Configuration) {
        if (config.isNightModeActive == darkMode) return
        darkMode = config.isNightModeActive
        follow()
    }

    private fun follow(screen: Screen) {
        val now = current(screen) ?: return
        if (now.key == screen.prefs.shown || !isOurs(screen)) return
        val which = if (screen == Screen.Home && lockSharesHome()) FLAG_SYSTEM or FLAG_LOCK else screen.flag
        show(screen, now, which)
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
                homeNow?.let { show(Screen.Home, it, FLAG_SYSTEM or FLAG_LOCK) }
                return@runCatching
            }
            // Setting only the home wallpaper while the lock screen shares it moves the old image to
            // the lock screen. So the lock screen stays as it was.
            val homeStale = homeChanged || !isOurs(Screen.Home) || lockSharesHome()
            if (homeStale) homeNow?.let { show(Screen.Home, it, FLAG_SYSTEM) }
            current(Screen.Lock)?.let { show(Screen.Lock, it, FLAG_LOCK) }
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

    private class Shown(val key: String, val photo: File, val framing: Framing, val dark: Boolean)

    private fun current(screen: Screen): Shown? {
        val dark = context.isDarkMode()
        val stored = screen.prefs
        val wanted = dark && !stored.sameImage
        val slot = if (photo(screen, wanted).exists()) wanted else !wanted
        val photo = photo(screen, slot).takeIf { it.exists() } ?: return null
        return Shown("${photo.name}:${stored.version}", photo, stored.framing(slot), dark)
    }

    private fun show(screen: Screen, now: Shown, which: Int) {
        val framed = render(now.photo, now.framing)
        val tones: WallpaperTones?
        val image = try {
            tones = if (screen == Screen.Home) framed.measureTones() else null
            framed.save(Bitmap.CompressFormat.JPEG, PhotoQuality)
        } finally {
            framed.recycle()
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
        tones?.let { store(it, now.key) }
        screen.prefs.id = id
        screen.prefs.shown = now.key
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

    private companion object {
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

enum class Screen(val file: String, val flag: Int) { Home("wallpaper", FLAG_SYSTEM), Lock("lock", FLAG_LOCK) }

enum class LockScreen { MatchesHome, Separate }

data class WallpaperChoice(val sameImage: Boolean, val light: Framing, val dark: Framing)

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
