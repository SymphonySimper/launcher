package com.symphonysimper.launcher.settings

import android.content.Intent
import android.content.res.Resources
import android.graphics.ImageDecoder
import android.graphics.Rect
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.Shuffle
import com.symphonysimper.launcher.Theme
import com.symphonysimper.launcher.ThemeLibrary
import com.symphonysimper.launcher.goHome
import com.symphonysimper.launcher.readStream
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.IconLabel
import com.symphonysimper.launcher.ui.InlineIconButton
import com.symphonysimper.launcher.ui.SplitGap
import com.symphonysimper.launcher.ui.splitShape
import com.symphonysimper.launcher.ui.theme.Sizes
import com.symphonysimper.launcher.ui.theme.pageBackground
import java.io.File
import kotlin.math.ceil
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun rememberUseTheme(): (Int) -> Unit {
    val app = LauncherApp.instance
    val context = LocalContext.current
    val activity = LocalActivity.current
    return remember(context, activity) {
        { id ->
            if (!app.themes.isActive(id) || !app.wallpaper.ours) app.themes.use(id)
            app.wallpaper.follow()
            context.goHome()
            activity?.finishAndRemoveTask()
        }
    }
}

@Composable
internal fun ThemesPage(onBack: () -> Unit, onEdit: (id: Int, isNew: Boolean) -> Unit) {
    val app = LauncherApp.instance
    val library = app.themes
    val prefs = app.prefs
    val context = LocalContext.current
    val resources = LocalResources.current
    val notify = LocalNotify.current
    val scope = rememberCoroutineScope()
    val themes = library.all
    val activeId = prefs.activeTheme.id
    val selection = rememberSelection(themes.mapTo(HashSet()) { it.id })
    val chosen = themes.filter { it.id in selection }
    var menu by rememberSaveable { mutableStateOf(false) }
    var shuffling by rememberSaveable { mutableStateOf(false) }
    val tiles = remember { LruCache<String, ImageBitmap>(TileCacheSize) }
    val use = rememberUseTheme()
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { context.readStream(uri) }.use { library.import(it) } }
                .onSuccess { added ->
                    val one = added.singleOrNull()
                    if (one != null) {
                        notify(R.string.theme_added, action = NoticeAction(R.string.use) { use(one.id) })
                    } else {
                        notify(resources.getQuantityString(R.plurals.themes_added, added.size, added.size))
                    }
                }
                .onFailure { notify(R.string.not_a_theme, failed = true) }
        }
    }
    val share = rememberShareThemes()
    BackHandler(menu) { menu = false }

    PageScaffold(
        stringResource(R.string.themes),
        onBack,
        selection = selection,
        actions = {
            if (selection.active) {
                if (chosen.any { it.hasPicture }) {
                    InlineIconButton(Ic.share, stringResource(R.string.share), { share(selection.keys) })
                }
                val archive = chosen.any { !it.archived }
                InlineIconButton(
                    if (archive) Ic.archive else Ic.unarchive,
                    stringResource(if (archive) R.string.archive else R.string.unarchive),
                    {
                        library.setArchived(selection.keys, archive)
                        selection.clear()
                    },
                )
                if (chosen.all { library.deletable(it.id) }) {
                    InlineIconButton(Ic.delete, stringResource(R.string.delete), {
                        library.delete(selection.keys)?.let { deleted -> notify(deleted.message(resources), action = NoticeAction(R.string.undo) { library.undo(deleted) }) }
                        selection.clear()
                    })
                }
            } else if (themes.count { it.inShuffle } >= 2) {
                ShufflePill(prefs.shuffle) { shuffling = true }
            }
        },
    ) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val (archived, current) = themes.partition { it.archived }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = FabRoom),
                verticalArrangement = Arrangement.spacedBy(SplitGap),
            ) {
                listOf(current, archived).forEachIndexed { group, list ->
                    if (group == 1 && list.isNotEmpty()) {
                        item(key = ArchivedKey) {
                            Text(
                                stringResource(R.string.archived),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.animateItem().padding(start = 16.dp, top = 18.dp, bottom = 6.dp),
                            )
                        }
                    }
                    itemsIndexed(list, key = { _, theme -> theme.id }) { i, theme ->
                        ThemeRow(
                            theme,
                            active = theme.id == activeId,
                            selection = selection,
                            shape = splitShape(top = i == 0, bottom = i == list.lastIndex),
                            tiles = tiles,
                            modifier = Modifier.animateItem(placementSpec = spring(stiffness = Spring.StiffnessMediumLow)),
                            onOpen = { onEdit(theme.id, false) },
                        )
                    }
                }
            }
            FabVisibility(!selection.active, Modifier) {
                SnackbarAnchor {
                    FloatingActionButtonMenu(
                        expanded = menu,
                        button = {
                            ToggleFloatingActionButton(
                                checked = menu,
                                onCheckedChange = { menu = it },
                                containerSize = ToggleFloatingActionButtonDefaults.containerSizeMedium(),
                                containerCornerRadius = ToggleFloatingActionButtonDefaults.containerCornerRadiusMedium(),
                            ) {
                                Icon(
                                    if (menu) Ic.close else Ic.add,
                                    stringResource(if (menu) R.string.close_menu else R.string.add_theme),
                                    Modifier.animateIcon({ checkedProgress }, size = ToggleFloatingActionButtonDefaults.iconSizeMedium()),
                                )
                            }
                        },
                        modifier = Modifier.padding(bottom = Sizes.ThumbLift - FabMenuOwnPadding),
                    ) {
                        FloatingActionButtonMenuItem(
                            onClick = {
                                menu = false
                                onEdit(library.create().id, true)
                            },
                            text = { Text(stringResource(R.string.new_theme)) },
                            icon = { Icon(Ic.palette, null) },
                        )
                        FloatingActionButtonMenuItem(
                            onClick = {
                                menu = false
                                import.launch(ThemeFileTypes)
                            },
                            text = { Text(stringResource(R.string.import_theme)) },
                            icon = { Icon(Ic.upload, null) },
                        )
                    }
                }
            }
        }
    }
    if (shuffling) ShuffleSheet(prefs.shuffle, onChoose = { prefs.shuffle = it }) { shuffling = false }
}

