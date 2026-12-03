package com.symphonysimper.launcher.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// Expected colors come from material-color-utilities' SchemeTonalSpot with the 2021 spec.
class SeedTest {
    private val blue = 0xFF1B6EF3.toInt()
    private val red = 0xFFB3261E.toInt()
    private val yellow = 0xFFFFC107.toInt()

    @Test fun lightScheme() {
        val blueLight = seedScheme(blue, dark = false)
        assertRoles(
            blueLight,
            primary = 0xFF475D92, onPrimary = 0xFFFFFFFF, primaryContainer = 0xFFD9E2FF,
            secondaryContainer = 0xFFDCE2F9, onSecondaryContainer = 0xFF404659, tertiary = 0xFF725572,
            surface = 0xFFFAF8FF, surfaceBright = 0xFFFAF8FF, surfaceContainer = 0xFFEEEDF4,
            surfaceContainerHigh = 0xFFE8E7EF, onSurface = 0xFF1A1B20, onSurfaceVariant = 0xFF44464F,
            outline = 0xFF757780, error = 0xFFBA1A1A,
        )
        assertRoles(
            seedScheme(yellow, dark = false),
            primary = 0xFF775A0B, onPrimary = 0xFFFFFFFF, primaryContainer = 0xFFFFDF9E,
            secondaryContainer = 0xFFF5E0BB, onSecondaryContainer = 0xFF52452A, tertiary = 0xFF4A6547,
            surface = 0xFFFFF8F2, surfaceBright = 0xFFFFF8F2, surfaceContainer = 0xFFF6ECDF,
            surfaceContainerHigh = 0xFFF1E7D9, onSurface = 0xFF1F1B13, onSurfaceVariant = 0xFF4D4639,
            outline = 0xFF7F7667, error = 0xFFBA1A1A,
        )
    }

    @Test fun darkScheme() {
        assertRoles(
            seedScheme(blue, dark = true),
            primary = 0xFFB0C6FF, onPrimary = 0xFF152E60, primaryContainer = 0xFF2F4578,
            secondaryContainer = 0xFF404659, onSecondaryContainer = 0xFFDCE2F9, tertiary = 0xFFE0BBDD,
            surface = 0xFF121318, surfaceBright = 0xFF38393F, surfaceContainer = 0xFF1E1F25,
            surfaceContainerHigh = 0xFF282A2F, onSurface = 0xFFE2E2E9, onSurfaceVariant = 0xFFC5C6D0,
            outline = 0xFF8F9099, error = 0xFFFFB4AB,
        )
        assertRoles(
            seedScheme(red, dark = true),
            primary = 0xFFFFB4AA, onPrimary = 0xFF561E18, primaryContainer = 0xFF73342C,
            secondaryContainer = 0xFF5D3F3B, onSecondaryContainer = 0xFFFFDAD5, tertiary = 0xFFDFC38C,
            surface = 0xFF1A1110, surfaceBright = 0xFF423735, surfaceContainer = 0xFF271D1C,
            surfaceContainerHigh = 0xFF322826, onSurface = 0xFFF1DEDC, onSurfaceVariant = 0xFFD8C2BE,
            outline = 0xFFA08C89, error = 0xFFFFB4AB,
        )
    }

    @Test fun tonesFollowTheSeed() {
        val tones = seedTones(red)
        assertColor(0xFF231918, tones.neutral10, "neutral10")
        assertColor(0xFF392E2C, tones.neutral20, "neutral20")
        assertColor(0xFFF1DEDC, tones.neutral90, "neutral90")
        assertColor(0xFF534341, tones.neutralVariant30, "neutralVariant30")
        assertColor(0xFFFFDAD5, tones.primary90, "primary90")
    }

    @Test fun swatchShowsSecondaryAndTertiary() {
        val light = seedScheme(blue, dark = false)
        val (_, secondary, tertiary) = seedSwatch(blue)
        assertEquals(listOf(light.secondaryFixedDim, light.tertiaryFixedDim), listOf(secondary, tertiary))
    }

    @Test fun everyHueOnTheSliderKeepsItsHue() {
        for (hue in 0 until 360) {
            val off = abs((seedHue(hueSeed(hue.toFloat())) - hue + 540) % 360 - 180)
            assertTrue("hue $hue is off by $off", off < 1.5f)
        }
    }

    @Test fun rainbowShowsTheSwatchEachHueGives() {
        hueRainbow().forEachIndexed { i, color ->
            assertColor(seedSwatch(hueSeed(i * 15f)).first().toArgb().toLong(), color, "hue ${i * 15}")
        }
    }

    @Test fun wallpaperSeedsWithTheSameHueCollapse() {
        val paleBlue = 0xFF8AB4F8.toInt()
        assertEquals(listOf(blue, red), distinctSeeds(listOf(blue, paleBlue, red)))
        assertEquals(listOf(blue, yellow), distinctSeeds(listOf(blue, yellow)))
    }

    @Test fun grayWallpaperColorsAreNotSeeds() {
        val white = 0xFFFFFFFF.toInt()
        val gray = 0xFF777777.toInt()
        val black = 0xFF000000.toInt()
        assertEquals(listOf(blue), distinctSeeds(listOf(white, blue, gray, black)))
    }

    private fun assertRoles(
        scheme: ColorScheme,
        primary: Long, onPrimary: Long, primaryContainer: Long, secondaryContainer: Long, onSecondaryContainer: Long,
        tertiary: Long, surface: Long, surfaceBright: Long, surfaceContainer: Long, surfaceContainerHigh: Long,
        onSurface: Long, onSurfaceVariant: Long, outline: Long, error: Long,
    ) {
        assertColor(primary, scheme.primary, "primary")
        assertColor(onPrimary, scheme.onPrimary, "onPrimary")
        assertColor(primaryContainer, scheme.primaryContainer, "primaryContainer")
        assertColor(secondaryContainer, scheme.secondaryContainer, "secondaryContainer")
        assertColor(onSecondaryContainer, scheme.onSecondaryContainer, "onSecondaryContainer")
        assertColor(tertiary, scheme.tertiary, "tertiary")
        assertColor(surface, scheme.surface, "surface")
        assertColor(surfaceBright, scheme.surfaceBright, "surfaceBright")
        assertColor(surfaceContainer, scheme.surfaceContainer, "surfaceContainer")
        assertColor(surfaceContainerHigh, scheme.surfaceContainerHigh, "surfaceContainerHigh")
        assertColor(onSurface, scheme.onSurface, "onSurface")
        assertColor(onSurfaceVariant, scheme.onSurfaceVariant, "onSurfaceVariant")
        assertColor(outline, scheme.outline, "outline")
        assertColor(error, scheme.error, "error")
    }

    // The solver may land one step off the reference in a channel.
    private fun assertColor(expected: Long, actual: Color, role: String) {
        val a = actual.toArgb()
        val e = expected.toInt()
        val off = (0..2).maxOf { abs((a shr (it * 8) and 0xFF) - (e shr (it * 8) and 0xFF)) }
        assertTrue("$role: expected %08X, got %08X".format(e, a), off <= 1)
    }
}
