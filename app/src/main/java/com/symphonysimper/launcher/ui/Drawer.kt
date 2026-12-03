package com.symphonysimper.launcher.ui

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.symphonysimper.launcher.App
import com.symphonysimper.launcher.Contact
import com.symphonysimper.launcher.ENGINES
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.PrivateSpace
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.Visibility
import com.symphonysimper.launcher.appInfo
import com.symphonysimper.launcher.call
import com.symphonysimper.launcher.copy
import com.symphonysimper.launcher.openContact
import com.symphonysimper.launcher.openUrl
import com.symphonysimper.launcher.searchContacts
import com.symphonysimper.launcher.ui.theme.Sizes
import com.symphonysimper.launcher.ui.theme.isDark
import com.symphonysimper.launcher.ui.theme.pageBackground
import com.symphonysimper.launcher.webSearch
import com.symphonysimper.launcher.whatsApp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter

private const val COLUMNS = 4
private val MinCell = 100.dp

private object DrawerColumns : GridCells {
    override fun Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): List<Int> {
        val count = maxOf(COLUMNS, (availableSize + spacing) / (MinCell.roundToPx() + spacing))
        return with(GridCells.Fixed(count)) { calculateCrossAxisCellSizes(availableSize, spacing) }
    }
}
private const val TYPING_SETTLE_MS = 60L

private val ResultsRise = 24.dp

private val EdgeRise = 14.dp
private val EdgeShadow = 12.dp

@Composable
fun Drawer(apps: List<App>, query: String, url: Uri?, answer: String?, appResults: List<App>, contacts: List<Contact>, drawer: DrawerState) {
    val edge = WindowInsets.systemBars.union(WindowInsets.ime).asPaddingValues().calculateBottomPadding() + searchBarSpace() - SearchBarGap + EdgeRise
    val bottom = edge + EdgeShadow
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.pageBackground, modifier = Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
            val motion = MaterialTheme.motionScheme
            val rise = with(LocalDensity.current) { ResultsRise.roundToPx() }
            AnimatedContent(
                query.isBlank(),
                transitionSpec = {
                    val results = slideInVertically(motion.fastSpatialSpec()) { if (targetState) 0 else rise }
                    fadeIn(motion.fastEffectsSpec()) + results togetherWith fadeOut(motion.fastEffectsSpec())
                },
                label = "search",
            ) { blank ->
                if (blank) AppGrid(apps, drawer, bottom)
                else Results(query, url, answer, appResults, contacts, bottom)
            }
        }
        val sheetHeight = LocalWindowInfo.current.containerSize.height
        val shade = Color.Black.copy(alpha = if (colors.isDark) 0.5f else 0.12f)
        val shadow = remember(shade) { Brush.verticalGradient(0f to Color.Transparent, 0.6f to shade.copy(alpha = shade.alpha * 0.35f), 1f to shade) }
        Column(
            Modifier
                .fillMaxSize()
                .wrapContentHeight(Alignment.Bottom)
                .graphicsLayer { translationY = -(1f - drawer.progress) * sheetHeight },
        ) {
            Spacer(Modifier.fillMaxWidth().height(EdgeShadow).background(shadow))
            Spacer(
                Modifier
                    .fillMaxWidth()
                    .height(edge)
                    .background(colors.pageBackground)
                    .pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } },
            )
        }
    }
}

@Composable
fun rememberContacts(query: String): List<Contact> {
    val context = LocalContext.current
    val enabled = LauncherApp.instance.prefs.contacts
    var contacts by remember { mutableStateOf(emptyList<Contact>()) }
    LaunchedEffect(query, enabled) {
        if (query.isBlank() || !enabled) {
            contacts = emptyList()
            return@LaunchedEffect
        }
        delay(TYPING_SETTLE_MS)
        contacts = context.searchContacts(query)
    }
    return contacts
}

