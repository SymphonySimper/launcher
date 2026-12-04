package com.symphonysimper.launcher

import android.annotation.SuppressLint
import android.app.WallpaperColors
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.util.Size
import com.symphonysimper.launcher.ui.theme.distinctSeeds
import java.io.File
import java.io.OutputStream
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ThemeStore(private val context: Context) {
    private val root = File(context.filesDir, "theme")

    fun picture(stamp: Int) = File(root, "$stamp")

    fun picture(theme: Theme, place: Place) = theme.picture(place)?.let(::picture)

    suspend fun storePicture(stamp: Int, source: ImageDecoder.Source) = withContext(Dispatchers.IO) {
        root.mkdirs()
        encode(source, picture(stamp))
    }

    @SuppressLint("SoftwareBitmap")
    private fun encode(source: ImageDecoder.Source, to: File) {
        val limit = context.screenSize().width * PictureScale
        val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val shorter = min(info.size.width, info.size.height)
            if (shorter > limit) {
                val scale = limit / shorter.toFloat()
                decoder.setTargetSize((info.size.width * scale).roundToInt(), (info.size.height * scale).roundToInt())
            }
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        try {
            to.writeAtomically { bitmap.compress(Bitmap.CompressFormat.JPEG, PictureQuality, it) }
        } finally {
            bitmap.recycle()
        }
    }

    suspend fun colors(theme: Theme, mode: Mode): List<Int> = withContext(Dispatchers.IO) {
        val file = picture(theme, Place.of(Screen.Home, mode)) ?: return@withContext emptyList()
        runCatching { colorsOf(file) }.getOrDefault(emptyList())
    }

    @SuppressLint("SoftwareBitmap")
    private fun colorsOf(file: File): List<Int> {
        val small = ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
            val scale = ColorSample / max(info.size.width, info.size.height).toFloat()
            if (scale < 1f) decoder.setTargetSize(ceil(info.size.width * scale).toInt(), ceil(info.size.height * scale).toInt())
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        try {
            val colors = WallpaperColors.fromBitmap(small)
            return distinctSeeds(listOfNotNull(colors.primaryColor, colors.secondaryColor, colors.tertiaryColor).map { it.toArgb() })
        } finally {
            small.recycle()
        }
    }

    suspend fun prune(theme: Theme) = withContext(Dispatchers.IO) {
        val keep = theme.pictures.values.map(Int::toString).toSet()
        root.listFiles { f -> f.name !in keep }?.forEach(File::delete)
    }

    fun migrate(prefs: Prefs) {
        val sp = prefs.sp
        val files = context.filesDir
        fun old(name: String) = File(files, name).takeIf { it.exists() }
        fun framing(slot: String) = Framing(sp.getFloat("${slot}_pan", CENTERED), sp.getFloat("${slot}_pan_y", CENTERED), sp.getFloat("${slot}_zoom", MIN_ZOOM))
        fun shown(file: String, framingKey: String, sameKey: String): Map<Mode, Pair<File, Framing>> {
            val light = old("${file}_light")?.to(framing("${framingKey}light"))
            val dark = old("${file}_dark")?.to(framing("${framingKey}dark"))
            val same = sp.getBoolean(sameKey, false)
            return listOfNotNull(
                (light ?: dark)?.let { Mode.Light to it },
                (if (same) light ?: dark else dark ?: light)?.let { Mode.Dark to it },
            ).toMap()
        }
        val home = shown("wallpaper", "", "same_image")
        val lockMirrored = sp.getString("lock_wallpaper_shown", "").orEmpty().startsWith("home:")
        val lock = if (lockMirrored) emptyMap() else shown("lock", "lock_", "lock_same_image")
        root.mkdirs()
        val moved = HashMap<File, Int>()
        var theme = Theme()
        fun place(place: Place, shown: Pair<File, Framing>?) {
            val (file, framing) = shown ?: return
            val stamp = moved[file]
            if (stamp == null) {
                val next = theme.nextStamp()
                if (!file.renameTo(picture(next))) return
                moved[file] = next
                theme = theme.withPicture(place, next)
            }
            if (framing != theme.framing(place)) theme = theme.withFraming(place, framing)
        }
        place(Place.HomeLight, home[Mode.Light])
        if (theme.hasPicture) {
            place(Place.HomeDark, home[Mode.Dark])
            place(Place.LockLight, lock[Mode.Light])
            place(Place.LockDark, lock[Mode.Dark])
        }
        val look = Look(
            seed = if (sp.contains("seed_color")) sp.getInt("seed_color", 0) else null,
            themedDock = sp.getBoolean("themed_dock", true),
            themedDrawer = sp.getBoolean("themed_drawer", false),
        )
        theme = theme.copy(looks = Mode.entries.associateWith { look })
        theme = theme.copy(colors = Mode.entries.associateWith { mode -> picture(theme, Place.of(Screen.Home, mode))?.let { runCatching { colorsOf(it) }.getOrNull() }.orEmpty() })
        prefs.theme = theme
        files.listFiles { f -> f.name.startsWith("wallpaper_") || f.name.startsWith("lock_") }?.forEach(File::delete)
        prefs.forgetOldWallpaperKeys()
    }

    private companion object {
        const val PictureScale = 2
        const val PictureQuality = 92
        const val ColorSample = 112
    }
}

private fun File.writeAtomically(write: (OutputStream) -> Unit) {
    val temp = File(parentFile, "$name.tmp")
    temp.outputStream().use(write)
    check(temp.renameTo(this))
}

fun Context.screenSize(): Size {
    val mode = getSystemService(android.hardware.display.DisplayManager::class.java).getDisplay(android.view.Display.DEFAULT_DISPLAY).mode
    return Size(min(mode.physicalWidth, mode.physicalHeight), max(mode.physicalWidth, mode.physicalHeight))
}
