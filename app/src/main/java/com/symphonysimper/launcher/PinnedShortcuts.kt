package com.symphonysimper.launcher

import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.os.UserHandle

class PinnedShortcuts(private val launcherApps: LauncherApps) {
    fun of(users: List<UserHandle>): List<ShortcutInfo> = users.flatMap { query(it).orEmpty() }.filter { it.isEnabled }

    fun remove(shortcut: Shortcut): Boolean {
        val pinned = query(shortcut.user, shortcut.pkg) ?: return false
        return whenAllowed { launcherApps.pinShortcuts(shortcut.pkg, pinned.map { it.id } - shortcut.id, shortcut.user) } != null
    }

    private fun query(user: UserHandle, pkg: String? = null): List<ShortcutInfo>? = whenAllowed {
        launcherApps.getShortcuts(LauncherApps.ShortcutQuery().setPackage(pkg).setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED), user)
    }

    // Android refuses unless we're the default home app, and for a profile that's locked or turned off.
    private fun <T : Any> whenAllowed(ask: () -> T?): T? = try {
        ask()
    } catch (_: SecurityException) {
        null
    } catch (_: IllegalStateException) {
        null
    }
}
