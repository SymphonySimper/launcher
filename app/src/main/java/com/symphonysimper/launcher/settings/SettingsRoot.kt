package com.symphonysimper.launcher.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.res.stringResource
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R

internal enum class Page(val parent: Page?) { Main(null), Welcome(null), Dock(Main), AddApp(Dock), Hidden(Main), Shortcuts(Main), Clock(Main), ClockApp(Clock), CalendarApp(Clock), Engine(Main), Contacts(Main), Style(Main), Backup(Main), About(Main) }

@Composable
internal fun SettingsRoot(resumes: Int, start: Page, heldApp: String?) {
    val prefs = LauncherApp.instance.prefs
    val repo = LauncherApp.instance.apps
    var trail by rememberSaveable { mutableStateOf(listOf(start)) }
    val held = rememberSaveableStateHolder()
    val go = { next: List<Page> ->
        (trail - next.toSet()).forEach { held.removeState(it.name) }
        trail = next
    }
    val page = trail.last()
    val open = { next: Page -> go(trail + next) }
    val arrivals = remember { Arrivals(heldApp) }
    val scope = rememberCoroutineScope()
    val back = { go(if (trail.size > 1) trail.dropLast(1) else listOf(page.parent ?: page)) }
    BackHandler(trail.size > 1 || page.parent != null, back)
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val notify = remember(scope, resources) { Notify(scope, snackbar, resources) }
    val lift = remember { mutableIntStateOf(0) }
    CompositionLocalProvider(LocalNotify provides notify, LocalSnackbarLift provides lift) {
        Box(Modifier.fillMaxSize()) {
            val fade = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
            AnimatedContent(page, transitionSpec = { fadeIn(fade) togetherWith fadeOut(fade) }, label = "page") { shownPage ->
                held.SaveableStateProvider(shownPage.name) {
                    when (shownPage) {
                        Page.Main -> MainPage(resumes, open)
                        Page.Welcome -> WelcomePage(resumes)
                        Page.Dock -> DockPage(back, arrivals) { open(Page.AddApp) }
                        Page.AddApp -> PickAppPage(stringResource(R.string.add_app), back, offer = { it.key !in prefs.dock && it.key !in prefs.hidden }) {
                            repo.dock += it.key
                        }
                        Page.Hidden -> HiddenPage(back, arrivals)
                        Page.Shortcuts -> ShortcutsPage(back, arrivals)
                        Page.Clock -> ClockPage(back, open)
                        Page.ClockApp -> PickAppPage(
                            stringResource(R.string.clock_app), back,
                            offer = { it.key != prefs.clockApp },
                            onDefault = { prefs.clockApp = "" }.takeIf { repo.find(prefs.clockApp) != null },
                        ) { prefs.clockApp = it.key }
                        Page.CalendarApp -> PickAppPage(
                            stringResource(R.string.calendar_app), back,
                            offer = { it.key != prefs.calendarApp },
                            onDefault = { prefs.calendarApp = "" }.takeIf { repo.find(prefs.calendarApp) != null },
                        ) { prefs.calendarApp = it.key }
                        Page.Engine -> EnginePage(back)
                        Page.Contacts -> ContactsPage(resumes, back)
                        Page.Style -> StylePage(back)
                        Page.Backup -> BackupPage(resumes, back)
                        Page.About -> AboutPage(back)
                    }
                }
            }
            NoticeHost(snackbar, lift, Modifier.align(Alignment.BottomCenter))
        }
    }
}
