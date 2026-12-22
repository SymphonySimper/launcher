package com.symphonysimper.launcher.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.ui.Ic

@Composable
internal fun ContactsPage(resumes: Int, onBack: () -> Unit) {
    val prefs = LauncherApp.instance.prefs
    val access = rememberAccess(resumes)
    PageScaffold(stringResource(R.string.contacts), onBack) {
        Group {
            row {
                SwitchRow(it, Ic.person, stringResource(R.string.contacts_in_search), access.contactsOn, { on ->
                    if (on && !access.contacts) access.askContacts() else prefs.contacts = on
                })
            }
        }
        if (access.contactsOn) {
            Group(stringResource(R.string.contact_buttons)) {
                row { SwitchRow(it, Ic.whatsApp, "WhatsApp", prefs.contactWhatsApp, { on -> prefs.contactWhatsApp = on }) }
                row { SwitchRow(it, Ic.sms, stringResource(R.string.message), prefs.contactMessage, { on -> prefs.contactMessage = on }) }
                row { SwitchRow(it, Ic.phone, stringResource(R.string.call), prefs.contactCall, { on -> prefs.contactCall = on }) }
            }
        }
    }
}
