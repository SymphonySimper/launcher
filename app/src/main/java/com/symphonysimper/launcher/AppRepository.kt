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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toDrawable
import com.symphonysimper.launcher.ui.NotchGap
import com.symphonysimper.launcher.ui.addIconOutline
import com.symphonysimper.launcher.ui.theme.Sizes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentMap
import java.util.concurrent.Executors

class App(
    val key: String,
    val component: ComponentName,
    val user: UserHandle,
    val label: String,
    val icon: ImageBitmap?,
    val mono: ImageBitmap?,
    val inPrivateSpace: Boolean,
) : SearchItem {
    val pkg: String get() = component.packageName
    override val searchName = SearchName(label)
    override val useKey get() = key
}

class PrivateSpace(val user: UserHandle, val locked: Boolean)

private class Mono(val image: ImageBitmap?, val fromApp: Boolean, val packVersion: String?) {
    fun validFor(version: String?) = fromApp || packVersion == version
}

private data class IconCache(
    val labels: Map<String, String> = emptyMap(),
    val icons: Map<String, ImageBitmap> = emptyMap(),
    val monos: Map<String, Mono> = emptyMap(),
    val badges: Map<UserHandle, IconRenderer.Badge> = emptyMap(),
) {
    fun withoutPackage(pkg: String): IconCache {
        fun String.ofPackage() = startsWith("$pkg/")
        return copy(
            labels = labels.filterKeys { !it.ofPackage() },
            icons = icons.filterKeys { !it.ofPackage() },
            monos = monos.filterKeys { !it.ofPackage() },
        )
    }
}

private data class IconLook(val px: Int, val dark: Boolean)

// The main thread and the render thread draw the first frame while icons load.
private val IconThreads = maxOf(1, Runtime.getRuntime().availableProcessors() - 2)

private class LoadedApp(val app: App, val icon: ImageBitmap?, val mono: Mono?)

private class Loaded(val apps: List<App>, val cache: IconCache, val pack: ThemedIconPack?)

