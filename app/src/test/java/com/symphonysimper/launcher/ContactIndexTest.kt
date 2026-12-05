package com.symphonysimper.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactIndexTest {
    private fun entry(id: Long, name: String, vararg numbers: String, whatsApp: String? = null, starred: Boolean = false) =
        ContactEntry(id, "key$id", name, numbers.map { PhoneNumber(it, null, false) }, whatsApp, starred)

    private val index = ContactIndex(
        listOf(
            entry(1, "Rajesh Kumar", "+91 98765 43210"),
            entry(2, "Priya Raman", "044 2345 6789", "98400 12345"),
            entry(3, "Ravi Shankar", "12345 98765"),
            entry(4, "Uncle Ravi"),
            entry(5, "Kavya Iyer", "99999 43210", whatsApp = "919999943210"),
        ).associateBy { it.id },
    )

    private fun ContactIndex.search(query: String) = search(query, emptyMap())

    private fun names(query: String, uses: Map<String, Int> = emptyMap()) = index.search(query, uses).map { it.name }

    @Test fun findsNamesByWordStartAndInitials() {
        assertEquals(listOf("Rajesh Kumar", "Ravi Shankar", "Priya Raman", "Uncle Ravi"), names("ra"))
        assertEquals(listOf("Rajesh Kumar"), names("rk"))
    }

    @Test fun findsNumbersAnywhereStartFirst() {
        assertEquals(listOf("Kavya Iyer", "Rajesh Kumar"), names("43210"))
        assertEquals(listOf("Ravi Shankar", "Rajesh Kumar"), names("98765"))
        assertEquals(listOf("Priya Raman"), names("2345 67"))
    }

    @Test fun showsTheMatchedNumber() {
        val priya = index.search("12345").first { it.id == 2L }
        assertEquals("98400 12345", priya.matchedNumber)
        assertEquals("98400 12345", priya.phone)
    }

    @Test fun ignoresShortDigitQueries() {
        assertTrue(index.search("43").isEmpty())
    }

    @Test fun keepsAtMostFour() {
        assertEquals(4, index.search("a").size)
    }

    @Test fun primaryNumberIsTheDefault() {
        val contact = ContactEntry(9, "k", "Mani", listOf(PhoneNumber("1111", null, false), PhoneNumber("2222", null, true)), null, false)
        assertEquals("2222", contact.toContact(null).phone)
        assertNull(contact.toContact(null).matchedNumber)
    }

    @Test fun normalizedFormMatchesToo() {
        val local = ContactIndex(mapOf(7L to ContactEntry(7, "k", "Office", listOf(PhoneNumber("98765 43210", "+919876543210", false)), null, false)))
        assertEquals(listOf("Office"), local.search("919876").map { it.name })
    }

    @Test fun patchReplacesAndRemoves() {
        val patched = index.patched(listOf(entry(1, "Rajesh K", "11111 22222")), listOf(3L))
        assertTrue(patched.search("98765").none { it.id == 3L })
        assertEquals(listOf("Rajesh K"), patched.search("22222").map { it.name })
        assertTrue(patched.search("43210").none { it.id == 1L })
    }

    @Test fun equalEntriesCompareEqual() {
        assertEquals(entry(1, "Rajesh Kumar", "+91 98765 43210"), index.entries[1L])
    }

    @Test fun usedContactsComeFirstAmongEqualMatches() {
        assertEquals(listOf("Uncle Ravi", "Rajesh Kumar", "Ravi Shankar", "Priya Raman"), names("ra", mapOf("key4" to 2)))
    }

    @Test fun useNeverBeatsABetterMatch() {
        val local = ContactIndex(listOf(entry(1, "Ravi"), entry(2, "Kiran")).associateBy { it.id })
        assertEquals(listOf("Ravi", "Kiran"), local.search("ra", mapOf("key2" to 9)).map { it.name })
    }

    @Test fun starredBreaksTiesAfterUse() {
        val local = ContactIndex(listOf(entry(1, "Ravi A"), entry(2, "Ravi B", starred = true), entry(3, "Ravi C")).associateBy { it.id })
        assertEquals(listOf("Ravi B", "Ravi A", "Ravi C"), local.search("ravi").map { it.name })
        assertEquals(listOf("Ravi C", "Ravi B", "Ravi A"), local.search("ravi", mapOf("key3" to 1)).map { it.name })
    }

    @Test fun usedNumbersComeFirstAmongEqualMatches() {
        assertEquals(listOf("Rajesh Kumar", "Kavya Iyer"), names("43210", mapOf("key1" to 1)))
    }
}
