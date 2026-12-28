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

    @Test fun wholeName() {
        assertEquals(Match.WholeName, match("Launcher", "launcher"))
        assertEquals(Match.WholeName, match("Café", " cafe "))
        assertEquals(Match.WordStart, match("Launcher Dev", "launcher"))
    }

    @Test fun wordPieces() {
        assertEquals(Match.WordPieces, match("Launcher Dev", "laudev"))
        assertEquals(Match.WordPieces, match("Launcher Dev", "la d"))
        assertEquals(Match.WordPieces, match("Fu 2", "fu2"))
        assertEquals(Match.WordPieces, match("Anna Nair", "annana"))
        assertEquals(Match.WordPieces, match("Mama Max", "mamax"))
        assertNull(match("Fu 1", "fu2"))
    }

    @Test fun wordStartsReachSkipsMatchesInsideWords() {
        fun match(query: String) = SearchName("Play Store").match(query, Reach.WordStarts)?.match
        assertEquals(Match.Initials, match("ps"))
        assertEquals(Match.WordPieces, match("plst"))
        assertNull(match("lay"))
        assertNull(match("pyst"))
    }

    @Test fun ignoresAccentsAndCase() {
        assertEquals(Match.WholeName, match("Café", "CAFE"))
        assertEquals(Match.WholeName, match("Cafe", "café"))
    }

    @Test fun noMatch() {
        assertNull(match("Calendar", "xyz"))
        assertNull(match("Calendar", "  "))
    }

    @Test fun firstWordStartWins() {
        assertEquals(5, SearchName("Play Store").match("s")?.at)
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
        reach: Reach = Reach.Anywhere,
    ) = bestNameMatches(names.map { Item(it, it in starred) }, query, UseCounts(uses), limit, reach).map { it.useKey }

    @Test fun wordStartsReachDropsWeakerMatches() {
        val names = listOf("Amelia Brooks", "Maya Lopez", "Sam Carter")
        assertEquals(listOf("Maya Lopez", "Amelia Brooks", "Sam Carter"), bestNames(names, "m"))
        assertEquals(listOf("Maya Lopez"), bestNames(names, "m", reach = Reach.WordStarts))
        assertEquals(listOf("Maya Lopez"), bestNames(names, "ml", reach = Reach.WordStarts))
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

    @Test fun wholeNameBeatsUse() {
        val names = listOf("Launcher", "Launcher Dev")
        assertEquals(names, bestNames(names, "launcher", mapOf("Launcher Dev" to 50)))
        assertEquals(names.reversed(), bestNames(names, "launch", mapOf("Launcher Dev" to 50)))
    }

    @Test fun contactMatchedByWordPiecesLeavesEnterToAnApp() {
        assertEquals(Match.WordPieces, match("Chitra Thomas", "cht"))
        assertEquals(Match.Fuzzy, match("Chat", "cht"))
        assertFalse(contactTakesEnter("cht", Item("Chitra Thomas"), Item("Chat")))
        assertTrue(contactTakesEnter("fu2", Item("Fu 2"), app = null))
    }

    @Test fun contactWithTheWholeNameTakesEnter() {
        assertTrue(contactTakesEnter("fu", Item("Fu"), Item("Fun")))
        assertFalse(contactTakesEnter("fu", Item("Fu 1"), Item("Fun")))
    }
}
