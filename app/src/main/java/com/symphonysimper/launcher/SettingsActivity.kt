package com.symphonysimper.launcher

import android.graphics.Bitmap
import android.Manifest
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.util.lerp
import androidx.compose.ui.unit.LayoutDirection
import android.app.NotificationManager
import android.app.Activity
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.unit.Dp
import com.symphonysimper.launcher.ui.theme.Sizes
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.graphics.Shape
import com.symphonysimper.launcher.ui.SplitGap
import com.symphonysimper.launcher.ui.splitShape
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.FilledIconButton
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.geometry.Size
import kotlin.math.roundToInt
import kotlin.math.ceil
import kotlin.math.max
import androidx.core.view.WindowCompat
import com.symphonysimper.launcher.ui.theme.isDark
import android.app.StatusBarManager
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.navigationBars
import kotlinx.coroutines.launch
import com.symphonysimper.launcher.ui.theme.pageBackground
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.symphonysimper.launcher.ui.AppIcon
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.SearchField
import com.symphonysimper.launcher.ui.theme.LauncherTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        followPortraitOnly()
        val start = intent.getStringExtra(StartPage)?.let(Page::valueOf) ?: Page.Main
        setContent { LauncherTheme { SettingsRoot(resumes, start) } }
    }

    private var resumes by mutableIntStateOf(0)

    override fun onResume() {
        super.onResume()
        resumes++
    }
}

private enum class Page(val parent: Page?) { Main(null), Welcome(null), Dock(Main), AddApp(Dock), Hidden(Main), HideApp(Hidden), Engine(Main), Wallpaper(Main) }

private const val StartPage = "page"

private fun Context.openSettings(page: Page) = startWithPlainSplash(
    Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK).putExtra(StartPage, page.name),
)

fun Context.openLauncherSettings() = openSettings(Page.Main)

fun Context.openDockSettings() = openSettings(Page.Dock)

fun Context.openWelcome() = openSettings(Page.Welcome)

private var welcomeWaitsForHome = false

// Android brings up the new home app as soon as it gets the role, which hides the welcome page.
fun Context.reopenWelcomeAfterHomeRole() {
    if (!welcomeWaitsForHome || !getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)) return
    welcomeWaitsForHome = false
    openWelcome()
}

private val LocalNotify = staticCompositionLocalOf<(String) -> Unit> { {} }

@Composable
private fun SettingsRoot(resumes: Int, start: Page) {
    val prefs = LauncherApp.instance.prefs
    var trail by rememberSaveable { mutableStateOf(listOf(start)) }
    val page = trail.last()
    val open = { next: Page -> trail = trail + next }
    val back = { trail = if (trail.size > 1) trail.dropLast(1) else listOf(page.parent ?: page) }
    BackHandler(trail.size > 1 || page.parent != null, back)
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val notify: (String) -> Unit = { message ->
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message)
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
                    Page.Wallpaper -> WallpaperPage(resumes, back)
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
private fun PageScaffold(
    title: String,
    onBack: (() -> Unit)?,
    bottom: (@Composable () -> Unit)? = null,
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
                    IconButton(onClick = onBack, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(Sizes.MinTouch)) {
                        Icon(Ic.back, "Back")
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = background, scrolledContainerColor = background),
            scrollBehavior = scroll,
        )
        Column(Modifier.weight(1f), content = content)
        bottom?.invoke()
    }
}

@Composable
private fun Title(text: String) = Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)

private val itemColors @Composable get() = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceBright)

@Composable
private fun SectionHeader(text: String, modifier: Modifier) =
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)

@Composable
private fun Group(header: String? = null, content: @Composable ColumnScope.() -> Unit) {
    if (header != null) SectionHeader(header, Modifier.padding(start = 28.dp, top = 18.dp, bottom = 8.dp))
    Column(
        Modifier.padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        content = content,
    )
}

@Composable
private fun Lead(icon: ImageVector) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = MaterialTheme.colorScheme.onSecondaryContainer) }
}

@Composable
private fun NavRow(i: Int, n: Int, icon: ImageVector, title: String, onClick: () -> Unit) {
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(i, n),
        colors = itemColors,
        leadingContent = { Lead(icon) },
        trailingContent = { Icon(Ic.chevron, null) },
    ) { Title(title) }
}

@Composable
private fun SwitchRow(
    i: Int,
    n: Int,
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    // Plain onClick, not the checked variant: that one tints the whole row when on.
    SegmentedListItem(
        onClick = { onChange(!checked) },
        shapes = ListItemDefaults.segmentedShapes(i, n),
        colors = itemColors,
        leadingContent = { Lead(icon) },
        trailingContent = { MonoSwitch(checked) },
    ) { Title(title) }
}

