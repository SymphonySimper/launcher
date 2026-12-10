package com.symphonysimper.launcher

import java.math.BigDecimal
import java.math.MathContext
import kotlin.math.abs
import kotlin.math.pow

private val OPERATOR_AFTER_START = Regex("""\S\s*[-+*/^]""")

fun calculate(query: String): String? {
    val text = query.trim().lowercase().replace('x', '*').replace('×', '*').replace('÷', '/')
    if (!OPERATOR_AFTER_START.containsMatchIn(text)) return null
    val value = Expression(text).parse() ?: return null
    if (value.isNaN() || value.isInfinite()) return null
    return format(value)
}

private fun format(value: Double): String {
    val rounded = BigDecimal(value).round(MathContext(12)).stripTrailingZeros()
    return if (abs(value) >= 1e15 || (value != 0.0 && abs(value) < 1e-6)) rounded.toString() else rounded.toPlainString()
}

private class Expression(val text: String) {
    var at = 0

    fun parse(): Double? = runCatching { sum().takeIf { skipSpaces() == null } }.getOrNull()

    fun skipSpaces(): Char? {
        while (at < text.length && text[at] == ' ') at++
        return text.getOrNull(at)
    }

    fun take(c: Char): Boolean = (skipSpaces() == c).also { if (it) at++ }

    fun sum(): Double {
        var value = product()
        while (true) value = when {
            take('+') -> value + product()
            take('-') -> value - product()
            else -> return value
        }
    }

    fun product(): Double {
        var value = unary()
        while (true) value = when {
            take('*') -> value * unary()
            take('/') -> value / unary()
            else -> return value
        }
    }

    fun unary(): Double = when {
        take('-') -> -unary()
        take('+') -> unary()
        else -> power()
    }

    fun power(): Double {
        val base = atom()
        return if (take('^')) base.pow(unary()) else base
    }

    fun atom(): Double {
        if (take('(')) return sum().also { check(take(')')) }
        skipSpaces()
        val start = at
        while (at < text.length && (text[at].isDigit() || text[at] == '.')) at++
        return text.substring(start, at).toDouble()
    }
}
