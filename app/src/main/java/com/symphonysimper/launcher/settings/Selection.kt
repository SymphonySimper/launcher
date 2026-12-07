package com.symphonysimper.launcher.settings

import com.symphonysimper.launcher.ui.theme.accent
import com.symphonysimper.launcher.ui.theme.onAccent
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.IconShape

@Stable
internal class Selection<K : Any>(initial: Set<K>) {
    var keys by mutableStateOf(initial)
        private set

    private var all by mutableStateOf(emptySet<K>())

    val active get() = keys.isNotEmpty()

    operator fun contains(key: K) = key in keys

    fun toggle(key: K) {
        keys = if (key in keys) keys - key else keys + key
    }

    fun clear() {
        keys = emptySet()
    }

    fun selectAll() {
        keys = all
    }

    fun within(valid: Set<K>) {
        all = valid
        if (!valid.containsAll(keys)) keys = keys intersect valid
    }
}

@Composable
internal fun <K : Any> rememberSelection(valid: Set<K>): Selection<K> {
    val selection = rememberSaveable(
        saver = listSaver<Selection<K>, K>(save = { it.keys.toList() }, restore = { Selection(it.toSet()) }),
    ) { Selection(emptySet()) }
    LaunchedEffect(valid) { selection.within(valid) }
    return selection
}

@Composable
internal fun <K : Any> Modifier.selectableRow(selection: Selection<K>, key: K, onClickLabel: String, onClick: () -> Unit): Modifier {
    val chosen = key in selection
    return semantics { if (selection.active) selected = chosen }
        .combinedClickable(
            onClickLabel = if (selection.active) stringResource(R.string.select) else onClickLabel,
            role = Role.Button,
            onLongClickLabel = stringResource(R.string.select),
            onLongClick = { selection.toggle(key) },
            onClick = { if (selection.active) selection.toggle(key) else onClick() },
        )
}

@Composable
internal fun SelectedMark(modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(modifier.background(colors.accent, IconShape), contentAlignment = Alignment.Center) {
        Icon(Ic.check, null, tint = colors.onAccent)
    }
}
