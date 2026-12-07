package com.symphonysimper.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class LegibilityTest {
    private fun strip(vararg parts: Pair<Float, Int>) = parts.flatMap { (luminance, count) -> List(count) { luminance } }.toFloatArray()

    private fun bar(vararg parts: Pair<Float, Int>) = look(Ink.BarIcon, Backdrop(strip(*parts), 3f)).also { assertEquals(false, it.shielded) }.tone

    private fun clock(vararg parts: Pair<Float, Int>) = look(Ink.Text, Backdrop(strip(*parts), 3f), Backdrop(strip(*parts), 4.5f))

    @Test fun blackGetsLight() {
        assertEquals(Tone.Light, bar(0f to 100))
        assertEquals(Look(Tone.Light), clock(0f to 100))
    }

    @Test fun whiteGetsDark() {
        assertEquals(Tone.Dark, bar(1f to 100))
        assertEquals(Look(Tone.Dark), clock(1f to 100))
    }

    @Test fun midGreyBarGetsLightIcons() = assertEquals(Tone.Light, bar(0.18f to 100))

    @Test fun mixedBarsTakeTheToneThatClearsMore() {
        assertEquals(Tone.Light, bar(0.04f to 60, 0.7f to 40))
        assertEquals(Tone.Dark, bar(0.04f to 40, 0.7f to 60))
    }

    @Test fun specksDontCallForShield() {
        assertEquals(Tone.Light, bar(0f to 95, 1f to 5))
        assertEquals(Tone.Dark, bar(1f to 95, 0f to 5))
        assertEquals(Look(Tone.Light), clock(0f to 95, 1f to 5))
        assertEquals(Look(Tone.Dark), clock(1f to 95, 0f to 5))
    }

    @Test fun brightLinesOnDarkGetShadowedLightText() =
        assertEquals(Look(Tone.Light, shielded = true), clock(0.03f to 55, 0.55f to 45))

    @Test fun busyBrightPictureKeepsPlainDarkText() =
        assertEquals(Look(Tone.Dark), clock(0.2f to 30, 0.9f to 70))

    @Test fun plainLookClearsNineTenthsElseBestCoverageWins() {
        val random = Random(7)
        repeat(2000) {
            val samples = FloatArray(200) { random.nextFloat() * if (random.nextBoolean()) 1f else 0.1f }
            fun cleared(contrastOver: (Float) -> Float) = samples.count { contrastOver(it) >= 3f } / 200f
            val dark = cleared { Ink.Text.contrastOver(Tone.Dark, it) }
            val light = cleared { Ink.Text.contrastOver(Tone.Light, it) }
            val shielded = cleared(Ink.Text::shieldedContrastOver)
            val look = look(Ink.Text, Backdrop(samples, 3f))
            val picked = when {
                look.shielded -> shielded
                look.tone == Tone.Dark -> dark
                else -> light
            }
            assertTrue("$look $dark $light $shielded", picked >= 0.9f || picked >= maxOf(dark, shielded))
        }
    }
}
