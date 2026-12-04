package com.symphonysimper.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.PowerManager
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class Shuffler(
    private val context: Context,
    private val prefs: Prefs,
    private val store: ThemeStore,
    private val wallpaper: Wallpaper,
) : SharedPreferences.OnSharedPreferenceChangeListener {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val wakeLock = context.getSystemService(PowerManager::class.java)
        .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "launcher:shuffle")
        .apply { setReferenceCounted(false) }
    private var listening = false

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = maybeShuffle()
    }

    fun start() {
        prefs.sp.registerOnSharedPreferenceChangeListener(this)
        follow()
    }

    override fun onSharedPreferenceChanged(sp: SharedPreferences?, key: String?) {
        if (key == SHUFFLE_KEY) follow()
    }

    private fun follow() {
        val on = prefs.shuffle != Shuffle.Off
        if (on == listening) return
        listening = on
        if (on) {
            context.registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF), Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.unregisterReceiver(screenOff)
        }
    }

    private fun maybeShuffle() {
        if (prefs.shuffle == Shuffle.Off) return
        if (System.currentTimeMillis() - prefs.shuffledAt < prefs.shuffle.hours.hours.inWholeMilliseconds) return
        wakeLock.acquire(WakeTimeout.inWholeMilliseconds)
        scope.launch {
            try {
                if (wallpaper.isOurs(Screen.Home)) next()?.let { wallpaper.apply(it) }
            } finally {
                wakeLock.release()
            }
        }
    }

    private suspend fun next(): Theme? {
        val themes = store.load()
        val active = prefs.activeTheme?.id
        val ids = themes.mapTo(LinkedHashSet()) { it.id }
        val bag = prefs.shuffleBag.filter { it in ids && it != active }.ifEmpty { (ids - setOfNotNull(active)).shuffled() }
        val id = bag.firstOrNull() ?: return null
        prefs.shuffleBag = bag.drop(1)
        return themes.first { it.id == id }
    }

    private companion object {
        const val SHUFFLE_KEY = "shuffle"
        val WakeTimeout = 30.seconds
    }
}
