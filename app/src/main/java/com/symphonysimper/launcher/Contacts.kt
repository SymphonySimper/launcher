package com.symphonysimper.launcher

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.Contacts
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.DeletedContacts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class Contact(
    val id: Long,
    val lookupKey: String,
    val name: String,
    val phone: String?,
    val whatsAppNumber: String?,
    val matchedNumber: String?,
)

fun Context.hasContactsPermission() =
    checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

private const val MAX_CONTACTS = 4
private const val MIN_NUMBER_DIGITS = 3
private val NUMBER_QUERY = Regex("[0-9+\\-() ]+")

data class PhoneNumber(val shown: String, val normalized: String?, val primary: Boolean) {
    val digitForms get() = listOfNotNull(shown, normalized).map { it.filter(Char::isDigit) }.filter { it.isNotEmpty() }.distinct()
}

data class ContactEntry(
    val id: Long,
    val lookupKey: String,
    val name: String,
    val numbers: List<PhoneNumber>,
    val whatsAppNumber: String?,
    val starred: Boolean,
) {
    val searchName = SearchName(name)
    val phone get() = (numbers.firstOrNull { it.primary } ?: numbers.firstOrNull())?.shown

    fun toContact(matchedNumber: String?) = Contact(id, lookupKey, name, matchedNumber ?: phone, whatsAppNumber, matchedNumber)
}

private enum class NumberHit { Start, End, Inside }

private class RankedContact(val entry: ContactEntry, val match: Int, val at: Int, val uses: Int, val number: String? = null)

private val ByRank = Comparator<RankedContact> { a, b ->
    when {
        a.match != b.match -> a.match.compareTo(b.match)
        a.uses != b.uses -> b.uses.compareTo(a.uses)
        a.entry.starred != b.entry.starred -> b.entry.starred.compareTo(a.entry.starred)
        a.at != b.at -> a.at.compareTo(b.at)
        else -> a.entry.name.compareTo(b.entry.name)
    }
}

private fun ArrayList<RankedContact>.offer(ranked: RankedContact, limit: Int) {
    if (size == limit && ByRank.compare(ranked, last()) >= 0) return
    val at = binarySearch(ranked, ByRank).let { if (it < 0) -it - 1 else it }
    add(at, ranked)
    if (size > limit) removeAt(limit)
}

class ContactIndex(val entries: Map<Long, ContactEntry>) {
    private val list = entries.values.toList()
    private val digits: String
    private val starts: IntArray
    private val owners: IntArray
    private val shown: Array<String>

    init {
        val packed = StringBuilder()
        val startList = ArrayList<Int>()
        val ownerList = ArrayList<Int>()
        val shownList = ArrayList<String>()
        list.forEachIndexed { owner, entry ->
            for (number in entry.numbers) {
                for (form in number.digitForms) {
                    startList += packed.length
                    ownerList += owner
                    shownList += number.shown
                    packed.append(form).append('\n')
                }
            }
        }
        digits = packed.toString()
        starts = startList.toIntArray()
        owners = ownerList.toIntArray()
        shown = shownList.toTypedArray()
    }

    fun search(query: String, uses: Map<String, Int>): List<Contact> {
        val found = LinkedHashMap<Long, Contact>()
        for (entry in byName(searchQuery(query), uses)) found[entry.id] = entry.toContact(null)
        val trimmed = query.trim()
        val queryDigits = trimmed.filter(Char::isDigit)
        if (trimmed.matches(NUMBER_QUERY) && queryDigits.length >= MIN_NUMBER_DIGITS) {
            val room = MAX_CONTACTS - found.size
            val best = ArrayList<RankedContact>(room + 1)
            for ((owner, hit) in byNumber(queryDigits)) {
                val entry = list[owner]
                val number = shown[hit.second]
                if (entry.id in found) found[entry.id] = entry.toContact(number)
                else if (room > 0) best.offer(RankedContact(entry, hit.first.ordinal, 0, uses[entry.lookupKey] ?: 0, number), room)
            }
            for (ranked in best) found[ranked.entry.id] = ranked.entry.toContact(ranked.number)
        }
        return found.values.toList()
    }

    fun patched(edits: List<ContactEntry>, gone: Collection<Long>) =
        ContactIndex(LinkedHashMap(entries).apply {
            gone.forEach(::remove)
            edits.forEach { put(it.id, it) }
        })

    private fun byName(query: String, uses: Map<String, Int>): List<ContactEntry> {
        if (query.isEmpty()) return emptyList()
        val best = ArrayList<RankedContact>(MAX_CONTACTS + 1)
        for (entry in list) {
            val hit = entry.searchName.match(query) ?: continue
            best.offer(RankedContact(entry, hit.match.ordinal, hit.at, uses[entry.lookupKey] ?: 0), MAX_CONTACTS)
        }
        return best.map { it.entry }
    }