internal fun ThemeLibrary.Deleted.message(resources: Resources): String =
    resources.getQuantityString(R.plurals.themes_deleted, themes.size, themes.size)

@Composable
internal fun rememberShareThemes(): (Set<Int>) -> Unit {
    val library = LauncherApp.instance.themes
    val context = LocalContext.current
    val notify = LocalNotify.current
    val scope = rememberCoroutineScope()
    return remember(context, notify, scope) {
        { ids ->
            scope.launch {
                runCatching { library.shareFile(ids) }
                    .onSuccess { uri ->
                        val send = Intent(Intent.ACTION_SEND)
                            .setType(ThemeFileTypes.first())
                            .putExtra(Intent.EXTRA_STREAM, uri)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        context.startActivity(Intent.createChooser(send, null))
                    }
                    .onFailure { notify(R.string.save_failed, failed = true) }
            }
        }
    }
}

private const val ArchivedKey = "archived"

@Composable
private fun ShufflePill(shuffle: Shuffle, onClick: () -> Unit) {
    if (shuffle == Shuffle.Off) {
        InlineIconButton(Ic.shuffle, stringResource(R.string.shuffle), onClick)
        return
    }
    FilledTonalButton(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        modifier = Modifier.height(Sizes.MinTouch).padding(end = 8.dp),
    ) { IconLabel(Ic.shuffle, stringResource(shuffle.shortLabel)) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShuffleSheet(current: Shuffle, onChoose: (Shuffle) -> Unit, onDismiss: () -> Unit) {
    val state = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = MaterialTheme.colorScheme.pageBackground) {
        Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = Sizes.ThumbLift)) {
            Text(
                stringResource(R.string.shuffle),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(start = 16.dp, bottom = 20.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                Shuffle.entries.forEachIndexed { i, option ->
                    SegmentedListItem(
                        onClick = {
                            onChoose(option)
                            scope.launch { state.hide() }.invokeOnCompletion { onDismiss() }
                        },
                        shapes = ListItemDefaults.segmentedShapes(i, Shuffle.entries.size),
                        colors = itemColors,
                        leadingContent = { RadioButton(selected = option == current, onClick = null) },
                    ) { Text(stringResource(option.label)) }
                }
            }
            Text(
                stringResource(R.string.shuffle_about),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
            )
        }
    }
}

private val Shuffle.label get() = when (this) {
    Shuffle.Off -> R.string.shuffle_off
    Shuffle.Hourly -> R.string.shuffle_hourly
    Shuffle.Daily -> R.string.shuffle_daily
}

private val Shuffle.shortLabel get() = when (this) {
    Shuffle.Off -> R.string.shuffle_off
    Shuffle.Hourly -> R.string.shuffle_hourly_short
    Shuffle.Daily -> R.string.shuffle_daily_short
}

