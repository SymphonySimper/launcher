package com.symphonysimper.launcher

import android.app.Application
import android.content.res.Configuration
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

class LauncherApp : Application() {
    lateinit var prefs: Prefs
        private set
    lateinit var contacts: ContactSearch
        private set
    lateinit var apps: AppRepository
        private set
    lateinit var wallpaper: Wallpaper
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        prefs = Prefs(getSharedPreferences("launcher", MODE_PRIVATE))
        wallpaper = Wallpaper(this, prefs)
        apps = AppRepository(this, prefs)
        apps.start()
        contacts = ContactSearch(this, prefs)
        contacts.preload()
        MainScope().launch { reconnectWhenBadgesTurnOn(prefs) }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        apps.onConfigurationChanged(newConfig)
    }

    companion object {
        lateinit var instance: LauncherApp
            private set
    }
}
