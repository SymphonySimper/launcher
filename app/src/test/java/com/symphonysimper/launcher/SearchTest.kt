package com.symphonysimper.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTest {
    private fun match(label: String, query: String) = SearchName(label).match(searchQuery(query))?.match

    @Test fun wordStart() {
        assertEquals(Match.WordStart, match("Calendar", "cal"))
        assertEquals(Match.WordStart, match("Play Store", "sto"))
        assertEquals(Match.WordStart, match("YouTube", "tube"))
    }

    @Test fun initials() {
        assertEquals(Match.Initials, match("Play Store", "ps"))
        assertEquals(Match.Initials, match("YouTube Music", "ytm"))
    }

    @Test fun inside() {
        assertEquals(Match.Inside, match("Calendar", "lend"))
    }

    @Test fun fuzzy() {
        assertEquals(Match.Fuzzy, match("Calendar", "clndr"))
        assertNull(match("Calendar", "cl"))
        assertNull(match("Calendar", "lndr"))
    }

    @Test fun stopsAtTheLoosestMatchAllowed() {
        fun match(query: String, loosest: Match) = SearchName("Play Store").match(query, loosest)?.match
        assertEquals(Match.Initials, match("ps", Match.Initials))
        assertNull(match("lay", Match.Initials))
        assertEquals(Match.Inside, match("lay", Match.Inside))
        assertNull(match("plst", Match.Inside))
        assertEquals(Match.Fuzzy, match("plst", Match.Fuzzy))
    }

    @Test fun ignoresAccentsAndCase() {
        assertEquals(Match.WordStart, match("Café", "CAFE"))
        assertEquals(Match.WordStart, match("Cafe", "café"))
    }

    @Test fun noMatch() {
        assertNull(match("Calendar", "xyz"))
        assertNull(match("Calendar", "  "))
    }

    @Test fun firstWordStartWins() {
        assertEquals(5, SearchName("Play Store").match("s")?.at)
    }

    private fun settings(query: String) =
        anyNameMatches(listOf("Launcher settings", "Haptics", "Hidden apps").map(::SearchName), query)

    @Test fun settingsNeedTwoLetters() {
        assertFalse(settings("h"))
        assertTrue(settings("hap"))
    }

    @Test fun settingsMatchWordStartsAndInitials() {
        assertTrue(settings("settings"))
        assertTrue(settings("ha"))
        assertFalse(settings("aptic"))
    }

    private class Item(name: String, override val starred: Boolean = false) : SearchItem {
        override val searchName = SearchName(name)
        override val useKey = name
    }

    private fun bestNames(
        names: List<String>,
        query: String,
        uses: Map<String, Int> = emptyMap(),
        limit: Int = 8,
        starred: Set<String> = emptySet(),
        loosest: Match = Match.Fuzzy,
    ) = bestNameMatches(names.map { Item(it, it in starred) }, query, UseCounts(uses), limit, loosest).map { it.useKey }

    @Test fun loosestDropsWeakerMatches() {
        val names = listOf("Amelia Brooks", "Maya Lopez", "Sam Carter")
        assertEquals(listOf("Maya Lopez", "Amelia Brooks", "Sam Carter"), bestNames(names, "m"))
        assertEquals(listOf("Maya Lopez"), bestNames(names, "m", loosest = Match.Initials))
        assertEquals(listOf("Maya Lopez"), bestNames(names, "ml", loosest = Match.Initials))
    }

    @Test fun betterMatchesComeFirst() {
        assertEquals(listOf("Maps", "Google Maps", "Gmail"), bestNames(listOf("Gmail", "Google Maps", "Maps"), "ma"))
        assertEquals(listOf("Maps", "Google Maps", "Gmail"), bestNames(listOf("Gmail", "Google Maps", "Maps"), "ma", mapOf("Gmail" to 9)))
    }

    @Test fun usesBreakTiesBeforeStarsAndPosition() {
        val names = listOf("Ravi A", "Ravi B", "Ravi C")
        assertEquals(names, bestNames(names, "ravi"))
        assertEquals(listOf("Ravi B", "Ravi A", "Ravi C"), bestNames(names, "ravi", starred = setOf("Ravi B")))
        assertEquals(listOf("Ravi C", "Ravi B", "Ravi A"), bestNames(names, "ravi", mapOf("Ravi C" to 1), starred = setOf("Ravi B")))
    }

    @Test fun keepsOnlyTheBestUpToTheLimit() {
        assertEquals(listOf("Ravi C", "Ravi A"), bestNames(listOf("Ravi A", "Ravi B", "Ravi C"), "ravi", mapOf("Ravi C" to 1), limit = 2))
    }
}