@Composable
private fun MonoSwitch(checked: Boolean) = Switch(
    checked = checked,
    onCheckedChange = null,
    thumbContent = if (checked) {
        { Icon(Ic.check, null, Modifier.size(SwitchDefaults.IconSize)) }
    } else null,
)

private class Access(
    val isDefault: Boolean,
    val badges: Boolean,
    val contacts: Boolean,
    val askHome: () -> Unit,
    val askBadges: () -> Unit,
    val askContacts: () -> Unit,
)

@Composable
private fun rememberAccess(resumes: Int): Access {
    val context = LocalContext.current
    val prefs = LauncherApp.instance.prefs
    val roles = context.getSystemService(RoleManager::class.java)

    // The role dialog needs to know who is asking. It only learns that when started for a result.
    // If it's dismissed, or Android won't show it after two refusals, open the system's home app picker.
    val home = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (!roles.isRoleHeld(RoleManager.ROLE_HOME)) context.start(Intent(Settings.ACTION_HOME_SETTINGS))
    }
    val contacts = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        prefs.contacts = it[Manifest.permission.READ_CONTACTS] == true
    }
    return remember(resumes) {
        val badgeService = ComponentName(context, BadgeService::class.java)
        Access(
            isDefault = roles.isRoleHeld(RoleManager.ROLE_HOME),
            badges = context.getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(badgeService),
            contacts = context.hasContactsPermission(),
            askHome = { home.launch(roles.createRequestRoleIntent(RoleManager.ROLE_HOME)) },
            askBadges = {
                context.start(
                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                        .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, badgeService.flattenToString()),
                )
            },
            askContacts = { contacts.launch(arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE)) },
        )
    }
}

@Composable
private fun MainPage(resumes: Int, open: (Page) -> Unit) {
    val context = LocalContext.current
    val prefs = LauncherApp.instance.prefs
    val notify = LocalNotify.current
    val access = rememberAccess(resumes)
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching { context.contentResolver.openOutputStream(uri)!!.use { it.write(prefs.toJson().toByteArray()) } }
            .onSuccess { notify("Settings saved") }
            .onFailure { notify("Couldn't save the file") }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching { prefs.fromJson(context.contentResolver.openInputStream(uri)!!.use { it.reader().readText() }) }
            .onSuccess { notify("Settings restored") }
            .onFailure { notify("That isn't a launcher backup") }
    }

    PageScaffold("Launcher", onBack = null) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            if (!access.isDefault) {
                Group {
                    NavRow(0, 1, Ic.home, "Set as default launcher", access.askHome)
                }
                Spacer(Modifier.height(12.dp))
            }
            Group("Wallpaper & style") {
                NavRow(0, 4, Ic.image, "Wallpaper") { open(Page.Wallpaper) }
                SwitchRow(1, 4, Ic.dock, "Themed dock icons", prefs.themedDock, { prefs.themedDock = it })
                SwitchRow(2, 4, Ic.apps, "Themed drawer icons", prefs.themedDrawer, { prefs.themedDrawer = it })
                SwitchRow(3, 4, Ic.bell, "Notification badges", prefs.badges && access.badges, { on ->
                    prefs.badges = on
                    if (on && !access.badges) access.askBadges()
                })
            }
            Group("Home & drawer") {
                NavRow(0, 3, Ic.dock, "Dock") { open(Page.Dock) }
                NavRow(1, 3, Ic.hide, "Hidden apps") { open(Page.Hidden) }
                SwitchRow(2, 3, Ic.portrait, "Portrait only", prefs.portraitOnly, { prefs.portraitOnly = it })
            }
            Group("Search") {
                NavRow(0, 2, Ic.globe, "Search engine") { open(Page.Engine) }
                SwitchRow(1, 2, Ic.person, "Contacts", prefs.contacts && access.contacts, { on ->
                    if (on && !access.contacts) {
                        access.askContacts()
                    } else {
                        prefs.contacts = on
                    }
                })
            }
            Group("Quick Settings") {
                StayAwakeTileRow(0, 1)
            }
            Group("Backup") {
                NavRow(0, 2, Ic.download, "Back up settings") { export.launch("launcher-backup.json") }
                NavRow(1, 2, Ic.upload, "Restore settings") { import.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
            }
            Spacer(Modifier.height(24.dp))
            Group {
                NavRow(0, 1, Ic.bug, "Report a bug") { context.reportBug() }
            }
        }
    }
}

