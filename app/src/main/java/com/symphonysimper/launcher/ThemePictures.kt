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

class ThemePictures(private val context: Context) {
    private val root = File(context.filesDir, "theme")

    fun picture(id: Int) = File(root, "$id")

    fun picture(theme: Theme, slot: WallpaperSlot) = theme.picture(slot)?.let(::picture)

    suspend fun storePicture(id: Int, source: ImageDecoder.Source) = withContext(Dispatchers.IO) {
        root.mkdirs()
        encode(source, picture(id))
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
        val file = picture(theme, WallpaperSlot.of(Screen.Home, mode)) ?: return@withContext emptyList()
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

    suspend fun keepOnly(themes: List<Theme>) = withContext(Dispatchers.IO) {
        val keep = themes.flatMap { it.pictures.values }.map(Int::toString).toSet()
        root.listFiles { f -> f.name !in keep }?.forEach(File::delete)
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
