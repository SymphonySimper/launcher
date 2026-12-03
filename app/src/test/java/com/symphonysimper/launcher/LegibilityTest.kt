package com.symphonysimper.launcher

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class LegibilityTest {
    private val darkText = 0.012f
    private val lightText = 0.78f
    private val side = 320
    private val time = TextBox(60, 60, 220, 120, 3f)
    private val date = TextBox(64, 130, 240, 150, 4.5f)
    private val boxes = listOf(time, date)

    private fun busy(seed: Int, from: Int = 0, until: Int = 256): IntArray {
        val random = Random(seed)
        val blocks = IntArray(side / 4 * side / 4) {
            val c = { random.nextInt(from, until) }
            (0xFF shl 24) or (c() shl 16) or (c() shl 8) or c()
        }
        return IntArray(side * side) { blocks[(it / side / 4) * (side / 4) + (it % side) / 4] }
    }

    private fun worst(pixels: IntArray, box: TextBox, text: Float, quantile: Float): Float {
        val contrasts = buildList {
            for (y in box.top until box.bottom) for (x in box.left until box.right) {
                add(Legibility.contrast(text, Legibility.luminanceOf(pixels[y * side + x])))
            }
        }.sorted()
        return contrasts[(quantile * contrasts.size).toInt()]
    }

    private fun clear(pixels: IntArray, tone: Tone) =
        Legibility(pixels, side, side, boxes, 1f).clear(tone, if (tone == Tone.Dark) darkText else lightText)

    @Test fun darkTextReachesTargets() = reachesTargets(Tone.Dark, darkText)

    @Test fun lightTextReachesTargets() = reachesTargets(Tone.Light, lightText)

    private fun reachesTargets(tone: Tone, text: Float) {
        repeat(4) { seed ->
            val pixels = busy(seed)
            clear(pixels, tone)
            boxes.forEach { box ->
                assertTrue(worst(pixels, box, text, 0.01f) >= box.contrast)
                assertTrue(worst(pixels, box, text, 0f) >= box.contrast * 0.98f)
            }
        }
    }

    @Test fun leavesFarPixelsAlone() {
        val before = busy(7)
        val after = before.copyOf()
        clear(after, Tone.Dark)
        val reach = Legibility.ReachDp.toInt() + 1
        for (y in 0 until side) for (x in 0 until side) {
            val near = boxes.any { x >= it.left - reach && x < it.right + reach && y >= it.top - reach && y < it.bottom + reach }
            if (!near) assertEquals(before[y * side + x], after[y * side + x])
        }
    }

    @Test fun leavesReadableBackgroundAlone() {
        val light = busy(3, from = 225)
        val pixels = light.copyOf()
        clear(pixels, Tone.Dark)
        assertArrayEquals(light, pixels)
    }

    @Test fun keepsHueWhileLifting() {
        val red = IntArray(side * side) { 0xFFB00000.toInt() }
        clear(red, Tone.Dark)
        val lifted = red[90 * side + 140]
        val r = (lifted shr 16) and 0xFF
        val g = (lifted shr 8) and 0xFF
        val b = lifted and 0xFF
        assertTrue(r > 3 * g && r > 3 * b)
    }

    @Test fun picksToneThatNeedsLess() {
        val white = IntArray(side * side) { -1 }
        val black = IntArray(side * side) { 0xFF000000.toInt() }
        assertEquals(Tone.Dark, Legibility(white, side, side, boxes, 1f).bestTone(darkText, lightText))
        assertEquals(Tone.Light, Legibility(black, side, side, boxes, 1f).bestTone(darkText, lightText))
    }
}
