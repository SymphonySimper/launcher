package com.symphonysimper.launcher

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RectF
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

enum class Tone { Dark, Light }

data class Look(val tone: Tone, val shielded: Boolean = false)

data class WallpaperTones(val clock: Look, val statusBar: Tone, val navigationBar: Tone)

enum class SystemBar(val area: RectF) {
    Status(RectF(0f, 0f, 1f, 0.045f)),
    Navigation(RectF(0.1f, 0.945f, 0.9f, 1f)),
}

class ClockArea(val time: RectF, val date: RectF)

enum class Ink(private val dark: (Float) -> Float, private val light: (Float) -> Float, private val shield: Float?) {
    Text({ contrast(TextDark, it) }, { contrast(TextLight, it) }, ShadowShade),

    // SystemUI draws light bar icons white. Dark ones are 60% black over what's behind them.
    BarIcon({ contrast(it, shaded(it, DarkIconInk)) }, { contrast(1f, it) }, shield = null),
    ;

    fun contrastOver(tone: Tone, behind: Float) = if (tone == Tone.Dark) dark(behind) else light(behind)

    val shielded get() = shield != null

    fun shieldedContrastOver(behind: Float) = light(shaded(behind, checkNotNull(shield)))
}

class Backdrop(private val luminance: FloatArray, private val target: Float) {
    val size get() = luminance.size
    fun cleared(contrastOver: (Float) -> Float) = luminance.count { contrastOver(it) >= target }
}

fun look(ink: Ink, vararg backdrops: Backdrop): Look {
    val samples = backdrops.sumOf { it.size }.toFloat()
    fun cleared(contrastOver: (Float) -> Float) = backdrops.sumOf { it.cleared(contrastOver) } / samples
    val dark = cleared { ink.contrastOver(Tone.Dark, it) }
    val light = cleared { ink.contrastOver(Tone.Light, it) }
    if (max(dark, light) >= Enough || !ink.shielded) return Look(if (dark > light) Tone.Dark else Tone.Light)
    return if (dark >= cleared(ink::shieldedContrastOver)) Look(Tone.Dark) else Look(Tone.Light, shielded = true)
}

fun Bitmap.wallpaperTones(clock: ClockArea?, zoom: Float): WallpaperTones {
    fun behind(area: RectF, target: Float) = Backdrop(luminanceBehind(area, zoom), target)
    val statusBar = look(Ink.BarIcon, behind(SystemBar.Status.area, IconContrast)).tone
    return WallpaperTones(
        clock = clock?.let { look(Ink.Text, behind(it.time, TimeContrast), behind(it.date, DateContrast)) } ?: Look(statusBar),
        statusBar = statusBar,
        navigationBar = look(Ink.BarIcon, behind(SystemBar.Navigation.area, IconContrast)).tone,
    )
}

private fun Bitmap.luminanceBehind(onScreen: RectF, zoom: Float): FloatArray {
    val area = onBitmap(onScreen, zoom)
    check(area.intersect(0, 0, width, height))
    val pixels = IntArray(area.width() * area.height())
    getPixels(pixels, 0, area.width(), area.left, area.top, area.width(), area.height())
    val step = max(1, area.width() / AreaSamples)
    val samples = ArrayList<Float>()
    for (y in 0 until area.height() step step) for (x in 0 until area.width() step step) samples += Color.luminance(pixels[y * area.width() + x])
    return samples.toFloatArray()
}

fun contrast(a: Float, b: Float) = (max(a, b) + 0.05f) / (min(a, b) + 0.05f)

fun shaded(luminance: Float, by: Float) = srgbToLinear(linearToSrgb(luminance) * (1 - by))

private fun srgbToLinear(c: Float) = if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)

private fun linearToSrgb(l: Float): Float {
    val c = l.coerceIn(0f, 1f)
    return if (c <= 0.0031308f) c * 12.92f else 1.055f * c.pow(1 / 2.4f) - 0.055f
}

// Material's neutral tone 10 and 90 are CIELAB lightness 10 and 90 whatever the seed.
private const val TextDark = 0.0113f
private const val TextLight = 0.763f
private const val Enough = 0.9f
private const val AreaSamples = 96
private const val TimeContrast = 3f
private const val DateContrast = 4.5f
private const val IconContrast = 3f
private const val DarkIconInk = 0.6f
private const val ShadowShade = 0.25f
