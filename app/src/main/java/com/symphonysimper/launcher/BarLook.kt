package com.symphonysimper.launcher

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RectF
import kotlin.math.max

enum class SystemBar(val area: RectF) {
    Status(RectF(0f, 0f, 1f, 0.045f)),
    Navigation(RectF(0.1f, 0.945f, 0.9f, 1f)),
}

data class BarLook(val tone: Tone, val scrim: Boolean = false)

fun Bitmap.barLook(bar: SystemBar, zoom: Float) = luminanceBehind(bar.area, zoom).barLook()

private fun Bitmap.luminanceBehind(onScreen: RectF, zoom: Float): FloatArray {
    val area = onBitmap(onScreen, zoom)
    val pixels = IntArray(area.width() * area.height())
    getPixels(pixels, 0, area.width(), area.left, area.top, area.width(), area.height())
    val step = max(1, area.width() / AreaSamples)
    val samples = ArrayList<Float>()
    for (y in 0 until area.height() step step) for (x in 0 until area.width() step step) samples += Color.luminance(pixels[y * area.width() + x])
    return samples.toFloatArray().apply { sort() }
}

fun FloatArray.barLook(): BarLook {
    val skipped = (size * ToneOutliers).toInt()
    val darkIcons = Tone.Dark.contrastOver(this[skipped])
    val lightIcons = Tone.Light.contrastOver(this[size - 1 - skipped])
    return when {
        max(darkIcons, lightIcons) < IconContrast -> BarLook(Tone.Light, scrim = true)
        darkIcons > lightIcons -> BarLook(Tone.Dark)
        else -> BarLook(Tone.Light)
    }
}

// SystemUI draws light bar icons white. Dark ones are 60% black over what's behind them.
fun Tone.contrastOver(behind: Float) = when (this) {
    Tone.Light -> Legibility.contrast(1f, behind)
    Tone.Dark -> Legibility.contrast(behind, Legibility.srgbToLinear(Legibility.linearToSrgbChannel(behind) * (1 - DarkIconInk)))
}

private const val AreaSamples = 96
private const val ToneOutliers = 0.1f
private const val IconContrast = 3f
private const val DarkIconInk = 0.6f
