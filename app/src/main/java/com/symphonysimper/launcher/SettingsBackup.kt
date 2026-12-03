package com.symphonysimper.launcher

import android.app.backup.BackupAgent
import android.app.backup.BackupDataInput
import android.app.backup.BackupDataOutput
import android.os.ParcelFileDescriptor
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.FileInputStream
import java.io.FileOutputStream

class SettingsBackup : BackupAgent() {
    override fun onBackup(oldState: ParcelFileDescriptor?, data: BackupDataOutput, newState: ParcelFileDescriptor) {
        val prefs = LauncherApp.instance.prefs
        val settings = prefs.toJson().toByteArray()
        val hash = settings.contentHashCode()
        val backedUp = oldState?.let { runCatching { DataInputStream(FileInputStream(it.fileDescriptor)).readInt() }.getOrNull() }
        if (hash != backedUp) {
            data.writeEntityHeader(SETTINGS_KEY, settings.size)
            data.writeEntityData(settings, settings.size)
        }
        DataOutputStream(FileOutputStream(newState.fileDescriptor)).writeInt(hash)
        if (data.transportFlags and FLAG_DEVICE_TO_DEVICE_TRANSFER == 0) {
            prefs.backedUpAt = System.currentTimeMillis()
            prefs.backedUpHash = hash
        }
    }

    override fun onRestore(data: BackupDataInput, appVersionCode: Int, newState: ParcelFileDescriptor) {
        while (data.readNextHeader()) {
            if (data.key != SETTINGS_KEY) {
                data.skipEntityData()
                continue
            }
            val settings = ByteArray(data.dataSize)
            data.readEntityData(settings, 0, settings.size)
            val prefs = LauncherApp.instance.prefs
            runCatching { prefs.fromJson(String(settings)) }.onSuccess { prefs.restoredFromAccount = true }
        }
    }
}

private const val SETTINGS_KEY = "settings"
