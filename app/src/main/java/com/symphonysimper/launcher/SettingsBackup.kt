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
        val settings = LauncherApp.instance.prefs.toJson().toByteArray()
        val hash = settings.contentHashCode()
        val backedUp = oldState?.let { runCatching { DataInputStream(FileInputStream(it.fileDescriptor)).readInt() }.getOrNull() }
        if (hash != backedUp) {
            data.writeEntityHeader(SETTINGS_KEY, settings.size)
            data.writeEntityData(settings, settings.size)
        }
        DataOutputStream(FileOutputStream(newState.fileDescriptor)).writeInt(hash)
    }

    override fun onRestore(data: BackupDataInput, appVersionCode: Int, newState: ParcelFileDescriptor) {
        while (data.readNextHeader()) {
            if (data.key != SETTINGS_KEY) {
                data.skipEntityData()
                continue
            }
            val settings = ByteArray(data.dataSize)
            data.readEntityData(settings, 0, settings.size)
            runCatching { LauncherApp.instance.prefs.fromJson(String(settings)) }
        }
    }
}

private const val SETTINGS_KEY = "settings"