@Composable
private fun StayAwakeTileRow(i: Int, n: Int) {
    val context = LocalContext.current
    val notify = LocalNotify.current
    SetupRow(i, n, Ic.coffee, "Stay awake", "Keeps the screen on until you lock the phone", LauncherApp.instance.prefs.stayAwakeTileAdded) {
        context.requestAddStayAwakeTile { result ->
            when (result) {
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> notify("Stay awake is in Quick Settings now")
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> notify("Stay awake is already in Quick Settings")
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> Unit
                else -> notify("Couldn't add it from here. Edit Quick Settings and drag Stay awake in.")
            }
        }
    }
}

@Composable
private fun SetupRow(i: Int, n: Int, icon: ImageVector, title: String, description: String, done: Boolean, onClick: () -> Unit) {
    val shapes = ListItemDefaults.segmentedShapes(i, n)
    val lead = @Composable { Lead(icon) }
    val support = @Composable { Text(description) }
    if (done) {
        SegmentedListItem(
            shapes = shapes,
            colors = itemColors,
            leadingContent = lead,
            supportingContent = support,
            trailingContent = { Icon(Ic.check, "Added", tint = MaterialTheme.colorScheme.primary) },
        ) { Title(title) }
    } else {
        SegmentedListItem(
            onClick = onClick,
            shapes = shapes,
            colors = itemColors,
            leadingContent = lead,
            supportingContent = support,
            trailingContent = { Icon(Ic.add, null) },
        ) { Title(title) }
    }
}

@Composable
private fun WelcomePage(resumes: Int, open: (Page) -> Unit) {
    val prefs = LauncherApp.instance.prefs
    val activity = LocalActivity.current
    val access = rememberAccess(resumes)
    val askAgain = "On in your backup. Allow it on this phone."
    val leave: () -> Unit = {
        welcomeWaitsForHome = false
        activity?.finish()
    }
    BackHandler(onBack = leave)
    LaunchedEffect(access.isDefault) { if (access.isDefault) welcomeWaitsForHome = false }

    PageScaffold("Welcome", onBack = null, bottom = {
        Button(
            onClick = leave,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier
                .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = Sizes.ThumbLift)
                .fillMaxWidth()
                .height(Sizes.Control),
        ) { Text("Done") }
    }) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Text(
                "Set up what you need now. You can change all of it later in Launcher settings.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            )
            if (prefs.restoredFromAccount) {
                Group {
                    SegmentedListItem(
                        shapes = ListItemDefaults.segmentedShapes(0, 1),
                        colors = itemColors,
                        leadingContent = { Lead(Ic.cloudDone) },
                        supportingContent = { Text("Your dock, hidden apps and search came back from your Google account.") },
                    ) { Title("Settings restored") }
                }
                Spacer(Modifier.height(12.dp))
            }
            Group {
                SetupRow(0, 5, Ic.home, "Set as default launcher", "Press Home to come back here", access.isDefault) {
                    welcomeWaitsForHome = true
                    access.askHome()
                }
                val contactsAgain = prefs.restoredFromAccount && prefs.contacts && !access.contacts
                SetupRow(
                    1, 5, Ic.person, "Contacts in search",
                    if (contactsAgain) askAgain else "Call or message people from search",
                    prefs.contacts && access.contacts, access.askContacts,
                )
                val badgesAgain = prefs.restoredFromAccount && prefs.badges && !access.badges
                SetupRow(
                    2, 5, Ic.bell, "Notification badges",
                    if (badgesAgain) askAgain else "A dot on apps with something new",
                    prefs.badges && access.badges,
                ) {
                    prefs.badges = true
                    access.askBadges()
                }
                StayAwakeTileRow(3, 5)
                SegmentedListItem(
                    onClick = { open(Page.Wallpaper) },
                    shapes = ListItemDefaults.segmentedShapes(4, 5),
                    colors = itemColors,
                    leadingContent = { Lead(Ic.image) },
                    supportingContent = { Text("Pebbles, or your own images") },
                    trailingContent = { Icon(Ic.chevron, null) },
                ) { Title("Wallpaper") }
            }
        }
    }
}

private class DockReorder(initial: List<String>, private val list: LazyListState, private val save: (List<String>) -> Unit) {
    val order = initial.toMutableStateList()
    var dragging by mutableStateOf<String?>(null)
        private set
    var offset by mutableFloatStateOf(0f)
        private set

