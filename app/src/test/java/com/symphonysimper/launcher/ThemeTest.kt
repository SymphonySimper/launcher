package com.symphonysimper.launcher

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class ThemeTest {
    private val base = Theme("t", "Coast", 1, mapOf(Place.HomeLight to 1), emptyMap(), emptyMap(), emptyMap())

    @Test fun everyPlaceFallsBackToHomeLight() {
        Place.entries.forEach { assertEquals(Place.HomeLight, base.source(it)) }
    }

    @Test fun lockDarkFollowsOwnLockLight() {
        val theme = base.withPicture(Place.LockLight, 2).withPicture(Place.HomeDark, 3)
        assertEquals(Place.LockLight, theme.source(Place.LockDark))
        assertEquals(2, theme.picture(Place.LockDark))
    }

    @Test fun lockDarkFollowsHomeDarkWithoutLockLight() {
        val theme = base.withPicture(Place.HomeDark, 2)
        assertEquals(Place.HomeDark, theme.source(Place.LockDark))
    }

    @Test fun borrowersInheritFraming() {
        val framing = Framing(0.2f, 0.3f, 2f)
        val theme = base.withFraming(Place.HomeLight, framing)
        assertEquals(framing, theme.framing(Place.LockDark))
        assertEquals(Framing(), theme.withPicture(Place.LockLight, 2).framing(Place.LockLight))
    }

    @Test fun newPictureDropsBorrowedFraming() {
        val theme = base.withFraming(Place.LockLight, Framing(0.1f)).withPicture(Place.HomeLight, 2)
        assertFalse(Place.LockLight in theme.framings)
        assertEquals(2, theme.serial)
    }

    @Test fun withoutOwnReturnsToFallback() {
        val theme = base.withPicture(Place.HomeDark, 2).withFraming(Place.LockDark, Framing(0.1f))
        val back = theme.withoutOwn(Place.HomeDark)
        assertFalse(back.owns(Place.HomeDark))
        assertFalse(Place.LockDark in back.framings)
        assertFalse(base.withFraming(Place.HomeDark, Framing(0.4f)).withoutOwn(Place.HomeDark).hasOwn(Place.HomeDark))
    }

    @Test fun seedFallsBackToFirstPictureColor() {
        val theme = base.copy(colors = mapOf(Mode.Light to listOf(0xFF112233.toInt())))
        assertEquals(0xFF112233.toInt(), theme.seed(Mode.Light))
        assertEquals(null, theme.seed(Mode.Dark))
        assertEquals(0xFF445566.toInt(), theme.withLook(Mode.Light, Look(seed = 0xFF445566.toInt())).seed(Mode.Light))
    }

    @Test fun jsonRoundTrips() {
        val theme = base.withPicture(Place.LockDark, 4)
            .withFraming(Place.HomeLight, Framing(0.25f, 0.75f, 1.5f))
            .withLook(Mode.Dark, Look(seed = 0xFF1B6EF3.toInt(), themedDock = false, themedDrawer = true))
            .copy(colors = mapOf(Mode.Light to listOf(0xFF102030.toInt(), 0xFF405060.toInt())))
        assertEquals(theme, Theme.fromJson(JSONObject(theme.toJson().toString())))
    }

    @Test fun fromJsonClampsAndTrims() {
        val json = JSONObject(
            """{"id": "x", "name": "  ${"n".repeat(100)}  ", "pictures": {"homeLight": 1}, "framing": {"homeLight": [3, -1, 99]}}""",
        )
        val theme = Theme.fromJson(json)
        assertEquals(Theme.MaxNameLength, theme.name.length)
        assertEquals(Framing(1f, 0f, MAX_ZOOM), theme.framing(Place.HomeLight))
    }

    @Test fun fromJsonNeedsHomePicture() {
        assertThrows(IllegalArgumentException::class.java) { Theme.fromJson(JSONObject("""{"id": "x", "pictures": {}}""")) }
    }

    @Test fun uniqueNamesCountUp() {
        assertEquals("Coast", uniqueName("Coast", listOf("Dunes")))
        assertEquals("Coast 2", uniqueName("Coast", listOf("Coast")))
        assertEquals("Coast 3", uniqueName("Coast 2", listOf("Coast", "Coast 2")))
        assertEquals("Coast 201", uniqueName("Coast", (1..200).map { "Coast $it" } + "Coast"))
    }
}
