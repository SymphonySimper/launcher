package com.symphonysimper.launcher.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import com.symphonysimper.launcher.ui.bottomGap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.material3.TwoRowsTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.MAX_DOCK
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.Visibility
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.InlineIconButton
import com.symphonysimper.launcher.ui.theme.pageBackground

internal enum class Page(val parent: Page?) { Main(null), Welcome(null), Dock(Main), AddApp(Dock), Hidden(Main), HideApp(Hidden), Engine(Main), Contacts(Main), Size(Main), About(Main), Backup(Main), Themes(Main), ThemeEditor(Themes), Framing(ThemeEditor) }

@Composable
internal fun SettingsRoot(resumes: Int, start: Page) {
    val prefs = LauncherApp.instance.prefs
    var trail by rememberSaveable { mutableStateOf(listOf(start)) }
    val page = trail.last()
    val open = { next: Page -> trail = trail + next }
    val session = rememberThemeSession()
    val scope = rememberCoroutineScope()
    val back = {
        if (page == Page.ThemeEditor) session.leave()
        trail = if (trail.size > 1) trail.dropLast(1) else listOf(page.parent ?: page)
    }
    LifecycleStartEffect(Unit) {
        onStopOrDispose {
            LauncherApp.instance.wallpaper.follow()
            if (Page.Themes in trail) scope.launch { LauncherApp.instance.themes.prune() }
        }
    }
    BackHandler(trail.size > 1 || page.parent != null, back)
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val notify = remember(scope, resources) { Notify(scope, snackbar, resources) }
    val lift = remember { mutableIntStateOf(0) }
    CompositionLocalProvider(LocalNotify provides notify, LocalSnackbarLift provides lift) {
        Box(Modifier.fillMaxSize()) {
            AnimatedContent(page, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "page") {
                when (it) {
                    Page.Main -> MainPage(resumes, open)
                    Page.Welcome -> WelcomePage(resumes, open)
                    Page.Dock -> DockPage(back) { open(Page.AddApp) }
                    Page.AddApp -> AddAppPage(back, offer = { it.key !in prefs.dock && it.key !in prefs.hidden }) {
                        prefs.dock = (prefs.dock + it.key).take(MAX_DOCK)
                    }
                    Page.Hidden -> HiddenPage(back) { open(Page.HideApp) }
                    Page.HideApp -> AddAppPage(back, offer = { prefs.visibility(it.key) == Visibility.Drawer }) {
                        prefs.setVisibility(it.key, Visibility.SearchOnly)
                    }
                    Page.Engine -> EnginePage(back)
                    Page.Contacts -> ContactsPage(resumes, back)
                    Page.Size -> SizePage(back)
                    Page.About -> AboutPage(back)
                    Page.Backup -> BackupPage(back)
                    Page.Themes -> ThemesPage(back) { id, isNew ->
                        session.edit(id, isNew)
                        open(Page.ThemeEditor)
                    }
                    Page.ThemeEditor -> ThemeEditorPage(session, back, openFraming = { open(Page.Framing) }) { deleted ->
                        trail = trail.dropLast(1)
                        notify(deleted.message(resources), action = NoticeAction(R.string.undo) { LauncherApp.instance.themes.undo(deleted) })
                    }
                    Page.Framing -> FramingPage(session, back) { framed ->
                        session.framed(framed)
                        trail = trail.dropLast(1)
                    }
                }
            }
            NoticeHost(snackbar, lift.intValue, Modifier.align(Alignment.BottomCenter))
        }
    }
}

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
    val background = MaterialTheme.colorScheme.pageBackground
    val selecting = selection?.active == true
    val heading = if (selecting) pluralStringResource(R.plurals.selected, selection.keys.size, selection.keys.size) else title
    BackHandler(selecting) { selection?.clear() }
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    ProvideTextStyle(Hyphenated) {
        Column(
            Modifier
                .fillMaxSize()
                .background(background)
                .nestedScroll(scroll.nestedScrollConnection)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
        ) {
            TwoRowsTopAppBar(
                title = { expanded ->
                    if (expanded) {
                        Text(heading, Modifier.paddingFromBaseline(bottom = ExpandedTitleGap), style = MaterialTheme.typography.displaySmall)
                    } else {
                        Text(heading, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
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
                colors = TopAppBarDefaults.topAppBarColors(containerColor = background, scrolledContainerColor = background),
                collapsedHeight = TopAppBarDefaults.LargeAppBarCollapsedHeight,
                expandedHeight = TopAppBarDefaults.LargeFlexibleAppBarWithoutSubtitleExpandedHeight,
                scrollBehavior = scroll,
            )
            Column(Modifier.weight(1f), content = content)
            if (bottom != null) BottomBar(bottomShown, bottom)
        }
    }
}

@Composable
private fun BottomBar(shown: Boolean, content: @Composable RowScope.() -> Unit) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        shown,
        enter = expandVertically(motion.fastEffectsSpec()) + fadeIn(motion.fastEffectsSpec()),
        exit = shrinkVertically(motion.fastEffectsSpec()) + fadeOut(motion.fastEffectsSpec()),
    ) {
        SnackbarAnchor {
            Row(
                Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = bottomGap()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}

private val ExpandedTitleGap = 22.dp
private val Hyphenated = TextStyle(hyphens = Hyphens.Auto)
