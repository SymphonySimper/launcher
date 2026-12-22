package com.symphonysimper.launcher.settings

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.IntState
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.bottomFloor
import com.symphonysimper.launcher.ui.theme.Elevation
import com.symphonysimper.launcher.ui.theme.Sizes
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal class Notify(private val scope: CoroutineScope, private val state: SnackbarHostState, private val resources: Resources) {
    operator fun invoke(@StringRes message: Int) {
        scope.launch {
            state.currentSnackbarData?.dismiss()
            state.showSnackbar(Notice(resources.getString(message)))
        }
    }
}

private class Notice(override val message: String) : SnackbarVisuals {
    override val actionLabel get() = null
    override val withDismissAction get() = false
    override val duration get() = SnackbarDuration.Short
}

internal val LocalNotify = staticCompositionLocalOf<Notify> { error("No Notify") }
internal val LocalSnackbarLift = staticCompositionLocalOf<MutableIntState> { error("No snackbar lift") }

@Composable
internal fun SnackbarAnchor(content: @Composable () -> Unit) {
    val lift = LocalSnackbarLift.current
    val mine = remember { mutableIntStateOf(0) }
    DisposableEffect(lift) { onDispose { if (lift.intValue == mine.intValue) lift.intValue = 0 } }
    Box(
        Modifier.onGloballyPositioned {
            mine.intValue = (it.findRootCoordinates().size.height - it.boundsInRoot().top).roundToInt()
            lift.intValue = mine.intValue
        },
    ) { content() }
}

@Composable
internal fun NoticeHost(state: SnackbarHostState, lift: IntState, modifier: Modifier) {
    val floor = bottomFloor()
    val place = remember(floor, lift) { NoticeFloor(floor, lift) }
    SnackbarHost(state, modifier.windowInsetsPadding(place)) { data ->
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            shadowElevation = Elevation.Level3,
            modifier = Modifier.padding(horizontal = 16.dp),
        ) {
            Row(
                Modifier.heightIn(min = Sizes.MinTouch).padding(start = 14.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Ic.check, null, Modifier.size(Sizes.Icon))
                Text(data.visuals.message, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

private val NoticeGap = 12.dp

@Stable
private class NoticeFloor(private val floor: WindowInsets, private val lift: IntState) : WindowInsets {
    override fun getLeft(density: Density, layoutDirection: LayoutDirection) = 0

    override fun getTop(density: Density) = 0

    override fun getRight(density: Density, layoutDirection: LayoutDirection) = 0

    override fun getBottom(density: Density) =
        if (lift.intValue == 0) floor.getBottom(density) else lift.intValue + with(density) { NoticeGap.roundToPx() }
}
