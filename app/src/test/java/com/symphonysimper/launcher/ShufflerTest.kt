package com.symphonysimper.launcher

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShufflerTest {
    @Test fun picksFromTheLeastRecentHalf() {
        val picks = (0 until 200).mapNotNull { nextTheme(listOf(1, 2, 3, 4), listOf(1, 2, 3, 4), Random(it)) }.toSet()
        assertEquals(setOf(1, 2), picks)
    }

    @Test fun neverShownComesFirst() {
        val picks = (0 until 200).mapNotNull { nextTheme(listOf(1, 2, 3, 4), listOf(3, 1), Random(it)) }.toSet()
        assertEquals(setOf(2, 4), picks)
    }

    @Test fun keepsSomeChance() {
        val picks = (0 until 200).mapNotNull { nextTheme(listOf(1, 2, 3, 4, 5, 6), emptyList(), Random(it)) }.toSet()
        assertTrue(picks.size > 1)
    }

    @Test fun waitsAtLeastHalfTheThemes() {
        val themes = (1..7).toList()
        var recent = listOf(1)
        val shown = mutableListOf(1)
        repeat(500) {
            val next = nextTheme(themes - recent.last(), recent, Random(it))!!
            val last = shown.lastIndexOf(next)
            assertTrue("$next came back after ${shown.size - 1 - last}", last < 0 || shown.size - 1 - last >= 3)
            shown += next
            recent = recent - next + next
        }
    }

    @Test fun oneCandidate() = assertEquals(5, nextTheme(listOf(5), listOf(5), Random(0)))

    @Test fun noCandidates() = assertNull(nextTheme(emptyList(), emptyList(), Random(0)))
}
