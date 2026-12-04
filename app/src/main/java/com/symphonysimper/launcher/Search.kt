package com.symphonysimper.launcher

import java.text.Normalizer

private const val MAX_APPS = 8
private const val MAX_SETTINGS = 3
private const val MIN_SETTINGS_QUERY = 2
private const val MIN_FUZZY = 3

private val Accents = Regex("\\p{Mn}+")

private fun stripAccents(text: String) = Normalizer.normalize(text, Normalizer.Form.NFD).replace(Accents, "")

fun searchQuery(query: String) = stripAccents(query.trim()).lowercase()

enum class Match { WordStart, Initials, Inside, Fuzzy }

class Hit(val match: Match, val at: Int)

class SearchName(label: String) {
    private val text: String
    private val starts: List<Int>
    private val initials: String

    init {
        val plain = stripAccents(label)
        text = plain.lowercase()
        starts = plain.indices.filter { i ->
            val c = plain[i]
            val before = plain.getOrNull(i - 1)
            c.isLetterOrDigit() && (before == null || !before.isLetterOrDigit() || (c.isUpperCase() && before.isLowerCase()))
        }
        initials = starts.map { text[it] }.joinToString("")
    }

    fun match(query: String): Hit? {
        if (query.isEmpty()) return null
        starts.firstOrNull { text.startsWith(query, it) }?.let { return Hit(Match.WordStart, it) }
        if (query.length > 1 && initials.startsWith(query)) return Hit(Match.Initials, 0)
        text.indexOf(query).takeIf { it >= 0 }?.let { return Hit(Match.Inside, it) }
        if (query.length < MIN_FUZZY) return null
        return starts.firstOrNull { text[it] == query[0] && isSubsequence(query, it) }?.let { Hit(Match.Fuzzy, it) }
    }

    private fun isSubsequence(query: String, from: Int): Boolean {
        var q = 0
        for (i in from until text.length) {
            if (text[i] == query[q] && ++q == query.length) return true
        }
        return false
    }
}

private class Ranked(val app: App, val hit: Hit, val uses: Int)

fun rankApps(apps: List<App>, query: String, uses: Map<String, Int>): List<App> {
    val q = searchQuery(query)
    if (q.isEmpty()) return emptyList()
    return apps
        .mapNotNull { app -> app.name.match(q)?.let { Ranked(app, it, uses[app.key] ?: 0) } }
        .sortedWith(compareBy<Ranked> { it.hit.match }.thenByDescending { it.uses }.thenBy { it.hit.at })
        .take(MAX_APPS)
        .map { it.app }
}

fun <T> rankSettings(settings: List<Pair<T, SearchName>>, query: String): List<T> {
    val q = searchQuery(query)
    if (q.length < MIN_SETTINGS_QUERY) return emptyList()
    return settings
        .mapNotNull { (setting, name) -> name.match(q)?.takeIf { it.match <= Match.Initials }?.let { setting to it } }
        .sortedBy { it.second.match }
        .take(MAX_SETTINGS)
        .map { it.first }
}