class AppRepository(private val context: Context, private val prefs: Prefs) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val users = context.getSystemService(UserManager::class.java)
    private val me = Process.myUserHandle()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var cache = IconCache()
    private var loadedPack: ThemedIconPack? = null
    private var loadJob: Job? = null
    private var shownLook = iconLook
    private var shownLocales = context.resources.configuration.locales
    private var dialer: String? = null
    private var messaging: String? = null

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
            cache = cache.copy(labels = emptyMap())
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

    fun ofPackage(pkg: String?): App? = all.mine(pkg)

    private fun List<App>.mine(pkg: String?) = firstOrNull { it.pkg == pkg && it.user == me }

    private fun reload() {
        loadJob?.cancel()
        val previous = cache
        val lastPack = loadedPack
        val themed = prefs.themedIcons
        loadJob = scope.launch {
            val space = findPrivateSpace()
            val pack = ThemedIconPack.find(context)
            val loaded = load(space, previous, themed, pack, lastPack)
            val dialerPkg = defaultDialer()
            val messagingPkg = Telephony.Sms.getDefaultSmsPackage(context)
            withContext(Dispatchers.Main) {
                cache = loaded.cache
                loadedPack = loaded.pack
                iconPack = pack
                dialer = dialerPkg
                messaging = messagingPkg
                all = loaded.apps
                privateSpace = space
                if (!prefs.initialized) applyDefaults(loaded.apps)
            }
        }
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

    private suspend fun load(
        space: PrivateSpace?,
        previous: IconCache,
        themed: Boolean,
        packName: String?,
        lastPack: ThemedIconPack?,
    ): Loaded {
        val density = density
        val px = iconPx
        val lockedUser = space?.takeIf { it.locked }?.user
        val infos = launcherApps.profiles
            .filter { it != lockedUser }
            .flatMap { launcherApps.getActivityList(null, it) }
        val packVersion = packName?.let { ThemedIconPack.version(context, it) }
        val pack = lazy {
            packName?.let { name ->
                val packages = infos.mapTo(HashSet()) { it.componentName.packageName }
                lastPack?.takeIf { it.version == packVersion && it.covers(packages) } ?: ThemedIconPack.load(context, name, packages)
            }
        }
        val badges = ConcurrentHashMap(previous.badges)
        // Drawing threads keep native caches until they exit, so the pool lives only as long as the load.
        val loaded = Executors.newFixedThreadPool(IconThreads).asCoroutineDispatcher().use { workers ->
            coroutineScope {
                infos.map { info ->
                    async(workers) {
                        val key = key(info.componentName, info.user)
                        val drawable by lazy { iconOf(info, density) }
                        val mono = if (themed) {
                            previous.monos[key]?.takeIf { it.validFor(packVersion) }
                                ?: monoOf(drawable, info.componentName.packageName, pack, packVersion, px, density)
                        } else {
                            null
                        }
                        val icon = if (mono?.image != null) {
                            null
                        } else {
                            previous.icons[key] ?: renderIcon(drawable, px, info.user, badges)
                        }
                        val label = previous.labels[key] ?: info.label.toString()
                        LoadedApp(App(key, info.componentName, info.user, label, icon, mono?.image, info.user == space?.user), icon, mono)
                    }
                }.awaitAll()
            }
        }
        val cache = IconCache(
            labels = loaded.associate { it.app.key to it.app.label },
            icons = loaded.mapNotNull { entry -> entry.icon?.let { entry.app.key to it } }.toMap(),
            monos = loaded.mapNotNull { entry -> entry.mono?.let { entry.app.key to it } }.toMap(),
            badges = badges,
        )
        val apps = loaded.map { it.app }.sortedByName { it.label }
        return Loaded(apps, cache, if (pack.isInitialized()) pack.value else lastPack)
    }

    // Apps in the main profile keep the plain component as their key, so saved docks still match.
    private fun key(component: ComponentName, user: UserHandle): String =
        if (user == me) component.flattenToString() else "${component.flattenToString()}#${users.getSerialNumberForUser(user)}"

    // Drawables from one resource share their state. Icons render on several threads, so each gets its own copy.
    private fun iconOf(info: LauncherActivityInfo, density: Int): Drawable = (shippedIcon(info, density) ?: info.getIcon(density)).mutate()

    // OEM icon themes (Samsung's, at least) replace what LauncherApps returns, not the app's own resources.
    private fun shippedIcon(info: LauncherActivityInfo, density: Int): Drawable? = runCatching {
        context.packageManager.getResourcesForApplication(info.applicationInfo)
            .getDrawableForDensity(info.activityInfo.iconResource, density, null)
    }.getOrNull()

    private fun monoOf(icon: Drawable, pkg: String, pack: Lazy<ThemedIconPack?>, packVersion: String?, size: Int, density: Int): Mono {
        IconRenderer.renderMonochrome(icon, size)?.let { return Mono(it, fromApp = true, packVersion = null) }
        val glyph = pack.value?.glyph(pkg, density)?.let { IconRenderer.renderGlyph(it, size) }
        return Mono(glyph, fromApp = false, packVersion = packVersion)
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
        prefs.resetToDefaults()
        applyDefaults(all)
    }

    private fun applyDefaults(list: List<App>) {
        val hide = setOf(context.packageName, "com.android.stk")
        prefs.hidden = list.filter { it.pkg in hide }.map { it.key }.toSet()
        prefs.dock = defaultDockPackages().mapNotNull { pkg -> list.mine(pkg)?.key }
            .distinct().take(MAX_DOCK)
        prefs.initialized = true
    }

    private fun defaultDialer(): String? = context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage

    private fun defaultDockPackages(): List<String> {
        val camera = context.packageManager
            .resolveActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName
        return listOfNotNull(
            dialer,
            messaging,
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

fun Bitmap.toGpu(): ImageBitmap {
    val hardware = copy(Bitmap.Config.HARDWARE, false) ?: return asImageBitmap().also { prepareToDraw() }
    recycle()
    return hardware.asImageBitmap()
}

object IconRenderer {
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

