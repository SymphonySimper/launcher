package com.symphonysimper.launcher

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.MediaStore
import android.provider.Telephony
import android.telecom.TelecomManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toDrawable
import com.symphonysimper.launcher.ui.AppBadgeSpan
import com.symphonysimper.launcher.ui.NotchGap
import com.symphonysimper.launcher.ui.addIconOutline
import com.symphonysimper.launcher.ui.theme.Sizes
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentMap
import java.util.concurrent.Executors

class PrivateSpace(val user: UserHandle, val locked: Boolean)

private class Mono(val picture: Picture?, val fromApp: Boolean, val packVersion: String?) {
    fun validFor(version: String?) = fromApp || packVersion == version
}

private class IconCache(
    val labels: ConcurrentMap<String, String> = ConcurrentHashMap(),
    val icons: ConcurrentMap<String, ImageBitmap> = ConcurrentHashMap(),
    val monos: ConcurrentMap<String, Mono> = ConcurrentHashMap(),
    val badges: ConcurrentMap<String, IconRenderer.Badge> = ConcurrentHashMap(),
) {
    fun picture(key: String, themed: Boolean, packVersion: String?): Picture? {
        if (themed) {
            val mono = monos[key]?.takeIf { it.validFor(packVersion) } ?: return null
            if (mono.picture != null) return mono.picture
        }
        return icons[key]?.let { Picture(it, Picture.Kind.FullColor) }
    }

    fun without(gone: (String) -> Boolean): IconCache {
        fun <T : Any> ConcurrentMap<String, T>.others() = ConcurrentHashMap(filterKeys { !gone(it) })
        return IconCache(labels.others(), icons.others(), monos.others(), badges)
    }

    fun keepOnly(apps: List<Listed>, themed: Boolean) {
        val keys = apps.mapTo(HashSet()) { it.app.key }
        labels.keys.retainAll(keys)
        monos.keys.retainAll(if (themed) keys else emptySet())
        icons.keys.retainAll(apps.filter { it.picture?.kind == Picture.Kind.FullColor }.mapTo(HashSet()) { it.app.key })
    }
}

private const val APP_BADGE = "app"

private data class IconLook(val px: Int, val dark: Boolean)

// The main thread and the render thread draw the first frame while icons load.
private val IconThreads = maxOf(1, Runtime.getRuntime().availableProcessors() - 2)

// Each drawn icon leaves its full-size pictures in native memory. Android can take a minute to free them.
private const val IconsPerCleanup = 50

private class Ink(val bitmap: Bitmap?, val fromApp: Boolean)

private class Art(val icon: () -> Drawable, val ink: (Drawable, PackSource) -> Ink, val badge: () -> IconRenderer.Badge?)

private class Listed(val app: App, val art: Art) {
    var picture: Picture? = null
}

private class PackSource(val version: String?, load: () -> ThemedIconPack?) {
    private val pack = lazy(load)
    val loaded get() = if (pack.isInitialized()) pack.value else null

    fun glyph(pkg: String, density: Int) = pack.value?.glyph(pkg, density)
}

private val NoPack = PackSource(version = null) { null }

