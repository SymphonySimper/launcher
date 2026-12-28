package com.symphonysimper.launcher

import android.content.ComponentName
import android.content.pm.LauncherApps
import android.graphics.Rect
import android.os.Bundle
import android.os.UserHandle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap

sealed class App(
    val key: String,
    val component: ComponentName,
    val user: UserHandle,
    val label: String,
    val inPrivateSpace: Boolean,
) : SearchItem {
    var picture by mutableStateOf<Picture?>(null)
    val pkg: String get() = component.packageName
    override val searchName = SearchName(label)
    override val useKey get() = key
    abstract val owner: App?
    abstract val showsBadge: Boolean

    abstract fun start(launcherApps: LauncherApps, source: Rect?, options: Bundle?)
}

class InstalledApp(key: String, component: ComponentName, user: UserHandle, label: String, inPrivateSpace: Boolean) :
    App(key, component, user, label, inPrivateSpace) {
    override val owner get() = null
    override val showsBadge get() = true

    override fun start(launcherApps: LauncherApps, source: Rect?, options: Bundle?) =
        launcherApps.startMainActivity(component, user, source, options)
}

class Shortcut(
    key: String,
    val id: String,
    override val owner: App?,
    component: ComponentName,
    user: UserHandle,
    label: String,
    inPrivateSpace: Boolean,
) : App(key, component, user, label, inPrivateSpace) {
    override val showsBadge get() = false

    override fun start(launcherApps: LauncherApps, source: Rect?, options: Bundle?) =
        launcherApps.startShortcut(pkg, id, source, options, user)
}

data class Picture(val image: ImageBitmap, val kind: Kind, val cutPlate: ImageBitmap? = null) {
    enum class Kind { FullColor, Monochrome }
}
