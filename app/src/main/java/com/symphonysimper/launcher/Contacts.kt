package com.symphonysimper.launcher

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.Contacts
import android.provider.ContactsContract.Data
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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

suspend fun Context.searchContacts(query: String): List<Contact> = withContext(Dispatchers.IO) { queryContacts(query) }

private const val MIN_NUMBER_DIGITS = 3
private val NUMBER_QUERY = Regex("[0-9+\\-() ]+")

private class Base(val id: Long, val lookup: String, val name: String, val matchedNumber: String?)

private enum class NumberHit { Start, End, Inside }

private fun Context.queryContacts(query: String): List<Contact> {
    if (query.isBlank() || !hasContactsPermission()) return emptyList()
    val bases = LinkedHashMap<Long, Base>()
    contentResolver.query(
        Uri.withAppendedPath(Contacts.CONTENT_FILTER_URI, Uri.encode(query.trim())),
        arrayOf(Contacts._ID, Contacts.LOOKUP_KEY, Contacts.DISPLAY_NAME_PRIMARY),
        null, null, null,
    )?.use { c ->
        while (bases.size < MAX_CONTACTS && c.moveToNext()) {
            val id = c.getLong(0)
            bases[id] = Base(id, c.getString(1) ?: continue, c.getString(2) ?: continue, null)
        }
    }
    val digits = query.filter(Char::isDigit)
    if (query.trim().matches(NUMBER_QUERY) && digits.length >= MIN_NUMBER_DIGITS) {
        for (match in matchNumbers(digits)) {
            val known = bases[match.id]
            if (known != null) bases[match.id] = Base(known.id, known.lookup, known.name, match.matchedNumber)
            else if (bases.size < MAX_CONTACTS) bases[match.id] = match
        }
    }
    if (bases.isEmpty()) return emptyList()

    val phones = HashMap<Long, String>()
    val primary = HashSet<Long>()
    val whatsApp = HashMap<Long, String>()
    val ids = bases.keys.joinToString(",")
    contentResolver.query(
        Data.CONTENT_URI,
        arrayOf(Data.CONTACT_ID, Data.MIMETYPE, Phone.NUMBER, Data.IS_SUPER_PRIMARY),
        "${Data.CONTACT_ID} IN ($ids) AND ${Data.MIMETYPE} IN (?, ?)",
        arrayOf(Phone.CONTENT_ITEM_TYPE, WHATSAPP_MIME),
        null,
    )?.use { c ->
        while (c.moveToNext()) {
            val contactId = c.getLong(0)
            val number = c.getString(2) ?: continue
            if (c.getString(1) == WHATSAPP_MIME) {
                whatsApp.putIfAbsent(contactId, number.substringBefore('@'))
                continue
            }
            val isPrimary = c.getInt(3) != 0
            if (contactId in phones && (!isPrimary || contactId in primary)) continue
            phones[contactId] = number
            if (isPrimary) primary += contactId
        }
    }
    return bases.values.map { b ->
        Contact(b.id, b.lookup, b.name, b.matchedNumber ?: phones[b.id], whatsApp[b.id], b.matchedNumber)
    }
}

// The contacts filter matches only the start of a number, so other positions need a scan.
private fun Context.matchNumbers(digits: String): List<Base> {
    val found = mutableListOf<Pair<NumberHit, Base>>()
    contentResolver.query(
        Phone.CONTENT_URI,
        arrayOf(Phone.CONTACT_ID, Phone.LOOKUP_KEY, Phone.DISPLAY_NAME_PRIMARY, Phone.NUMBER, Phone.NORMALIZED_NUMBER),
        null, null, null,
    )?.use { c ->
        while (c.moveToNext()) {
            val number = c.getString(3) ?: continue
            val forms = listOfNotNull(number, c.getString(4)).map { it.filter(Char::isDigit) }
            val hit = when {
                forms.any { it.startsWith(digits) } -> NumberHit.Start
                forms.any { it.endsWith(digits) } -> NumberHit.End
                forms.any { digits in it } -> NumberHit.Inside
                else -> continue
            }
            found += hit to Base(c.getLong(0), c.getString(1) ?: continue, c.getString(2) ?: continue, number)
        }
    }
    return found.sortedBy { it.first }.map { it.second }.distinctBy { it.id }
}
