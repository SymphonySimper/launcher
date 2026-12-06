package com.symphonysimper.launcher

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.net.toUri

object StayAwake {
    private const val NEVER = Int.MAX_VALUE
    private const val CHANNEL = "stay_awake_status"
    private const val NOTIFICATION_ID = 1

    private val prefs get() = LauncherApp.instance.prefs

    fun isOn(context: Context) = prefs.stayAwake && timeout(context) == NEVER

    fun canTurnOn(context: Context) = Settings.System.canWrite(context)

    fun canNotify(context: Context) =
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun set(context: Context, on: Boolean) {
        if (on) {
            timeout(context).takeIf { it != NEVER }?.let { prefs.savedTimeout = it }
            putTimeout(context, NEVER)
        } else {
            putTimeout(context, prefs.savedTimeout)
        }
        prefs.stayAwake = on
        watchScreenOff(context, on)
        sync(context)
    }

    // Android only tells a running process that the screen went off. A new process can't know
    // whether the phone was locked or rebooted while it was gone.
    fun resume(context: Context) {
        if (isOn(context)) putTimeout(context, prefs.savedTimeout)
        prefs.stayAwake = false
        sync(context)
    }

    fun sync(context: Context) {
        updateNotification(context)
        TileService.requestListeningState(context, ComponentName(context, StayAwakeTile::class.java))
    }

    private fun updateNotification(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (!isOn(context) || !canNotify(context)) {
            manager.cancel(NOTIFICATION_ID)
            return
        }
        // Android hides the status bar icon of silent notifications, so the channel is default
        // importance with no sound or vibration.
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.stay_awake_label), NotificationManager.IMPORTANCE_DEFAULT).apply {
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            },
        )
        val turnOff = PendingIntent.getBroadcast(
            context, 0, Intent(context, StayAwakeOffReceiver::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val icon = Icon.createWithResource(context, R.drawable.ic_stay_awake)
        manager.notify(
            NOTIFICATION_ID,
            Notification.Builder(context, CHANNEL)
                .setSmallIcon(icon)
                .setContentTitle(context.getString(R.string.stay_awake_on))
                .setContentText(context.getString(R.string.stay_awake_until))
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setDeleteIntent(turnOff)
                .addAction(Notification.Action.Builder(icon, context.getString(R.string.turn_off), turnOff).build())
                .build(),
        )
    }

    // Android only sends screen off to receivers registered at run time. So this one lives in the
    // app, and only while Stay awake is on.
    private var screenOff: BroadcastReceiver? = null

    private fun watchScreenOff(context: Context, on: Boolean) {
        val app = context.applicationContext
        screenOff?.let { app.unregisterReceiver(it) }
        screenOff = null
        if (!on) return
        screenOff = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                if (isOn(app)) set(app, false) else {
                    watchScreenOff(app, false)
                    sync(app)
                }
            }
        }.also { app.registerReceiver(it, IntentFilter(Intent.ACTION_SCREEN_OFF), Context.RECEIVER_NOT_EXPORTED) }
    }

    private fun timeout(context: Context) =
        Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, DEFAULT_TIMEOUT)

    private fun putTimeout(context: Context, ms: Int) {
        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, ms)
    }
}

class StayAwakeTile : TileService() {
    override fun onTileAdded() {
        super.onTileAdded()
        LauncherApp.instance.prefs.stayAwakeTileAdded = true
    }

    override fun onTileRemoved() {
        super.onTileRemoved()
        LauncherApp.instance.prefs.stayAwakeTileAdded = false
    }

    override fun onStartListening() {
        super.onStartListening()
        LauncherApp.instance.prefs.stayAwakeTileAdded = true
        if (!StayAwake.isOn(this)) StayAwake.sync(this)
        refresh()
    }

    override fun onClick() {
        super.onClick()
        if (!StayAwake.canTurnOn(this)) {
            openAndCollapse(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, "package:$packageName".toUri()))
            return
        }
        val on = !StayAwake.isOn(this)
        StayAwake.set(this, on)
        refresh()
        val prefs = LauncherApp.instance.prefs
        if (on && !StayAwake.canNotify(this) && !prefs.stayAwakeNotificationsAsked) {
            prefs.stayAwakeNotificationsAsked = true
            openAndCollapse(Intent(this, NotificationPermissionActivity::class.java))
        }
    }

    private fun refresh() {
        val tile = qsTile ?: return
        tile.state = if (StayAwake.isOn(this)) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }

    // Android 14 only takes a PendingIntent here and throws on a plain Intent.
    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openAndCollapse(intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}

class StayAwakeOffReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = StayAwake.set(context, false)
}

class NotificationPermissionActivity : ComponentActivity() {
    private val ask = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        StayAwake.sync(this)
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
