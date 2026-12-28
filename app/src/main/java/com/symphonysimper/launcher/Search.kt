package com.symphonysimper.launcher

import android.net.Uri
import java.text.Collator
import java.text.Normalizer

private const val MAX_APPS = 8
private const val MIN_FUZZY = 3

private const val FIRST_NON_ASCII = 0x80

private val Accents = Regex("\\p{Mn}+")

private fun stripAccents(text: String) =
    if (text.all { it.code < FIRST_NON_ASCII }) text else Normalizer.normalize(text, Normalizer.Form.NFD).replace(Accents, "")

fun searchQuery(query: String) = stripAccents(query.trim()).lowercase()

enum class Match { WholeName, WordStart, Initials, Inside, WordPieces, Fuzzy }

enum class Reach { WordStarts, Anywhere }

class Hit(val match: Match, val at: Int)

class SearchName(label: String) {
    private val text: String
    private val starts: IntArray
    private val initials: String

    init {
        val plain = stripAccents(label)
        text = plain.lowercase()
        starts = plain.indices.filter { i ->
            val c = plain[i]
            val before = plain.getOrNull(i - 1)
            c.isLetterOrDigit() && (before == null || !before.isLetterOrDigit() || (c.isUpperCase() && before.isLowerCase()))
        }.toIntArray()
        initials = starts.map { text[it] }.joinToString("")
    }

    fun match(query: String, reach: Reach = Reach.Anywhere): Hit? {
        if (query.isEmpty()) return null
        if (text == query) return Hit(Match.WholeName, 0)
        for (start in starts) if (text.startsWith(query, start)) return Hit(Match.WordStart, start)
        if (query.length > 1 && initials.startsWith(query)) return Hit(Match.Initials, 0)
        if (reach == Reach.Anywhere) text.indexOf(query).takeIf { it >= 0 }?.let { return Hit(Match.Inside, it) }
        if (query.length < MIN_FUZZY) return null
        if (isWordPieces(query)) return Hit(Match.WordPieces, 0)
        if (reach == Reach.WordStarts) return null
        return starts.firstOrNull { text[it] == query[0] && isSubsequence(query, it) }?.let { Hit(Match.Fuzzy, it) }
    }

    private fun isWordPieces(query: String, from: Int = 0, word: Int = 0): Boolean {
        var q = from
        while (q < query.length && query[q] == ' ') q++
        if (q == query.length) return true
        if (word == starts.size) return false
        val start = starts[word]
        val end = if (word == starts.lastIndex) text.length else starts[word + 1]
        var length = 0
        while (q + length < query.length && start + length < end && query[q + length] == text[start + length]) length++
        while (length > 0) {
            if (isWordPieces(query, q + length, word + 1)) return true
            length--
        }
        return false
    }

    private fun isSubsequence(query: String, from: Int): Boolean {
        var q = 0
        for (i in from until text.length) {
            if (text[i] == query[q] && ++q == query.length) return true
        }
        return false
    }
}

interface SearchItem {
    val searchName: SearchName
    val useKey: String
    val starred: Boolean get() = false
}

class UseCounts(private val byKey: Map<String, Int>) {
    operator fun get(item: SearchItem) = byKey[item.useKey] ?: 0
}

class RankedMatch<T>(
    val item: T,
    val matchKind: Match,
    private val at: Int,
    private val uses: Int,
    private val starred: Boolean,
    private val order: Int,
) : Comparable<RankedMatch<*>> {
    override fun compareTo(other: RankedMatch<*>) = when {
        matchKind != other.matchKind -> matchKind.compareTo(other.matchKind)
        uses != other.uses -> other.uses.compareTo(uses)
        starred != other.starred -> other.starred.compareTo(starred)
        at != other.at -> at.compareTo(other.at)
        else -> order.compareTo(other.order)
    }
}

class BestMatches<T>(private val limit: Int) {
    private val kept = ArrayList<RankedMatch<T>>(limit + 1)

    fun canTake(matchKind: Match) = kept.size < limit || matchKind <= kept.last().matchKind

    fun offer(candidate: RankedMatch<T>) {
        if (kept.size == limit && candidate >= kept.last()) return
        var at = kept.size
        while (at > 0 && candidate < kept[at - 1]) at--
        kept.add(at, candidate)
        if (kept.size > limit) kept.removeAt(limit)
    }

    fun items(): List<T> = kept.map { it.item }
}

fun <T : SearchItem> bestNameMatches(items: List<T>, query: String, uses: UseCounts, limit: Int, reach: Reach = Reach.Anywhere): List<T> {
    val q = searchQuery(query)
    if (q.isEmpty()) return emptyList()
    val best = BestMatches<T>(limit)
    items.forEachIndexed { order, item ->
        val hit = item.searchName.match(q, reach) ?: return@forEachIndexed
        if (best.canTake(hit.match)) best.offer(RankedMatch(item, hit.match, hit.at, uses[item], item.starred, order))
    }
    return best.items()
}

fun rankApps(apps: List<App>, query: String, uses: UseCounts) = bestNameMatches(apps, query, uses, MAX_APPS)

fun <T> Iterable<T>.sortedByName(name: (T) -> String): List<T> {
    val collator = Collator.getInstance()
    return sortedWith { a, b -> collator.compare(name(a), name(b)) }
}

sealed interface TopResult {
    data class Link(val url: Uri) : TopResult
    data class Answer(val text: String) : TopResult
    data class BestApp(val app: App) : TopResult
    data class BestContact(val contact: Contact) : TopResult
    data object WebSearch : TopResult
}

fun topResult(query: String, apps: List<App>, contacts: List<Contact>): TopResult {
    webUrl(query)?.let { return TopResult.Link(it) }
    calculate(query)?.let { return TopResult.Answer(it) }
    val app = apps.firstOrNull()
    val contact = contacts.firstOrNull()
    return when {
        contact != null && contactTakesEnter(query, contact, app) -> TopResult.BestContact(contact)
        app != null -> TopResult.BestApp(app)
        else -> TopResult.WebSearch
    }
}

fun contactTakesEnter(query: String, contact: SearchItem, app: SearchItem?): Boolean {
    if (app == null) return true
    val q = searchQuery(query)
    val contactFits = contact.searchName.match(q)?.match ?: Match.Fuzzy
    val appFits = app.searchName.match(q)?.match ?: Match.Fuzzy
    return contactFits < minOf(appFits, Match.WordPieces)
}