@Composable
private fun AppGrid(apps: List<App>, drawer: DrawerState, bottom: Dp) {
    val grid = rememberLazyGridState()
    val motion = MaterialTheme.motionScheme
    LaunchedEffect(drawer) {
        snapshotFlow { drawer.progress <= 0f }.filter { it }.collect { grid.scrollToItem(0) }
    }
    val (privateApps, mainApps) = remember(apps) { apps.partition { it.inPrivateSpace } }
    val fade = motion.defaultEffectsSpec<Float>()
    val place = motion.defaultSpatialSpec<IntOffset>()
    val space = LauncherApp.instance.apps.privateSpace
    LazyVerticalGrid(
        columns = DrawerColumns,
        state = grid,
        modifier = Modifier.fillMaxSize().nestedScroll(drawer.pullToClose),
        overscrollEffect = drawer.overscroll,
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 24.dp, bottom = bottom),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(mainApps, key = { it.key }) { AppCell(it, Modifier.animateItem(fade, place, fade)) }
        if (space != null) {
            item(key = PRIVATE_SPACE, span = { GridItemSpan(maxLineSpan) }) { PrivateSpaceRow(space, Modifier.animateItem(fade, place, fade)) }
            items(privateApps, key = { it.key }) { AppCell(it, Modifier.animateItem(fade, place, fade)) }
        }
    }
}

private const val PRIVATE_SPACE = "private space"

