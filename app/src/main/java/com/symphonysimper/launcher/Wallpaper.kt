package com.symphonysimper.launcher

import android.annotation.SuppressLint
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.app.WallpaperManager.FLAG_LOCK
import android.app.WallpaperManager.FLAG_SYSTEM
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Rect
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.luminance
import com.symphonysimper.launcher.ui.theme.Tones
import com.symphonysimper.launcher.ui.theme.tones
import java.io.File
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

class Wallpaper(private val context: Context, private val prefs: Prefs, private val store: ThemeStore) {
    private val manager = context.getSystemService(WallpaperManager::class.java)
    private val worker = Dispatchers.Default.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + worker)

    init {
        forgetPebbles()
    }

    private fun forgetPebbles() {
        if (!prefs.home.shown.startsWith("pebbles:")) return
        prefs.home.id = 0
        prefs.home.shown = ""
    }

    var tones by mutableStateOf(if (prefs.tonesFor == prefs.home.shown) storedTones() else unknownTones(context.isDarkMode()))
        private set

    var ours by mutableStateOf(prefs.home.id != 0 && prefs.home.shown.isNotEmpty())
        private set

    private var dark by mutableStateOf(context.isDarkMode())

    val look get() = look(dark)

    fun look(dark: Boolean) = prefs.theme.look(Mode.of(dark))

    fun seed(dark: Boolean): Int? {
        val mode = Mode.of(dark)
        return if (ours) prefs.theme.seed(mode) else prefs.theme.look(mode).seed
    }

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
            val mine = isOurs(Screen.Home)
            val read = if (mine) ourTones() else (changed ?: manager.getWallpaperColors(FLAG_SYSTEM)).tones()
            withContext(Dispatchers.Main) {
                ours = mine
                tones = read
            }
        }
    }

    fun refreshOurs() {
        scope.launch {
            val mine = isOurs(Screen.Home)
            withContext(Dispatchers.Main) { ours = mine }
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

    fun follow() {
        scope.launch {
            val _ = runCatching { show(force = false) }
        }
    }

    fun choose() {
        ours = true
        scope.launch { showChosen() }
    }

    fun claim(screen: Screen) {
        scope.launch {
            if (isOurs(screen)) return@launch
            withContext(Dispatchers.Main) { ours = true }
            showChosen()
        }
    }

    private suspend fun showChosen() {
        runCatching { show(force = true) }.onFailure {
            val mine = isOurs(Screen.Home)
            withContext(Dispatchers.Main) {
                ours = mine
                context.toast(R.string.wallpaper_failed)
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

    fun onConfigurationChanged(config: Configuration) {
        if (config.isNightModeActive == dark) return
        dark = config.isNightModeActive
        follow()
    }

    private fun show(force: Boolean) {
        val home = current(Screen.Home) ?: return
        val lock = current(Screen.Lock) ?: return
        val homeOurs = isOurs(Screen.Home)
        val homeDue = force || (homeOurs && home.key != prefs.home.shown)
        // Setting only the home wallpaper while the lock screen shares it moves the old image to the lock screen.
        val lockOurs = isOurs(Screen.Lock) || (homeOurs && lockSharesHome())
        val lockDue = force || (lockOurs && (lock.key != prefs.lock.shown || (homeDue && lockSharesHome())))
        if (homeDue && lockDue && home.picture == lock.picture) {
            showBoth(home, lock)
            return
        }
        if (lockDue) showLock(lock)
        if (homeDue) showHome(home)
    }

    private class Shown(val picture: String, val key: String, val photo: File, val framing: Framing, val seed: Int?, val dark: Boolean)

    private fun current(screen: Screen): Shown? {
        val theme = prefs.theme
        val dark = context.isDarkMode()
        val mode = Mode.of(dark)
        val place = Place.of(screen, mode)
        val photo = store.picture(theme, place)?.takeIf { it.exists() } ?: return null
        val framing = theme.framing(place)
        val picture = "${photo.name}:${framing.x},${framing.y},${framing.zoom}"
        val seed = theme.seed(mode)
        val key = if (screen == Screen.Home) "$picture:$seed:${prefs.clockPlace}" else picture
        return Shown(picture, key, photo, framing, seed, dark)
    }

    private fun showBoth(home: Shown, lock: Shown) {
        val framed = render(home.photo, home.framing)
        try {
            prefs.lock.id = framed.setAs(FLAG_LOCK)
            prefs.lock.shown = lock.key
            bake(framed, home)
        } finally {
            framed.recycle()
        }
    }

    private fun showHome(now: Shown) {
        val framed = render(now.photo, now.framing)
        try {
            bake(framed, now)
        } finally {
            framed.recycle()
        }
    }

    private fun bake(framed: Bitmap, now: Shown) {
        val tones = framed.makeLegible(now.seed, bake = true)
        val id = framed.setAs(FLAG_SYSTEM)
        store(tones, now.key)
        prefs.home.id = id
        prefs.home.shown = now.key
        main.post { ours = true }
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
        val screen = context.screenSize()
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

    private fun measure(now: Shown) = measure(now.photo, now.framing, now.seed)

    private fun measure(photo: File, framing: Framing, seed: Int?): WallpaperTones {
        val framed = render(photo, framing)
        try {
            return framed.makeLegible(seed, bake = false)
        } finally {
            framed.recycle()
        }
    }

    suspend fun clockTone(photo: File, framing: Framing, seed: Int?): Tone? =
        withContext(Dispatchers.IO) { runCatching { measure(photo, framing, seed).clock }.getOrNull() }

    private fun Bitmap.makeLegible(seed: Int?, bake: Boolean): WallpaperTones {
        val text = tones(context, seed)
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

    private companion object {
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

enum class Screen(val flag: Int) { Home(FLAG_SYSTEM), Lock(FLAG_LOCK) }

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
