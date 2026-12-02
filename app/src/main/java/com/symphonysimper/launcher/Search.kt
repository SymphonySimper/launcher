package com.symphonysimper.launcher

private const val MAX_APPS = 8

private enum class Match { WordStart, Inside }

private class Ranked(val app: App, val match: Match, val at: Int, val uses: Int)

fun rankApps(apps: List<App>, query: String, uses: Map<String, Int>): List<App> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return emptyList()
    return apps.mapNotNull { app ->
        val label = app.label.lowercase()
        val at = label.indexOf(q)
        val match = when {
            at < 0 -> return@mapNotNull null
            at == 0 || !label[at - 1].isLetterOrDigit() -> Match.WordStart
            else -> Match.Inside
        }
        Ranked(app, match, at, uses[app.key] ?: 0)
    }
        .sortedWith(compareBy<Ranked> { it.match }.thenByDescending { it.uses }.thenBy { it.at })
        .take(MAX_APPS)
        .map { it.app }
}
