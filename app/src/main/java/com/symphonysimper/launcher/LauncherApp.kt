package com.symphonysimper.launcher

import android.app.Application
import android.app.backup.BackupManager
import android.content.res.Configuration

class LauncherApp : Application() {
    lateinit var prefs: Prefs
        private set
    lateinit var contacts: ContactSearch
        private set
    lateinit var apps: AppRepository
        private set
    lateinit var wallpaper: Wallpaper
        private set
    lateinit var themes: ThemeStore
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        val backup = BackupManager(this)
        prefs = Prefs(getSharedPreferences("launcher", MODE_PRIVATE), backup::dataChanged)
        if (prefs.backedUpAt == 0L) backup.dataChanged()
        themes = ThemeStore(this)
        wallpaper = Wallpaper(this, prefs, themes)
        apps = AppRepository(this, prefs) { wallpaper.look }
        apps.start()
        if (!prefs.themesMigrated) themes.migrate(prefs) { wallpaper.isOurs(Screen.Home) }
        wallpaper.follow()
        Shuffler(this, prefs, themes, wallpaper).start()
        StayAwake.resume(this)
        contacts = ContactSearch(this, prefs)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        apps.onConfigurationChanged(newConfig)
        wallpaper.onConfigurationChanged(newConfig)
    }

    companion object {
        lateinit var instance: LauncherApp
            private set
    }
}
