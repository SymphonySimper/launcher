package com.symphonysimper.launcher.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import kotlinx.coroutines.launch
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.MAX_DOCK
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.Visibility

internal enum class Page(val parent: Page?) { Main(null), Welcome(null), Dock(Main), AddApp(Dock), Hidden(Main), HideApp(Hidden), Engine(Main), Contacts(Main), Style(Main), Size(Style), About(Main), Backup(Main), Themes(Style), ThemeEditor(Themes), Framing(ThemeEditor) }

@Composable
internal fun SettingsRoot(resumes: Int, start: Page) {
    val prefs = LauncherApp.instance.prefs
    var trail by rememberSaveable { mutableStateOf(listOf(start)) }
    val held = rememberSaveableStateHolder()
    val go = { next: List<Page> ->
        (trail - next.toSet()).forEach { held.removeState(it.name) }
        trail = next
    }
    val page = trail.last()
    val open = { next: Page -> go(trail + next) }
    val session = rememberThemeSession()
    val arrivals = remember { Arrivals() }
    val scope = rememberCoroutineScope()
    val back = {
        if (page == Page.ThemeEditor) session.leave()
        go(if (trail.size > 1) trail.dropLast(1) else listOf(page.parent ?: page))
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
            AnimatedContent(page, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "page") { shownPage ->
                held.SaveableStateProvider(shownPage.name) {
                    when (shownPage) {
                        Page.Main -> MainPage(resumes, open)
                        Page.Welcome -> WelcomePage(resumes, open)
                        Page.Dock -> DockPage(back) { open(Page.AddApp) }
                        Page.AddApp -> AddAppPage(back, offer = { it.key !in prefs.dock && it.key !in prefs.hidden }) {
                            prefs.dock = (prefs.dock + it.key).take(MAX_DOCK)
                        }
                        Page.Hidden -> HiddenPage(back, arrivals) { open(Page.HideApp) }
                        Page.HideApp -> AddAppPage(back, offer = { prefs.visibility(it.key) == Visibility.Drawer }) {
                            prefs.setVisibility(it.key, Visibility.SearchOnly)
                            arrivals.land(it.key)
                        }
                        Page.Engine -> EnginePage(back)
                        Page.Contacts -> ContactsPage(resumes, back)
                        Page.Size -> SizePage(back)
                        Page.Style -> StylePage(back, open)
                        Page.About -> AboutPage(back)
                        Page.Backup -> BackupPage(resumes, back)
                        Page.Themes -> ThemesPage(back) { id, isNew ->
                            session.edit(id, isNew)
                            open(Page.ThemeEditor)
                        }
                        Page.ThemeEditor -> ThemeEditorPage(session, back, openFraming = { open(Page.Framing) }) { deleted ->
                            go(trail.dropLast(1))
                            notify(deleted.message(resources), action = NoticeAction(R.string.undo) { LauncherApp.instance.themes.undo(deleted) })
                        }
                        Page.Framing -> FramingPage(session, back) { framed ->
                            session.framed(framed)
                            go(trail.dropLast(1))
                        }
                    }
                }
            }
            NoticeHost(snackbar, lift.intValue, Modifier.align(Alignment.BottomCenter))
        }
    }
}
