package com.symphonysimper.launcher.ui

import com.symphonysimper.launcher.ui.theme.accent
import com.symphonysimper.launcher.ui.theme.highlight
import com.symphonysimper.launcher.ui.theme.onHighlight
import com.symphonysimper.launcher.ui.theme.raised
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.App
import com.symphonysimper.launcher.Contact
import com.symphonysimper.launcher.ENGINES
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.PrivateSpace
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.SearchName
import com.symphonysimper.launcher.TopResult
import com.symphonysimper.launcher.call
import com.symphonysimper.launcher.anyNameMatches
import com.symphonysimper.launcher.copy
import com.symphonysimper.launcher.message
import com.symphonysimper.launcher.openContact
import com.symphonysimper.launcher.openLauncherSettings
import com.symphonysimper.launcher.openUrl
import com.symphonysimper.launcher.settings.SettingNames
import com.symphonysimper.launcher.ui.theme.Sizes
import com.symphonysimper.launcher.ui.theme.pageBackground
import com.symphonysimper.launcher.webSearch
import com.symphonysimper.launcher.whatsApp
import kotlinx.coroutines.flow.filter

private const val COLUMNS = 4
private val MinCell = 100.dp

private object DrawerColumns : GridCells {
    override fun Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): List<Int> {
        val count = maxOf(COLUMNS, (availableSize + spacing) / (MinCell.roundToPx() + spacing))
        return with(GridCells.Fixed(count)) { calculateCrossAxisCellSizes(availableSize, spacing) }
    }
}

private val ResultsRise = 24.dp

private const val FadeSplit = 0.35f

private val GridSide = 12.dp

private val RowInset = BarSide - GridSide

private val ResultsTop = 12.dp

@Stable
class EnterTile {
    var source: LaunchSource? = null
}

@Composable
fun Drawer(
    apps: List<App>,
    query: String,
    top: TopResult,
    appResults: List<App>,
    contacts: List<Contact>,
    showSettings: Boolean,
    drawer: DrawerState,
    floor: WindowInsets,
    enterTile: EnterTile,
) {
    val bar = floor.add(WindowInsets(bottom = BarRise))
    val cut = floor.add(WindowInsets(bottom = CutRise))
    val page = MaterialTheme.colorScheme.pageBackground
    val grid = rememberLazyGridState()
    val sheetHeight = LocalWindowInfo.current.containerSize.height
    val browsing = query.isBlank()
    Surface(color = page, modifier = Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
            val motion = MaterialTheme.motionScheme
            val rise = with(LocalDensity.current) { ResultsRise.toPx() }
            AnimatedContent(
                browsing,
                transitionSpec = { EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished },
                label = "search",
            ) { blank ->
                val shown = transition.animateFloat({ motion.defaultEffectsSpec() }, label = "shown") { if (it == EnterExitState.Visible) 1f else 0f }
                val lift = transition.animateFloat({ motion.fastSpatialSpec() }, label = "lift") { if (it == EnterExitState.Visible) 0f else 1f }
                val through = Modifier.graphicsLayer {
                    val t = shown.value
                    val entering = transition.targetState == EnterExitState.Visible
                    alpha = if (entering) ((t - FadeSplit) / (1f - FadeSplit)).coerceIn(0f, 1f) else ((t - 1f + FadeSplit) / FadeSplit).coerceIn(0f, 1f)
                    if (!blank && entering) translationY = lift.value * rise
                }
                if (blank) AppGrid(apps, grid, drawer, bar, through)
                else Results(query, top, appResults, contacts, showSettings, cut, enterTile, through)
            }
        }
        BarBacking(
            page,
            Modifier
                .fillMaxSize()
                .wrapContentHeight(Alignment.Bottom)
                .graphicsLayer { translationY = -(1f - drawer.progress) * sheetHeight },
        ) {
            Spacer(Modifier.fillMaxWidth().windowInsetsBottomHeight(cut))
        }
    }
}

@Composable
fun rememberContacts(query: String): List<Contact> {
    val prefs = LauncherApp.instance.prefs
    val enabled = prefs.contacts
    val index = LauncherApp.instance.contacts.index
    val uses = prefs.contactUses.counts
    return remember(index, query, enabled, uses) { if (enabled && index != null) index.search(query, uses) else emptyList() }
}

@Composable
private fun AppGrid(apps: List<App>, grid: LazyGridState, drawer: DrawerState, bar: WindowInsets, modifier: Modifier) {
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
        modifier = modifier.fillMaxSize().nestedScroll(drawer.pullToClose),
        overscrollEffect = drawer.overscroll,
        contentPadding = bar.add(WindowInsets(left = GridSide, top = 24.dp, right = GridSide)).asPaddingValues(),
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
    WideRow({ LauncherApp.instance.apps.setPrivateSpaceLocked(!space.locked) }, highlight = false, modifier.padding(start = RowInset, top = 12.dp, end = RowInset)) {
        Lead(if (space.locked) Ic.lockFilled else Ic.lockOpen)
        Text(stringResource(R.string.private_space), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(if (space.locked) R.string.unlock else R.string.lock), color = colors.accent, style = MaterialTheme.typography.labelLarge)
    }
}

