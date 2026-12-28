package com.symphonysimper.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactIndexTest {
    private fun entry(id: Long, name: String, phone: String? = null, whatsApp: String? = null, starred: Boolean = false) =
        Contact(id, "key$id", name, phone, whatsApp, starred, photoId = null)

    private val index = ContactIndex(
        listOf(
            entry(1, "Rajesh Kumar", "+91 98765 43210"),
            entry(2, "Priya Raman", "98400 12345"),
            entry(3, "Ravi Shankar", "12345 98765"),
            entry(4, "Uncle Ravi"),
            entry(5, "Kavya Iyer", "99999 43210", whatsApp = "919999943210"),
        ).associateBy { it.id },
    )

    private fun ContactIndex.search(query: String, uses: Map<String, Int> = emptyMap()) = search(query, UseCounts(uses))

    private fun names(query: String, uses: Map<String, Int> = emptyMap()) = index.search(query, uses).map { it.name }

    @Test fun findsNamesByWordStartAndInitials() {
        assertEquals(listOf("Rajesh Kumar", "Ravi Shankar", "Priya Raman", "Uncle Ravi"), names("ra"))
        assertEquals(listOf("Rajesh Kumar"), names("rk"))
    }

    @Test fun tellsNumberedNamesApart() {
        val numbered = ContactIndex((1L..3L).associateWith { entry(it, "Fu $it") } + (4L to entry(4, "Fu")))
        assertEquals("Fu", numbered.search("fu", mapOf("key1" to 9)).first().name)
        assertEquals(listOf("Fu 2"), numbered.search("fu2").map { it.name })
        assertEquals(listOf("Fu 2"), numbered.search("f2").map { it.name })
    }

    @Test fun ignoresNumbers() {
        assertTrue(index.search("98765").isEmpty())
    }

    @Test fun keepsAtMostFour() {
        val many = ContactIndex((1L..6L).associateWith { entry(it, "Ravi $it") })
        assertEquals(4, many.search("ravi").size)
    }

    @Test fun skipsMatchesInsideWords() {
        assertTrue(index.search("aj").isEmpty())
        assertTrue(index.search("rjsh").isEmpty())
    }

    @Test fun patchReplacesAndRemoves() {
        val patched = index.patched(listOf(entry(1, "Rajesh K")), listOf(3L))
        assertEquals(listOf("Rajesh K", "Priya Raman", "Uncle Ravi"), patched.search("ra").map { it.name })
    }

    @Test fun equalEntriesCompareEqual() {
        assertEquals(entry(1, "Rajesh Kumar", "+91 98765 43210"), index.entries[1L])
    }

    @Test fun usedContactsComeFirstAmongEqualMatches() {
        assertEquals(listOf("Uncle Ravi", "Rajesh Kumar", "Ravi Shankar", "Priya Raman"), names("ra", mapOf("key4" to 2)))
    }

    @Test fun starredContactsComeFirstAmongEqualMatches() {
        val local = ContactIndex(listOf(entry(1, "Ravi A"), entry(2, "Ravi B", starred = true)).associateBy { it.id })
        assertEquals(listOf("Ravi B", "Ravi A"), local.search("ravi").map { it.name })
    }

    @Test fun equalMatchesFollowTheAlphabet() {
        val local = ContactIndex(listOf(entry(1, "Ravi B"), entry(2, "Ravi A")).associateBy { it.id })
        assertEquals(listOf("Ravi A", "Ravi B"), local.search("ravi").map { it.name })
    }
}
