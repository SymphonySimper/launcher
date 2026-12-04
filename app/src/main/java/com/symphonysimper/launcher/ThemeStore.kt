package com.symphonysimper.launcher

import android.annotation.SuppressLint
import android.app.WallpaperColors
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import androidx.core.graphics.createBitmap
import android.graphics.Rect
import android.util.AtomicFile
import android.util.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.symphonysimper.launcher.ui.theme.distinctSeeds
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class ThemeStore(private val context: Context) {
    private val root = File(context.filesDir, "themes")
    private val index = AtomicFile(File(root, "index.json"))
    private val mutex = Mutex()
    private val thumbWorkers = Dispatchers.IO.limitedParallelism(ThumbWorkers)

    suspend fun load(): List<Theme> = mutex.withLock { withContext(Dispatchers.IO) { read() } }

    suspend fun save(themes: List<Theme>) = mutex.withLock { withContext(Dispatchers.IO) { write(themes) } }

    private fun read(): List<Theme> {
        if (!index.baseFile.exists()) return emptyList()
        val list = JSONObject(index.readFully().decodeToString()).getJSONArray("themes")
        return List(list.length()) { i -> runCatching { Theme.fromJson(list.getJSONObject(i)) }.getOrNull() }.filterNotNull()
    }

    private fun write(themes: List<Theme>) {
        root.mkdirs()
        val json = JSONObject().put("version", 1).put("themes", JSONArray(themes.map(Theme::toJson)))
        val out = index.startWrite()
        try {
            out.write(json.toString().toByteArray())
            index.finishWrite(out)
        } catch (e: Exception) {
            index.failWrite(out)
            throw e
        }
    }

    fun newId(): String = UUID.randomUUID().toString().replace("-", "").take(IdLength)

    private fun dir(id: String) = File(root, id)

    fun picture(id: String, stamp: Int) = File(dir(id), "$stamp")

    fun picture(theme: Theme, place: Place) = picture(theme.id, theme.picture(place))

    suspend fun storePicture(id: String, stamp: Int, source: ImageDecoder.Source) = withContext(Dispatchers.IO) {
        dir(id).mkdirs()
        encode(source, picture(id, stamp))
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

    private suspend fun adopt(file: File, to: File, encoding: Mutex) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Not an image" }
        val small = min(bounds.outWidth, bounds.outHeight) <= context.screenSize().width * PictureScale
        if (bounds.outMimeType == "image/jpeg" && small && file.renameTo(to)) return
        encoding.withLock { encode(ImageDecoder.createSource(file), to) }
    }

    private suspend fun adoptAll(text: String, pictures: Map<Place, File>, encoding: Mutex): Theme? {
        val id = newId()
        return runCatching {
            dir(id).mkdirs()
            val stamps = pictures.entries.mapIndexed { i, (place, file) ->
                adopt(file, picture(id, i + 1), encoding)
                place.key to i + 1
            }.toMap()
            val parsed = Theme.fromJson(JSONObject(text).put("pictures", JSONObject(stamps)).put("serial", stamps.size), id)
            if (Mode.entries.all { !parsed.colors[it].isNullOrEmpty() }) parsed else withColors(parsed)
        }.onFailure { dir(id).deleteRecursively() }.getOrNull()
    }

    suspend fun colors(theme: Theme, mode: Mode): List<Int> = withContext(Dispatchers.IO) {
        runCatching { colorsOf(picture(theme, Place.of(Screen.Home, mode))) }.getOrDefault(emptyList())
    }

    suspend fun withColors(theme: Theme): Theme {
        val light = colors(theme, Mode.Light)
        val sameHome = theme.picture(Place.HomeDark) == theme.picture(Place.HomeLight)
        return theme.copy(colors = mapOf(Mode.Light to light, Mode.Dark to if (sameHome) light else colors(theme, Mode.Dark)))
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

    private fun thumbFile(theme: Theme): File {
        val tiles = theme.tiles.joinToString(";") { "${it.key}${theme.pictures[it]}${theme.framing(it)}" }
        return File(dir(theme.id), "thumb_%08x".format(tiles.hashCode()))
    }

    suspend fun thumbnail(theme: Theme, sizePx: Int): ImageBitmap? = withContext(thumbWorkers) {
        runCatching {
            val file = thumbFile(theme)
            if (!file.exists()) renderThumb(theme, file)
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, _, _ -> decoder.setTargetSize(sizePx, sizePx) }.asImageBitmap()
        }.getOrNull()
    }

    @SuppressLint("SoftwareBitmap")
    private fun renderThumb(theme: Theme, to: File) {
        val size = (ThumbDp * context.resources.displayMetrics.density).roundToInt()
        val tiles = theme.tiles
        val out = createBitmap(size, size)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        try {
            val canvas = Canvas(out)
            tiles.zip(collage(tiles.size, size)).forEach { (place, rect) ->
                val tile = decodeTile(picture(theme, place), rect.width(), rect.height(), theme.framing(place))
                canvas.drawBitmap(tile, null, rect, paint)
                tile.recycle()
            }
            to.writeAtomically { out.compress(Bitmap.CompressFormat.JPEG, ThumbQuality, it) }
        } finally {
            out.recycle()
        }
        dir(theme.id).listFiles { f -> f.name.startsWith("thumb_") && f != to }?.forEach(File::delete)
    }

    @SuppressLint("SoftwareBitmap")
    private fun decodeTile(file: File, w: Int, h: Int, framing: Framing): Bitmap =
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
            val scale = max(w / info.size.width.toFloat(), h / info.size.height.toFloat())
            val width = ceil(info.size.width * scale).toInt().coerceAtLeast(w)
            val height = ceil(info.size.height * scale).toInt().coerceAtLeast(h)
            val left = ((width - w) * framing.x).roundToInt()
            val top = ((height - h) * framing.y).roundToInt()
            decoder.setTargetSize(width, height)
            decoder.crop = Rect(left, top, left + w, top + h)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }

    suspend fun prune(theme: Theme) = withContext(Dispatchers.IO) {
        val keep = theme.pictures.values.map(Int::toString).toSet()
        dir(theme.id).listFiles { f -> !f.name.startsWith("thumb_") && f.name !in keep }?.forEach(File::delete)
    }

    suspend fun pruneThemes(themes: List<Theme>) = withContext(Dispatchers.IO) {
        val ids = themes.mapTo(HashSet()) { it.id }
        root.listFiles { f -> f.isDirectory && f.name !in ids && f.name != NEW }?.forEach(File::deleteRecursively)
    }

    suspend fun delete(theme: Theme) = withContext(Dispatchers.IO) { dir(theme.id).deleteRecursively() }

    suspend fun duplicate(theme: Theme, name: String): Theme = withContext(Dispatchers.IO) {
        val id = newId()
        dir(theme.id).copyRecursively(dir(id))
        theme.copy(id = id, name = name)
    }

    suspend fun startNew(): String = withContext(Dispatchers.IO) {
        dir(NEW).deleteRecursively()
        dir(NEW).mkdirs()
        NEW
    }

    suspend fun discardNew() = withContext(Dispatchers.IO) { dir(NEW).deleteRecursively() }

    suspend fun keepNew(theme: Theme): Theme = withContext(Dispatchers.IO) {
        val id = newId()
        check(dir(NEW).renameTo(dir(id)))
        theme.copy(id = id)
    }

    suspend fun export(themes: List<Theme>, out: OutputStream) = withContext(Dispatchers.IO) {
        ZipOutputStream(out.buffered()).use { zip ->
            zip.setLevel(Deflater.NO_COMPRESSION)
            themes.forEachIndexed { i, theme ->
                val folder = "${i + 1}"
                zip.putNextEntry(ZipEntry("$folder/$ThemeJson"))
                zip.write(theme.toJson().apply { remove("id") }.toString(2).toByteArray())
                zip.closeEntry()
                theme.pictures.forEach { (place, stamp) ->
                    zip.putNextEntry(ZipEntry("$folder/${place.key}.jpg"))
                    picture(theme.id, stamp).inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }
    }

    suspend fun import(input: InputStream, taken: Collection<String>): List<Theme> = withContext(Dispatchers.IO) {
        val staging = File(context.cacheDir, "import").apply {
            deleteRecursively()
            mkdirs()
        }
        try {
            val texts = sortedMapOf<String, String>(compareBy({ it.toIntOrNull() ?: Int.MAX_VALUE }, { it }))
            val files = HashMap<String, MutableMap<Place, File>>()
            ZipInputStream(input.buffered()).use { zip ->
                var entries = 0
                while (true) {
                    val entry = zip.nextEntry ?: break
                    require(++entries <= MaxEntries) { "Too many files" }
                    val parts = entry.name.split('/')
                    if (entry.isDirectory || parts.size != 2 || parts[0].isEmpty() || parts[0].length > MaxFolder) continue
                    val (folder, name) = parts
                    if (name == ThemeJson) {
                        texts[folder] = zip.readCapped(MaxJsonBytes).decodeToString()
                        continue
                    }
                    val place = Place.entries.firstOrNull { "${it.key}.jpg" == name } ?: continue
                    val file = File(staging, "$entries")
                    file.outputStream().use { zip.copyCapped(it, MaxPictureBytes) }
                    files.getOrPut(folder) { mutableMapOf() }[place] = file
                }
            }
            val encoding = Mutex()
            val workers = Dispatchers.IO.limitedParallelism(Runtime.getRuntime().availableProcessors())
            val adopted = coroutineScope {
                texts.mapNotNull { (folder, text) ->
                    val pictures = files[folder] ?: return@mapNotNull null
                    async(workers) { adoptAll(text, pictures, encoding) }
                }.awaitAll()
            }
            val names = taken.toMutableList()
            adopted.filterNotNull().map { theme -> theme.copy(name = uniqueName(theme.name, names)).also { names += it.name } }
        } finally {
            staging.deleteRecursively()
        }
    }

    fun migrate(prefs: Prefs, homeIsOurs: () -> Boolean) {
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
        val homeLight = home[Mode.Light]
        if (homeLight != null) {
            val id = newId()
            dir(id).mkdirs()
            val moved = HashMap<File, Int>()
            var theme = Theme(id, context.getString(R.string.theme_number, 1), 0, emptyMap(), emptyMap(), emptyMap(), emptyMap())
            fun place(place: Place, shown: Pair<File, Framing>?) {
                val (file, framing) = shown ?: return
                val stamp = moved[file]
                if (stamp == null) {
                    val next = theme.nextStamp()
                    if (!file.renameTo(picture(id, next))) return
                    moved[file] = next
                    theme = theme.withPicture(place, next)
                }
                if (framing != theme.framing(place)) theme = theme.withFraming(place, framing)
            }
            place(Place.HomeLight, homeLight)
            place(Place.HomeDark, home[Mode.Dark])
            place(Place.LockLight, lock[Mode.Light])
            place(Place.LockDark, lock[Mode.Dark])
            val look = Look(
                seed = if (sp.contains("seed_color")) sp.getInt("seed_color", 0) else null,
                themedDock = sp.getBoolean("themed_dock", true),
                themedDrawer = sp.getBoolean("themed_drawer", false),
            )
            theme = theme.copy(looks = Mode.entries.associateWith { look })
            theme = theme.copy(colors = Mode.entries.associateWith { runCatching { colorsOf(picture(theme, Place.of(Screen.Home, it))) }.getOrDefault(emptyList()) })
            write(listOf(theme))
            if (homeIsOurs()) prefs.activeTheme = theme
        }
        files.listFiles { f -> f.name.startsWith("wallpaper_") || f.name.startsWith("lock_") }?.forEach(File::delete)
        prefs.forgetOldWallpaperKeys()
    }

    private companion object {
        const val NEW = "new"
        const val IdLength = 12
        const val PictureScale = 2
        const val PictureQuality = 92
        const val ThumbQuality = 90
        const val ThumbDp = 56
        const val ColorSample = 112
        const val ThumbWorkers = 2
        const val ThemeJson = "theme.json"
        const val MaxEntries = 10_000
        const val MaxFolder = 64
        const val MaxJsonBytes = 64 * 1024
        const val MaxPictureBytes = 64L * 1024 * 1024
    }
}

fun collage(count: Int, size: Int): List<Rect> {
    val half = size / 2
    return when (count) {
        1 -> listOf(Rect(0, 0, size, size))
        2 -> listOf(Rect(0, 0, half, size), Rect(half, 0, size, size))
        3 -> listOf(Rect(0, 0, half, size), Rect(half, 0, size, half), Rect(half, half, size, size))
        else -> listOf(Rect(0, 0, half, half), Rect(half, 0, size, half), Rect(0, half, half, size), Rect(half, half, size, size))
    }
}

private fun File.writeAtomically(write: (OutputStream) -> Unit) {
    val temp = File(parentFile, "$name.tmp")
    temp.outputStream().use(write)
    check(temp.renameTo(this))
}

private fun InputStream.readCapped(limit: Int): ByteArray {
    val bytes = readNBytes(limit + 1)
    require(bytes.size <= limit) { "File too big" }
    return bytes
}

private fun InputStream.copyCapped(out: OutputStream, limit: Long) {
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var total = 0L
    while (true) {
        val n = read(buffer)
        if (n < 0) return
        total += n
        require(total <= limit) { "File too big" }
        out.write(buffer, 0, n)
    }
}

fun Context.screenSize(): Size {
    val mode = getSystemService(android.hardware.display.DisplayManager::class.java).getDisplay(android.view.Display.DEFAULT_DISPLAY).mode
    return Size(min(mode.physicalWidth, mode.physicalHeight), max(mode.physicalWidth, mode.physicalHeight))
}
