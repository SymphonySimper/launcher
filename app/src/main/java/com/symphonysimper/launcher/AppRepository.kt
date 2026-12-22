package com.symphonysimper.launcher

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentMap
import java.util.concurrent.Executors

class App(
    val key: String,
    val component: ComponentName,
    val user: UserHandle,
    val label: String,
    val inPrivateSpace: Boolean,
) : SearchItem {
    var picture by mutableStateOf<Picture?>(null)
    val pkg: String get() = component.packageName
    override val searchName = SearchName(label)
    override val useKey get() = key
}

data class Picture(val image: ImageBitmap, val kind: Kind) {
    enum class Kind { FullColor, Monochrome }
}

class PrivateSpace(val user: UserHandle, val locked: Boolean)

private class Mono(val image: ImageBitmap?, val fromApp: Boolean, val packVersion: String?) {
    fun validFor(version: String?) = fromApp || packVersion == version
}

private class IconCache(
    val labels: ConcurrentMap<String, String> = ConcurrentHashMap(),
    val icons: ConcurrentMap<String, ImageBitmap> = ConcurrentHashMap(),
    val monos: ConcurrentMap<String, Mono> = ConcurrentHashMap(),
    val badges: ConcurrentMap<UserHandle, IconRenderer.Badge> = ConcurrentHashMap(),
) {
    fun picture(key: String, themed: Boolean, packVersion: String?): Picture? {
        if (themed) {
            val mono = monos[key]?.takeIf { it.validFor(packVersion) } ?: return null
            if (mono.image != null) return Picture(mono.image, Picture.Kind.Monochrome)
        }
        return icons[key]?.let { Picture(it, Picture.Kind.FullColor) }
    }

    fun withoutPackage(pkg: String): IconCache {
        fun <T : Any> ConcurrentMap<String, T>.others() = ConcurrentHashMap(filterKeys { !it.startsWith("$pkg/") })
        return IconCache(labels.others(), icons.others(), monos.others(), badges)
    }

    fun keepOnly(apps: List<Listed>, themed: Boolean) {
        val keys = apps.mapTo(HashSet()) { it.app.key }
        labels.keys.retainAll(keys)
        monos.keys.retainAll(if (themed) keys else emptySet())
        icons.keys.retainAll(apps.filter { it.picture?.kind == Picture.Kind.FullColor }.mapTo(HashSet()) { it.app.key })
    }
}

private data class IconLook(val px: Int, val dark: Boolean)

// The main thread and the render thread draw the first frame while icons load.
private val IconThreads = maxOf(1, Runtime.getRuntime().availableProcessors() - 2)

// Each drawn icon leaves its full-size pictures in native memory. Android can take a minute to free them.
private const val IconsPerCleanup = 50

private class Listed(val info: LauncherActivityInfo, val app: App) {
    var picture: Picture? = null
}

private class PackSource(val version: String?, load: () -> ThemedIconPack?) {
    private val pack = lazy(load)
    val loaded get() = if (pack.isInitialized()) pack.value else null

    fun glyph(pkg: String, density: Int) = pack.value?.glyph(pkg, density)
}

