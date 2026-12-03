package com.symphonysimper.launcher.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object Badges {
    var packages by mutableStateOf<Set<String>>(emptySet())
}
