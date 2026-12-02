package com.symphonysimper.launcher.ui.theme

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

internal class Hct(val hue: Double, val chroma: Double) {

    fun tone(tone: Double): Int {
        if (tone <= 0.0) return Black
        if (tone >= 100.0) return White
        val y = yFromLstar(tone)
        solve(chroma, y)?.let { return argb(it) }
        var low = 0.0
        var high = chroma
        var best = doubleArrayOf(y, y, y)
        while (high - low > ChromaPrecision) {
            val mid = (low + high) / 2
            val rgb = solve(mid, y)
            if (rgb != null) {
                best = rgb
                low = mid
            } else {
                high = mid
            }
        }
        return argb(best)
    }

    private fun solve(chroma: Double, y: Double): DoubleArray? {
        var j = sqrt(y) * 11
        repeat(JSteps) {
            val rgb = linearRgb(j, chroma)
            if (rgb.any { it < 0 }) return null
            val found = 0.2126 * rgb[0] + 0.7152 * rgb[1] + 0.0722 * rgb[2]
            if (found <= 0) return null
            if (it == JSteps - 1 || abs(found - y) < 0.002) return rgb.takeIf { c -> c.all { v -> v <= 100 + GamutSlack } }
            j -= (found - y) * j / (2 * found)
        }
        return null
    }

    private fun linearRgb(j: Double, chroma: Double): DoubleArray {
        val alpha = if (chroma == 0.0 || j == 0.0) 0.0 else chroma / sqrt(j / 100)
        val t = (alpha / Viewing.alphaScale).pow(1 / 0.9)
        val h = Math.toRadians(hue)
        val p1 = eccentricity(hue) * 50000.0 / 13 * Viewing.nbb
        val p2 = Viewing.aw * (j / 100).pow(1 / Viewing.c / Viewing.z) / Viewing.nbb
        val gamma = 23 * (p2 + 0.305) * t / (23 * p1 + 11 * t * cos(h) + 108 * t * sin(h))
        val a = gamma * cos(h)
        val b = gamma * sin(h)
        val r = unadapt((460 * p2 + 451 * a + 288 * b) / 1403) / Viewing.rgbD[0]
        val g = unadapt((460 * p2 - 891 * a - 261 * b) / 1403) / Viewing.rgbD[1]
        val bl = unadapt((460 * p2 - 220 * a - 6300 * b) / 1403) / Viewing.rgbD[2]
        val x = 1.86206786 * r - 1.01125463 * g + 0.14918677 * bl
        val yy = 0.38752654 * r + 0.62144744 * g - 0.00897398 * bl
        val z = -0.01584150 * r - 0.03412294 * g + 1.04996444 * bl
        return doubleArrayOf(
            3.2413774792388685 * x - 1.5376652402851851 * yy - 0.49885366846268053 * z,
            -0.9691452513005321 * x + 1.8758853451067872 * yy + 0.04156585530208713 * z,
            0.05562093689691305 * x - 0.20395524564742123 * yy + 1.0571799111220335 * z,
        )
    }

    companion object {
        fun of(argb: Int): Hct {
            val r = linear(argb shr 16 and 0xFF)
            val g = linear(argb shr 8 and 0xFF)
            val b = linear(argb and 0xFF)
            val x = 0.41233895 * r + 0.35762064 * g + 0.18051042 * b
            val y = 0.2126 * r + 0.7152 * g + 0.0722 * b
            val z = 0.01932141 * r + 0.11916382 * g + 0.95034478 * b
            val rA = adapt(Viewing.rgbD[0] * (0.401288 * x + 0.650173 * y - 0.051461 * z))
            val gA = adapt(Viewing.rgbD[1] * (-0.250268 * x + 1.204414 * y + 0.045854 * z))
            val bA = adapt(Viewing.rgbD[2] * (-0.002079 * x + 0.048952 * y + 0.953127 * z))
            val a = (11 * rA - 12 * gA + bA) / 11
            val bb = (rA + gA - 2 * bA) / 9
            val u = (20 * rA + 20 * gA + 21 * bA) / 20
            val p2 = (40 * rA + 20 * gA + bA) / 20
            val hue = Math.toDegrees(atan2(bb, a)).mod(360.0)
            val j = 100 * (p2 * Viewing.nbb / Viewing.aw).pow(Viewing.c * Viewing.z)
            val t = 50000.0 / 13 * eccentricity(hue) * Viewing.nbb * hypot(a, bb) / (u + 0.305)
            return Hct(hue, t.pow(0.9) * Viewing.alphaScale * sqrt(j / 100))
        }
    }
}

