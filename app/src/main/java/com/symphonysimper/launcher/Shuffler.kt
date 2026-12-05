package com.symphonysimper.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import androidx.compose.runtime.snapshotFlow
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class Shuffler(private val app: LauncherApp) {
    private val prefs = app.prefs
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val wakeLock = app.getSystemService(PowerManager::class.java)
        .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "launcher:shuffle")
        .apply { setReferenceCounted(false) }

    private var listening = false

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = shuffleIfDue()
    }

    fun start() {
        scope.launch {
            snapshotFlow { prefs.shuffle != Shuffle.Off && prefs.themes.count { it.hasPicture } >= 2 }
                .collect { on ->
                    if (on == listening) return@collect
                    listening = on
                    if (on) {
                        app.registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF), Context.RECEIVER_NOT_EXPORTED)
                    } else {
                        app.unregisterReceiver(screenOff)
                    }
                }
        }
    }

    private fun shuffleIfDue() {
        val now = System.currentTimeMillis()
        if (now - prefs.shuffledAt < prefs.shuffle.hours.hours.inWholeMilliseconds) return
        if (!app.wallpaper.isOurs(Screen.Home)) return
        val next = next() ?: return
        prefs.shuffledAt = now
        prefs.activeThemeId = next
        wakeLock.acquire(WakeTimeout.inWholeMilliseconds)
        scope.launch {
            try {
                app.wallpaper.chooseNow()
            } finally {
                wakeLock.release()
            }
        }
    }

    private fun next(): Int? {
        val active = prefs.activeTheme.id
        val ids = prefs.themes.filter { it.hasPicture && it.id != active }.map { it.id }
        val bag = prefs.shuffleBag.filter { it in ids }.ifEmpty { ids.shuffled() }
        prefs.shuffleBag = bag.drop(1)
        return bag.firstOrNull()
    }

    private companion object {
        val WakeTimeout = 30.seconds
    }
}