    fun start(key: String) {
        dragging = key
        offset = 0f
    }

    fun move(dy: Float) {
        val key = dragging ?: return
        offset += dy
        val items = list.layoutInfo.visibleItemsInfo
        val current = items.firstOrNull { it.key == key } ?: return
        val center = current.offset + offset + current.size / 2
        val target = items.firstOrNull { it.key != key && it.key in order && center.toInt() in it.offset until it.offset + it.size }
            ?: return
        order.add(order.indexOf(target.key), order.removeAt(order.indexOf(key)))
        offset += current.offset - target.offset
    }

    fun end() {
        if (dragging == null) return
        dragging = null
        offset = 0f
        save(order.toList())
    }

    fun remove(key: String) {
        order.remove(key)
        save(order.toList())
    }
}

@Composable
private fun DockPage(onBack: () -> Unit, onAdd: () -> Unit) {
    val prefs = LauncherApp.instance.prefs
    val repo = LauncherApp.instance.apps
    val list = rememberLazyListState()
    val drag = remember { DockReorder(prefs.dock.filter { repo.find(it) != null }, list) { prefs.dock = it } }
    val order = drag.order

    PageScaffold("Dock", onBack) {
        LazyColumn(
            state = list,
            contentPadding = PaddingValues(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            itemsIndexed(order, key = { _, key -> key }) { i, key ->
                val app = repo.find(key) ?: return@itemsIndexed
                val isDragged = drag.dragging == key
                val lift by animateFloatAsState(if (isDragged) 1f else 0f, label = "lift")
                SegmentedListItem(
                    onClick = {},
                    shapes = ListItemDefaults.segmentedShapes(i, order.size),
                    colors = if (isDragged) ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.secondaryContainer) else itemColors,
                    modifier = Modifier
                        .animateItem(placementSpec = if (isDragged) null else spring(stiffness = Spring.StiffnessMediumLow))
                        .zIndex(if (isDragged) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (isDragged) drag.offset else 0f
                            scaleX = 1f + 0.03f * lift
                            scaleY = scaleX
                            shadowElevation = 6.dp.toPx() * lift
                            shape = RoundedCornerShape(16.dp)
                        }
                        .pointerInput(key) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { drag.start(key) },
                                onDrag = { change, amount -> change.consume(); drag.move(amount.y) },
                                onDragEnd = drag::end,
                                onDragCancel = drag::end,
                            )
                        },
                    leadingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { drag.remove(key) },
                                shapes = IconButtonDefaults.shapes(),
                                modifier = Modifier.size(Sizes.MinTouch),
                            ) {
                                Icon(Ic.remove, "Remove")
                            }
                            AppIcon(app, 40.dp)
                        }
                    },
                    trailingContent = {
                        Icon(
                            Ic.drag, "Drag to reorder",
                            Modifier.size(Sizes.MinTouch).wrapContentSize().pointerInput(key) {
                                detectVerticalDragGestures(
                                    onDragStart = { drag.start(key) },
                                    onVerticalDrag = { change, dy -> change.consume(); drag.move(dy) },
                                    onDragEnd = drag::end,
                                    onDragCancel = drag::end,
                                )
                            },
                        )
                    },
                ) { Title(app.label) }
            }
            if (order.size < MAX_DOCK) {
                item(key = AddKey) { AddAppButton(onAdd) }
            }
        }
    }
}

@Composable
private fun AppListPage(
    title: String,
    onBack: () -> Unit,
    list: LazyListScope.(query: String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    PageScaffold(
        title, onBack,
        bottom = {
            SearchField(query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp))
        },
    ) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) { list(query) }
    }
}

private fun List<App>.matching(query: String) =
    if (query.isBlank()) this else filter { it.label.contains(query.trim(), ignoreCase = true) }

@Composable
private fun AddAppPage(onBack: () -> Unit, offer: (App) -> Boolean, onPick: (App) -> Unit) {
    val all = LauncherApp.instance.apps.all
    AppListPage("Add app", onBack) { query ->
        val apps = all.filter(offer).matching(query)
        itemsIndexed(apps, key = { _, app -> app.key }) { i, app ->
            AppRow(app, ListItemDefaults.segmentedShapes(i, apps.size)) {
                onPick(app)
                onBack()
            }
        }
    }
}