class AppRepository(private val context: Context, private val prefs: Prefs) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val users = context.getSystemService(UserManager::class.java)
    private val me = Process.myUserHandle()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var cache = IconCache()
    private var loadedPack: ThemedIconPack? = null
    private val loading = Mutex()
    private var loadJob: Job? = null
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

    private fun List<App>.mine(pkg: String?) = firstOrNull { it.pkg == pkg && it.user == me }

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
            val (docked, others) = listed.filter { it.picture == null }.partition { it.app.key in dock }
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
        val lockedUser = space?.takeIf { it.locked }?.user
        launcherApps.profiles
            .filter { it != lockedUser }
            .flatMap { user ->
                val suffix = keySuffix(user)
                launcherApps.getActivityList(null, user).map { it to suffix }
            }
            .map { (info, suffix) ->
                async(workers) {
                    val key = info.componentName.flattenToString() + suffix
                    val label = cache.labels.getOrPut(key) { info.label.toString() }
                    val inPrivateSpace = info.user == space?.user
                    val same = shown[key]?.takeIf { it.label == label && it.inPrivateSpace == inPrivateSpace }
                    Listed(info, same ?: App(key, info.componentName, info.user, label, inPrivateSpace))
                }
            }
            .awaitAll()
            .sortedByName { it.app.label }
    }

    private fun packSource(name: String?, apps: List<App>, last: ThemedIconPack?): PackSource {
        val version = name?.let { ThemedIconPack.version(context, it) }
        return PackSource(version) {
            val packages = apps.mapTo(HashSet()) { it.pkg }
            name?.let { last?.takeIf { it.version == version && it.covers(packages) } ?: ThemedIconPack.load(context, name, packages) }
        }
    }

    private fun draw(listed: Listed, cache: IconCache, themed: Boolean, pack: PackSource): Picture {
        val key = listed.app.key
        val px = iconPx
        val drawable by lazy { iconOf(listed.info, density) }
        if (themed) {
            val mono = cache.monos[key]?.takeIf { it.validFor(pack.version) }
                ?: monoOf(drawable, listed.app.pkg, pack, px, density).also { cache.monos[key] = it }
            if (mono.image != null) return Picture(mono.image, Picture.Kind.Monochrome)
        }
        return Picture(cache.icons.getOrPut(key) { renderIcon(drawable, px, listed.app.user, cache.badges) }, Picture.Kind.FullColor)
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

    private fun monoOf(icon: Drawable, pkg: String, pack: PackSource, size: Int, density: Int): Mono {
        IconRenderer.renderMonochrome(icon, size)?.let { return Mono(it, fromApp = true, packVersion = null) }
        val glyph = pack.glyph(pkg, density)?.let { IconRenderer.renderGlyph(it, size) }
        return Mono(glyph, fromApp = false, packVersion = pack.version)
    }

    private fun renderIcon(
        icon: Drawable,
        size: Int,
        user: UserHandle,
        badges: ConcurrentMap<UserHandle, IconRenderer.Badge>,
    ): ImageBitmap {
        val bitmap = IconRenderer.render(icon, size)
        if (user != me) IconRenderer.drawNotched(bitmap, badges.getOrPut(user) { badge(user, size) })
        return bitmap.toGpu()
    }

    private fun badge(user: UserHandle, size: Int): IconRenderer.Badge {
        val blank = createBitmap(size, size)
        val badged = context.packageManager.getUserBadgedIcon(blank.toDrawable(context.resources), user)
        return IconRenderer.badge(badged, size).also { blank.recycle() }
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
        cache = cache.withoutPackage(packageName)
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
    }
}

private fun Bitmap.toGpu(): ImageBitmap {
    val hardware = copy(Bitmap.Config.HARDWARE, false) ?: return asImageBitmap().also { prepareToDraw() }
    recycle()
    return hardware.asImageBitmap()
}

private object IconRenderer {
    private val clear = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }

    private fun outside(size: Int): AndroidPath =
        Path().apply { addIconOutline(size.toFloat(), size.toFloat()) }.asAndroidPath()
            .apply { fillType = AndroidPath.FillType.INVERSE_WINDING }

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

    class Badge(val paint: Paint, val disc: RectF?)

    fun badge(badged: Drawable, size: Int): Badge {
        val bitmap = createBitmap(size, size)
        badged.setBounds(0, 0, size, size)
        badged.draw(Canvas(bitmap))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
        return Badge(paint, bitmap.visibleBounds())
    }

    // Android's badge is a disc with a soft shadow. Only the disc is drawn, so the notch stays crisp.
    fun drawNotched(icon: Bitmap, badge: Badge) {
        val disc = badge.disc ?: return
        val canvas = Canvas(icon)
        val gap = NotchGap * icon.width
        val notch = RectF(disc).apply { inset(-gap, -gap) }
        canvas.drawOval(notch, clear)
        canvas.drawOval(disc, badge.paint)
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

    fun renderMonochrome(icon: Drawable, size: Int): ImageBitmap? {
        val mono = (icon as? AdaptiveIconDrawable)?.monochrome ?: return null
        val outset = (size * AdaptiveIconDrawable.getExtraInsetFraction()).toInt()
        return tinted(mono, size, -outset)
    }

    fun renderGlyph(glyph: Drawable, size: Int): ImageBitmap = tinted(glyph, size, (size * GLYPH_INSET).toInt())

    private fun tinted(drawable: Drawable, size: Int, inset: Int): ImageBitmap {
        drawable.setBounds(inset, inset, size - inset, size - inset)
        val bitmap = drawable.fitted(size, GLYPH_SPAN)
        val alpha = bitmap.extractAlpha()
        // Some GPUs can't hold an 8-bit hardware bitmap. The copy returns null there.
        val mask = alpha.copy(Bitmap.Config.HARDWARE, false)
        alpha.recycle()
        if (mask != null) {
            bitmap.recycle()
            return mask.asImageBitmap()
        }
        Canvas(bitmap).drawColor(Color.WHITE, PorterDuff.Mode.SRC_IN)
        return bitmap.toGpu()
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

