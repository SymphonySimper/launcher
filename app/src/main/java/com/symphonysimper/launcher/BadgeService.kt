package com.symphonysimper.launcher

import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.symphonysimper.launcher.ui.BadgedApp
import com.symphonysimper.launcher.ui.Badges

class BadgeService : NotificationListenerService() {
    override fun onListenerConnected() = refresh()
    override fun onNotificationPosted(sbn: StatusBarNotification) = refresh()
    override fun onNotificationRemoved(sbn: StatusBarNotification) = refresh()
    override fun onListenerDisconnected() {
        Badges.apps = emptySet()
    }

    private fun refresh() {
        val active = try { activeNotifications } catch (_: SecurityException) { null } ?: return
        Badges.apps = active
            .filter { !it.isOngoing && it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0 }
            .mapTo(HashSet()) { BadgedApp(it.packageName, it.user) }
    }
}

fun Context.hasBadgeAccess() =
    getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(ComponentName(this, BadgeService::class.java))
