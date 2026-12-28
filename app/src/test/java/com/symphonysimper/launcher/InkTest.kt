package com.symphonysimper.launcher

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val SIZE = 60
private const val WHITE = 0xFFFFFFFF.toInt()
private const val BLACK = 0xFF000000.toInt()

class InkTest {
    private fun picture(color: (x: Int, y: Int) -> Int) = IntArray(SIZE * SIZE) { color(it % SIZE, it / SIZE) }

    private fun logo(background: Int, mark: Int) = picture { x, y -> if (x in 20..39 && y in 20..39) mark else background }

    private fun IntArray.inkAt(x: Int, y: Int) = this[y * SIZE + x] ushr 24

    @Test
    fun aPlainBackgroundTakesNoInkInEitherMode() {
        for ((background, mark) in listOf(WHITE to BLACK, BLACK to WHITE, 0xFF4DD0E1.toInt() to WHITE)) {
            val light = inkOf(logo(background, mark), SIZE, dark = false)!!
            val dark = inkOf(logo(background, mark), SIZE, dark = true)!!
            assertArrayEquals(light, dark)
            assertEquals(0, light.inkAt(2, 2))
            assertEquals(255, light.inkAt(30, 30))
        }
    }

    private val photo = picture { x, y -> (0xFF shl 24) or (x * 4 shl 16) or (y * 4 shl 8) or ((x + y) * 2) }

    @Test
    fun aPhotoKeepsItsLightAndShade() {
        val light = inkOf(photo, SIZE, dark = false)!!
        val dark = inkOf(photo, SIZE, dark = true)!!
        assertTrue(light.inkAt(1, 1) > light.inkAt(58, 58))
        assertTrue(dark.inkAt(1, 1) < dark.inkAt(58, 58))
    }

    @Test
    fun aPlainWallAroundAPhotoTakesNoInk() {
        val portrait = picture { x, y -> if (x in 10..49 && y in 10..49) photo[y * SIZE + x] else WHITE }
        for (dark in listOf(false, true)) {
            val ink = inkOf(portrait, SIZE, dark)!!
            assertEquals(0, ink.inkAt(2, 2))
            assertEquals(dark, ink.inkAt(12, 12) < ink.inkAt(47, 47))
        }
    }

    @Test
    fun aSoftEdgeTakesNoInkFromThePlainWallBehindIt() {
        val soft = picture { x, y -> if (x == 0) 0x80FFFFFF.toInt() else if (x in 10..49 && y in 10..49) photo[y * SIZE + x] else WHITE }
        assertEquals(0, inkOf(soft, SIZE, dark = true)!!.inkAt(0, 30))
    }

    @Test
    fun transparentPixelsTakeNoInk() {
        val round = picture { x, y -> if (x < 5) 0 else if (x in 25..34) BLACK else WHITE }
        assertEquals(0, inkOf(round, SIZE, dark = true)!!.inkAt(0, 30))
    }

    @Test
    fun oneFlatColorHasNoInk() = assertNull(inkOf(picture { _, _ -> 0xFF2A6FDB.toInt() }, SIZE, dark = false))

    private val orange = 0xFFFF6600.toInt()

    private fun onCard(tile: (x: Int, y: Int) -> Int) = picture { x, y -> if (x in 10..49 && y in 10..49) tile(x, y) else WHITE }

    @Test
    fun aSquareBehindALogoTakesNoInk() {
        for (mark in listOf(WHITE, BLACK)) {
            val tile = onCard { x, y -> if (x in 25..34 && y in 20..39) mark else orange }
            for (dark in listOf(false, true)) {
                val ink = inkOf(tile, SIZE, dark)!!
                assertEquals(0, ink.inkAt(2, 2))
                assertEquals(0, ink.inkAt(10, 30))
                assertEquals(0, ink.inkAt(15, 30))
                assertEquals(255, ink.inkAt(30, 30))
            }
        }
    }

    @Test
    fun aSquareWithNothingInItKeepsItsInk() {
        val ink = inkOf(onCard { _, _ -> orange }, SIZE, dark = true)!!
        assertEquals(0, ink.inkAt(2, 2))
        assertEquals(255, ink.inkAt(30, 30))
    }

    @Test
    fun aRoundLogoKeepsItsShape() {
        val round = picture { x, y -> if ((x - 30) * (x - 30) + (y - 30) * (y - 30) > 400) WHITE else if (x in 27..33) WHITE else orange }
        assertEquals(255, inkOf(round, SIZE, dark = true)!!.inkAt(18, 30))
    }
}
