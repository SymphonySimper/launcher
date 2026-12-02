package com.symphonysimper.launcher.settings

import android.Manifest
import android.app.NotificationManager
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.symphonysimper.launcher.BadgeService
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.hasContactsPermission
import com.symphonysimper.launcher.isHome
import com.symphonysimper.launcher.startInTask
import kotlinx.coroutines.launch

internal class Access(
    val isDefault: Boolean,
    val badges: Boolean,
    val contacts: Boolean,
    val askHome: () -> Unit,
    val askBadges: () -> Unit,
    val askContacts: () -> Unit,
) {
    private val prefs get() = LauncherApp.instance.prefs
    val badgesOn get() = prefs.badges && badges
    val contactsOn get() = prefs.contacts && contacts
}

@Composable
internal fun rememberAccess(resumes: Int): Access {
    val context = LocalContext.current
    val prefs = LauncherApp.instance.prefs

    // The role dialog needs to know who is asking. It only learns that when started for a result.
    // If it's dismissed, or Android won't show it after two refusals, open the system's home app picker.
    val home = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (!context.isHome()) context.startInTask(Intent(Settings.ACTION_HOME_SETTINGS))
    }
    val contacts = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        prefs.contacts = it[Manifest.permission.READ_CONTACTS] == true
    }
    return remember(resumes) {
        val badgeService = ComponentName(context, BadgeService::class.java)
        Access(
            isDefault = context.isHome(),
            badges = context.getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(badgeService),
            contacts = context.hasContactsPermission(),
            askHome = { home.launch(context.getSystemService(RoleManager::class.java).createRequestRoleIntent(RoleManager.ROLE_HOME)) },
            askBadges = {
                context.startInTask(
                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                        .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, badgeService.flattenToString()),
                )
            },
            askContacts = { contacts.launch(arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE)) },
        )
    }
}