class AppRepository(private val context: Context, private val prefs: Prefs) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val pinnedShortcuts = PinnedShortcuts(launcherApps)
    private val users = context.getSystemService(UserManager::class.java)
    private val me = Process.myUserHandle()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var cache = IconCache()
    private var loadedPack: ThemedIconPack? = null
    private val loading = Mutex()
    private var loadJob: Job? = null
    private var shortcutCheck: Job? = null
    private var watchingShortcuts = false
    private var shortcutTimes = emptyMap<String, Long>()
    private var shownLook = iconLook
    private var shownLocales = context.resources.configuration.locales

    var all by mutableStateOf<List<App>>(emptyList())
        private set

    var privateSpace by mutableStateOf<PrivateSpace?>(null)
        private set

    var iconPack by mutableStateOf<String?>(null)
        private set

    fun start() {
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        context.registerReceiver(profileChanged, profileActions(), Context.RECEIVER_NOT_EXPORTED)
        reload()
        scope.launch(Dispatchers.Main) {
            snapshotFlow { prefs.themedIcons }.drop(1).collect { reload() }
        }
        scope.launch(Dispatchers.Main) {
            snapshotFlow { prefs.layoutScale }.drop(1).collect { if (forgetIconsIfLookChanged()) reload() }
        }
    }

    fun onConfigurationChanged(config: Configuration) {
        val lookChanged = forgetIconsIfLookChanged()
        val relabel = config.locales != shownLocales
        if (relabel) {
            shownLocales = config.locales
            cache = IconCache(icons = cache.icons, monos = cache.monos, badges = cache.badges)
        }
        if (lookChanged || relabel) reload()
    }

    private fun forgetIconsIfLookChanged(): Boolean {
        val look = iconLook
        if (look == shownLook) return false
        shownLook = look
        cache = IconCache(labels = cache.labels)
        return true
    }

    fun find(key: String): App? = all.firstOrNull { it.key == key }

    var dock: List<String>
        get() = prefs.dock.filter { find(it) != null }
        set(shown) {
            val missing = prefs.dock.filter { find(it) == null }
            prefs.dock = (shown + missing).take(MAX_DOCK)
        }

    fun ofPackage(pkg: String?): App? = all.mine(pkg)

    private fun List<App>.mine(pkg: String?) = firstOrNull { it is InstalledApp && it.pkg == pkg && it.user == me }

    private fun reload() {
        loadJob?.cancel()
        val cache = cache
        val lastPack = loadedPack
        val themed = prefs.themedIcons
        val dock = prefs.dock.toSet()
        loadJob = scope.launch { loading.withLock { load(cache, lastPack, themed, dock) } }
    }

    private suspend fun load(cache: IconCache, lastPack: ThemedIconPack?, themed: Boolean, dock: Set<String>) = coroutineScope {
        val shown = all
        val unfinished = shown.isEmpty() || shown.any { it.picture == null }
        val space = findPrivateSpace()
        val packName = ThemedIconPack.find(context)
        withWorkers { workers ->
            val listed = list(space, cache, shown.associateBy { it.key }, workers)
            val apps = listed.map { it.app }
            val pack = packSource(packName, apps, lastPack)
            listed.forEach { it.picture = cache.picture(it.app.key, themed, pack.version) }
            val inDock = apps.filter { it.key in dock }.flatMapTo(HashSet()) { listOfNotNull(it, it.owner) }
            val (docked, others) = listed.filter { it.picture == null }.partition { it.app in inDock }
            fun show() = Snapshot.withMutableSnapshot {
                ensureActive()
                iconPack = packName
                listed.forEach { row -> row.picture?.let { row.app.picture = it } }
                all = apps
                privateSpace = space
                if (!prefs.initialized) applyDefaults(apps, defaultDockPackages())
            }
            suspend fun drawAll(some: List<Listed>) = coroutineScope {
                some.map {
                    async(workers) {
                        val picture = draw(it, cache, themed, pack)
                        it.picture = picture
                        if (unfinished) it.app.picture = picture
                    }
                }.awaitAll()
            }
            drawAll(docked)
            if (unfinished) show()
            others.chunked(IconsPerCleanup).forEach {
                drawAll(it)
                launch { System.gc() }
            }
            cache.keepOnly(listed, themed)
            if (!unfinished) show()
            val usesPack = themed && packName != null
            if (!usesPack) ThemedIconPack.forget(context)
            withContext(Dispatchers.Main) { loadedPack = if (usesPack) pack.loaded ?: lastPack else null }
        }
    }

    // Drawing threads keep native caches until they exit, so the pool lives only as long as the load.
    private suspend fun withWorkers(load: suspend (CoroutineDispatcher) -> Unit) = traced("apps") {
        Executors.newFixedThreadPool(IconThreads).asCoroutineDispatcher().use { load(it) }
    }

    private val density get() = context.resources.displayMetrics.densityDpi
    private val iconPx get() = (Sizes.AppIcon.value * context.resources.displayMetrics.density * prefs.layoutScale).toInt()
    private val iconLook get() = IconLook(iconPx, context.isDarkMode())

    fun setPrivateSpaceLocked(locked: Boolean) {
        val space = privateSpace ?: return
        users.requestQuietModeEnabled(locked, space.user)
    }

    private fun findPrivateSpace(): PrivateSpace? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return null
        val user = launcherApps.profiles.firstOrNull {
            launcherApps.getLauncherUserInfo(it)?.userType == UserManager.USER_TYPE_PROFILE_PRIVATE
        } ?: return null
        return PrivateSpace(user, users.isQuietModeEnabled(user))
    }

    private suspend fun list(
        space: PrivateSpace?,
        cache: IconCache,
        shown: Map<String, App>,
        workers: CoroutineDispatcher,
    ): List<Listed> = coroutineScope {
        val profiles = openProfiles(space)
        val pinned = async(workers) { shortcutsIn(profiles) }
        val activities = profiles.flatMap { user ->
            val suffix = keySuffix(user)
            launcherApps.getActivityList(null, user).map { it to suffix }
        }
        val installed = activities.map { (info, suffix) -> async(workers) { installedApp(info, suffix, space, cache, shown) } }.awaitAll()
        shortcutTimes = pinned.await().times()
        val owners = installed.map { it.app }
        val shortcuts = pinned.await().map { shortcut(it, ownerOf(it, owners), space, cache, shown) }
        (installed + shortcuts).sortedByName { it.app.label }
    }

    private fun openProfiles(space: PrivateSpace?): List<UserHandle> =
        launcherApps.profiles.filterNot { space?.locked == true && it == space.user }

    // Android can still list a paused profile's shortcuts for a moment, but refuses to open them.
    private fun shortcutsIn(profiles: List<UserHandle>) = pinnedShortcuts.of(profiles.filterNot(users::isQuietModeEnabled))

    private fun installedApp(info: LauncherActivityInfo, suffix: String, space: PrivateSpace?, cache: IconCache, shown: Map<String, App>): Listed {
        val key = info.componentName.flattenToString() + suffix
        val label = cache.labels.getOrPut(key) { info.label.toString() }
        val inPrivateSpace = info.user == space?.user
        return Listed(
            shown.same(key, label, inPrivateSpace, owner = null) ?: InstalledApp(key, info.componentName, info.user, label, inPrivateSpace),
            Art(
                icon = { iconOf(info, density) },
                ink = { icon, pack -> appInk(icon, info.componentName.packageName, pack, iconPx, density) },
                badge = { profileBadge(info.user, cache) },
            ),
        )
    }

    private fun shortcut(info: ShortcutInfo, owner: App?, space: PrivateSpace?, cache: IconCache, shown: Map<String, App>): Listed {
        val key = keyOf(info)
        val label = prefs.shortcutNames[key] ?: ownName(info)
        val user = info.userHandle
        val inPrivateSpace = user == space?.user
        val component = owner?.component ?: ComponentName(info.`package`, "")
        return Listed(
            shown.same(key, label, inPrivateSpace, owner) ?: Shortcut(key, info.id, owner, component, user, label, inPrivateSpace),
            Art(
                icon = { shortcutIcon(info) },
                ink = { icon, _ -> shortcutInk(icon, iconPx) },
                badge = { owner?.let { cache.badges.getOrPut(APP_BADGE) { IconRenderer.roomForAppBadge(iconPx) } } },
            ),
        )
    }

    private fun Map<String, App>.same(key: String, label: String, inPrivateSpace: Boolean, owner: App?) =
        get(key)?.takeIf { it.label == label && it.inPrivateSpace == inPrivateSpace && it.owner === owner }

    private fun ownerOf(info: ShortcutInfo, apps: List<App>): App? {
        val own = apps.filter { it is InstalledApp && it.pkg == info.`package` && it.user == info.userHandle }
        return own.firstOrNull { it.component == info.activity } ?: own.firstOrNull()
    }

    private fun shortcutIcon(info: ShortcutInfo): Drawable =
        runCatching { launcherApps.getShortcutIconDrawable(info, density) }.getOrNull()
            ?: runCatching { context.packageManager.getApplicationIcon(info.`package`) }.getOrNull()
            ?: context.packageManager.defaultActivityIcon

    private fun ownName(info: ShortcutInfo) = (info.longLabel?.ifBlank { null } ?: info.shortLabel)?.toString().orEmpty()

    private fun keyOf(info: ShortcutInfo) = "${info.`package`}/shortcut:${info.id}" + keySuffix(info.userHandle)

    private fun List<ShortcutInfo>.times() = associate { keyOf(it) to it.lastChangedTimestamp }

    suspend fun preview(info: ShortcutInfo): App {
        val apps = snapshotFlow { all }.first { it.isNotEmpty() }
        return withContext(Dispatchers.Default) {
            val cache = IconCache()
            val listed = shortcut(info, ownerOf(info, apps), space = null, cache, shown = emptyMap())
            listed.app.also { it.picture = draw(listed, cache, prefs.themedIcons, NoPack) }
        }
    }

    fun added(info: ShortcutInfo, name: String) {
        val key = keyOf(info)
        val given = name.trim()
        prefs.shortcutNames = if (given.isEmpty() || given == ownName(info)) prefs.shortcutNames - key else prefs.shortcutNames + (key to given)
        cache = cache.without { it == key }
        reload()
    }

    fun remove(shortcut: Shortcut) {
        all = all - shortcut
        prefs.dock -= shortcut.key
        prefs.shortcutNames -= shortcut.key
        scope.launch {
            if (!pinnedShortcuts.remove(shortcut)) withContext(Dispatchers.Main) { reload() }
        }
    }

    fun watchShortcuts(): () -> Unit {
        watchingShortcuts = true
        checkShortcuts()
        return { watchingShortcuts = false }
    }

    // Chat apps update their shortcuts with every message, so only a change to a pinned one reloads.
    private fun checkShortcuts() {
        shortcutCheck?.cancel()
        shortcutCheck = scope.launch {
            val changed = loading.withLock {
                val now = shortcutsIn(openProfiles(findPrivateSpace())).times()
                (now.keys + shortcutTimes.keys).filterTo(HashSet()) { now[it] != shortcutTimes[it] }
            }
            if (changed.isEmpty()) return@launch
            withContext(Dispatchers.Main) {
                cache = cache.without { it in changed }
                reload()
            }
        }
    }

    private fun packSource(name: String?, apps: List<App>, last: ThemedIconPack?): PackSource {
        if (name == null) return NoPack
        val version = ThemedIconPack.version(context, name)
        return PackSource(version) {
            val packages = apps.mapTo(HashSet()) { it.pkg }
            last?.takeIf { it.version == version && it.covers(packages) } ?: ThemedIconPack.load(context, name, version, packages)
        }
    }

    private fun draw(listed: Listed, cache: IconCache, themed: Boolean, pack: PackSource): Picture {
        val key = listed.app.key
        val px = iconPx
        val drawable by lazy(listed.art.icon)
        val badge by lazy(listed.art.badge)
        if (themed) {
            val mono = cache.monos[key]?.takeIf { it.validFor(pack.version) }
                ?: monoOf(listed.art.ink(drawable, pack), badge, pack).also { cache.monos[key] = it }
            if (mono.picture != null) return mono.picture
        }
        return Picture(cache.icons.getOrPut(key) { renderIcon(drawable, px, badge) }, Picture.Kind.FullColor)
    }

    // Apps in the main profile keep the plain component as their key, so saved docks still match.
    private fun keySuffix(user: UserHandle) = if (user == me) "" else "#${users.getSerialNumberForUser(user)}"

    // Drawables from one resource share their state. Icons render on several threads, so each gets its own copy.
    private fun iconOf(info: LauncherActivityInfo, density: Int): Drawable = (shippedIcon(info, density) ?: info.getIcon(density)).mutate()

    // OEM icon themes (Samsung's, at least) replace what LauncherApps returns, not the app's own resources.
    private fun shippedIcon(info: LauncherActivityInfo, density: Int): Drawable? = runCatching {
        context.packageManager.getResourcesForApplication(info.applicationInfo)
            .getDrawableForDensity(info.activityInfo.iconResource, density, null)
    }.getOrNull()

    private fun appInk(icon: Drawable, pkg: String, pack: PackSource, size: Int, density: Int): Ink =
        IconRenderer.monochromeInk(icon, size)?.let { Ink(it, fromApp = true) }
            ?: Ink(pack.glyph(pkg, density)?.let { IconRenderer.glyphInk(it, size) }, fromApp = false)

    private fun shortcutInk(icon: Drawable, size: Int) =
        Ink(IconRenderer.monochromeInk(icon, size) ?: IconRenderer.pictureInk(icon, size, context.isDarkMode()), fromApp = true)

    private fun monoOf(ink: Ink, badge: IconRenderer.Badge?, pack: PackSource): Mono {
        val picture = ink.bitmap?.let {
            badge?.drawInkOn(it)
            Picture(it.toTintable(), Picture.Kind.Monochrome, badge?.plate)
        }
        return Mono(picture, ink.fromApp, pack.version)
    }

    private fun renderIcon(icon: Drawable, size: Int, badge: IconRenderer.Badge?): ImageBitmap {
        val bitmap = IconRenderer.render(icon, size)
        badge?.drawOn(bitmap)
        return bitmap.toGpu()
    }

    private fun profileBadge(user: UserHandle, cache: IconCache): IconRenderer.Badge? =
        if (user == me) null else cache.badges.getOrPut(user.toString()) { drawProfileBadge(user, iconPx) }

    private fun drawProfileBadge(user: UserHandle, size: Int): IconRenderer.Badge {
        val blank = createBitmap(size, size)
        val badged = context.packageManager.getUserBadgedIcon(blank.toDrawable(context.resources), user)
        return IconRenderer.profileBadge(badged, size).also { blank.recycle() }
    }

    fun resetSettings() {
        scope.launch {
            val dockPackages = defaultDockPackages()
            withContext(Dispatchers.Main) {
                prefs.resetToDefaults()
                applyDefaults(all, dockPackages)
            }
        }
    }

    private fun applyDefaults(list: List<App>, dockPackages: List<String>) {
        val hide = setOf(context.packageName, "com.android.stk")
        prefs.hidden = list.filter { it.pkg in hide }.map { it.key }.toSet()
        prefs.dock = dockPackages.mapNotNull { pkg -> list.mine(pkg)?.key }
            .distinct().take(MAX_DOCK)
        prefs.initialized = true
    }

    private fun defaultDockPackages(): List<String> {
        val camera = context.packageManager
            .resolveActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName
        return listOfNotNull(
            context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage,
            Telephony.Sms.getDefaultSmsPackage(context),
            camera,
        )
    }

    private fun changed(packageName: String) {
        cache = cache.without { it.startsWith("$packageName/") }
        reload()
    }

    private val profileChanged = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = reload()
    }

    private fun profileActions() = IntentFilter().apply {
        addAction(Intent.ACTION_MANAGED_PROFILE_ADDED)
        addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED)
        addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
        addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
        addAction(Intent.ACTION_MANAGED_PROFILE_UNLOCKED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            addAction(Intent.ACTION_PROFILE_ADDED)
            addAction(Intent.ACTION_PROFILE_REMOVED)
            addAction(Intent.ACTION_PROFILE_AVAILABLE)
            addAction(Intent.ACTION_PROFILE_UNAVAILABLE)
        }
    }

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = changed(packageName)
        override fun onPackageAdded(packageName: String, user: UserHandle) = changed(packageName)
        override fun onPackageChanged(packageName: String, user: UserHandle) = changed(packageName)
        override fun onPackagesAvailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) = reload()
        override fun onPackagesUnavailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) = reload()
        override fun onShortcutsChanged(packageName: String, shortcuts: List<ShortcutInfo>, user: UserHandle) {
            if (watchingShortcuts) checkShortcuts()
        }
    }
}

