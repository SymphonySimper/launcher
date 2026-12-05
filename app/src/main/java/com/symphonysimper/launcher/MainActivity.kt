package com.symphonysimper.launcher

import android.content.Intent
import android.os.Bundle
import android.view.MotionEvent
import java.io.File
import java.io.FileDescriptor
import java.io.PrintWriter
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.core.view.WindowInsetsCompat
import com.symphonysimper.launcher.ui.Drawer
import com.symphonysimper.launcher.ui.Home
import com.symphonysimper.launcher.ui.SearchField
import com.symphonysimper.launcher.ui.rememberContacts
import com.symphonysimper.launcher.ui.rememberShowSettings
import com.symphonysimper.launcher.ui.DrawerState
import com.symphonysimper.launcher.ui.rememberDrawerState
import com.symphonysimper.launcher.ui.searchBarBottom
import com.symphonysimper.launcher.ui.theme.LauncherTheme
import com.symphonysimper.launcher.ui.theme.Scaled
import com.symphonysimper.launcher.ui.theme.isDark
import kotlinx.coroutines.runBlocking

class MainActivity : ComponentActivity() {
    private var resetSignal by mutableIntStateOf(0)
    private var homeSignal by mutableIntStateOf(0)
    private var homeGestureSignal by mutableIntStateOf(0)
    private var edgeTouch = EdgeTouch.None

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.enableEdgeToEdge(window)
        followPortraitOnly()
        setContent {
            LauncherTheme {
                Scaled(LauncherApp.instance.prefs.layoutScale) { LauncherRoot(resetSignal, homeSignal, homeGestureSignal) }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        // An app that opens with a focused text field keeps the keyboard up. The launcher only learns
        // it closed once it's back on screen. Its first frames would then be laid out above the keyboard.
        WindowCompat.getInsetsController(window, window.decorView).hide(WindowInsetsCompat.Type.ime())
    }

    override fun onResume() {
        super.onResume()
        val prefs = LauncherApp.instance.prefs
        when {
            !prefs.welcomed -> {
                prefs.welcomed = true
                prefs.stayAwakeTileOffered = true
                openWelcome()
            }
            !prefs.stayAwakeTileOffered && !prefs.stayAwakeTileAdded -> {
                prefs.stayAwakeTileOffered = true
                requestAddStayAwakeTile()
            }
            else -> reopenWelcomeAfterHomeRole()
        }
    }

    override fun onStop() {
        super.onStop()
        resetSignal++
    }

    // The system takes over a swipe from the bottom gesture area as the home or recents gesture.
    // It cancels the touch for this window, then moves focus to its own input window.
    // Both happen while the finger still moves. The home intent only comes on release.
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN ->
                edgeTouch = if (event.y >= window.decorView.height - gestureEdge()) EdgeTouch.Down else EdgeTouch.None
            MotionEvent.ACTION_CANCEL -> if (edgeTouch == EdgeTouch.Down) edgeTouch = EdgeTouch.TakenOver
        }
        return super.dispatchTouchEvent(event)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus && edgeTouch == EdgeTouch.TakenOver) homeGestureSignal++
        edgeTouch = EdgeTouch.None
    }

    private fun gestureEdge(): Int =
        ViewCompat.getRootWindowInsets(window.decorView)?.getInsets(WindowInsetsCompat.Type.mandatorySystemGestures())?.bottom ?: 0

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) homeSignal++
    }

    /**
     * Backs up and restores settings and themes from a computer, so testing that reinstalls the
     * launcher can put them back. Only adb and the system may call this (it needs the DUMP
     * permission). The zip lives in the app's external files folder, which adb can read and write:
     *
     *   adb shell dumpsys activity com.symphonysimper.launcher/.MainActivity backup
     *   adb pull /sdcard/Android/data/com.symphonysimper.launcher/files/backup.zip
     *   adb push backup.zip /sdcard/Android/data/com.symphonysimper.launcher/files/backup.zip
     *   adb shell dumpsys activity com.symphonysimper.launcher/.MainActivity restore
     */
    override fun dump(prefix: String, fd: FileDescriptor?, writer: PrintWriter, args: Array<out String>?) {
        val themes = LauncherApp.instance.themes
        val file = File(getExternalFilesDir(null), "backup.zip")
        when (args?.firstOrNull()) {
            "backup" -> runCatching { runBlocking { file.outputStream().use { themes.backUp(it) } } }
                .onSuccess { writer.println("Saved ${file.path}") }
                .onFailure { writer.println("Couldn't save the backup: ${it.message}") }
            "restore" -> runCatching { runBlocking { file.inputStream().use { themes.restore(it) } } }
                .onSuccess {
                    LauncherApp.instance.wallpaper.follow()
                    writer.println("Backup restored")
                }
                .onFailure { writer.println("That isn't a launcher backup: ${it.message}") }
            else -> super.dump(prefix, fd, writer, args)
        }
    }
}

private const val ScrimAlpha = 0.28f

private enum class EdgeTouch { None, Down, TakenOver }

