package com.symphonysimper.launcher

import android.app.Application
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
    lateinit var pictures: ThemePictures
        private set
    lateinit var themes: ThemeLibrary
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        prefs = Prefs(getSharedPreferences("launcher", MODE_PRIVATE))
        pictures = ThemePictures(this)
        wallpaper = Wallpaper(this, prefs, pictures)
        themes = ThemeLibrary(this)
        themes.ensureOne()
        apps = AppRepository(this, prefs) { wallpaper.look }
        apps.start()
        wallpaper.follow()
        StayAwake.resume(this)
        Shuffler(this).start()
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
