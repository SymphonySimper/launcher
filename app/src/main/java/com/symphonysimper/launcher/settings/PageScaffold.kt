package com.symphonysimper.launcher.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import com.symphonysimper.launcher.ui.BarBacking
import com.symphonysimper.launcher.ui.BarFadeAbove
import com.symphonysimper.launcher.ui.EdgeFade
import com.symphonysimper.launcher.ui.VerticalEdge
import com.symphonysimper.launcher.ui.bottomGap
import com.symphonysimper.launcher.ui.fadedBackground
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.paddingFromBaseline
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.InlineIconButton
import com.symphonysimper.launcher.ui.theme.pageBackground
import com.symphonysimper.launcher.ui.theme.Sizes
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.State
import androidx.compose.runtime.Stable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.offset
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.ListItemDefaults
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first

@Composable
internal fun PageScaffold(
    title: String,
    onBack: (() -> Unit)?,
    bottom: (@Composable RowScope.() -> Unit)? = null,
    bottomShown: Boolean = true,
    selection: Selection<*>? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val scroll = rememberScrollState()
    PageFrame(title, onBack, bottom, bottomShown, selection, actions, { scroll.value }, { scroll.maxValue }) { space ->
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(space.padding())) {
            space.Title(0.dp)
            content()
        }
    }
}

@Composable
internal fun ListPageScaffold(
    title: String,
    onBack: () -> Unit,
    bottom: @Composable RowScope.() -> Unit,
    bottomShown: Boolean = true,
    selection: Selection<*>? = null,
    actions: @Composable RowScope.() -> Unit = {},
    state: LazyListState = rememberLazyListState(),
    spacing: Dp = ListItemDefaults.SegmentedGap,
    list: LazyListScope.() -> Unit,
) {
    val scrolled = { if (state.firstVisibleItemIndex > 0) Int.MAX_VALUE else state.firstVisibleItemScrollOffset }
    PageFrame(title, onBack, bottom, bottomShown, selection, actions, scrolled, state::scrollRange) { space ->
        LazyColumn(
            Modifier.fillMaxSize(),
            state = state,
            contentPadding = space.padding(sides = ListSides),
            verticalArrangement = Arrangement.spacedBy(spacing),
        ) {
            item(key = TitleKey) { space.Title(ListSides) }
            list()
        }
    }
}

@Composable
internal fun Modifier.pinBelowBar(state: LazyListState, key: Any, gap: Dp): Modifier {
    val background = MaterialTheme.colorScheme.pageBackground
    val pinned = { -(state.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }?.offset ?: 0).coerceAtMost(0).toFloat() }
    return graphicsLayer { translationY = pinned() }
        .drawBehind { pinned().let { drawRect(background, Offset(0f, -it), Size(size.width, it)) } }
        .fadedBackground(background, VerticalEdge.Bottom, gap)
        .padding(bottom = gap)
}

internal suspend fun LazyListState.pinTop(item: Int) {
    val index = item + TitleItems
    if (firstVisibleItemIndex >= index) scrollToItem(index)
}

internal suspend fun LazyListState.reveal(item: Int) {
    val index = item + TitleItems
    val info = snapshotFlow { layoutInfo }.first { it.totalItemsCount > index }
    val shown = info.viewportEndOffset - info.afterContentPadding
    val row = info.visibleItemsInfo.firstOrNull { it.index == index }
    if (row != null && row.offset >= 0 && row.offset + row.size <= shown) return
    val size = row?.size ?: info.visibleItemsInfo.last().size
    animateScrollToItem(index, -(shown - size) / 2)
}

private fun LazyListState.scrollRange(): Int {
    val info = layoutInfo
    val last = info.visibleItemsInfo.lastOrNull()
    if (firstVisibleItemIndex > 0 || last == null || last.index < info.totalItemsCount - 1) return Int.MAX_VALUE
    return firstVisibleItemScrollOffset + last.offset + last.size + info.afterContentPadding - info.viewportEndOffset
}