@Composable
private fun HiddenPage(onBack: () -> Unit, onAdd: () -> Unit) {
    val prefs = LauncherApp.instance.prefs
    val all = LauncherApp.instance.apps.all
    AppListPage("Hidden apps", onBack) { query ->
        val apps = all.filter { prefs.visibility(it.key) != Visibility.Drawer }.matching(query)
        itemsIndexed(apps, key = { _, app -> app.key }) { i, app ->
            HiddenRow(
                app,
                prefs.visibility(app.key),
                top = i == 0,
                bottom = i == apps.lastIndex,
                modifier = Modifier.animateItem(placementSpec = spring(stiffness = Spring.StiffnessMediumLow)),
            ) { prefs.setVisibility(app.key, it) }
        }
        item(key = AddKey) { AddAppButton(onAdd) }
    }
}

@Composable
private fun HiddenRow(
    app: App,
    visibility: Visibility,
    top: Boolean,
    bottom: Boolean,
    modifier: Modifier,
    onChange: (Visibility) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().height(Sizes.ControlLarge), horizontalArrangement = Arrangement.spacedBy(SplitGap)) {
        Row(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(splitShape(top, bottom, end = false))
                .background(colors.surfaceBright)
                .padding(start = 4.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { onChange(Visibility.Drawer) },
                shapes = IconButtonDefaults.shapes(),
                modifier = Modifier.size(Sizes.MinTouch),
            ) {
                Icon(Ic.remove, "Show in drawer")
            }
            AppIcon(app, 40.dp)
            Spacer(Modifier.width(16.dp))
            Text(app.label, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        VisibilityToggle(Ic.search, "Search only", visibility == Visibility.SearchOnly, splitShape(top, bottom, start = false, end = false)) {
            onChange(Visibility.SearchOnly)
        }
        VisibilityToggle(Ic.hide, "Hidden", visibility == Visibility.Hidden, splitShape(top, bottom, start = false)) {
            onChange(Visibility.Hidden)
        }
    }
}

@Composable
private fun VisibilityToggle(icon: ImageVector, label: String, checked: Boolean, shape: Shape, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    ToggleButton(
        checked = checked,
        onCheckedChange = { onClick() },
        shapes = ToggleButtonShapes(shape, splitShape(), splitShape()),
        colors = ToggleButtonDefaults.colors(
            containerColor = colors.surfaceBright,
            contentColor = colors.onSurfaceVariant,
            checkedContainerColor = colors.secondaryContainer,
            checkedContentColor = colors.onSecondaryContainer,
        ),
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier.width(Sizes.Control).fillMaxHeight().semantics { role = Role.RadioButton },
    ) { Icon(icon, label, Modifier.size(Sizes.Icon)) }
}

@Composable
private fun LazyItemScope.AddAppButton(onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.animateItem().fillMaxWidth().padding(vertical = 12.dp).height(Sizes.Control),
    ) {
        Icon(Ic.add, null)
        Spacer(Modifier.width(8.dp))
        Text("Add app")
    }
}

private const val AddKey = "add"

@Composable
private fun AppRow(app: App, shapes: ListItemShapes, onClick: () -> Unit) {
    SegmentedListItem(
        onClick = onClick,
        shapes = shapes,
        colors = itemColors,
        leadingContent = { AppIcon(app, 40.dp) },
    ) { Title(app.label) }
}

@Composable
private fun EnginePage(onBack: () -> Unit) {
    val prefs = LauncherApp.instance.prefs
    val options = ENGINES.map { (key, value) -> key to value.first } + ("custom" to "Custom")
    PageScaffold("Search engine", onBack) {
        Group {
            options.forEachIndexed { i, (key, name) ->
                SegmentedListItem(
                    onClick = { prefs.engine = key },
                    shapes = ListItemDefaults.segmentedShapes(i, options.size),
                    colors = itemColors,
                    leadingContent = { RadioButton(selected = prefs.engine == key, onClick = null) },
                    supportingContent = if (key == "custom") {
                        {
                            val problem = prefs.customUrl.takeIf { it.isNotBlank() }?.let(::searchUrlProblem)
                            OutlinedTextField(
                                value = prefs.customUrl,
                                onValueChange = {
                                    prefs.customUrl = it.trim()
                                    if (it.isNotBlank()) prefs.engine = "custom"
                                },
                                placeholder = { Text("https://…?q=%s") },
                                isError = problem != null,
                                supportingText = problem?.let { { Text(it.message) } },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            )
                        }
                    } else null,
                ) { Title(name) }
            }
        }
    }
}