@Composable
private fun PrivateSpaceRow(space: PrivateSpace, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Segment(
        splitShape(),
        onClick = { LauncherApp.instance.apps.setPrivateSpaceLocked(!space.locked) },
        modifier.padding(top = 12.dp).fillMaxWidth().height(Sizes.ControlLarge),
        highlight = false,
    ) {
        Icon(if (space.locked) Ic.lock else Ic.lockOpen, null, tint = colors.onSurface)
        Text(stringResource(R.string.private_space), Modifier.weight(1f), colors.onSurface, style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(if (space.locked) R.string.unlock else R.string.lock), color = colors.primary, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun Results(query: String, url: Uri?, answer: String?, apps: List<App>, contacts: List<Contact>, bottom: Dp) {
    val context = LocalContext.current
    val enterOpensBottomRow = url != null || answer != null
    val browser = rememberAppIcon(LauncherApp.instance.apps.browser)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState(), reverseScrolling = true)
                .padding(start = 12.dp, end = 12.dp, bottom = bottom),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            WebRow(query, browser, highlight = !enterOpensBottomRow && apps.isEmpty() && contacts.isEmpty())
            if (contacts.isNotEmpty()) {
                val whatsApp = rememberAppIcon("com.whatsapp")
                val phone = rememberAppIcon(LauncherApp.instance.apps.dialer)
                Column(verticalArrangement = Arrangement.spacedBy(SplitGap)) {
                    contacts.asReversed().forEachIndexed { i, contact ->
                        ContactRow(
                            contact = contact,
                            whatsAppIcon = whatsApp,
                            phoneIcon = phone,
                            highlight = !enterOpensBottomRow && apps.isEmpty() && i == contacts.lastIndex,
                            top = i == 0,
                            bottom = i == contacts.lastIndex,
                            onOpen = { context.openContact(contact) },
                            onCall = { context.call(contact) },
                            onWhatsApp = { context.whatsApp(contact) },
                        )
                    }
                }
            }
            apps.chunked(COLUMNS).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { AppCell(it, Modifier.weight(1f), highlight = !enterOpensBottomRow && it === apps.first()) }
                    repeat(COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (url != null) UrlRow(query.trim(), browser) { context.openUrl(url) }
            else if (answer != null) AnswerRow(answer) { context.copy(answer) }
        }
    }
}

@Composable
private fun rememberAppIcon(pkg: String?): ImageBitmap? {
    val all = LauncherApp.instance.apps.all
    return remember(all, pkg) { all.firstOrNull { it.pkg == pkg }?.icon }
}

@Composable
private fun Modifier.segment(shape: Shape, highlight: Boolean, onClick: () -> Unit): Modifier {
    val colors = MaterialTheme.colorScheme
    return fillMaxSize()
        .clip(shape)
        .background(if (highlight) colors.secondaryContainer else colors.surfaceBright)
        .clickable(onClick = onClick)
}

@Composable
private fun Segment(
    shape: Shape,
    onClick: () -> Unit,
    modifier: Modifier,
    highlight: Boolean,
    content: @Composable RowScope.() -> Unit,
) = Row(
    modifier.segment(shape, highlight, onClick).padding(horizontal = 16.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
    content = content,
)

@Composable
private fun IconSegment(shape: Shape, highlight: Boolean, image: ImageBitmap?, fallback: ImageVector, label: String, onClick: () -> Unit) {
    Box(Modifier.width(Sizes.ControlLarge).segment(shape, highlight, onClick), contentAlignment = Alignment.Center) {
        ResultIcon(image, fallback, label)
    }
}

@Composable
private fun ResultIcon(image: ImageBitmap?, fallback: ImageVector, label: String?) {
    if (image != null) Image(image, label, Modifier.size(32.dp))
    else Icon(fallback, label, tint = MaterialTheme.colorScheme.onSurface)
}


@Composable
private fun UrlRow(text: String, browser: ImageBitmap?, onClick: () -> Unit) {
    Segment(splitShape(), onClick, Modifier.fillMaxWidth().height(Sizes.ControlLarge), highlight = true) {
        ResultIcon(browser, Ic.globe, null)
        Text(
            stringResource(R.string.open_url, text),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AnswerRow(answer: String, onClick: () -> Unit) {
    Segment(splitShape(), onClick, Modifier.fillMaxWidth().height(Sizes.ControlLarge), highlight = true) {
        Text(
            "= $answer",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun WebRow(query: String, browser: ImageBitmap?, highlight: Boolean) {
    val context = LocalContext.current
    val prefs = LauncherApp.instance.prefs
    Row(Modifier.fillMaxWidth().height(Sizes.ControlLarge), horizontalArrangement = Arrangement.spacedBy(SplitGap)) {
        Segment(splitShape(), onClick = { context.webSearch(query) }, Modifier.weight(1f), highlight) {
            ResultIcon(browser, Ic.globe, null)
            Text(
                ENGINES[prefs.engine]?.first?.let { stringResource(R.string.search_with, it) } ?: stringResource(R.string.search_web),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private val CellShape = RoundedCornerShape(20.dp)

@Composable
private fun AppCell(app: App, modifier: Modifier = Modifier, highlight: Boolean = false) {
    val context = LocalContext.current
    val source = rememberLaunchSource()
    var menu by remember { mutableStateOf(false) }
    val press = remember { MutableInteractionSource() }
    Box(modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(if (highlight) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent, CellShape)
                .combinedClickable(
                    press,
                    indication = null,
                    onLongClick = {
                        menu = true
                        press.tryEmit(MenuInteraction.Open)
                    },
                ) { source.launch(app) }
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppIcon(app, Sizes.AppIcon, source.modifier.indication(press, rememberSquish()), badge = true, themed = LauncherApp.instance.prefs.themedDrawer)
            Spacer(Modifier.height(10.dp))
            Text(
                app.label,
                style = MaterialTheme.typography.bodyMedium.copy(letterSpacing = 0.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
        val prefs = LauncherApp.instance.prefs
        LauncherMenu(
            menu,
            listOf(
                MenuEntry(Ic.hide, stringResource(R.string.hide)) { prefs.setVisibility(app.key, Visibility.Hidden) },
                if (prefs.visibility(app.key) == Visibility.SearchOnly) {
                    MenuEntry(Ic.apps, stringResource(R.string.show_in_drawer)) { prefs.setVisibility(app.key, Visibility.Drawer) }
                } else {
                    MenuEntry(Ic.search, stringResource(R.string.search_only)) { prefs.setVisibility(app.key, Visibility.SearchOnly) }
                },
                MenuEntry(Ic.info, stringResource(R.string.app_info)) { context.appInfo(app) },
            ),
            arrow = true,
            onDismiss = {
                menu = false
                press.tryEmit(MenuInteraction.Close)
            },
        )
    }
}

@Composable
private fun ContactRow(
    contact: Contact,
    whatsAppIcon: ImageBitmap?,
    phoneIcon: ImageBitmap?,
    highlight: Boolean,
    top: Boolean,
    bottom: Boolean,
    onOpen: () -> Unit,
    onCall: () -> Unit,
    onWhatsApp: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val hasWhatsApp = contact.whatsAppNumber != null
    val hasCall = contact.phone != null
    Row(Modifier.fillMaxWidth().height(Sizes.ControlLarge), horizontalArrangement = Arrangement.spacedBy(SplitGap)) {
        Segment(splitShape(top, bottom, end = !hasWhatsApp && !hasCall), onOpen, Modifier.weight(1f), highlight) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(40)).background(if (highlight) colors.surfaceBright else colors.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(contact.name.take(1).uppercase(), color = colors.onPrimaryContainer, style = MaterialTheme.typography.titleMedium)
            }
            Text(contact.name, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (hasWhatsApp) {
            IconSegment(splitShape(top, bottom, start = false, end = !hasCall), highlight, whatsAppIcon, Ic.chat, "WhatsApp", onWhatsApp)
        }
        if (hasCall) IconSegment(splitShape(top, bottom, start = false), highlight, phoneIcon, Ic.phone, stringResource(R.string.call), onCall)
    }
}