private const val SETTINGS = "settings"
private const val WEB = "web"
private const val LINK = "link"
private const val ANSWER = "answer"

private val ResultGap = 12.dp

@Composable
private fun Results(
    query: String,
    top: TopResult,
    apps: List<App>,
    contacts: List<Contact>,
    showSettings: Boolean,
    cut: WindowInsets,
    enterTile: EnterTile,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val prefs = LauncherApp.instance.prefs
    val motion = MaterialTheme.motionScheme
    val fade = motion.fastEffectsSpec<Float>()
    val place = motion.fastSpatialSpec<IntOffset>()
    val wide = Modifier.padding(start = RowInset, top = ResultGap, end = RowInset)
    fun LazyGridScope.wideItem(key: Any, content: @Composable LazyGridItemScope.() -> Unit) =
        item(key = key, span = { GridItemSpan(maxLineSpan) }, content = content)
    fun LazyGridScope.appItems() = items(apps, key = { it.key }) {
        AppCell(
            it,
            Modifier.animateItem(fade, place, fade).padding(top = ResultGap),
            highlight = top is TopResult.BestApp && it === top.app,
            enterTile = enterTile,
        )
    }
    fun LazyGridScope.contactItems() = contacts.forEachIndexed { i, contact ->
        val topmost = i == contacts.lastIndex
        wideItem(contact.id) {
            ContactRow(
                contact = contact,
                modifier = Modifier.animateItem(fade, place, fade).padding(start = RowInset, top = if (topmost) ResultGap else SplitGap, end = RowInset),
                showWhatsApp = prefs.contactWhatsApp,
                showMessage = prefs.contactMessage,
                showCall = prefs.contactCall,
                highlight = top is TopResult.BestContact && contact === top.contact,
                top = topmost,
                bottom = i == 0,
                onOpen = { context.openContact(contact) },
                onCall = { context.call(contact) },
                onWhatsApp = { context.whatsApp(contact) },
                onMessage = { context.message(contact) },
            )
        }
    }
    LazyVerticalGrid(
        columns = DrawerColumns,
        modifier = modifier.fillMaxSize().windowInsetsPadding(cut),
        reverseLayout = true,
        contentPadding = PaddingValues(start = GridSide, top = ResultsTop, end = GridSide, bottom = BarRise - CutRise),
    ) {
        if (top is TopResult.Link) wideItem(LINK) { UrlRow(query.trim(), Modifier.animateItem(fade, place, fade).then(wide)) { context.openUrl(top.url) } }
        if (top is TopResult.Answer) wideItem(ANSWER) { AnswerRow(top.text, Modifier.animateItem(fade, place, fade).then(wide)) { context.copy(top.text) } }
        if (top is TopResult.BestContact) {
            contactItems()
            appItems()
        } else {
            appItems()
            contactItems()
        }
        wideItem(WEB) { WebRow(query, highlight = top is TopResult.WebSearch, Modifier.animateItem(fade, place, fade).then(wide)) }
        if (showSettings) wideItem(SETTINGS) { SettingsRow(Modifier.animateItem(fade, place, fade).then(wide)) { context.openLauncherSettings() } }
    }
}

@Composable
fun rememberShowSettings(query: String): Boolean {
    val resources = LocalResources.current
    val configuration = LocalConfiguration.current
    val names = remember(resources, configuration) { SettingNames.map { SearchName(resources.getString(it)) } }
    return remember(names, query) { anyNameMatches(names, query) }
}

@Composable
private fun SettingsRow(modifier: Modifier, onClick: () -> Unit) {
    WideRow(onClick, highlight = false, modifier) {
        Lead(Ic.tune)
        RowLabel(stringResource(R.string.settings_label))
    }
}

@Composable
private fun Modifier.segment(shape: Shape, highlight: Boolean, onClick: () -> Unit): Modifier {
    val colors = MaterialTheme.colorScheme
    return fillMaxSize()
        .clip(shape)
        .background(if (highlight) colors.highlight else colors.raised)
        .clickable(onClick = onClick)
}

