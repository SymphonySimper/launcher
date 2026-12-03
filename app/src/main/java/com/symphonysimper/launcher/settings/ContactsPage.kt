package com.symphonysimper.launcher.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.WHATSAPP
import com.symphonysimper.launcher.ui.Ic

@Composable
internal fun ContactsPage(resumes: Int, onBack: () -> Unit) {
    val prefs = LauncherApp.instance.prefs
    val apps = LauncherApp.instance.apps
    val access = rememberAccess(resumes)
    PageScaffold(stringResource(R.string.contacts), onBack) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Group {
                SwitchRow(0, 1, Ic.person, stringResource(R.string.contacts_in_search), access.contactsOn, { on ->
                    if (on && !access.contacts) access.askContacts() else prefs.contacts = on
                })
            }
            if (access.contactsOn) {
                Group(stringResource(R.string.contact_buttons)) {
                    SwitchRow(0, 3, { Lead(WHATSAPP, Ic.chat) }, "WhatsApp", prefs.contactWhatsApp, { prefs.contactWhatsApp = it })
                    SwitchRow(1, 3, { Lead(apps.messaging, Ic.sms) }, stringResource(R.string.message), prefs.contactMessage, { prefs.contactMessage = it })
                    SwitchRow(2, 3, { Lead(apps.dialer, Ic.phone) }, stringResource(R.string.call), prefs.contactCall, { prefs.contactCall = it })
                }
            }
        }
    }
}

@Composable
internal fun contactsSummary(on: Boolean): String {
    if (!on) return stringResource(R.string.off)
    val prefs = LauncherApp.instance.prefs
    val buttons = listOfNotNull(
        "WhatsApp".takeIf { prefs.contactWhatsApp },
        stringResource(R.string.message).takeIf { prefs.contactMessage },
        stringResource(R.string.call).takeIf { prefs.contactCall },
    )
    return if (buttons.isEmpty()) stringResource(R.string.no_buttons) else buttons.joinToString(", ")
}
