package com.symphonysimper.launcher.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.math.abs

// The tonal spot scheme of material-color-utilities' 2021 spec: its palettes and the tone of each role.
private class Palettes(seed: Int) {
    private val source = Hct.of(seed)
    val primary = Hct(source.hue, PrimaryChroma)
    val secondary = Hct(source.hue, 16.0)
    val tertiary = Hct((source.hue + 60).mod(360.0), 24.0)
    val neutral = Hct(source.hue, 6.0)
    val neutralVariant = Hct(source.hue, 8.0)
}

private val ErrorPalette = Hct(25.0, 84.0)

fun seedTones(seed: Int): Tones = Palettes(seed).run {
    Tones(
        neutral10 = neutral.color(10),
        neutral20 = neutral.color(20),
        neutral90 = neutral.color(90),
        neutralVariant30 = neutralVariant.color(30),
        primary90 = primary.color(90),
    )
}

fun seedSwatch(seed: Int): List<Color> = Palettes(seed).run { listOf(primary.color(SwatchTone), secondary.color(80), tertiary.color(80)) }

fun seedScheme(seed: Int, dark: Boolean): ColorScheme = Palettes(seed).run {
    fun Hct.at(light: Int, darkTone: Int) = color(if (dark) darkTone else light)
    ColorScheme(
        primary = primary.at(40, 80),
        onPrimary = primary.at(100, 20),
        primaryContainer = primary.at(90, 30),
        onPrimaryContainer = primary.at(30, 90),
        inversePrimary = primary.at(80, 40),
        secondary = secondary.at(40, 80),
        onSecondary = secondary.at(100, 20),
        secondaryContainer = secondary.at(90, 30),
        onSecondaryContainer = secondary.at(30, 90),
        tertiary = tertiary.at(40, 80),
        onTertiary = tertiary.at(100, 20),
        tertiaryContainer = tertiary.at(90, 30),
        onTertiaryContainer = tertiary.at(30, 90),
        background = neutral.at(98, 6),
        onBackground = neutral.at(10, 90),
        surface = neutral.at(98, 6),
        onSurface = neutral.at(10, 90),
        surfaceVariant = neutralVariant.at(90, 30),
        onSurfaceVariant = neutralVariant.at(30, 80),
        surfaceTint = primary.at(40, 80),
        inverseSurface = neutral.at(20, 90),
        inverseOnSurface = neutral.at(95, 20),
        error = ErrorPalette.at(40, 80),
        onError = ErrorPalette.at(100, 20),
        errorContainer = ErrorPalette.at(90, 30),
        onErrorContainer = ErrorPalette.at(30, 90),
        outline = neutralVariant.at(50, 60),
        outlineVariant = neutralVariant.at(80, 30),
        scrim = Color.Black,
        surfaceBright = neutral.at(98, 24),
        surfaceDim = neutral.at(87, 6),
        surfaceContainer = neutral.at(94, 12),
        surfaceContainerHigh = neutral.at(92, 17),
        surfaceContainerHighest = neutral.at(90, 22),
        surfaceContainerLow = neutral.at(96, 10),
        surfaceContainerLowest = neutral.at(100, 4),
        primaryFixed = primary.color(90),
        primaryFixedDim = primary.color(80),
        onPrimaryFixed = primary.color(10),
        onPrimaryFixedVariant = primary.color(30),
        secondaryFixed = secondary.color(90),
        secondaryFixedDim = secondary.color(80),
        onSecondaryFixed = secondary.color(10),
        onSecondaryFixedVariant = secondary.color(30),
        tertiaryFixed = tertiary.color(90),
        tertiaryFixedDim = tertiary.color(80),
        onTertiaryFixed = tertiary.color(10),
        onTertiaryFixedVariant = tertiary.color(30),
    )
}

private fun Hct.color(tone: Int) = Color(tone(tone.toDouble()))

fun hueSeed(hue: Float): Int = Hct(hue.toDouble(), PrimaryChroma).tone(SwatchTone.toDouble())

fun seedHue(seed: Int): Float = Hct.of(seed).hue.toFloat()

fun hueRainbow(): List<Color> = (0..360 step RainbowStep).map { Hct(it.toDouble(), PrimaryChroma).color(SwatchTone) }

fun distinctSeeds(colors: List<Int>): List<Int> {
    val hues = mutableListOf<Double>()
    return colors.filter { color ->
        val seed = Hct.of(color)
        val distinct = seed.chroma >= MinChroma && hues.none { abs((seed.hue - it + 540) % 360 - 180) < MinHueGap }
        if (distinct) hues += seed.hue
        distinct
    }
}

private const val PrimaryChroma = 36.0
private const val SwatchTone = 50
private const val RainbowStep = 15
private const val MinChroma = 5.0
private const val MinHueGap = 15.0