    private fun byNumber(query: String): Map<Int, Pair<NumberHit, Int>> {
        val best = HashMap<Int, Pair<NumberHit, Int>>()
        var at = digits.indexOf(query)
        while (at >= 0) {
            val form = starts.binarySearch(at).let { if (it < 0) -it - 2 else it }
            val end = if (form + 1 < starts.size) starts[form + 1] - 1 else digits.length - 1
            val hit = when {
                at == starts[form] -> NumberHit.Start
                at + query.length == end -> NumberHit.End
                else -> NumberHit.Inside
            }
            val old = best[owners[form]]
            if (old == null || hit < old.first) best[owners[form]] = hit to form
            at = digits.indexOf(query, at + 1)
        }
        return best
    }
}

class ContactSearch(private val context: Context, private val prefs: Prefs) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()
    private var checkedAt = 0L

    var index by mutableStateOf<ContactIndex?>(null)
        private set

    fun watch(): () -> Unit {
        if (!prefs.contacts || !context.hasContactsPermission()) {
            index = null
            return {}
        }
        val changes = Channel<Unit>(Channel.CONFLATED)
        val observer = object : ContentObserver(null) {
            override fun onChange(selfChange: Boolean) {
                changes.trySend(Unit)
            }
        }
        context.contentResolver.registerContentObserver(ContactsContract.AUTHORITY_URI, true, observer)
        changes.trySend(Unit)
        val job = scope.launch { changes.consumeEach { sync() } }
        return {
            context.contentResolver.unregisterContentObserver(observer)
            job.cancel()
        }
    }

    private suspend fun sync() = lock.withLock {
        val started = System.currentTimeMillis()
        val current = withContext(Dispatchers.Main) { index }
        if (current == null) {
            publish(ContactIndex(read(null).associateBy { it.id }))
        } else {
            val changed = ids(Contacts.CONTENT_URI, Contacts._ID, Contacts.CONTACT_LAST_UPDATED_TIMESTAMP)
            val deleted = ids(DeletedContacts.CONTENT_URI, DeletedContacts.CONTACT_ID, DeletedContacts.CONTACT_DELETED_TIMESTAMP)
            val fresh = if (changed.isEmpty()) emptyList() else read(changed)
            val edits = fresh.filter { current.entries[it.id] != it }
            val gone = (deleted + (changed - fresh.map { it.id }.toSet())).filter { it in current.entries }
            if (edits.isNotEmpty() || gone.isNotEmpty()) publish(current.patched(edits, gone))
        }
        checkedAt = started
    }

    private suspend fun publish(built: ContactIndex) = withContext(Dispatchers.Main) { index = built }

    // Android reports only that contacts changed. These timestamps narrow it down to the contacts involved.
    private fun ids(uri: Uri, idColumn: String, timeColumn: String): Set<Long> =
        context.contentResolver.query(uri, arrayOf(idColumn), "$timeColumn >= ?", arrayOf(checkedAt.toString()), null)?.use { c ->
            buildSet { while (c.moveToNext()) add(c.getLong(0)) }
        } ?: emptySet()

    private fun read(ids: Set<Long>?): List<ContactEntry> {
        val only = ids?.joinToString(",", "(", ")")
        val names = LinkedHashMap<Long, Triple<String, String, Boolean>>()
        context.contentResolver.query(
            Contacts.CONTENT_URI,
            arrayOf(Contacts._ID, Contacts.LOOKUP_KEY, Contacts.DISPLAY_NAME_PRIMARY, Contacts.STARRED),
            only?.let { "${Contacts._ID} IN $it" },
            null, null,
        )?.use { c ->
            while (c.moveToNext()) {
                names[c.getLong(0)] = Triple(c.getString(1) ?: continue, c.getString(2) ?: continue, c.getInt(3) != 0)
            }
        }
        val numbers = HashMap<Long, MutableList<PhoneNumber>>()
        val whatsApp = HashMap<Long, String>()
        context.contentResolver.query(
            Data.CONTENT_URI,
            arrayOf(Data.CONTACT_ID, Data.MIMETYPE, Phone.NUMBER, Phone.NORMALIZED_NUMBER, Data.IS_SUPER_PRIMARY),
            "${Data.MIMETYPE} IN (?, ?)" + (only?.let { " AND ${Data.CONTACT_ID} IN $it" } ?: ""),
            arrayOf(Phone.CONTENT_ITEM_TYPE, WHATSAPP_MIME),
            Data._ID,
        )?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                val number = c.getString(2) ?: continue
                if (c.getString(1) == WHATSAPP_MIME) {
                    whatsApp.putIfAbsent(id, number.substringBefore('@'))
                } else {
                    numbers.getOrPut(id) { mutableListOf() } += PhoneNumber(number, c.getString(3), c.getInt(4) != 0)
                }
            }
        }
        return names.map { (id, name) -> ContactEntry(id, name.first, name.second, numbers[id].orEmpty(), whatsApp[id], name.third) }
    }
}
