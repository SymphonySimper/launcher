package com.symphonysimper.launcher.settings

import com.symphonysimper.launcher.ui.theme.highlight
import com.symphonysimper.launcher.ui.theme.raised
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.MAX_DOCK
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.theme.Elevation
import com.symphonysimper.launcher.ui.theme.Sizes

private class DockReorder(initial: List<String>, private val list: LazyListState, private val save: (List<String>) -> Unit) {
    val order = initial.toMutableStateList()
    var dragging by mutableStateOf<String?>(null)
        private set
    var offset by mutableFloatStateOf(0f)
        private set

    fun start(key: String) {
        dragging = key
        offset = 0f
    }

    fun move(dy: Float) {
        val key = dragging ?: return
        offset += dy
        val items = list.layoutInfo.visibleItemsInfo
        val current = items.firstOrNull { it.key == key } ?: return
        val center = current.offset + offset + current.size / 2
        val target = items.firstOrNull { it.key != key && it.key in order && center.toInt() in it.offset until it.offset + it.size }
            ?: return
        order.add(order.indexOf(target.key), order.removeAt(order.indexOf(key)))
        offset += current.offset - target.offset
    }

    fun end() {
        if (dragging == null) return
        dragging = null
        offset = 0f
        save(order.toList())
    }

    fun step(key: String, by: Int): Boolean {
        val to = order.indexOf(key) + by
        if (to !in order.indices) return false
        order.remove(key)
        order.add(to, key)
        save(order.toList())
        return true
    }

    fun remove(key: String) {
        order.remove(key)
        save(order.toList())
    }
}

@Composable
private fun Modifier.movable(at: Int, count: Int, move: (Int) -> Boolean): Modifier {
    val place = stringResource(R.string.dock_position, at + 1, count)
    val up = CustomAccessibilityAction(stringResource(R.string.move_up)) { move(-1) }
    val down = CustomAccessibilityAction(stringResource(R.string.move_down)) { move(1) }
    return semantics(mergeDescendants = true) {
        stateDescription = place
        customActions = listOfNotNull(up.takeIf { at > 0 }, down.takeIf { at < count - 1 })
    }
}

private val LiftedShape = RoundedCornerShape(16.dp)

@Composable
internal fun DockPage(onBack: () -> Unit, arrivals: Arrivals, onAdd: () -> Unit) {
    val repo = LauncherApp.instance.apps
    val list = rememberLazyListState()
    val drag = remember(repo.all) { DockReorder(repo.dock, list) { repo.dock = it } }
    val order = drag.order
    val arrival = rememberArrival(arrivals, list, order::indexOf)
    val motion = MaterialTheme.motionScheme

    ListPageScaffold(
        stringResource(R.string.dock),
        onBack,
        bottom = { BottomButton(Ic.add, stringResource(R.string.add_app), onClick = onAdd) },
        bottomShown = order.size < MAX_DOCK,
        state = list,
    ) {
        itemsIndexed(order, key = { _, key -> key }) { i, key ->
            val app = repo.find(key) ?: return@itemsIndexed
            val isDragged = drag.dragging == key
            val lift by animateFloatAsState(if (isDragged) 1f else 0f, motion.fastSpatialSpec(), label = "lift")
            EditRow(
                app,
                stringResource(R.string.remove_app, app.label),
                { drag.remove(key) },
                ListItemDefaults.segmentedShapes(i, order.size).shape,
                MaterialTheme.colorScheme.run { if (isDragged) highlight else raised },
                Modifier
                    .movable(i, order.size) { drag.step(key, it) }
                    .animateItem(placementSpec = if (isDragged) null else motion.defaultSpatialSpec())
                    .zIndex(if (isDragged) 1f else 0f)
                    .graphicsLayer {
                        translationY = if (isDragged) drag.offset else 0f
                        scaleX = 1f + 0.03f * lift
                        scaleY = scaleX
                        shadowElevation = Elevation.Level4.toPx() * lift
                        shape = LiftedShape
                    }
                    .pointerInput(drag, key) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { drag.start(key) },
                            onDrag = { change, amount -> change.consume(); drag.move(amount.y) },
                            onDragEnd = drag::end,
                            onDragCancel = drag::end,
                        )
                    },
                inner = Modifier.arrivalGlow(arrival, key, MaterialTheme.colorScheme.highlight),
            ) {
                Icon(
                    Ic.drag, null,
                    Modifier.size(Sizes.MinTouch).wrapContentSize().pointerInput(drag, key) {
                        detectVerticalDragGestures(
                            onDragStart = { drag.start(key) },
                            onVerticalDrag = { change, dy -> change.consume(); drag.move(dy) },
                            onDragEnd = drag::end,
                            onDragCancel = drag::end,
                        )
                    },
                )
            }
        }
    }
}
