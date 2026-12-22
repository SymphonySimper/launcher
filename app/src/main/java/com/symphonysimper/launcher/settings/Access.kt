package com.symphonysimper.launcher.settings

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.badgeService
import com.symphonysimper.launcher.hasBadgeAccess
import com.symphonysimper.launcher.hasContactsPermission
import com.symphonysimper.launcher.isHome
import com.symphonysimper.launcher.reconnectBadges
import com.symphonysimper.launcher.startInTask

internal class Access(
    val isDefault: Boolean,
    val badges: Boolean,
    val contacts: Boolean,
    val askHome: () -> Unit,
    val askBadges: () -> Unit,
    val askContacts: () -> Unit,
    val askRestored: () -> Unit,
) {
    private val prefs get() = LauncherApp.instance.prefs
    val badgesOn get() = prefs.badges && badges
    val contactsOn get() = prefs.contacts && contacts
}

@Composable
internal fun rememberAccess(resumes: Int): Access {
    val context = LocalContext.current
    val prefs = LauncherApp.instance.prefs

    LaunchedEffect(resumes, prefs.badges) {
        if (prefs.badges && context.hasBadgeAccess()) context.reconnectBadges()
    }

    // The role dialog needs to know who is asking. It only learns that when started for a result.
    // If it's dismissed, or Android won't show it after two refusals, open the system's home app picker.
    val home = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (!context.isHome()) context.startInTask(Intent(Settings.ACTION_HOME_SETTINGS))
    }
    fun askBadges() {
        context.startInTask(
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, context.badgeService().flattenToString()),
        )
    }
    fun askBadgesIfOn() {
        if (prefs.badges && !context.hasBadgeAccess()) askBadges()
    }
    var badgesNext by rememberSaveable { mutableStateOf(false) }
    val contacts = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        prefs.contacts = it[Manifest.permission.READ_CONTACTS] == true
        if (badgesNext) {
            badgesNext = false
            askBadgesIfOn()
        }
    }
    val contactPermissions = arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE)
    return remember(resumes) {
        Access(
            isDefault = context.isHome(),
            badges = context.hasBadgeAccess(),
            contacts = context.hasContactsPermission(),
            askHome = { home.launch(context.getSystemService(RoleManager::class.java).createRequestRoleIntent(RoleManager.ROLE_HOME)) },
            askBadges = ::askBadges,
            askContacts = { contacts.launch(contactPermissions) },
            askRestored = {
                if (prefs.contacts && !context.hasContactsPermission()) {
                    badgesNext = true
                    contacts.launch(contactPermissions)
                } else {
                    askBadgesIfOn()
                }
            },
        )
    }
}
