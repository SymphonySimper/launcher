package com.symphonysimper.launcher

import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.runtime.snapshotFlow
import com.symphonysimper.launcher.ui.BadgedApp
import com.symphonysimper.launcher.ui.Badges
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BadgeService : NotificationListenerService() {
    private val shown = HashMap<String, BadgedApp>()
    private val ranking = Ranking()
    private val scope = MainScope()
    private var waitingForOff: Job? = null

    override fun onListenerConnected() {
        val prefs = LauncherApp.instance.prefs
        waitingForOff?.cancel()
        waitingForOff = scope.launch {
            snapshotFlow { prefs.badges }.first { !it }
            requestUnbind()
        }
        if (!prefs.badges) return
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
        waitingForOff?.cancel()
        shown.clear()
        publish()
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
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

fun Context.badgeService() = ComponentName(this, BadgeService::class.java)

fun Context.hasBadgeAccess() =
    getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(badgeService())

suspend fun Context.reconnectWhenBadgesTurnOn(prefs: Prefs) =
    snapshotFlow { prefs.badges }.drop(1).filter { it }.collect { NotificationListenerService.requestRebind(badgeService()) }
