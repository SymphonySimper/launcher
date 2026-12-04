package com.symphonysimper.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    private fun settings(query: String, names: List<String> = listOf("Launcher settings", "Haptics", "Hidden apps", "Reset settings")) =
        rankSettings(names.map { it to SearchName(it) }, query)

    @Test fun settingsNeedTwoLetters() {
        assertEquals(emptyList<String>(), settings("h"))
        assertEquals(listOf("Haptics"), settings("hap"))
    }

    @Test fun settingsMatchWordStartsThenInitials() {
        assertEquals(listOf("Haptics", "Hidden apps"), settings("ha"))
        assertEquals(listOf("Launcher settings", "Reset settings"), settings("settings"))
        assertEquals(emptyList<String>(), settings("aptic"))
    }

    @Test fun settingsShowAtMostThree() {
        assertEquals(listOf("Dock", "Docs", "Dots"), settings("do", listOf("Dock", "Docs", "Dots", "Door")))
    }
}
