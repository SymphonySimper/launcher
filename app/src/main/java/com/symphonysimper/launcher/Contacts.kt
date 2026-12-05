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
    override val starred: Boolean,
) : SearchItem {
    override val searchName = SearchName(name)
    override val useKey get() = lookupKey
    val phone get() = (numbers.firstOrNull { it.primary } ?: numbers.firstOrNull())?.shown

    fun toContact(matchedNumber: String?) = Contact(id, lookupKey, name, matchedNumber ?: phone, whatsAppNumber, matchedNumber)
}

private enum class NumberMatch { Start, End, Inside }

private class NumberHit(val match: NumberMatch, val form: Int)

class ContactIndex(val entries: Map<Long, ContactEntry>) {
    private val sortedEntries = entries.values.sortedByName { it.name }
    private val digits: String
    private val starts: IntArray
    private val owners: IntArray
    private val shown: Array<String>

    init {
        val packed = StringBuilder()
        val startList = ArrayList<Int>()
        val ownerList = ArrayList<Int>()
        val shownList = ArrayList<String>()
        sortedEntries.forEachIndexed { owner, entry ->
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

    fun search(query: String, uses: UseCounts): List<Contact> {
        val found = LinkedHashMap<Long, Contact>()
        for (entry in bestNameMatches(sortedEntries, query, uses, MAX_CONTACTS)) found[entry.id] = entry.toContact(null)
        val trimmed = query.trim()
        val queryDigits = trimmed.filter(Char::isDigit)
        if (trimmed.matches(NUMBER_QUERY) && queryDigits.length >= MIN_NUMBER_DIGITS) {
            val best = BestMatches<Int>(MAX_CONTACTS - found.size)
            for ((owner, hit) in bestNumberHits(queryDigits)) {
                val entry = sortedEntries[owner]
                if (entry.id in found) found[entry.id] = entry.toContact(shown[hit.form])
                else if (best.canTake(hit.match)) best.offer(RankedMatch(hit.form, hit.match, at = 0, uses[entry], entry.starred, order = owner))
            }
            for (form in best.items()) {
                val entry = sortedEntries[owners[form]]
                found[entry.id] = entry.toContact(shown[form])
            }
        }
        return found.values.toList()
    }

    fun patched(edits: List<ContactEntry>, gone: Collection<Long>) =
        ContactIndex(LinkedHashMap(entries).apply {
            gone.forEach(::remove)
            edits.forEach { put(it.id, it) }
        })

    private fun bestNumberHits(query: String): Map<Int, NumberHit> {
        val best = HashMap<Int, NumberHit>()
        var at = digits.indexOf(query)
        while (at >= 0) {
            val form = starts.binarySearch(at).let { if (it < 0) -it - 2 else it }
            val end = if (form + 1 < starts.size) starts[form + 1] - 1 else digits.length - 1
            val match = when {
                at == starts[form] -> NumberMatch.Start
                at + query.length == end -> NumberMatch.End
                else -> NumberMatch.Inside
            }
            val old = best[owners[form]]
            if (old == null || match < old.match) best[owners[form]] = NumberHit(match, form)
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
            null,
            Contacts.DISPLAY_NAME_PRIMARY,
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
