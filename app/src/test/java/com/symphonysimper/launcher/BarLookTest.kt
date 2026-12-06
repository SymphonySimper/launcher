package com.symphonysimper.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class BarLookTest {
    private val scrimStrength = 0.45f

    private fun strip(vararg parts: Pair<Float, Int>) = parts.flatMap { (luminance, count) -> List(count) { luminance } }.sorted().toFloatArray()

    private fun underScrim(luminance: Float) = Legibility.srgbToLinear(Legibility.linearToSrgbChannel(luminance) * (1 - scrimStrength))

    @Test fun blackGetsLightIcons() = assertEquals(BarLook(Tone.Light), strip(0f to 100).barLook())

    @Test fun whiteGetsDarkIcons() = assertEquals(BarLook(Tone.Dark), strip(1f to 100).barLook())

    @Test fun midGreyGetsLightIcons() = assertEquals(BarLook(Tone.Light), strip(0.18f to 100).barLook())

    @Test fun everyEvenGreyNeedsNoScrim() {
        for (step in 0..100) assertEquals("grey $step%", false, strip(step / 100f to 100).barLook().scrim)
    }

    @Test fun mixedStripsGetScrimAndLightIcons() {
        assertEquals(BarLook(Tone.Light, scrim = true), strip(0.04f to 60, 0.7f to 40).barLook())
        assertEquals(BarLook(Tone.Light, scrim = true), strip(0f to 50, 1f to 50).barLook())
        assertEquals(BarLook(Tone.Light, scrim = true), strip(0.05f to 30, 1f to 70).barLook())
    }

    @Test fun specksDontCallForScrim() {
        assertEquals(BarLook(Tone.Light), strip(0f to 95, 1f to 5).barLook())
        assertEquals(BarLook(Tone.Dark), strip(1f to 95, 0f to 5).barLook())
    }

    @Test fun pickedIconsReachContrastOrScrimRescuesThem() {
        val random = Random(7)
        repeat(2000) {
            val samples = FloatArray(200) { random.nextFloat() * if (random.nextBoolean()) 1f else 0.1f }.apply { sort() }
            val look = samples.barLook()
            val kept = samples.copyOfRange(20, 180)
            val worst = if (look.scrim) kept.minOf { Tone.Light.contrastOver(underScrim(it)) } else kept.minOf { look.tone.contrastOver(it) }
            assertTrue("$look worst $worst", worst >= 2.99f)
        }
    }
}
