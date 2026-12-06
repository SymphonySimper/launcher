package com.symphonysimper.launcher

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTest {
    private val base = Theme().withPicture(WallpaperSlot.HomeLight, 1)

    @Test fun everyPlaceFallsBackToHomeLight() {
        WallpaperSlot.entries.forEach { assertEquals(WallpaperSlot.HomeLight, base.source(it)) }
    }

    @Test fun lockDarkFollowsOwnLockLight() {
        val theme = base.withPicture(WallpaperSlot.LockLight, 2).withPicture(WallpaperSlot.HomeDark, 3)
        assertEquals(WallpaperSlot.LockLight, theme.source(WallpaperSlot.LockDark))
        assertEquals(2, theme.picture(WallpaperSlot.LockDark))
    }

    @Test fun lockDarkFollowsHomeDarkWithoutLockLight() {
        val theme = base.withPicture(WallpaperSlot.HomeDark, 2)
        assertEquals(WallpaperSlot.HomeDark, theme.source(WallpaperSlot.LockDark))
    }

    @Test fun borrowersInheritFraming() {
        val framing = Framing(0.2f, 0.3f, 2f)
        val theme = base.withFraming(WallpaperSlot.HomeLight, framing)
        assertEquals(framing, theme.framing(WallpaperSlot.LockDark))
        assertEquals(Framing(), theme.withPicture(WallpaperSlot.LockLight, 2).framing(WallpaperSlot.LockLight))
    }

    @Test fun newPictureDropsBorrowedFraming() {
        val theme = base.withFraming(WallpaperSlot.LockLight, Framing(0.1f)).withPicture(WallpaperSlot.HomeLight, 2)
        assertFalse(WallpaperSlot.LockLight in theme.framings)
    }

    @Test fun withoutOwnReturnsToFallback() {
        val theme = base.withPicture(WallpaperSlot.HomeDark, 2).withFraming(WallpaperSlot.LockDark, Framing(0.1f))
        val back = theme.withoutOwn(WallpaperSlot.HomeDark)
        assertFalse(back.owns(WallpaperSlot.HomeDark))
        assertFalse(WallpaperSlot.LockDark in back.framings)
        assertFalse(base.withFraming(WallpaperSlot.HomeDark, Framing(0.4f)).withoutOwn(WallpaperSlot.HomeDark).hasOwn(WallpaperSlot.HomeDark))
    }

    @Test fun seedFallsBackToFirstPictureColor() {
        val theme = base.copy(colors = mapOf(Mode.Light to listOf(0xFF112233.toInt())))
        assertEquals(0xFF112233.toInt(), theme.seed(Mode.Light))
        assertEquals(null, theme.seed(Mode.Dark))
        assertEquals(0xFF445566.toInt(), theme.withSeed(Mode.Light, 0xFF445566.toInt()).seed(Mode.Light))
    }

    @Test fun storedJsonRoundTrips() {
        val theme = base.withPicture(WallpaperSlot.LockDark, 4)
            .withFraming(WallpaperSlot.HomeLight, Framing(0.1f, 0.75f, 1.5f))
            .withSeed(Mode.Dark, 0xFF1B6EF3.toInt())
            .copy(colors = mapOf(Mode.Light to listOf(0xFF102030.toInt(), 0xFF405060.toInt())))
            .copy(id = 7, name = "Beach", archived = true)
        assertEquals(theme, Theme.fromStoredJson(JSONObject(theme.toStoredJson().toString())))
    }

    @Test fun sharedJsonLeavesOutIdsPicturesAndColors() {
        val theme = base.copy(id = 7, name = "Beach", colors = mapOf(Mode.Light to listOf(0xFF102030.toInt())))
            .withSeed(Mode.Light, 0xFF1B6EF3.toInt())
        val json = theme.toSharedJson()
        listOf("id", "pictures", "colors").forEach { assertFalse(json.has(it)) }
        assertEquals(theme.copy(id = 0, pictures = emptyMap(), colors = emptyMap()), Theme.fromSharedJson(JSONObject(json.toString())))
    }

    @Test fun sampleThemeAlwaysReads() {
        val sample = """
            {
              "name": "Beach",
              "archived": true,
              "framing": { "homeLight": { "x": 0.25, "y": 0.5, "zoom": 2 }, "lockDark": { "zoom": 1.5 } },
              "light": { "color": "#1B6EF3" },
              "dark": {}
            }
        """
        val theme = Theme.fromSharedJson(JSONObject(sample))
        assertEquals("Beach", theme.name)
        assertTrue(theme.archived)
        assertEquals(Framing(0.25f, 0.5f, 2f), theme.framings[WallpaperSlot.HomeLight])
        assertEquals(Framing(zoom = 1.5f), theme.framings[WallpaperSlot.LockDark])
        assertEquals(mapOf(Mode.Light to 0xFF1B6EF3.toInt()), theme.chosenSeeds)
    }

    @Test fun missingKeysReadAsDefaults() {
        assertEquals(Theme(), Theme.fromSharedJson(JSONObject("{}")))
    }

    @Test fun framingIsClamped() {
        val theme = Theme.fromSharedJson(JSONObject("""{"framing": {"homeLight": {"x": 3, "y": -1, "zoom": 99}}}"""))
        assertEquals(Framing(1f, 0f, MAX_ZOOM), theme.framing(WallpaperSlot.HomeLight))
    }

    @Test fun picturesNeedHomeLight() {
        val theme = Theme.fromStoredJson(Theme().toStoredJson().put("pictures", JSONObject("""{"lockDark": 2}""")))
        assertFalse(theme.hasPicture)
        assertEquals(null, theme.picture(WallpaperSlot.LockDark))
    }
}
