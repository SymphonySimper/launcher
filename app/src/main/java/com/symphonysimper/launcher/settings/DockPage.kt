package com.symphonysimper.launcher.settings

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.MAX_DOCK
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.ui.AppIcon
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.InlineIconButton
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

    fun remove(key: String) {
        order.remove(key)
        save(order.toList())
    }
}

private val LiftedShape = RoundedCornerShape(16.dp)

@Composable
internal fun DockPage(onBack: () -> Unit, onAdd: () -> Unit) {
    val prefs = LauncherApp.instance.prefs
    val repo = LauncherApp.instance.apps
    val list = rememberLazyListState()
    val drag = remember { DockReorder(prefs.dock.filter { repo.find(it) != null }, list) { prefs.dock = it } }
    val order = drag.order

    PageScaffold(stringResource(R.string.dock), onBack) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                state = list,
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = FabRoom),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                itemsIndexed(order, key = { _, key -> key }) { i, key ->
                    val app = repo.find(key) ?: return@itemsIndexed
                    val isDragged = drag.dragging == key
                    val lift by animateFloatAsState(if (isDragged) 1f else 0f, label = "lift")
                    SegmentedListItem(
                        onClick = {},
                        shapes = ListItemDefaults.segmentedShapes(i, order.size),
                        colors = if (isDragged) ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.secondaryContainer) else itemColors,
                        modifier = Modifier
                            .animateItem(placementSpec = if (isDragged) null else spring(stiffness = Spring.StiffnessMediumLow))
                            .zIndex(if (isDragged) 1f else 0f)
                            .graphicsLayer {
                                translationY = if (isDragged) drag.offset else 0f
                                scaleX = 1f + 0.03f * lift
                                scaleY = scaleX
                                shadowElevation = Elevation.Level4.toPx() * lift
                                shape = LiftedShape
                            }
                            .pointerInput(key) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { drag.start(key) },
                                    onDrag = { change, amount -> change.consume(); drag.move(amount.y) },
                                    onDragEnd = drag::end,
                                    onDragCancel = drag::end,
                                )
                            },
                        leadingContent = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                InlineIconButton(Ic.remove, stringResource(R.string.remove), { drag.remove(key) })
                                AppIcon(app, Sizes.RowLead)
                            }
                        },
                        trailingContent = {
                            Icon(
                                Ic.drag, stringResource(R.string.drag_to_reorder),
                                Modifier.size(Sizes.MinTouch).wrapContentSize().pointerInput(key) {
                                    detectVerticalDragGestures(
                                        onDragStart = { drag.start(key) },
                                        onVerticalDrag = { change, dy -> change.consume(); drag.move(dy) },
                                        onDragEnd = drag::end,
                                        onDragCancel = drag::end,
                                    )
                                },
                            )
                        },
                    ) { Text(app.label) }
                }
            }
            AddFab(stringResource(R.string.add_app), order.size < MAX_DOCK, bottom = Sizes.ThumbLift, onAdd)
        }
    }
}