@Composable
private fun PageFrame(
    title: String,
    onBack: (() -> Unit)?,
    bottom: (@Composable RowScope.() -> Unit)?,
    bottomShown: Boolean,
    selection: Selection<*>?,
    actions: @Composable RowScope.() -> Unit,
    scrolled: () -> Int,
    range: () -> Int,
    body: @Composable (PageSpace) -> Unit,
) {
    val background = MaterialTheme.colorScheme.pageBackground
    val end = animateDpAsState(
        if (bottom != null && bottomShown) BarFadeAbove + Sizes.Control + bottomGap() + ListEndGap else EdgeFade,
        MaterialTheme.motionScheme.fastEffectsSpec(),
    )
    val selecting = selection?.active == true
    val heading = if (selecting) pluralStringResource(R.plurals.selected, selection.keys.size, selection.keys.size) else title
    BackHandler(selecting) { selection?.clear() }
    val headingState = rememberUpdatedState(heading)
    val morph = remember(scrolled, range) { TitleMorph(scrolled, range) }
    val space = remember(morph) { PageSpace(end, headingState) }
    val smallStyle = MaterialTheme.typography.titleLarge
    val bigStyle = MaterialTheme.typography.displaySmall
    morph.ratio = smallStyle.fontSize.value / bigStyle.fontSize.value
    ProvideTextStyle(Hyphenated) {
        Box(
            Modifier
                .fillMaxSize()
                .background(background)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
        ) {
            Column(Modifier.fillMaxSize()) {
                TopAppBar(
                    title = {
                        Text(
                            heading,
                            Modifier
                                .fillMaxWidth()
                                .clearAndSetSemantics {}
                                .onPlaced {
                                    morph.smallLeft = it.positionInRoot().x
                                    morph.smallTop = it.positionInRoot().y
                                    morph.slotWidth = it.size.width
                                }
                                .graphicsLayer { alpha = if (morph.handsOff()) 1f else 0f },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            onTextLayout = { morph.smallBaseline = it.firstBaseline },
                        )
                    },
                    modifier = Modifier.zIndex(1f).fadedBackground(background, VerticalEdge.Bottom, TopFade),
                    navigationIcon = {
                        if (selecting) {
                            InlineIconButton(Ic.close, stringResource(R.string.clear_selection), { selection.clear() })
                        } else if (onBack != null) {
                            InlineIconButton(Ic.back, stringResource(R.string.back), onBack)
                        }
                    },
                    actions = {
                        if (selecting) InlineIconButton(Ic.selectAll, stringResource(R.string.select_all), selection::selectAll)
                        actions()
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent),
                )
                Box(Modifier.weight(1f).reachUnder(TopFade)) {
                    body(space)
                    Spacer(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(EdgeFade)
                            .fadedBackground(background, VerticalEdge.Top, EdgeFade),
                    )
                    if (bottom != null) BottomBar(bottomShown, Modifier.align(Alignment.BottomCenter), bottom)
                }
            }
            BigTitle(
                heading,
                Modifier
                    .windowInsetsPadding(TopAppBarDefaults.windowInsets)
                    .padding(top = TopAppBarDefaults.TopAppBarExpandedHeight, start = TitleInset, end = TitleInset),
                Modifier
                    .onPlaced { morph.bigLeft = it.positionInRoot().x; morph.bigTop = it.positionInRoot().y }
                    .graphicsLayer {
                        val progress = morph.progress()
                        val scale = 1f + (morph.ratio - 1f) * progress
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(0f, morph.bigBaseline / size.height)
                        translationX = (morph.smallLeft - morph.bigLeft) * progress
                        translationY = -morph.travel() * progress - morph.ride()
                        alpha = if (morph.handsOff()) 0f else 1f
                    },
                onTextLayout = {
                    morph.bigBaseline = it.firstBaseline
                    morph.bigWidth = if (it.lineCount == 1) it.size.width else Int.MAX_VALUE
                },
            )
        }
    }
}

