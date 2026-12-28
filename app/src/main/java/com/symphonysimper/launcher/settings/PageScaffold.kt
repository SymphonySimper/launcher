package com.symphonysimper.launcher.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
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
import com.symphonysimper.launcher.ui.PageSide
import com.symphonysimper.launcher.ui.BarRise
import com.symphonysimper.launcher.ui.CutRise
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.InlineIconButton
import com.symphonysimper.launcher.ui.bottomFloor
import com.symphonysimper.launcher.ui.pageCut
import com.symphonysimper.launcher.ui.theme.pageBackground
import kotlinx.coroutines.flow.first

@Composable
internal fun PageScaffold(
    title: String,
    onBack: (() -> Unit)?,
    bottom: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scroll = rememberScrollState()
    PageFrame(title, onBack, bottom, bottomShown = true, actions = {}) { end ->
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(end.padding()), content = content)
    }
}

@Composable
internal fun ListPageScaffold(
    title: String,
    onBack: () -> Unit,
    bottom: (@Composable RowScope.() -> Unit)?,
    bottomShown: Boolean = true,
    state: LazyListState,
    fromBottom: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
    list: LazyListScope.() -> Unit,
) {
    PageFrame(title, onBack, bottom, bottomShown, actions) { end ->
        LazyColumn(
            Modifier.fillMaxSize(),
            state = state,
            reverseLayout = fromBottom,
            contentPadding = end.padding(sides = PageSide),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap, if (fromBottom) Alignment.Bottom else Alignment.Top),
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
    actions: @Composable RowScope.() -> Unit,
    body: @Composable (PageEnd) -> Unit,
) {
    val background = MaterialTheme.colorScheme.pageBackground
    val barShown = bottom != null && bottomShown
    val end = animateDpAsState(
        if (barShown) BarRise - CutRise + ListEndGap else PageEndGap,
        MaterialTheme.motionScheme.fastEffectsSpec(),
    )
    val shown = animateFloatAsState(if (barShown) 1f else 0f, MaterialTheme.motionScheme.fastEffectsSpec())
    val cut = pageCut(shown)
    val pageEnd = remember(end) { PageEnd(end) }
    val bar = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    ProvideTextStyle(Hyphenated) {
        Column(
            Modifier
                .fillMaxSize()
                .background(background)
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))
                .nestedScroll(bar.nestedScrollConnection),
        ) {
            LargeFlexibleTopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.zIndex(1f).background(background),
                navigationIcon = {
                    if (onBack != null) InlineIconButton(Ic.back, stringResource(R.string.back), onBack)
                },
                actions = actions,
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent),
                scrollBehavior = bar,
            )
            Box(Modifier.weight(1f)) {
                Box(Modifier.windowInsetsPadding(cut)) { body(pageEnd) }
                if (bottom != null) BottomBar(bottomShown, Modifier.align(Alignment.BottomCenter), bottom)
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
private fun BottomBar(shown: Boolean, modifier: Modifier, content: @Composable RowScope.() -> Unit) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        shown,
        modifier,
        enter = expandVertically(motion.fastEffectsSpec()) + fadeIn(motion.fastEffectsSpec()),
        exit = shrinkVertically(motion.fastEffectsSpec()) + fadeOut(motion.fastEffectsSpec()),
    ) {
        SnackbarAnchor {
            Row(
                Modifier.padding(horizontal = PageSide).windowInsetsPadding(bottomFloor()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}

private val ListEndGap = 4.dp
private val PageEndGap = 12.dp
private val Hyphenated = TextStyle(hyphens = Hyphens.Auto)
