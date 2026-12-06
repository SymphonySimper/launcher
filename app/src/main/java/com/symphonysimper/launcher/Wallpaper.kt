package com.symphonysimper.launcher

import android.annotation.SuppressLint
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.app.WallpaperManager.FLAG_LOCK
import android.app.WallpaperManager.FLAG_SYSTEM
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Rect
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.luminance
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

class Wallpaper(private val context: Context, private val prefs: Prefs, private val store: ThemePictures) {
    private val manager = context.getSystemService(WallpaperManager::class.java)
    private val worker = Dispatchers.Default.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + worker)

    var tones by mutableStateOf(if (prefs.tonesFor == prefs.home.shown) storedTones() else unknownTones(context.isDarkMode()))
        private set

    var ours by mutableStateOf(prefs.home.id != 0 && prefs.home.shown.isNotEmpty())
        private set

    private var dark by mutableStateOf(context.isDarkMode())

    fun seed(dark: Boolean): Int? {
        val mode = Mode.of(dark)
        return if (ours) prefs.activeTheme.seed(mode) else prefs.activeTheme.chosenSeeds[mode]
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

    private fun ourTones(): WallpaperTones {
        if (prefs.tonesFor == prefs.home.shown) return storedTones()
        val now = current(Screen.Home) ?: return unknownTones(context.isDarkMode())
        if (now.key != prefs.home.shown) return unknownTones(now.dark)
        val measured = runCatching { measure(now.photo, now.framing, now.seed, Screen.Home) }.getOrDefault(unknownTones(now.dark))
        return measured.also { store(it, now.key) }
    }

    private fun storedTones() = WallpaperTones(
        tone(prefs.clockDarkText),
        BarLook(tone(prefs.statusBarDarkIcons), prefs.statusBarScrim),
        BarLook(tone(prefs.navigationBarDarkIcons), prefs.navigationBarScrim),
        prefs.clockScrim,
    )

    private fun tone(dark: Boolean) = if (dark) Tone.Dark else Tone.Light

    private fun store(tones: WallpaperTones, key: String) {
        prefs.clockDarkText = tones.clock == Tone.Dark
        prefs.statusBarDarkIcons = tones.statusBar.tone == Tone.Dark
        prefs.statusBarScrim = tones.statusBar.scrim
        prefs.navigationBarDarkIcons = tones.navigationBar.tone == Tone.Dark
        prefs.navigationBarScrim = tones.navigationBar.scrim
        prefs.clockScrim = tones.clockScrim
        prefs.tonesFor = key
    }

    private fun unknownTones(dark: Boolean) = tone(!dark).let { BarLook(it).let { bar -> WallpaperTones(it, bar, bar, clockScrim = true) } }

    private fun WallpaperColors?.tones() = when {
        this == null -> unknownTones(context.isDarkMode())
        colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0 -> WallpaperTones(Tone.Dark, BarLook(Tone.Dark), BarLook(Tone.Dark), clockScrim = false)
        else -> WallpaperTones(Tone.Light, BarLook(Tone.Light), BarLook(Tone.Light), clockScrim = true)
    }

    private val Screen.prefs get() = if (this == Screen.Home) this@Wallpaper.prefs.home else this@Wallpaper.prefs.lock

    fun isOurs(screen: Screen) = manager.getWallpaperId(screen.flag) == screen.prefs.id

    private fun lockSharesHome() = manager.getWallpaperId(FLAG_LOCK) < 0

    private var chosen = false

    fun follow() {
        val force = chosen
        chosen = false
        scope.launch {
            if (force) {
                showChosen()
            } else {
                val _ = runCatching { show(force = false) }
            }
        }
    }

    fun choose() {
        ours = true
        chosen = true
    }

    suspend fun chooseNow() {
        ours = true
        withContext(worker) { showChosen() }
    }

    fun claim(screen: Screen) {
        scope.launch {
            if (isOurs(screen)) return@launch
            withContext(Dispatchers.Main) { choose() }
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
        val theme = prefs.activeTheme
        val dark = context.isDarkMode()
        val mode = Mode.of(dark)
        val slot = WallpaperSlot.of(screen, mode)
        val photo = store.picture(theme, slot)?.takeIf { it.exists() } ?: return null
        val framing = theme.framing(slot)
        val picture = "${photo.name}:${framing.x},${framing.y},${framing.zoom}"
        val seed = theme.seed(mode)
        val key = if (screen == Screen.Home) "$picture:$seed:${prefs.clockPlace}" else picture
        return Shown(picture, key, photo, framing, seed, dark)
    }

    private fun showBoth(home: Shown, lock: Shown) = rendered(home.photo, home.framing) {
        prefs.lock.id = it.setAs(FLAG_LOCK)
        prefs.lock.shown = lock.key
        bake(it, home)
    }

    private fun showHome(now: Shown) = rendered(now.photo, now.framing) { bake(it, now) }

    private fun bake(framed: Bitmap, now: Shown) {
        val tones = framed.makeLegible(now.seed, Screen.Home, bake = true)
        val id = framed.setAs(FLAG_SYSTEM)
        store(tones, now.key)
        prefs.home.id = id
        prefs.home.shown = now.key
        main.post { ours = true }
    }

    private fun showLock(now: Shown) = rendered(now.photo, now.framing) {
        prefs.lock.id = it.setAs(FLAG_LOCK)
        prefs.lock.shown = now.key
    }

    // The system forgets the old wallpaper's colors as soon as a set starts. If anyone asks for
    // them before the new image is in, it reads them from the old image again. So hand it a
    // finished file. It's already screen sized, so the system has nothing to crop. Android 13
    // fails to apply a crop that's a fraction of a pixel narrower than the screen.
    private fun Bitmap.setAs(which: Int): Int {
        val image = File(context.cacheDir, "wallpaper_set")
        image.outputStream().use { compress(Bitmap.CompressFormat.JPEG, PhotoQuality, it) }
        val id = try {
            image.inputStream().use { manager.setStream(it, null, true, which) }
        } finally {
            image.delete()
        }
        check(id > 0)
        return id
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

    private inline fun <T> rendered(photo: File, framing: Framing, use: (Bitmap) -> T): T {
        val framed = render(photo, framing)
        try {
            return use(framed)
        } finally {
            framed.recycle()
        }
    }

    private fun measure(photo: File, framing: Framing, seed: Int?, screen: Screen) =
        rendered(photo, framing) { it.makeLegible(seed, screen, bake = false) }

    suspend fun previewTones(photo: File, framing: Framing, seed: Int?, screen: Screen): WallpaperTones? =
        withContext(Dispatchers.IO) { runCatching { measure(photo, framing, seed, screen) }.getOrNull() }

    private fun Bitmap.makeLegible(seed: Int?, screen: Screen, bake: Boolean): WallpaperTones {
        val text = tones(context, seed)
        val dark = text.neutral10.luminance()
        val light = text.neutral90.luminance()
        val pxPerDp = context.resources.displayMetrics.run { density * width / min(widthPixels, heightPixels) } / screen.zoom
        val (time, date) = clockPlace().map { onBitmap(it, screen.zoom) }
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
            statusBar = barLook(SystemBar.Status, screen.zoom),
            navigationBar = barLook(SystemBar.Navigation, screen.zoom),
            clockScrim = false,
        )
    }

    private companion object {
        val DefaultTimeArea = RectF(0.05f, 0.095f, 0.5f, 0.15f)
        val DefaultDateArea = RectF(0.055f, 0.17f, 0.6f, 0.195f)
        const val TimeContrast = 3f
        const val DateContrast = 4.5f
        const val PhotoQuality = 95
        val ClockSettle = 1.seconds
    }
}

// The system draws a still wallpaper zoomed in on home, 110% by Android's default.
// It zooms out only while the shade is open.
const val SystemZoom = 1.1f

enum class Screen(val flag: Int, val zoom: Float) { Home(FLAG_SYSTEM, SystemZoom), Lock(FLAG_LOCK, 1f) }

fun Bitmap.onBitmap(onScreen: RectF, zoom: Float): Rect {
    fun zoomed(f: Float) = 0.5f + (f - 0.5f) / zoom
    return Rect(
        (width * zoomed(onScreen.left)).toInt(),
        (height * zoomed(onScreen.top)).toInt(),
        ceil(width * zoomed(onScreen.right)).toInt(),
        ceil(height * zoomed(onScreen.bottom)).toInt(),
    )
}

enum class Tone { Dark, Light }

data class WallpaperTones(val clock: Tone, val statusBar: BarLook, val navigationBar: BarLook, val clockScrim: Boolean)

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
