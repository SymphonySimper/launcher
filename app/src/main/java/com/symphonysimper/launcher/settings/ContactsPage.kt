package com.symphonysimper.launcher.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.WHATSAPP
import com.symphonysimper.launcher.ui.ContactButtonIcon
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.ThemedGlyph
import com.symphonysimper.launcher.ui.theme.Sizes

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
                    SwitchRow(0, 2, { AppLead(WHATSAPP, Ic.chat, ThemedGlyph.App) }, "WhatsApp", prefs.contactWhatsApp, { prefs.contactWhatsApp = it })
                    SwitchRow(1, 2, { AppLead(apps.messaging, Ic.sms, ThemedGlyph.Ours) }, stringResource(R.string.message), prefs.contactMessage, { prefs.contactMessage = it })
                }
                Spacer(Modifier.height(12.dp))
                Group {
                    SwitchRow(0, 1, Ic.palette, stringResource(R.string.themed_contact_buttons), prefs.themedContacts, { prefs.themedContacts = it })
                }
            }
        }
    }
}

@Composable
private fun AppLead(pkg: String?, glyph: ImageVector, themedGlyph: ThemedGlyph) {
    ContactButtonIcon(LauncherApp.instance.apps.ofPackage(pkg), glyph, themedGlyph, Sizes.RowLead, Modifier) { Lead(glyph) }
}

@Composable
internal fun contactsSummary(on: Boolean): String {
    if (!on) return stringResource(R.string.off)
    val prefs = LauncherApp.instance.prefs
    return listOfNotNull(
        "WhatsApp".takeIf { prefs.contactWhatsApp },
        stringResource(R.string.message).takeIf { prefs.contactMessage },
        stringResource(R.string.call),
    ).joinToString(", ")
}