private object Viewing {
    const val c = 0.69
    val rgbD: DoubleArray
    val fl: Double
    val nbb: Double
    val z: Double
    val aw: Double
    val alphaScale: Double

    init {
        val white = doubleArrayOf(95.047, 100.0, 108.883)
        val la = 200 / Math.PI * yFromLstar(50.0) / 100
        val cone = doubleArrayOf(
            0.401288 * white[0] + 0.650173 * white[1] - 0.051461 * white[2],
            -0.250268 * white[0] + 1.204414 * white[1] + 0.045854 * white[2],
            -0.002079 * white[0] + 0.048952 * white[1] + 0.953127 * white[2],
        )
        val d = (1 - 1 / 3.6 * exp((-la - 42) / 92)).coerceIn(0.0, 1.0)
        rgbD = DoubleArray(3) { d * 100 / cone[it] + 1 - d }
        val k = 1 / (5 * la + 1)
        val k4 = k.pow(4)
        fl = k4 * la + 0.1 * (1 - k4) * (1 - k4) * cbrt(5 * la)
        val n = yFromLstar(50.0) / white[1]
        z = 1.48 + sqrt(n)
        nbb = 0.725 / n.pow(0.2)
        val rgbA = DoubleArray(3) {
            val f = (fl * rgbD[it] * cone[it] / 100).pow(0.42)
            400 * f / (f + 27.13)
        }
        aw = (2 * rgbA[0] + rgbA[1] + 0.05 * rgbA[2]) * nbb
        alphaScale = (1.64 - 0.29.pow(n)).pow(0.73)
    }
}

private fun linear(channel: Int): Double {
    val v = channel / 255.0
    return 100 * if (v <= 0.040449936) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
}

private fun adapt(component: Double): Double {
    val f = (Viewing.fl * abs(component) / 100).pow(0.42)
    return sign(component) * 400 * f / (f + 27.13)
}

private fun unadapt(component: Double): Double {
    val base = max(0.0, 27.13 * abs(component) / (400 - abs(component)))
    return sign(component) * 100 / Viewing.fl * base.pow(1 / 0.42)
}

private fun eccentricity(hue: Double) = 0.25 * (cos(Math.toRadians(if (hue < 20.14) hue + 360 else hue) + 2) + 3.8)

private fun yFromLstar(lstar: Double): Double {
    val ft = (lstar + 16) / 116
    val cube = ft * ft * ft
    return 100 * if (cube > 216.0 / 24389) cube else (116 * ft - 16) / (24389.0 / 27)
}

private fun argb(linear: DoubleArray): Int {
    fun channel(v: Double): Int {
        val n = (v / 100).coerceIn(0.0, 1.0)
        val s = if (n <= 0.0031308) n * 12.92 else 1.055 * n.pow(1 / 2.4) - 0.055
        return (s * 255).roundToInt()
    }
    return Black or (channel(linear[0]) shl 16) or (channel(linear[1]) shl 8) or channel(linear[2])
}

private const val Black = 0xFF000000.toInt()
private const val White = 0xFFFFFFFF.toInt()
private const val JSteps = 5
private const val ChromaPrecision = 0.05
private const val GamutSlack = 0.01
