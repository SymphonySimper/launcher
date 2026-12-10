package com.symphonysimper.launcher.ui

import android.os.UserHandle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

data class BadgedApp(val pkg: String, val user: UserHandle)

object Badges {
    var apps by mutableStateOf<Set<BadgedApp>>(emptySet())
}
