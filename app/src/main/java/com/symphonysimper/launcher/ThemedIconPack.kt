package com.symphonysimper.launcher

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.content.res.XmlResourceParser
import android.graphics.drawable.Drawable
import android.util.AtomicFile
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.IOException

class ThemedIconPack private constructor(
    val version: String,
    private val resources: Resources,
    private val glyphs: Map<String, Int>,
) {
    fun covers(packages: Set<String>) = glyphs.keys.containsAll(packages)

    fun glyph(pkg: String, density: Int): Drawable? = glyphs[pkg]?.takeIf { it != NO_GLYPH }?.let { id ->
        runCatching { resources.getDrawableForDensity(id, density, null)?.mutate() }.getOrNull()
    }

    companion object {
        private const val ACTION = "app.lawnchair.icons.THEMED_ICON"
        private val LAWNICONS = listOf("app.lawnchair.lawnicons.play", "app.lawnchair.lawnicons")
        const val CACHE = "themed_icon_pack"
        private const val NO_GLYPH = 0

        fun find(context: Context): String? {
            val answering = context.packageManager.queryIntentActivities(Intent(ACTION), 0).map { it.activityInfo.packageName }
            return LAWNICONS.firstOrNull { it in answering }
        }

        fun version(context: Context, pack: String): String =
            "$pack ${runCatching { context.packageManager.getPackageInfo(pack, 0).lastUpdateTime }.getOrDefault(0L)}"

        fun load(context: Context, pack: String, packages: Set<String>): ThemedIconPack? {
            val resources = runCatching { context.packageManager.getResourcesForApplication(pack) }.getOrNull() ?: return null
            val version = version(context, pack)
            val cache = cacheFile(context)
            val cached = read(cache, version)
            if (cached != null && cached.keys.containsAll(packages)) return ThemedIconPack(version, resources, cached)
            val glyphs = parse(resources, pack, packages)
            write(cache, version, glyphs)
            return ThemedIconPack(version, resources, glyphs)
        }

        fun forget(context: Context) = cacheFile(context).delete()

        private fun cacheFile(context: Context) = AtomicFile(File(context.noBackupFilesDir, CACHE))

        private fun parse(resources: Resources, pack: String, packages: Set<String>): Map<String, Int> {
            @SuppressLint("DiscouragedApi")
            val map = resources.getIdentifier("grayscale_icon_map", "xml", pack)
            val found = if (map == 0) null else runCatching { resources.getXml(map).use { read(it, packages) } }.getOrNull()
            return packages.associateWith { found?.get(it) ?: NO_GLYPH }
        }

        // Compiled XML keeps each tag's attributes in one sorted order, so positions repeat across tags.
        private fun read(parser: XmlResourceParser, packages: Set<String>): Map<String, Int> = buildMap {
            var count = -1
            var pkgAt = -1
            var drawableAt = -1
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType != XmlPullParser.START_TAG || parser.depth != 2 || parser.name != "icon") continue
                if (parser.attributeCount != count) {
                    count = parser.attributeCount
                    pkgAt = -1
                    drawableAt = -1
                    for (i in 0 until count) when (parser.getAttributeName(i)) {
                        "package" -> pkgAt = i
                        "drawable" -> drawableAt = i
                    }
                }
                if (pkgAt < 0 || drawableAt < 0) continue
                val pkg = parser.getAttributeValue(pkgAt)
                if (pkg in packages) put(pkg, parser.getAttributeResourceValue(drawableAt, NO_GLYPH))
            }
        }

        private fun read(cache: AtomicFile, version: String): Map<String, Int>? = runCatching {
            cache.openRead().bufferedReader().useLines { lines ->
                val rows = lines.iterator()
                if (!rows.hasNext() || rows.next() != version) return@runCatching null
                buildMap<String, Int> {
                    while (rows.hasNext()) {
                        val row = rows.next()
                        put(row.substringBefore(' '), row.substringAfter(' ').toInt())
                    }
                }
            }
        }.getOrNull()

        private fun write(cache: AtomicFile, version: String, glyphs: Map<String, Int>) {
            val text = buildString {
                append(version).append('\n')
                glyphs.forEach { (pkg, id) -> append(pkg).append(' ').append(id).append('\n') }
            }
            val out = try {
                cache.startWrite()
            } catch (_: IOException) {
                return
            }
            try {
                out.write(text.toByteArray())
                cache.finishWrite(out)
            } catch (_: IOException) {
                cache.failWrite(out)
            }
        }
    }
}
