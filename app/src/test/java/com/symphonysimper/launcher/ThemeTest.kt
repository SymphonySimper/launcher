package com.symphonysimper.launcher

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        assertEquals(0xFF445566.toInt(), theme.withLook(Mode.Light, Look(seed = 0xFF445566.toInt())).seed(Mode.Light))
    }

    @Test fun jsonRoundTrips() {
        val theme = base.withPicture(WallpaperSlot.LockDark, 4)
            .withFraming(WallpaperSlot.HomeLight, Framing(0.25f, 0.75f, 1.5f))
            .withLook(Mode.Dark, Look(seed = 0xFF1B6EF3.toInt(), themedDock = false, themedDrawer = true))
            .copy(colors = mapOf(Mode.Light to listOf(0xFF102030.toInt(), 0xFF405060.toInt())))
            .copy(id = 7, name = "Beach")
        assertEquals(theme, Theme.fromJson(JSONObject(theme.toStoredJson().toString())))
    }

    @Test fun sharedJsonLeavesOutIdsAndPictures() {
        val theme = base.copy(id = 7, name = "Beach").withLook(Mode.Light, Look(themedDrawer = true))
        val shared = Theme.fromJson(JSONObject(theme.toSharedJson().toString()))
        assertEquals(theme.copy(id = 0, pictures = emptyMap()), shared)
    }

    @Test fun fromJsonClampsAndTrims() {
        val json = JSONObject(
            """{"pictures": {"homeLight": 1}, "framing": {"homeLight": [3, -1, 99]}}""",
        )
        val theme = Theme.fromJson(json)
        assertEquals(Framing(1f, 0f, MAX_ZOOM), theme.framing(WallpaperSlot.HomeLight))
    }

    @Test fun picturesNeedHomeLight() {
        val theme = Theme.fromJson(JSONObject("""{"pictures": {"lockDark": 2}}"""))
        assertFalse(theme.hasPicture)
        assertEquals(null, theme.picture(WallpaperSlot.LockDark))
    }
}
