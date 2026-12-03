package com.symphonysimper.launcher.ui

import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import com.symphonysimper.launcher.LauncherApp
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

class TextInk(val left: Float, val top: Float, val right: Float, val bottom: Float)

class ClockText {
    var coordinates: LayoutCoordinates? = null
    var baseline = Float.NaN
    var ink: TextInk? = null

    fun onScreen(home: LayoutCoordinates, rtl: Boolean): RectF? {
        val text = coordinates?.takeIf { it.isAttached } ?: return null
        val ink = ink ?: return null
        if (baseline.isNaN()) return null
        val width = ink.right - ink.left
        val start = if (rtl) text.size.width - width else ink.left
        val topLeft = home.localPositionOf(text, Offset(start, baseline + ink.top))
        val bottomRight = home.localPositionOf(text, Offset(start + width, baseline + ink.bottom))
        return RectF(
            topLeft.x / home.size.width,
            topLeft.y / home.size.height,
            bottomRight.x / home.size.width,
            bottomRight.y / home.size.height,
        )
    }
}

class ClockPlace {
    var home: LayoutCoordinates? = null
    val time = ClockText()
    val date = ClockText()
    var rtl = false
    private var reported: List<RectF>? = null

    fun report() {
        val home = home?.takeIf { it.isAttached } ?: return
        if (home.size.width >= home.size.height) return
        val time = time.onScreen(home, rtl) ?: return
        val date = date.onScreen(home, rtl) ?: return
        if (reported == listOf(time, date)) return
        reported = listOf(time, date)
        LauncherApp.instance.wallpaper.placeClock(time, date)
    }
}

fun textPaint(sizePx: Float, letterSpacingPx: Float = 0f) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    typeface = Typeface.DEFAULT
    textSize = sizePx
    letterSpacing = letterSpacingPx / sizePx
}

fun widestTimeInk(time: SimpleDateFormat, locale: Locale, paint: Paint): TextInk {
    val twoDigitHour = Calendar.getInstance(locale).apply { set(SampleYear, Calendar.JANUARY, 1, TwoDigitHour, 0, 0) }
    return inkOf(listOf(time.format(twoDigitHour.time)).withWidestDigit(locale, paint), paint)
}

fun widestDateInk(date: SimpleDateFormat, locale: Locale, paint: Paint): TextInk {
    val day = Calendar.getInstance(locale)
    fun on(month: Int, dayOfMonth: Int) = day.apply { set(SampleYear, month, dayOfMonth) }.time.let(date::format)
    val months = (Calendar.JANUARY..Calendar.DECEMBER).map { on(it, LastWeekStart) }.withWidestDigit(locale, paint)
    val month = months.indices.maxBy { paint.measureText(months[it]) }
    val week = (LastWeekStart until LastWeekStart + DaysInWeek).map { on(month, it) }
    return inkOf(week.withWidestDigit(locale, paint), paint)
}

private fun List<String>.withWidestDigit(locale: Locale, paint: Paint): List<String> {
    val zero = DecimalFormatSymbols.getInstance(locale).zeroDigit
    val widest = (0..9).map { zero + it }.maxBy { paint.measureText(it.toString()) }
    return map { s -> String(CharArray(s.length) { if (s[it].isDigit()) widest else s[it] }) }
}

private fun inkOf(lines: List<String>, paint: Paint): TextInk {
    val bounds = Rect()
    var left = 0f
    var top = 0f
    var right = 0f
    var bottom = 0f
    for (line in lines) {
        paint.getTextBounds(line, 0, line.length, bounds)
        left = min(left, bounds.left.toFloat())
        top = min(top, bounds.top.toFloat())
        right = max(right, max(bounds.right.toFloat(), paint.measureText(line)))
        bottom = max(bottom, bounds.bottom.toFloat())
    }
    return TextInk(left, top, right, bottom)
}

private const val SampleYear = 2026
private const val TwoDigitHour = 22
private const val LastWeekStart = 22
private const val DaysInWeek = 7
