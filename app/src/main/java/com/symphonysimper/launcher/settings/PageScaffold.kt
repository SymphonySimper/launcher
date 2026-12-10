package com.symphonysimper.launcher.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.ui.BarBacking
import com.symphonysimper.launcher.ui.BarPadding
import com.symphonysimper.launcher.ui.EdgeFade
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.InlineIconButton
import com.symphonysimper.launcher.ui.VerticalEdge
import com.symphonysimper.launcher.ui.barFade
import com.symphonysimper.launcher.ui.bottomGap
import com.symphonysimper.launcher.ui.fadedBackground
import com.symphonysimper.launcher.ui.theme.Sizes
import com.symphonysimper.launcher.ui.theme.pageBackground
import kotlinx.coroutines.flow.first

@Composable
internal fun PageScaffold(
    title: String,
    onBack: (() -> Unit)?,
    bottom: (@Composable RowScope.() -> Unit)? = null,
    bottomShown: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scroll = rememberScrollState()
    PageFrame(title, onBack, bottom, bottomShown, { scroll.value > 0 }, { scroll.canScrollForward }) { end ->
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(end.padding()), content = content)
    }
}

@Composable
internal fun ListPageScaffold(
    title: String,
    onBack: () -> Unit,
    bottom: @Composable RowScope.() -> Unit,
    bottomShown: Boolean = true,
    state: LazyListState = rememberLazyListState(),
    list: LazyListScope.() -> Unit,
) {
    PageFrame(title, onBack, bottom, bottomShown, { state.canScrollBackward }, { state.canScrollForward }) { end ->
        LazyColumn(
            Modifier.fillMaxSize(),
            state = state,
            contentPadding = end.padding(sides = ListSides),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            content = list,
        )
    }
}

internal suspend fun LazyListState.reveal(index: Int) {
    val info = snapshotFlow { layoutInfo }.first { it.totalItemsCount > index }
    val shown = info.viewportEndOffset - info.afterContentPadding
    val row = info.visibleItemsInfo.firstOrNull { it.index == index }
    if (row != null && row.offset >= 0 && row.offset + row.size <= shown) return
    val size = row?.size ?: info.visibleItemsInfo.last().size
    animateScrollToItem(index, -(shown - size) / 2)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PageFrame(
    title: String,
    onBack: (() -> Unit)?,
    bottom: (@Composable RowScope.() -> Unit)?,
    bottomShown: Boolean,
    scrolledUnder: () -> Boolean,
    more: () -> Boolean,
    body: @Composable (PageEnd) -> Unit,
) {
    val background = MaterialTheme.colorScheme.pageBackground
    val end = animateDpAsState(
        if (bottom != null && bottomShown) BarPadding + Sizes.Control + bottomGap() + ListEndGap else EdgeFade,
        MaterialTheme.motionScheme.fastEffectsSpec(),
    )
    val pageEnd = remember(end) { PageEnd(end) }
    val bar = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    ProvideTextStyle(Hyphenated) {
        Column(
            Modifier
                .fillMaxSize()
                .background(background)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .nestedScroll(bar.nestedScrollConnection),
        ) {
            LargeFlexibleTopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.zIndex(1f).background(background).barFade(background, VerticalEdge.Bottom, scrolledUnder),
                navigationIcon = {
                    if (onBack != null) InlineIconButton(Ic.back, stringResource(R.string.back), onBack)
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent),
                scrollBehavior = bar,
            )
            Box(Modifier.weight(1f)) {
                body(pageEnd)
                Spacer(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(EdgeFade)
                        .fadedBackground(background, VerticalEdge.Top, EdgeFade),
                )
                if (bottom != null) BottomBar(bottomShown, more, Modifier.align(Alignment.BottomCenter), bottom)
            }
        }
    }
}

@Stable
private class PageEnd(private val end: State<Dp>) {
    fun padding(sides: Dp = 0.dp): PaddingValues = object : PaddingValues {
        override fun calculateLeftPadding(layoutDirection: LayoutDirection) = sides
        override fun calculateTopPadding() = 0.dp
        override fun calculateRightPadding(layoutDirection: LayoutDirection) = sides
        override fun calculateBottomPadding() = end.value
    }
}

@Composable
private fun BottomBar(shown: Boolean, more: () -> Boolean, modifier: Modifier, content: @Composable RowScope.() -> Unit) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        shown,
        modifier,
        enter = expandVertically(motion.fastEffectsSpec()) + fadeIn(motion.fastEffectsSpec()),
        exit = shrinkVertically(motion.fastEffectsSpec()) + fadeOut(motion.fastEffectsSpec()),
    ) {
        SnackbarAnchor {
            val background = MaterialTheme.colorScheme.pageBackground
            BarBacking(background, Modifier.padding(top = EdgeFade).barFade(background, VerticalEdge.Top, more)) {
                Row(
                    Modifier.padding(start = 12.dp, end = 12.dp, top = BarPadding, bottom = bottomGap()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = content,
                )
            }
        }
    }
}

private val ListSides = 12.dp
private val ListEndGap = 4.dp
private val Hyphenated = TextStyle(hyphens = Hyphens.Auto)
