package com.symphonysimper.launcher.settings

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.ui.Ic

class Setting internal constructor(@StringRes val title: Int, val icon: ImageVector, internal val page: Page)

val SearchableSettings = listOf(
    Setting(R.string.settings_label, Ic.tune, Page.Main),
    Setting(R.string.wallpaper_style, Ic.palette, Page.Style),
    Setting(R.string.wallpaper, Ic.image, Page.Wallpaper),
    Setting(R.string.colors, Ic.palette, Page.Style),
    Setting(R.string.themed_dock, Ic.dock, Page.Style),
    Setting(R.string.themed_drawer, Ic.apps, Page.Style),
    Setting(R.string.layout_size, Ic.home, Page.Style),
    Setting(R.string.dock, Ic.dock, Page.Dock),
    Setting(R.string.hidden_apps, Ic.hide, Page.Hidden),
    Setting(R.string.notification_badges, Ic.bell, Page.Main),
    Setting(R.string.portrait_only, Ic.portrait, Page.Main),
    Setting(R.string.haptics, Ic.vibration, Page.Main),
    Setting(R.string.search_engine, Ic.globe, Page.Engine),
    Setting(R.string.contacts_in_search, Ic.person, Page.Contacts),
    Setting(R.string.stay_awake_label, Ic.coffee, Page.Main),
    Setting(R.string.backup, Ic.cloudDone, Page.Main),
    Setting(R.string.back_up_settings, Ic.download, Page.Main),
    Setting(R.string.restore_settings, Ic.upload, Page.Main),
    Setting(R.string.reset_settings, Ic.restore, Page.Main),
)
