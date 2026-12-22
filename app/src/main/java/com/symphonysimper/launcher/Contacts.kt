package com.symphonysimper.launcher

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.graphics.ImageDecoder
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.Contacts
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.DeletedContacts
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class Contact(
    val id: Long,
    val lookupKey: String,
    val name: String,
    val phone: String?,
    val whatsAppNumber: String?,
    override val starred: Boolean,
    val photoId: Long?,
) : SearchItem {
    override val searchName = SearchName(name)
    override val useKey get() = lookupKey
}

fun Context.hasContactsPermission() =
    checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

private const val MAX_CONTACTS = 4
private const val CACHED_PHOTOS = 16

class ContactIndex(val entries: Map<Long, Contact>) {
    private val sortedEntries = entries.values.sortedByName { it.name }

    fun search(query: String, uses: UseCounts): List<Contact> = bestNameMatches(sortedEntries, query, uses, MAX_CONTACTS, loosest = Match.Initials)

    fun patched(edits: List<Contact>, gone: Collection<Long>) =
        ContactIndex(LinkedHashMap(entries).apply {
            gone.forEach(::remove)
            edits.forEach { put(it.id, it) }
        })
}

private class Named(val id: Long, val lookupKey: String, val name: String, val starred: Boolean, val photoId: Long?)

private data class PhotoKey(val id: Long, val size: Int)

private data class Numbers(val phones: Map<Long, String>, val whatsApp: Map<Long, String>)

class ContactSearch(private val context: Context, private val prefs: Prefs) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()
    private var checkedAt = 0L

    var index by mutableStateOf<ContactIndex?>(null)
        private set

    private val photos = LruCache<PhotoKey, ImageBitmap>(CACHED_PHOTOS)

    fun cachedPhoto(contact: Contact, size: Int): ImageBitmap? = contact.photoId?.let { photos[PhotoKey(it, size)] }

    suspend fun photo(contact: Contact, size: Int): ImageBitmap? {
        val key = PhotoKey(contact.photoId ?: return null, size)
        photos[key]?.let { return it }
        val uri = Uri.withAppendedPath(ContentUris.withAppendedId(Contacts.CONTENT_URI, contact.id), Contacts.Photo.CONTENT_DIRECTORY)
        return withContext(Dispatchers.IO) {
            runCatching {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                    if (info.size.width > size) decoder.setTargetSize(size, size * info.size.height / info.size.width)
                }.asImageBitmap()
            }.getOrNull()
        }?.also { photos.put(key, it) }
    }

    private val allowed get() = prefs.contacts && context.hasContactsPermission()

    // Android can start the process long before home is opened, to connect the notification listener.
    fun preload() {
        if (allowed) scope.launch { sync() }
    }

    fun watch(): () -> Unit {
        if (!allowed) {
            index = null
            photos.evictAll()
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
        val current = index
        if (current == null) {
            traced("contacts") { publish(ContactIndex(read(null).associateBy { it.id })) }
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

    private suspend fun publish(built: ContactIndex) {
        currentCoroutineContext().ensureActive()
        index = built
    }

    // Android reports only that contacts changed. These timestamps narrow it down to the contacts involved.
    private fun ids(uri: Uri, idColumn: String, timeColumn: String): Set<Long> =
        context.contentResolver.query(uri, arrayOf(idColumn), "$timeColumn >= ?", arrayOf(checkedAt.toString()), null)?.use { c ->
            buildSet { while (c.moveToNext()) add(c.getLong(0)) }
        } ?: emptySet()

    private suspend fun read(ids: Set<Long>?): List<Contact> = coroutineScope {
        val only = ids?.joinToString(",", "(", ")")
        val numbers = async { readNumbers(only) }
        val named = readNames(only)
        val (phones, whatsApp) = numbers.await()
        named.map { Contact(it.id, it.lookupKey, it.name, phones[it.id], whatsApp[it.id], it.starred, it.photoId) }
    }

    private fun readNames(only: String?): List<Named> = buildList {
        context.contentResolver.query(
            Contacts.CONTENT_URI,
            arrayOf(Contacts._ID, Contacts.LOOKUP_KEY, Contacts.DISPLAY_NAME_PRIMARY, Contacts.STARRED, Contacts.PHOTO_ID),
            only?.let { "${Contacts._ID} IN $it" },
            null,
            Contacts.DISPLAY_NAME_PRIMARY,
        )?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                val photoId = if (c.isNull(4)) null else c.getLong(4)
                add(Named(id, c.getString(1) ?: continue, c.getString(2) ?: continue, c.getInt(3) != 0, photoId))
            }
        }
    }

    private fun readNumbers(only: String?): Numbers {
        val phones = HashMap<Long, String>()
        val primaries = HashSet<Long>()
        val whatsApp = HashMap<Long, String>()
        context.contentResolver.query(
            Data.CONTENT_URI,
            arrayOf(Data.CONTACT_ID, Data.MIMETYPE, Phone.NUMBER, Data.IS_SUPER_PRIMARY),
            "${Data.MIMETYPE} IN (?, ?)" + (only?.let { " AND ${Data.CONTACT_ID} IN $it" } ?: ""),
            arrayOf(Phone.CONTENT_ITEM_TYPE, WHATSAPP_MIME),
            Data._ID,
        )?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                val number = c.getString(2) ?: continue
                if (c.getString(1) == WHATSAPP_MIME) {
                    whatsApp.putIfAbsent(id, number.substringBefore('@'))
                } else if (c.getInt(3) != 0 && primaries.add(id)) {
                    phones[id] = number
                } else if (id !in primaries) {
                    phones.putIfAbsent(id, number)
                }
            }
        }
        return Numbers(phones, whatsApp)
    }
}