@Composable
private fun WallpaperPage(resumes: Int, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = LauncherApp.instance.prefs
    val notify = LocalNotify.current
    val wallpaper = LauncherApp.instance.wallpaper
    val ours = remember(resumes, prefs.wallpaperId) { wallpaper.isOurs }
    var showDark by rememberSaveable { mutableStateOf(context.isDarkMode()) }
    var images by rememberSaveable { mutableStateOf(prefs.wallpaperImages) }
    var sameImage by rememberSaveable { mutableStateOf(prefs.sameImage) }
    var picks by rememberSaveable { mutableIntStateOf(0) }
    val lightPan = rememberSaveable { mutableFloatStateOf(prefs.lightPan) }
    val darkPan = rememberSaveable { mutableFloatStateOf(prefs.darkPan) }
    val panOf = { dark: Boolean -> if (dark) darkPan else lightPan }
    val moved by remember { derivedStateOf { lightPan.floatValue != prefs.lightPan || darkPan.floatValue != prefs.darkPan } }
    val linked = images && sameImage
    val slotDark = showDark && !linked

    val activity = LocalActivity.current
    DisposableEffect(Unit) {
        onDispose { if (activity?.isChangingConfigurations != true) wallpaper.discardDrafts() }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openInputStream(uri)!!.use { wallpaper.saveDraft(slotDark, it) }
        }.onSuccess {
            panOf(slotDark).floatValue = CENTERED
            picks++
        }.onFailure { notify("Couldn't use that image") }
    }
    val pick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    val window = LocalWindowInfo.current.containerSize
    val version = prefs.wallpaperVersion
    val lightImage = rememberWallpaperImage(dark = false, version, picks, window)
    val darkImage = rememberWallpaperImage(dark = true, version, picks, window)
    val shown = if (images) Preview.Photo(slotDark, if (slotDark) darkImage else lightImage) else Preview.Pebbles(showDark)
    val previewDark = when (shown) {
        is Preview.Pebbles -> shown.dark
        is Preview.Photo -> shown.image?.darkUnderStatusBar ?: MaterialTheme.colorScheme.isDark
    }
    SystemBarIcons(lightIcons = previewDark)

    val hasDrafts = remember(picks, version) { wallpaper.hasDrafts() }
    val changed = images != prefs.wallpaperImages || images && (sameImage != prefs.sameImage || hasDrafts || moved)
    val ready = shown !is Preview.Photo || shown.image != null

    Box(Modifier.fillMaxSize()) {
        WallpaperArt(shown, panOf, onChoose = pick, Modifier.fillMaxSize())

        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundButton(Ic.back, "Back", size = Sizes.Control, onClick = onBack)
            SourcePicker(if (images) Source.Images else Source.Pebbles, Modifier.weight(1f).height(Sizes.Control)) {
                images = it == Source.Images
            }
        }

        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(start = 12.dp, end = 12.dp, bottom = Sizes.ThumbLift),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(SplitGap)) {
                SlotPicker(
                    slots = if (images) Slot.entries else listOf(Slot.Light, Slot.Dark),
                    selected = when {
                        linked -> Slot.Same
                        showDark -> Slot.Dark
                        else -> Slot.Light
                    },
                    joinedEnd = images,
                ) { slot ->
                    if (images) sameImage = slot == Slot.Same
                    if (slot != Slot.Same) showDark = slot == Slot.Dark
                }
                if (images) {
                    val what = if (linked) "image" else if (slotDark) "dark image" else "light image"
                    val verb = if (shown is Preview.Photo && shown.image == null) "Choose" else "Change"
                    RoundButton(Ic.edit, "$verb $what", size = Sizes.ControlLarge, shape = splitPill(start = false), onClick = pick)
                }
            }
            if ((!ours || changed) && ready) {
                RoundButton(
                    Ic.check, "Set wallpaper",
                    size = Sizes.ControlLarge,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    wallpaper.set(images, sameImage, lightPan.floatValue, darkPan.floatValue)
                    context.goHome()
                    activity?.finish()
                }
            }
        }
    }
}

private val JointCorner = 4.dp

private fun splitPill(start: Boolean = true, end: Boolean = true): Shape {
    val round = CornerSize(50)
    val joint = CornerSize(JointCorner)
    return RoundedCornerShape(
        topStart = if (start) round else joint,
        topEnd = if (end) round else joint,
        bottomEnd = if (end) round else joint,
        bottomStart = if (start) round else joint,
    )
}

private val FloatShadow = 3.dp

