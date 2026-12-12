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
    private val shown = HashMap<String, BadgedApp>()
    private val ranking = Ranking()

    override fun onListenerConnected() {
        val active = try { activeNotifications } catch (_: SecurityException) { null } ?: return
        shown.clear()
        active.forEach(::track)
        publish()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        track(sbn)
        publish()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        shown.remove(sbn.key)
        publish()
    }

    override fun onNotificationRankingUpdate(rankingMap: RankingMap) = publish()

    override fun onListenerDisconnected() {
        shown.clear()
        publish()
    }

    private fun track(sbn: StatusBarNotification) {
        if (sbn.isOngoing || sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) shown.remove(sbn.key)
        else shown[sbn.key] = BadgedApp(sbn.packageName, sbn.user)
    }

    private fun publish() {
        val rankings = currentRanking
        Badges.apps = shown.entries.mapNotNullTo(HashSet()) { (key, app) ->
            app.takeIf { rankings.getRanking(key, ranking) && ranking.canShowBadge() }
        }
    }
}

fun Context.hasBadgeAccess() =
    getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(ComponentName(this, BadgeService::class.java))
