package com.symphonysimper.launcher.settings

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.ui.theme.Sizes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal class NoticeAction(@param:StringRes val label: Int, val run: () -> Unit)

internal class Notify(private val scope: CoroutineScope, private val state: SnackbarHostState, private val resources: Resources) {
    operator fun invoke(@StringRes message: Int, action: NoticeAction? = null) = invoke(resources.getString(message), action)

    operator fun invoke(message: String, action: NoticeAction? = null) {
        scope.launch {
            state.currentSnackbarData?.dismiss()
            val result = state.showSnackbar(Notice(message, action?.label?.let(resources::getString)))
            if (result == SnackbarResult.ActionPerformed) action?.run?.invoke()
        }
    }
}

private class Notice(override val message: String, override val actionLabel: String?) : SnackbarVisuals {
    override val withDismissAction get() = false
    override val duration get() = if (actionLabel == null) SnackbarDuration.Short else SnackbarDuration.Long
}

internal val LocalNotify = staticCompositionLocalOf<Notify> { error("No Notify") }
internal val LocalSnackbarLift = staticCompositionLocalOf<MutableIntState> { error("No snackbar lift") }

@Composable
internal fun SnackbarAnchor(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val lift = LocalSnackbarLift.current
    val mine = remember { mutableIntStateOf(0) }
    DisposableEffect(lift) { onDispose { if (lift.intValue == mine.intValue) lift.intValue = 0 } }
    Box(
        modifier.onGloballyPositioned {
            mine.intValue = (it.findRootCoordinates().size.height - it.boundsInRoot().top).roundToInt()
            lift.intValue = mine.intValue
        },
    ) { content() }
}

@Composable
internal fun NoticeHost(state: SnackbarHostState, lift: Int, modifier: Modifier) {
    val place = if (lift == 0) {
        Modifier.windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)).padding(bottom = Sizes.ThumbLift)
    } else {
        Modifier.padding(bottom = with(LocalDensity.current) { lift.toDp() } + NoticeGap)
    }
    SnackbarHost(state, modifier.then(place)) { Snackbar(it, Modifier.padding(horizontal = 16.dp)) }
}

private val NoticeGap = 12.dp
