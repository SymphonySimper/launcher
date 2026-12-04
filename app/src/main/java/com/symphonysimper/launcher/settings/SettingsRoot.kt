package com.symphonysimper.launcher.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.MAX_DOCK
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.Visibility
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.InlineIconButton
import com.symphonysimper.launcher.ui.theme.pageBackground
import kotlinx.coroutines.launch

internal enum class Page(val parent: Page?) { Main(null), Welcome(null), Dock(Main), AddApp(Dock), Hidden(Main), HideApp(Hidden), Engine(Main), Contacts(Main), Style(Main), Themes(Style), ThemeEditor(Themes), Framing(ThemeEditor) }

internal val LocalNotify = staticCompositionLocalOf<(Int) -> Unit> { {} }

@Composable
internal fun SettingsRoot(resumes: Int, start: Page) {
    val prefs = LauncherApp.instance.prefs
    var trail by rememberSaveable { mutableStateOf(listOf(start)) }
    val page = trail.last()
    val open = { next: Page -> trail = trail + next }
    val session = rememberThemeSession()
    val back = {
        when (page) {
            Page.ThemeEditor -> session.closeEditor()
            Page.Framing -> if (session.original == null) session.discardNew()
            else -> Unit
        }
        trail = if (trail.size > 1) trail.dropLast(1) else listOf(page.parent ?: page)
    }
    val inThemes = Page.Themes in trail
    LaunchedEffect(inThemes) { if (!inThemes) session.release() }
    BackHandler(trail.size > 1 || page.parent != null, back)
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    val notify: (Int) -> Unit = { message ->
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(resources.getString(message))
        }
    }
    CompositionLocalProvider(LocalNotify provides notify) {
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
                    Page.Style -> StylePage(back) { open(Page.Themes) }
                    Page.Themes -> ThemesPage(session, back, openEditor = { open(Page.ThemeEditor) }, openFraming = { open(Page.Framing) })
                    Page.ThemeEditor -> ThemeEditor(session, back) { open(Page.Framing) }
                    Page.Framing -> FramingPage(session, back) { framed ->
                        if (session.original == null) {
                            session.keepNew(framed) { trail = trail.dropLast(1) + Page.ThemeEditor }
                        } else {
                            session.framed(framed)
                            trail = trail.dropLast(1)
                        }
                    }
                }
            }
            SnackbarHost(
                snackbar,
                Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
            )
        }
    }
}

@Composable
internal fun PageScaffold(
    title: String,
    onBack: (() -> Unit)?,
    bottom: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val background = MaterialTheme.colorScheme.pageBackground
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Column(
        Modifier
            .fillMaxSize()
            .background(background)
            .nestedScroll(scroll.nestedScrollConnection)
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
    ) {
        LargeFlexibleTopAppBar(
            title = { Text(title) },
            navigationIcon = {
                if (onBack != null) {
                    InlineIconButton(Ic.back, stringResource(R.string.back), onBack)
                }
            },
            actions = actions,
            colors = TopAppBarDefaults.topAppBarColors(containerColor = background, scrolledContainerColor = background),
            scrollBehavior = scroll,
        )
        Column(Modifier.weight(1f), content = content)
        bottom?.invoke()
    }
}

@Composable
internal fun Title(text: String) = Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
