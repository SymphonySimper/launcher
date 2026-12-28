package com.symphonysimper.launcher

import kotlin.math.abs

private const val EDGE_SPAN = 0.03f
private const val PLAIN_EDGE = 0.95f
private const val PLAIN_TILE_EDGE = 0.75f
private const val TILE_FILL = 0.88f
private const val TILE_SQUARENESS = 0.85f
private const val SAME_COLOR = 24
private const val MOST_LOGO_SHADES = 80
private const val OUTLIERS = 0.02f

fun inkOf(pixels: IntArray, width: Int, dark: Boolean) = inkOf(pixels, width, dark, PLAIN_EDGE)

private fun inkOf(pixels: IntArray, width: Int, dark: Boolean, plainEdge: Float): IntArray? {
    val solid = pixels.indices.filter { pixels[it] ushr 24 == 0xFF }
    val edge = edgeOf(pixels, width, solid)
    val background = plainColor(pixels, edge, plainEdge)
    val surround = if (background != null) reachedFrom(edge, pixels, width, background) else BooleanArray(pixels.size)
    if (background != null) tileIn(pixels, width, surround)?.let { inkOf(it, width, dark, PLAIN_TILE_EDGE) }?.let { return it }
    if (background != null && isLogo(pixels, solid, background)) {
        return stretched(pixels, solid, lightIsInk = true, from = 0) { distance(it, background) }
    }
    val ink = stretched(pixels, solid.filterNot { surround[it] }, lightIsInk = dark, from = null, ::brightness) ?: return null
    return IntArray(pixels.size) { if (surround[it]) 0 else ink[it] }
}

private fun stretched(pixels: IntArray, shown: List<Int>, lightIsInk: Boolean, from: Int?, level: (Int) -> Int): IntArray? {
    if (shown.isEmpty()) return null
    val sorted = shown.map { level(pixels[it]) }.sorted()
    val low = from ?: sorted[(sorted.size * OUTLIERS).toInt()]
    val high = sorted[(sorted.size * (1 - OUTLIERS)).toInt()]
    if (high - low < SAME_COLOR) return null
    return IntArray(pixels.size) {
        val light = ((level(pixels[it]) - low) * 255 / (high - low)).coerceIn(0, 255)
        val ink = if (lightIsInk) light else 255 - light
        (ink * (pixels[it] ushr 24) / 255) shl 24
    }
}

private fun tileIn(pixels: IntArray, width: Int, surround: BooleanArray): IntArray? {
    val shown = pixels.indices.filterNot { surround[it] }
    if (shown.isEmpty()) return null
    val across = shown.maxOf { it % width } - shown.minOf { it % width } + 1
    val down = shown.last() / width - shown.first() / width + 1
    if (minOf(across, down) < maxOf(across, down) * TILE_SQUARENESS || shown.size < across * down * TILE_FILL) return null
    val whole = IntArray(pixels.size) { if (surround[it]) 0 else pixels[it] }
    val softRim = edgeOf(whole, width, shown).toSet()
    val tile = IntArray(pixels.size) { if (it in softRim) 0 else whole[it] }
    val edge = edgeOf(tile, width, shown.filterNot { it in softRim })
    return tile.takeIf { plainColor(tile, edge, PLAIN_TILE_EDGE) != null }
}

private fun plainColor(pixels: IntArray, edge: List<Int>, plain: Float): Int? {
    val main = edge.groupingBy { shade(pixels[it]) }.eachCount().maxByOrNull { it.value }?.key ?: return null
    val color = pixels[edge.first { shade(pixels[it]) == main }]
    return color.takeIf { edge.count { distance(pixels[it], color) < SAME_COLOR } >= edge.size * plain }
}

private fun isLogo(pixels: IntArray, solid: List<Int>, background: Int) =
    solid.filter { distance(pixels[it], background) >= SAME_COLOR }.distinctBy { shade(pixels[it]) }.size <= MOST_LOGO_SHADES

private fun reachedFrom(edge: List<Int>, pixels: IntArray, width: Int, color: Int): BooleanArray {
    val reached = BooleanArray(pixels.size) { pixels[it] ushr 24 != 0xFF }
    val next = ArrayDeque<Int>()
    fun visit(at: Int) {
        if (reached[at] || distance(pixels[at], color) >= SAME_COLOR) return
        reached[at] = true
        next.add(at)
    }
    edge.forEach(::visit)
    while (next.isNotEmpty()) {
        val at = next.removeLast()
        if (at % width > 0) visit(at - 1)
        if (at % width < width - 1) visit(at + 1)
        if (at >= width) visit(at - width)
        if (at < pixels.size - width) visit(at + width)
    }
    return reached
}

private fun edgeOf(pixels: IntArray, width: Int, solid: List<Int>): List<Int> {
    val reach = maxOf(1, (width * EDGE_SPAN).toInt())
    val height = pixels.size / width
    fun open(x: Int, y: Int) = x !in 0 until width || y !in 0 until height || pixels[y * width + x] ushr 24 != 0xFF
    return solid.filter {
        val x = it % width
        val y = it / width
        open(x - reach, y) || open(x + reach, y) || open(x, y - reach) || open(x, y + reach)
    }
}

private fun red(color: Int) = color shr 16 and 0xFF
private fun green(color: Int) = color shr 8 and 0xFF
private fun blue(color: Int) = color and 0xFF
private fun shade(color: Int) = color and 0xF0F0F0
private fun brightness(color: Int) = (red(color) * 54 + green(color) * 183 + blue(color) * 19) shr 8
private fun distance(a: Int, b: Int) = maxOf(abs(red(a) - red(b)), abs(green(a) - green(b)), abs(blue(a) - blue(b)))