@Composable
private fun SystemBarIcons(drawer: DrawerState) {
    val activity = LocalActivity.current ?: return
    val density = LocalDensity.current
    val statusBarTop = WindowInsets.statusBars.getTop(density)
    val navigationBarBottom = WindowInsets.navigationBars.getBottom(density)
    val sheetUnderStatusBar by remember(statusBarTop) {
        derivedStateOf { (1f - drawer.progress) * drawer.range < statusBarTop }
    }
    val sheetUnderNavigationBar by remember(navigationBarBottom) {
        derivedStateOf { drawer.progress * drawer.range > navigationBarBottom }
    }
    val onPage = if (MaterialTheme.colorScheme.isDark) Tone.Light else Tone.Dark
    val tones = LauncherApp.instance.wallpaper.tones
    val statusBar = if (sheetUnderStatusBar) onPage else tones.statusBar
    val navigationBar = if (sheetUnderNavigationBar) onPage else tones.navigationBar
    DisposableEffect(statusBar, navigationBar) {
        WindowCompat.getInsetsController(activity.window, activity.window.decorView).run {
            isAppearanceLightStatusBars = statusBar == Tone.Dark
            isAppearanceLightNavigationBars = navigationBar == Tone.Dark
        }
        onDispose {}
    }
}

private val SheetCorner = 28.dp

@Composable
private fun LauncherRoot(resetSignal: Int, homeSignal: Int, homeGestureSignal: Int) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val prefs = LauncherApp.instance.prefs
    val repo = LauncherApp.instance.apps
    val drawer = rememberDrawerState()
    val search = rememberTextFieldState()
    val query by remember { derivedStateOf { search.text.toString() } }
    val searchFocus = remember { FocusRequester() }
    var focusOnOpen by remember { mutableStateOf(false) }

    LaunchedEffect(resetSignal) { drawer.snapTo(false) }
    LaunchedEffect(homeSignal) { if (drawer.open) drawer.snapTo(false) }
    LaunchedEffect(homeGestureSignal) { if (drawer.open) drawer.animateTo(false) }
    val wallpaper = LauncherApp.instance.wallpaper
    LifecycleStartEffect(wallpaper) {
        val stopWatching = wallpaper.watchColors()
        onStopOrDispose { stopWatching() }
    }
    val contactSearch = LauncherApp.instance.contacts
    LifecycleStartEffect(contactSearch, prefs.contacts) {
        val stopWatching = contactSearch.watch()
        onStopOrDispose { stopWatching() }
    }
    SystemBarIcons(drawer)
    BackHandler(drawer.open) { drawer.animateTo(false) }
    LaunchedEffect(drawer.open) {
        if (drawer.open) {
            if (focusOnOpen) searchFocus.requestFocus()
        } else {
            focusManager.clearFocus()
            search.clearText()
        }
        focusOnOpen = false
    }

    val searchable = remember(repo.all, prefs.hidden) { repo.all.filter { it.key !in prefs.hidden } }
    val inDrawer = remember(searchable, prefs.searchOnly) { searchable.filter { it.key !in prefs.searchOnly } }
    val dock = remember(repo.all, prefs.dock) { prefs.dock.mapNotNull(repo::find) }
    val uses = prefs.appUses.counts
    val appResults = remember(searchable, query, uses) { rankApps(searchable, query, uses) }
    val contacts = rememberContacts(query)
    val showSettings = rememberShowSettings(query)
    val url = remember(query) { webUrl(query) }
    val answer = remember(query) { calculate(query) }

    fun onEnter() {
        when {
            query.isBlank() -> Unit
            url != null -> context.openUrl(url)
            answer != null -> context.copy(answer)
            appResults.isNotEmpty() -> context.launch(appResults.first())
            contacts.isNotEmpty() -> context.openContact(contacts.first())
            else -> context.webSearch(query)
        }
    }

    val scrim = MaterialTheme.colorScheme.scrim
    Box(Modifier.fillMaxSize().onSizeChanged { drawer.range = it.height.toFloat() }) {
        Home(
            dock = dock,
            drawer = drawer,
            onSystemSettings = { context.openSystemSettings() },
            onLauncherSettings = { context.openLauncherSettings() },
            onThemes = { context.openThemes() },
        )
        Box(
            Modifier.fillMaxSize().drawBehind {
                val p = drawer.progress
                if (p > 0f && p < 1f) drawRect(scrim, alpha = ScrimAlpha * p)
            },
        )
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val p = drawer.progress
                translationY = (1f - p) * size.height
                // The top corners square off as the sheet reaches the top. All four corners are rounded
                // to keep the fast round-rect clip. The bottom two stay below the screen until the
                // sheet is fully open, and by then the radius is 0.
                shape = RoundedCornerShape(SheetCorner.toPx() * (1f - p))
                clip = true
            },
        ) {
            Drawer(apps = inDrawer, query = query, url = url, answer = answer, appResults = appResults, contacts = contacts, showSettings = showSettings, drawer = drawer)
        }
        SearchField(
            state = search,
            onSearch = ::onEnter,
            focusRequester = searchFocus,
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            iconColor = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.ime))
                .padding(start = 16.dp, end = 16.dp, bottom = searchBarBottom())
                .fillMaxWidth()
                .focusProperties { canFocus = drawer.open }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(pass = PointerEventPass.Initial)
                        if (!drawer.open) {
                            focusOnOpen = true
                            drawer.animateTo(true)
                        }
                    }
                },
        )
    }
}