@Composable
private fun RoundButton(
    icon: ImageVector,
    label: String,
    size: Dp,
    shape: Shape = CircleShape,
    containerColor: Color = MaterialTheme.colorScheme.surfaceBright,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    FilledIconButton(
        onClick = onClick,
        shape = shape,
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = containerColor, contentColor = contentColor),
        modifier = Modifier.size(size).shadow(FloatShadow, shape),
    ) { Icon(icon, label, Modifier.size(Sizes.Icon)) }
}

private val PillPadding = 4.dp

private enum class Source(val icon: ImageVector, val label: String) {
    Pebbles(Ic.shapes, "Pebbles"),
    Images(Ic.image, "My images"),
}

@Composable
private fun SourcePicker(selected: Source, modifier: Modifier, onSelect: (Source) -> Unit) {
    val position = animateFloatAsState(selected.ordinal.toFloat(), MaterialTheme.motionScheme.defaultSpatialSpec())
    val highlight = MaterialTheme.colorScheme.secondaryContainer
    Row(
        modifier
            .shadow(FloatShadow, CircleShape)
            .background(MaterialTheme.colorScheme.surfaceBright)
            .drawBehind {
                val gap = PillPadding.toPx()
                val count = Source.entries.size
                val item = (size.width - gap * (count + 1)) / count
                val start = gap + position.value.coerceIn(0f, count - 1f) * (item + gap)
                val left = if (layoutDirection == LayoutDirection.Ltr) start else size.width - start - item
                val height = size.height - 2 * gap
                drawRoundRect(highlight, Offset(left, gap), Size(item, height), CornerRadius(height / 2))
            }
            .padding(PillPadding),
        horizontalArrangement = Arrangement.spacedBy(PillPadding),
    ) {
        Source.entries.forEach { source ->
            SourceButton(source.label, source.icon, checked = source == selected) { onSelect(source) }
        }
    }
}

private enum class Slot(val icon: ImageVector, val label: String) {
    Light(Ic.sun, "Light"),
    Same(Ic.link, "Same image for both"),
    Dark(Ic.moon, "Dark"),
}

@Composable
private fun SlotPicker(slots: List<Slot>, selected: Slot, joinedEnd: Boolean, onSelect: (Slot) -> Unit) {
    val shape = splitPill(end = !joinedEnd)
    val position = animateFloatAsState(slots.indexOf(selected).toFloat(), MaterialTheme.motionScheme.defaultSpatialSpec())
    val highlight = MaterialTheme.colorScheme.secondaryContainer
    val path = remember { Path() }
    Row(
        Modifier
            .height(Sizes.ControlLarge)
            .shadow(FloatShadow, shape)
            .background(MaterialTheme.colorScheme.surfaceBright)
            .drawBehind {
                val last = slots.lastIndex.toFloat()
                val at = position.value.coerceIn(0f, last)
                val gap = PillPadding.toPx()
                val item = Sizes.Control.toPx()
                val start = gap + at * (item + gap)
                val left = if (layoutDirection == LayoutDirection.Ltr) start else size.width - start - item
                val round = CornerRadius(item / 2)
                val end = if (joinedEnd) CornerRadius(lerp(item / 2, JointCorner.toPx(), (at - last + 1).coerceIn(0f, 1f))) else round
                val (leftCorner, rightCorner) = if (layoutDirection == LayoutDirection.Ltr) round to end else end to round
                path.reset()
                path.addRoundRect(
                    RoundRect(left, gap, left + item, size.height - gap, leftCorner, rightCorner, rightCorner, leftCorner),
                )
                drawPath(path, highlight)
            }
            .padding(PillPadding),
        horizontalArrangement = Arrangement.spacedBy(PillPadding),
    ) {
        slots.forEach { slot -> PillToggle(slot.icon, slot.label, checked = slot == selected) { onSelect(slot) } }
    }
}

@Composable
private fun SystemBarIcons(lightIcons: Boolean) {
    val view = LocalView.current
    DisposableEffect(lightIcons) {
        val window = (view.context as Activity).window
        val bars = WindowCompat.getInsetsController(window, view)
        val status = bars.isAppearanceLightStatusBars
        val navigation = bars.isAppearanceLightNavigationBars
        bars.isAppearanceLightStatusBars = !lightIcons
        bars.isAppearanceLightNavigationBars = !lightIcons
        onDispose {
            bars.isAppearanceLightStatusBars = status
            bars.isAppearanceLightNavigationBars = navigation
        }
    }
}

private val PillShapes @Composable get() = ToggleButtonShapes(CircleShape, ToggleButtonDefaults.pressedShape, CircleShape)

@Composable
private fun pillColors() = ToggleButtonDefaults.colors(
    containerColor = Color.Transparent,
    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    checkedContainerColor = Color.Transparent,
    checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
)

