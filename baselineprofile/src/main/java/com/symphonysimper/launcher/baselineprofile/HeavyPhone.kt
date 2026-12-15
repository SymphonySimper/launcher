package com.symphonysimper.launcher.baselineprofile

import android.content.ContentProviderOperation
import android.content.ContentProviderOperation.newInsert
import android.os.Build
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import android.provider.ContactsContract.Contacts
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.RawContacts
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.random.Random

private const val CONTACTS = 3_000
private const val INSERTS_PER_BATCH = 400
private const val WHATSAPP = "com.whatsapp"
private const val WHATSAPP_PROFILE = "vnd.android.cursor.item/vnd.com.whatsapp.profile"

private val FirstNames =
    "Ravi Priya Rajesh Kavya Anand Meena Suresh Lakshmi Karthik Divya Senthil Deepa Arjun Nithya Vijay Fátima José Zoë Bala".split(" ")
private val LastNames =
    "Kumar Raman Shankar Iyer Nair Reddy Patel Sharma Menon Pillai Fernandes D'Souza Electrician Plumber Office Uncle Aunty School".split(" ")

/** Makes the emulator that `just bench` starts as full as a heavy user's phone. A light one hides slow code. */
@RunWith(AndroidJUnit4::class)
class HeavyPhone {
    @Test
    fun addContacts() {
        check(Build.HARDWARE == "ranchu") { "This adds thousands of made-up contacts, so it only runs on an emulator" }
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val resolver = instrumentation.context.contentResolver
        instrumentation.uiAutomation.adoptShellPermissionIdentity()
        val random = Random(5)
        val inserts = ArrayList<ContentProviderOperation>()
        fun flush() {
            resolver.applyBatch(ContactsContract.AUTHORITY, inserts)
            inserts.clear()
        }
        fun add(account: String?, vararg details: Pair<String, String>) {
            val contact = inserts.size
            inserts += newInsert(RawContacts.CONTENT_URI)
                .withValue(RawContacts.ACCOUNT_TYPE, account)
                .withValue(RawContacts.ACCOUNT_NAME, account)
                .build()
            details.mapTo(inserts) { (type, value) ->
                newInsert(Data.CONTENT_URI)
                    .withValueBackReference(Data.RAW_CONTACT_ID, contact)
                    .withValue(Data.MIMETYPE, type)
                    .withValue(Data.DATA1, value)
                    .build()
            }
        }
        repeat(CONTACTS) { n ->
            val name = StructuredName.CONTENT_ITEM_TYPE to "${FirstNames.random(random)} ${LastNames.random(random)} $n"
            val number = "9${random.nextInt(100_000_000, 999_999_999)}"
            add(null, name, Phone.CONTENT_ITEM_TYPE to number)
            if (n % 2 == 0) add(WHATSAPP, name, Phone.CONTENT_ITEM_TYPE to number, WHATSAPP_PROFILE to "91$number@s.whatsapp.net")
            if (inserts.size > INSERTS_PER_BATCH) flush()
        }
        flush()
        val added = resolver.query(Contacts.CONTENT_URI, arrayOf(Contacts._ID), null, null)!!.use { it.count }
        check(added >= CONTACTS) { "Expected $CONTACTS contacts, found $added" }
    }
}