@Composable
private fun Segment(
    shape: Shape,
    onClick: () -> Unit,
    modifier: Modifier,
    highlight: Boolean,
    content: @Composable RowScope.() -> Unit,
) = CompositionLocalProvider(LocalContentColor provides segmentContent(highlight)) {
    Row(
        modifier.segment(shape, highlight, onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

@Composable
private fun IconSegment(shape: Shape, onClick: () -> Unit, highlight: Boolean, glyph: @Composable () -> Unit) {
    CompositionLocalProvider(LocalContentColor provides segmentContent(highlight)) {
        Box(Modifier.width(Sizes.ControlLarge).segment(shape, highlight, onClick), contentAlignment = Alignment.Center) { glyph() }
    }
}

@Composable
private fun WideRow(onClick: () -> Unit, highlight: Boolean, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) =
    Segment(splitShape(), onClick, modifier.fillMaxWidth().height(Sizes.ControlLarge), highlight, content)

@Composable
private fun RowLabel(text: String, style: TextStyle = MaterialTheme.typography.bodyLarge) =
    Text(text, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)

@Composable
private fun segmentContent(highlight: Boolean) = MaterialTheme.colorScheme.run { if (highlight) onHighlight else onSurface }

@Composable
private fun UrlRow(text: String, modifier: Modifier, onClick: () -> Unit) {
    WideRow(onClick, highlight = true, modifier) {
        Lead(Ic.openInNew, highlight = true)
        RowLabel(stringResource(R.string.open_url, text))
    }
}

@Composable
private fun AnswerRow(answer: String, modifier: Modifier, onClick: () -> Unit) {
    WideRow(onClick, highlight = true, modifier) {
        RowLabel("= $answer", MaterialTheme.typography.headlineSmall)
    }
}

@Composable
private fun WebRow(query: String, highlight: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    val prefs = LauncherApp.instance.prefs
    WideRow({ context.webSearch(query) }, highlight, modifier) {
        Lead(Ic.travelExplore, highlight)
        RowLabel(ENGINES[prefs.engine]?.first?.let { stringResource(R.string.search_with, it) } ?: stringResource(R.string.search_web))
    }
}

private val CellShape = RoundedCornerShape(32.dp)

@Composable
private fun AppCell(app: App, modifier: Modifier, highlight: Boolean = false, enterTile: EnterTile? = null) {
    val source = rememberLaunchSource()
    val menu = rememberIconMenu()
    if (highlight && enterTile != null) {
        DisposableEffect(enterTile, source) {
            enterTile.source = source
            onDispose { if (enterTile.source === source) enterTile.source = null }
        }
    }
    Box(modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(if (highlight) MaterialTheme.colorScheme.highlight else Color.Transparent, CellShape)
                .launchOrShowMenu(menu) { source.launch(app) }
                .padding(top = 12.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppIcon(app, Sizes.AppIcon, source.modifier.indication(menu.press, rememberSquish()), badge = true, highlight = highlight)
            Spacer(Modifier.height(AppLabelGap))
            AppLabel(app.label)
        }
        AppMenu(app, menu)
    }
}

@Composable
private fun ContactRow(
    contact: Contact,
    modifier: Modifier,
    showWhatsApp: Boolean,
    showMessage: Boolean,
    showCall: Boolean,
    highlight: Boolean,
    top: Boolean,
    bottom: Boolean,
    onOpen: () -> Unit,
    onCall: () -> Unit,
    onWhatsApp: () -> Unit,
    onMessage: () -> Unit,
) {
    val hasWhatsApp = showWhatsApp && contact.whatsAppNumber != null
    val hasNumber = contact.phone != null
    val hasMessage = showMessage && hasNumber
    val hasCall = showCall && hasNumber
    Row(modifier.fillMaxWidth().height(Sizes.ControlLarge), horizontalArrangement = Arrangement.spacedBy(SplitGap)) {
        Segment(splitShape(top, bottom, end = !hasWhatsApp && !hasMessage && !hasCall), onOpen, Modifier.weight(1f), highlight) {
            ContactAvatar(contact, highlight)
            RowLabel(contact.name)
        }
        if (hasWhatsApp) {
            IconSegment(splitShape(top, bottom, start = false, end = !hasMessage && !hasCall), onWhatsApp, highlight) {
                Icon(Ic.whatsApp, "WhatsApp")
            }
        }
        if (hasMessage) {
            IconSegment(splitShape(top, bottom, start = false, end = !hasCall), onMessage, highlight) {
                Icon(Ic.sms, stringResource(R.string.message))
            }
        }
        if (hasCall) {
            IconSegment(splitShape(top, bottom, start = false), onCall, highlight) {
                Icon(Ic.phone, stringResource(R.string.call))
            }
        }
    }
}

@Composable
private fun ContactAvatar(contact: Contact, highlight: Boolean) {
    val contacts = LauncherApp.instance.contacts
    val size = with(LocalDensity.current) { Sizes.RowLead.roundToPx() }
    val photo by produceState(contacts.cachedPhoto(contact), contact.photoId, size) { value = contacts.photo(contact, size) }
    photo?.let {
        Image(it, null, Modifier.size(Sizes.RowLead).clip(IconShape), contentScale = ContentScale.Crop)
        return
    }
    IconPlate(highlight) {
        Text(contact.name.take(1).uppercase(), style = MaterialTheme.typography.titleMedium)
    }
}