@Composable
private fun RowScope.SourceButton(text: String, icon: ImageVector, checked: Boolean, onClick: () -> Unit) {
    ToggleButton(
        checked = checked,
        onCheckedChange = { onClick() },
        shapes = PillShapes,
        colors = pillColors(),
        modifier = Modifier.weight(1f).fillMaxHeight().semantics { role = Role.RadioButton },
    ) {
        Icon(icon, null, Modifier.size(ToggleButtonDefaults.IconSize))
        Spacer(Modifier.width(ToggleButtonDefaults.IconSpacing))
        Text(text, maxLines = 1)
    }
}

@Composable
private fun PillToggle(icon: ImageVector, label: String, checked: Boolean, onClick: () -> Unit) {
    ToggleButton(
        checked = checked,
        onCheckedChange = { onClick() },
        shapes = PillShapes,
        colors = pillColors(),
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier.width(Sizes.Control).fillMaxHeight().semantics { role = Role.RadioButton },
    ) { Icon(icon, label, Modifier.size(Sizes.Icon)) }
}

private sealed interface Preview {
    data class Pebbles(val dark: Boolean) : Preview
    data class Photo(val dark: Boolean, val image: PreviewImage?) : Preview
}

private class PreviewImage(val bitmap: ImageBitmap, val darkUnderStatusBar: Boolean)

@Composable
private fun rememberWallpaperImage(dark: Boolean, version: Int, picks: Int, size: IntSize): PreviewImage? {
    val image by produceState<PreviewImage?>(null, version, picks, dark, size) {
        value = withContext(Dispatchers.IO) {
            val file = LauncherApp.instance.wallpaper.draftOrPhoto(dark)
            decodeSampled(file, size.width.coerceAtLeast(1), size.height.coerceAtLeast(1))?.let { decoded ->
                val darkUnderStatusBar = decoded.isDarkUnderStatusBar()
                val onGpu = decoded.copy(Bitmap.Config.HARDWARE, false)
                decoded.recycle()
                PreviewImage(onGpu.asImageBitmap(), darkUnderStatusBar)
            }
        }
    }
    return image
}

private fun Bitmap.isDarkUnderStatusBar(): Boolean {
    var sum = 0f
    var n = 0
    for (x in 0 until 8) for (y in 0 until 3) {
        val c = getPixel(width * (2 * x + 1) / 16, height * (2 * y + 1) / 60)
        sum += Color(c).luminance()
        n++
    }
    return sum / n < 0.5f
}

@Composable
private fun WallpaperArt(shown: Preview, panOf: (Boolean) -> MutableFloatState, onChoose: () -> Unit, modifier: Modifier) {
    Crossfade(shown, modifier, label = "wallpaper") { state ->
        when (state) {
            is Preview.Pebbles -> Canvas(Modifier.fillMaxSize()) {
                drawIntoCanvas { Pebbles.draw(it.nativeCanvas, size.width, size.height, state.dark) }
            }
            is Preview.Photo -> if (state.image != null) {
                PannedImage(state.image.bitmap, panOf(state.dark))
            } else {
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .clickable(onClick = onChoose),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Ic.add, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (state.dark) "Choose a dark image" else "Choose an image",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private const val PanStep = 0.1f

@Composable
private fun PannedImage(image: ImageBitmap, pan: MutableFloatState) {
    fun move(by: Float) {
        pan.floatValue = (pan.floatValue + by).coerceIn(0f, 1f)
    }
    Canvas(
        Modifier
            .fillMaxSize()
            .pointerInput(image, pan) {
                detectHorizontalDragGestures { change, dx ->
                    val spare = image.coverSize(size.toSize()).width - size.width
                    if (spare > 0f) {
                        change.consume()
                        move(-dx / spare)
                    }
                }
            }
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction("Move image left") { move(PanStep); true },
                    CustomAccessibilityAction("Move image right") { move(-PanStep); true },
                )
            },
    ) {
        val cover = image.coverSize(size)
        drawImage(
            image,
            dstOffset = IntOffset(
                ((size.width - cover.width) * pan.floatValue).roundToInt(),
                ((size.height - cover.height) / 2).roundToInt(),
            ),
            dstSize = IntSize(ceil(cover.width).toInt(), ceil(cover.height).toInt()),
        )
    }
}

private fun ImageBitmap.coverSize(box: Size): Size {
    val scale = max(box.width / width, box.height / height)
    return Size(width * scale, height * scale)
}
