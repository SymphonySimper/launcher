package com.symphonysimper.launcher

import kotlin.math.cbrt
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

class TextBox(val left: Int, val top: Int, val right: Int, val bottom: Int, val contrast: Float)

class Legibility(
    private val pixels: IntArray,
    private val width: Int,
    private val height: Int,
    private val boxes: List<TextBox>,
    pxPerDp: Float,
) {
    private val lightness = FloatArray(pixels.size) { lightnessOf(pixels[it]) }
    private val cell = max(1, (CellDp * pxPerDp).roundToInt())
    private val cols = ceil(width / cell.toFloat()).toInt()
    private val rows = ceil(height / cell.toFloat()).toInt()
    private val grow = max(1, (GrowDp * pxPerDp / cell).roundToInt())
    private val sigma = BlurDp * pxPerDp / cell
    private val rgb = FloatArray(3)

    fun bestTone(darkText: Float, lightText: Float) =
        if (shortfall(Tone.Dark, darkText) <= shortfall(Tone.Light, lightText)) Tone.Dark else Tone.Light

    private fun shortfall(tone: Tone, text: Float): Double {
        var sum = 0.0
        boxes.forEach { box ->
            val target = targetLightness(tone, text, box.contrast)
            box.forEach { i -> sum += max(0f, if (tone == Tone.Dark) target - lightness[i] else lightness[i] - target) }
        }
        return sum
    }

    fun clear(tone: Tone, text: Float) {
        val field = fieldFor(tone, text)
        for (y in 0 until height) for (x in 0 until width) {
            val lift = field.at(x, y)
            if (lift < MinChange) continue
            val i = y * width + x
            pixels[i] = withLightness(pixels[i], shifted(lightness[i], lift, tone))
        }
    }

    private fun fieldFor(tone: Tone, text: Float): FloatArray {
        val targets = boxes.map { targetLightness(tone, text, it.contrast) + if (tone == Tone.Dark) Margin else -Margin }
        val field = FloatArray(cols * rows)
        repeat(Rounds) {
            val gaps = FloatArray(cols * rows)
            var short = false
            boxes.forEachIndexed { b, box ->
                for (y in box.top until box.bottom) for (x in box.left until box.right) {
                    val l = lightness[y * width + x]
                    val now = shifted(l, field.at(x, y), tone)
                    val gap = if (tone == Tone.Dark) (targets[b] - now) / max(1f - l / 100f, MinRoom) else (now - targets[b]) / max(l / 100f, MinRoom)
                    if (gap <= 0f) continue
                    short = true
                    val c = (y / cell) * cols + x / cell
                    gaps[c] = max(gaps[c], gap)
                }
            }
            if (!short) return field
            dilate(gaps)
            blur(gaps)
            for (c in field.indices) field[c] += gaps[c]
        }
        return field
    }

    private inline fun TextBox.forEach(action: (Int) -> Unit) {
        for (y in top until bottom) for (x in left until right) action(y * width + x)
    }

    private fun FloatArray.at(x: Int, y: Int): Float {
        val u = ((x + 0.5f) / cell - 0.5f).coerceIn(0f, cols - 1f)
        val v = ((y + 0.5f) / cell - 0.5f).coerceIn(0f, rows - 1f)
        val c0 = floor(u).toInt()
        val r0 = floor(v).toInt()
        val c1 = min(c0 + 1, cols - 1)
        val r1 = min(r0 + 1, rows - 1)
        val fu = u - c0
        val fv = v - r0
        val top = this[r0 * cols + c0] * (1 - fu) + this[r0 * cols + c1] * fu
        val bottom = this[r1 * cols + c0] * (1 - fu) + this[r1 * cols + c1] * fu
        return top * (1 - fv) + bottom * fv
    }

    private fun dilate(grid: FloatArray) {
        val line = FloatArray(max(cols, rows))
        for (r in 0 until rows) {
            for (c in 0 until cols) line[c] = grid[r * cols + c]
            for (c in 0 until cols) {
                var m = 0f
                for (k in max(0, c - grow)..min(cols - 1, c + grow)) m = max(m, line[k])
                grid[r * cols + c] = m
            }
        }
        for (c in 0 until cols) {
            for (r in 0 until rows) line[r] = grid[r * cols + c]
            for (r in 0 until rows) {
                var m = 0f
                for (k in max(0, r - grow)..min(rows - 1, r + grow)) m = max(m, line[k])
                grid[r * cols + c] = m
            }
        }
    }

    private fun blur(grid: FloatArray) {
        val reach = ceil(3 * sigma).toInt()
        val kernel = FloatArray(2 * reach + 1) { exp(-((it - reach) * (it - reach)) / (2 * sigma * sigma)) }
        val total = kernel.sum()
        for (k in kernel.indices) kernel[k] /= total
        val line = FloatArray(max(cols, rows))
        for (r in 0 until rows) {
            for (c in 0 until cols) line[c] = grid[r * cols + c]
            for (c in 0 until cols) {
                var s = 0f
                for (k in max(0, c - reach)..min(cols - 1, c + reach)) s += line[k] * kernel[k - c + reach]
                grid[r * cols + c] = s
            }
        }
        for (c in 0 until cols) {
            for (r in 0 until rows) line[r] = grid[r * cols + c]
            for (r in 0 until rows) {
                var s = 0f
                for (k in max(0, r - reach)..min(rows - 1, r + reach)) s += line[k] * kernel[k - r + reach]
                grid[r * cols + c] = s
            }
        }
    }

    private fun withLightness(argb: Int, l: Float): Int {
        val r = Linear[(argb shr 16) and 0xFF]
        val g = Linear[(argb shr 8) and 0xFF]
        val b = Linear[argb and 0xFF]
        val fx = labF((0.4124f * r + 0.3576f * g + 0.1805f * b) / WhiteX)
        val fy = labF(0.2126f * r + 0.7152f * g + 0.0722f * b)
        val fz = labF((0.0193f * r + 0.1192f * g + 0.9505f * b) / WhiteZ)
        val a = 500f * (fx - fy)
        val bb = 200f * (fy - fz)
        if (!toLinear(l, a, bb, rgb)) {
            var lo = 0f
            var hi = 1f
            repeat(GamutSteps) {
                val mid = (lo + hi) / 2
                if (toLinear(l, a * mid, bb * mid, rgb)) lo = mid else hi = mid
            }
            toLinear(l, a * lo, bb * lo, rgb)
        }
        return (argb and 0xFF000000.toInt()) or (linearToSrgb(rgb[0]) shl 16) or (linearToSrgb(rgb[1]) shl 8) or linearToSrgb(rgb[2])
    }

    companion object {
        private const val CellDp = 2f
        private const val GrowDp = 8f
        private const val BlurDp = 16f
        const val ReachDp = GrowDp + 3 * BlurDp + 2 * CellDp
        private const val Rounds = 16
        private const val Margin = 0.5f
        private const val MinRoom = 0.05f
        private const val MinChange = 0.05f
        private const val GamutSteps = 12

        private val Linear = FloatArray(256) { srgbToLinear(it / 255f) }

        private fun srgbToLinear(c: Float) = if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)

        private fun linearToSrgb(l: Float): Int {
            val c = l.coerceIn(0f, 1f)
            val s = if (c <= 0.0031308f) c * 12.92f else 1.055f * c.pow(1 / 2.4f) - 0.055f
            return (s * 255f).roundToInt().coerceIn(0, 255)
        }

        fun luminanceOf(argb: Int) =
            0.2126f * Linear[(argb shr 16) and 0xFF] + 0.7152f * Linear[(argb shr 8) and 0xFF] + 0.0722f * Linear[argb and 0xFF]

        fun lightnessOf(argb: Int) = lightnessOf(luminanceOf(argb))

        private fun lightnessOf(y: Float) = 116f * labF(y) - 16f

        private fun labF(t: Float) = if (t > LabEdge * LabEdge * LabEdge) cbrt(t) else t / (3 * LabEdge * LabEdge) + 4f / 29f

        private fun labFInverse(t: Float) = if (t > LabEdge) t * t * t else 3 * LabEdge * LabEdge * (t - 4f / 29f)

        private const val LabEdge = 6f / 29f
        private const val WhiteX = 0.95047f
        private const val WhiteZ = 1.08883f

        fun contrast(a: Float, b: Float) = (max(a, b) + 0.05f) / (min(a, b) + 0.05f)

        fun targetLightness(tone: Tone, text: Float, contrast: Float): Float {
            val y = if (tone == Tone.Dark) contrast * (text + 0.05f) - 0.05f else (text + 0.05f) / contrast - 0.05f
            return lightnessOf(y.coerceIn(0f, 1f))
        }

        private fun shifted(l: Float, lift: Float, tone: Tone) =
            if (tone == Tone.Dark) min(100f, l + lift * (1f - l / 100f)) else max(0f, l - lift * (l / 100f))

        private fun toLinear(l: Float, a: Float, b: Float, out: FloatArray): Boolean {
            val fy = (l + 16f) / 116f
            val x = WhiteX * labFInverse(fy + a / 500f)
            val y = labFInverse(fy)
            val z = WhiteZ * labFInverse(fy - b / 200f)
            out[0] = 3.2406f * x - 1.5372f * y - 0.4986f * z
            out[1] = -0.9689f * x + 1.8758f * y + 0.0415f * z
            out[2] = 0.0557f * x - 0.2040f * y + 1.0570f * z
            return out.all { it in -GamutSlack..1f + GamutSlack }
        }

        private const val GamutSlack = 0.001f
    }
}