private fun Bitmap.toGpu(): ImageBitmap {
    val hardware = copy(Bitmap.Config.HARDWARE, false) ?: return asImageBitmap().also { prepareToDraw() }
    recycle()
    return hardware.asImageBitmap()
}

private fun Bitmap.toTintable(): ImageBitmap {
    val alpha = extractAlpha()
    // Some GPUs can't hold an 8-bit hardware bitmap. The copy returns null there.
    val mask = alpha.copy(Bitmap.Config.HARDWARE, false)
    alpha.recycle()
    if (mask != null) {
        recycle()
        return mask.asImageBitmap()
    }
    Canvas(this).drawColor(Color.WHITE, PorterDuff.Mode.SRC_IN)
    return toGpu()
}

private object IconRenderer {
    private val solid = Paint(Paint.ANTI_ALIAS_FLAG)
    private val clear = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }

    private fun outline(size: Int): AndroidPath = Path().apply { addIconOutline(size.toFloat(), size.toFloat()) }.asAndroidPath()

    private fun outside(size: Int): AndroidPath = outline(size).apply { fillType = AndroidPath.FillType.INVERSE_WINDING }

    fun render(icon: Drawable, size: Int): Bitmap {
        val bitmap = createBitmap(size, size)
        val canvas = Canvas(bitmap)
        if (icon is AdaptiveIconDrawable) {
            // The layers are drawn 50% larger than the bounds; the mask below crops them.
            icon.setBounds(0, 0, size, size)
            icon.background?.draw(canvas)
            icon.foreground?.draw(canvas)
        } else {
            canvas.drawColor(Color.WHITE)
            val inset = (size * LEGACY_INSET).toInt()
            icon.setBounds(inset, inset, size - inset, size - inset)
            val fitted = icon.fitted(size, 1 - 2 * LEGACY_INSET)
            canvas.drawBitmap(fitted, 0f, 0f, null)
            fitted.recycle()
        }
        canvas.drawPath(outside(size), clear)
        return bitmap
    }

    class Badge(private val size: Int, private val outline: AndroidPath, private val color: Bitmap?, private val ink: Bitmap?) {
        private val gap = AndroidPath().also {
            val grow = Paint().apply {
                style = Paint.Style.FILL_AND_STROKE
                strokeWidth = 2 * NotchGap * size
            }
            grow.getFillPath(outline, it)
        }

        // The GPU draws a cut outline with rough edges, so the plate is a picture too.
        val plate: ImageBitmap by lazy {
            val bitmap = createBitmap(size, size)
            val canvas = Canvas(bitmap)
            canvas.drawPath(outline(size), solid)
            canvas.drawPath(gap, clear)
            if (ink != null) canvas.drawPath(outline, solid)
            bitmap.toTintable()
        }

        fun drawOn(icon: Bitmap) = draw(icon, color)

        fun drawInkOn(icon: Bitmap) = draw(icon, ink)

        private fun draw(icon: Bitmap, art: Bitmap?) {
            val canvas = Canvas(icon)
            canvas.drawPath(gap, clear)
            art ?: return
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = BitmapShader(art, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
            canvas.drawPath(outline, paint)
        }
    }

    // The app's icon is drawn over this gap on screen, so it follows themed icons and dark mode.
    fun roomForAppBadge(size: Int): Badge {
        val span = (size * AppBadgeSpan).toInt()
        val at = (size - span).toFloat()
        return Badge(size, outline(span).apply { offset(at, at) }, color = null, ink = null)
    }

    // Android's badge is a disc with a soft shadow. Only the disc is drawn, so the notch stays crisp.
    fun profileBadge(badged: Drawable, size: Int): Badge {
        val bitmap = createBitmap(size, size)
        badged.setBounds(0, 0, size, size)
        badged.draw(Canvas(bitmap))
        val disc = AndroidPath().apply { bitmap.visibleBounds()?.let { addOval(it, AndroidPath.Direction.CW) } }
        return Badge(size, disc, bitmap, bitmap.ink(dark = false) ?: createBitmap(size, size))
    }

    private fun Bitmap.ink(dark: Boolean): Bitmap? {
        val pixels = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }
        return inkOf(pixels, width, dark)?.let { ink -> createBitmap(width, height).also { it.setPixels(ink, 0, width, 0, 0, width, height) } }
    }

    fun pictureInk(icon: Drawable, size: Int, dark: Boolean): Bitmap? {
        val picture = render(icon, size)
        return picture.ink(dark).also { picture.recycle() }
    }

    private fun Bitmap.visibleBounds(): RectF? {
        val row = IntArray(width)
        var left = width
        var top = height
        var right = -1
        var bottom = -1
        for (y in 0 until height) {
            getPixels(row, 0, width, 0, y, width, 1)
            for (x in 0 until width) {
                if (row[x] ushr 24 < HALF_ALPHA) continue
                left = minOf(left, x)
                top = minOf(top, y)
                right = maxOf(right, x)
                bottom = maxOf(bottom, y)
            }
        }
        return if (right < 0) null else RectF(left.toFloat(), top.toFloat(), right + 1f, bottom + 1f)
    }

    fun monochromeInk(icon: Drawable, size: Int): Bitmap? {
        val mono = (icon as? AdaptiveIconDrawable)?.monochrome ?: return null
        val outset = (size * AdaptiveIconDrawable.getExtraInsetFraction()).toInt()
        return glyph(mono, size, -outset)
    }

    fun glyphInk(glyph: Drawable, size: Int): Bitmap = glyph(glyph, size, (size * GLYPH_INSET).toInt())

    private fun glyph(drawable: Drawable, size: Int, inset: Int): Bitmap {
        drawable.setBounds(inset, inset, size - inset, size - inset)
        return drawable.fitted(size, GLYPH_SPAN)
    }

    private fun Drawable.fitted(size: Int, span: Float): Bitmap {
        val bitmap = createBitmap(size, size)
        val canvas = Canvas(bitmap)
        draw(canvas)
        val shown = bitmap.visibleBounds() ?: return bitmap
        if (shown.left <= 0 || shown.top <= 0 || shown.right >= size || shown.bottom >= size) return bitmap
        val scale = size * span / maxOf(shown.width(), shown.height())
        bitmap.eraseColor(Color.TRANSPARENT)
        canvas.translate(size / 2f, size / 2f)
        canvas.scale(scale, scale)
        canvas.translate(-shown.centerX(), -shown.centerY())
        draw(canvas)
        return bitmap
    }

    private const val LEGACY_INSET = 0.17f
    private const val GLYPH_INSET = 0.2f
    private const val GLYPH_SPAN = 0.6f
    private const val HALF_ALPHA = 0x80
}