@Composable
private fun BigTitle(
    text: String,
    modifier: Modifier,
    textModifier: Modifier = Modifier,
    onTextLayout: (TextLayoutResult) -> Unit = {},
) {
    Text(
        text,
        modifier
            .heightIn(min = TitleHeight)
            .wrapContentHeight(Alignment.Bottom)
            .paddingFromBaseline(bottom = ExpandedTitleGap)
            .then(textModifier),
        color = MaterialTheme.colorScheme.onSurface,
        style = MaterialTheme.typography.displaySmall,
        onTextLayout = onTextLayout,
    )
}

@Stable
private class TitleMorph(private val scrolled: () -> Int, private val range: () -> Int) {
    var ratio = 1f
    var bigLeft by mutableFloatStateOf(0f)
    var bigTop by mutableFloatStateOf(0f)
    var bigBaseline by mutableFloatStateOf(0f)
    var smallLeft by mutableFloatStateOf(0f)
    var smallTop by mutableFloatStateOf(0f)
    var smallBaseline by mutableFloatStateOf(0f)
    var bigWidth by mutableIntStateOf(0)
    var slotWidth by mutableIntStateOf(0)

    fun travel(): Float = bigTop + bigBaseline - (smallTop + smallBaseline)

    private fun lands(): Boolean = range() >= travel()

    fun progress(): Float {
        val travel = travel()
        return if (travel <= 0f || !lands()) 0f else (scrolled() / travel).coerceIn(0f, 1f)
    }

    fun ride(): Float = if (lands()) 0f else scrolled().toFloat()

    fun handsOff(): Boolean = bigWidth * ratio > slotWidth && progress() >= 1f
}

private fun Modifier.reachUnder(by: Dp) = layout { measurable, constraints ->
    val extra = by.roundToPx()
    val placeable = measurable.measure(constraints.offset(vertical = extra))
    layout(placeable.width, placeable.height - extra) { placeable.place(0, -extra) }
}

@Stable
private class PageSpace(private val end: State<Dp>, private val heading: State<String>) {
    fun padding(sides: Dp = 0.dp): PaddingValues = object : PaddingValues {
        override fun calculateLeftPadding(layoutDirection: LayoutDirection) = sides
        override fun calculateTopPadding() = TopFade
        override fun calculateRightPadding(layoutDirection: LayoutDirection) = sides
        override fun calculateBottomPadding() = end.value
    }

    @Composable
    fun Title(sides: Dp) {
        BigTitle(heading.value, Modifier.padding(horizontal = TitleInset - sides).clearAndSetSemantics {}.alpha(0f))
    }
}

@Composable
private fun BottomBar(shown: Boolean, modifier: Modifier, content: @Composable RowScope.() -> Unit) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        shown,
        modifier,
        enter = expandVertically(motion.fastEffectsSpec()) + fadeIn(motion.fastEffectsSpec()),
        exit = shrinkVertically(motion.fastEffectsSpec()) + fadeOut(motion.fastEffectsSpec()),
    ) {
        SnackbarAnchor {
            BarBacking(MaterialTheme.colorScheme.pageBackground) {
                Row(
                    Modifier.padding(start = 12.dp, end = 12.dp, top = BarFadeAbove, bottom = bottomGap()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = content,
                )
            }
        }
    }
}

private val ExpandedTitleGap = 22.dp
private val TopFade = TopAppBarDefaults.TopAppBarExpandedHeight / 2
private val TitleHeight = TopAppBarDefaults.LargeFlexibleAppBarWithoutSubtitleExpandedHeight - TopAppBarDefaults.TopAppBarExpandedHeight
private val TitleInset = 16.dp
private val ListSides = 12.dp
private const val TitleKey = "page title"
private const val TitleItems = 1
private val ListEndGap = 4.dp
private val Hyphenated = TextStyle(hyphens = Hyphens.Auto)
