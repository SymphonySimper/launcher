package com.symphonysimper.launcher.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.WHATSAPP
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.Lead

@Composable
internal fun ContactsPage(resumes: Int, onBack: () -> Unit) {
    val prefs = LauncherApp.instance.prefs
    val access = rememberAccess(resumes)
    PageScaffold(stringResource(R.string.contacts), onBack) {
        Group {
            SwitchRow(0, 1, Ic.person, stringResource(R.string.contacts_in_search), access.contactsOn, { on ->
                if (on && !access.contacts) access.askContacts() else prefs.contacts = on
            })
        }
        if (access.contactsOn) {
            Group(stringResource(R.string.contact_buttons)) {
                SwitchRow(0, 3, { Lead(WHATSAPP, Ic.chat) }, "WhatsApp", prefs.contactWhatsApp, { prefs.contactWhatsApp = it })
                SwitchRow(1, 3, Ic.sms, stringResource(R.string.message), prefs.contactMessage, { prefs.contactMessage = it })
                SwitchRow(2, 3, Ic.phone, stringResource(R.string.call), prefs.contactCall, { prefs.contactCall = it })
            }
        }
    }
}