@Composable
private fun ThemeRow(
    theme: Theme,
    active: Boolean,
    selection: Selection<Int>,
    shape: Shape,
    tiles: LruCache<String, ImageBitmap>,
    modifier: Modifier,
    onOpen: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val chosen = theme.id in selection
    Row(
        modifier
            .fillMaxWidth()
            .height(RowHeight)
            .clip(shape)
            .background(if (chosen) colors.secondaryContainer else colors.surfaceBright)
            .selectableRow(selection, theme.id, stringResource(R.string.edit_theme, theme.name), onOpen)
            .padding(start = 12.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (chosen) SelectedMark(ThumbShape, Modifier.size(ThumbSize)) else Thumb(theme, active, tiles)
        Spacer(Modifier.width(16.dp))
        Text(theme.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Icon(Ic.chevron, null, tint = colors.onSurfaceVariant)
    }
}

@Composable
private fun Thumb(theme: Theme, active: Boolean, tiles: LruCache<String, ImageBitmap>) = Box {
    val colors = MaterialTheme.colorScheme
    Collage(theme.pictureIds.take(4), tiles, Modifier.size(ThumbSize).clip(ThumbShape).background(colors.surfaceContainerHighest))
    if (active) {
        Box(
            Modifier.align(Alignment.BottomEnd).offset(4.dp, 4.dp).size(18.dp).clip(CircleShape)
                .background(colors.surfaceBright).padding(2.dp).clip(CircleShape).background(colors.primary),
            contentAlignment = Alignment.Center,
        ) { Icon(Ic.check, stringResource(R.string.in_use), Modifier.size(12.dp), tint = colors.onPrimary) }
    }
}

private class Tile(val pictureId: Int, val at: IntOffset, val size: IntSize) {
    val key get() = "$pictureId:${size.width}x${size.height}"
}

@Composable
private fun Collage(pictureIds: List<Int>, cache: LruCache<String, ImageBitmap>, modifier: Modifier) {
    val side = with(LocalDensity.current) { ThumbSize.roundToPx() }
    val gap = with(LocalDensity.current) { SplitGap.roundToPx() }
    val layout = remember(pictureIds, side, gap) { collage(pictureIds, side, gap) }
    val pictures = LauncherApp.instance.pictures
    val images by produceState(layout.map { cache.get(it.key) }, layout) {
        if (value.all { it != null }) return@produceState
        value = withContext(Dispatchers.IO) {
            layout.map { tile -> cache.get(tile.key) ?: decodeTile(pictures.picture(tile.pictureId), tile.size)?.also { cache.put(tile.key, it) } }
        }
    }
    Canvas(modifier) {
        layout.zip(images).forEach { (tile, image) ->
            if (image != null) drawImage(image, topLeft = Offset(tile.at.x.toFloat(), tile.at.y.toFloat()))
        }
    }
}

private fun collage(ids: List<Int>, side: Int, gap: Int): List<Tile> {
    val half = (side - gap) / 2
    val far = side - half
    val whole = IntSize(side, side)
    val tall = IntSize(half, side)
    val small = IntSize(half, half)
    return when (ids.size) {
        0 -> emptyList()
        1 -> listOf(Tile(ids[0], IntOffset.Zero, whole))
        2 -> listOf(Tile(ids[0], IntOffset.Zero, tall), Tile(ids[1], IntOffset(far, 0), tall))
        3 -> listOf(Tile(ids[0], IntOffset.Zero, tall), Tile(ids[1], IntOffset(far, 0), small), Tile(ids[2], IntOffset(far, far), small))
        else -> listOf(
            Tile(ids[0], IntOffset.Zero, small),
            Tile(ids[1], IntOffset(far, 0), small),
            Tile(ids[2], IntOffset(0, far), small),
            Tile(ids[3], IntOffset(far, far), small),
        )
    }
}

private fun decodeTile(file: File, size: IntSize): ImageBitmap? = runCatching {
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
        val scale = max(size.width / info.size.width.toFloat(), size.height / info.size.height.toFloat())
        val width = ceil(info.size.width * scale).toInt().coerceAtLeast(size.width)
        val height = ceil(info.size.height * scale).toInt().coerceAtLeast(size.height)
        val left = (width - size.width) / 2
        val top = (height - size.height) / 2
        decoder.setTargetSize(width, height)
        decoder.crop = Rect(left, top, left + size.width, top + size.height)
        decoder.allocator = ImageDecoder.ALLOCATOR_HARDWARE
    }.asImageBitmap()
}.getOrNull()

internal val ThemeFileTypes = arrayOf("application/zip", "application/octet-stream")

private val RowHeight = 72.dp
private val ThumbSize = 48.dp
private val ThumbShape = RoundedCornerShape(12.dp)
private val FabMenuOwnPadding = 16.dp
private const val TileCacheSize = 120
