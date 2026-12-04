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
import android.graphics.Path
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toDrawable
import androidx.core.net.toUri
import com.symphonysimper.launcher.ui.NotchGap
import com.symphonysimper.launcher.ui.theme.Sizes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.concurrent.ConcurrentHashMap

class App(
    val key: String,
    val component: ComponentName,
    val user: UserHandle,
    val label: String,
    val icon: ImageBitmap,
    val inPrivateSpace: Boolean,
) {
    val pkg: String get() = component.packageName
    val name = SearchName(label)
}

class PrivateSpace(val user: UserHandle, val locked: Boolean)

class AppRepository(private val context: Context, private val prefs: Prefs, private val look: () -> Look) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val users = context.getSystemService(UserManager::class.java)
    private val me = Process.myUserHandle()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val icons = ConcurrentHashMap<String, ImageBitmap>()
    private val badges = ConcurrentHashMap<UserHandle, IconRenderer.Badge>()
    private val monochromes = mutableStateMapOf<String, ImageBitmap>()
    private val noMonochrome = ConcurrentHashMap.newKeySet<String>()
    private val stale = mutableSetOf<String>()
    private val fromPack = mutableSetOf<String>()
    private var packStale = false
    private var packGeneration = 0
    private var loadedPack: ThemedIconPack? = null
    private var loadJob: Job? = null
    private var shownIconPx = iconPx
    private var shownLocales = context.resources.configuration.locales

    var all by mutableStateOf<List<App>>(emptyList())
        private set

    var privateSpace by mutableStateOf<PrivateSpace?>(null)
        private set

    var browser by mutableStateOf<String?>(null)
        private set

    var dialer by mutableStateOf<String?>(null)
        private set

    var messaging by mutableStateOf<String?>(null)
        private set

    var iconPack by mutableStateOf<String?>(null)
        private set

    fun start() {
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        context.registerReceiver(profileChanged, profileActions(), Context.RECEIVER_NOT_EXPORTED)
        reload()
        scope.launch(Dispatchers.Main) {
            snapshotFlow { themedKeys(all) }.drop(1).collectLatest { syncMonochromes(it, all) }
        }
        scope.launch(Dispatchers.Main) {
            snapshotFlow { prefs.layoutScale }.drop(1).collect { if (dropIconsIfResized()) reload() }
        }
    }

    fun onConfigurationChanged(config: Configuration) {
        val resized = dropIconsIfResized()
        if (!resized && config.locales == shownLocales) return
        shownLocales = config.locales
        reload()
    }

    private fun dropIconsIfResized(): Boolean {
        val px = iconPx
        if (px == shownIconPx) return false
        icons.clear()
        badges.clear()
        monochromes.clear()
        noMonochrome.clear()
        stale.clear()
        fromPack.clear()
        shownIconPx = px
        return true
    }

    private fun packChanged() {
        packGeneration++
        loadedPack = null
        stale += fromPack
        stale += noMonochrome
    }

    fun monochrome(key: String): ImageBitmap? = monochromes[key]

    private fun themedKeys(apps: List<App>): Set<String> = buildSet {
        when {
            look().themedDrawer -> apps.mapTo(this) { it.key }
            look().themedDock -> addAll(prefs.dock)
        }
        listOf(PLAY_STORE, WHATSAPP, messaging, dialer).mapNotNullTo(this) { pkg -> apps.firstOrNull { it.pkg == pkg && it.user == me }?.key }
    }

    fun find(key: String): App? = all.firstOrNull { it.key == key }

    fun ofPackage(pkg: String?): App? = all.firstOrNull { it.pkg == pkg && it.user == me }

    private fun reload() {
        loadJob?.cancel()
        loadJob = scope.launch {
            val space = findPrivateSpace()
            val list = load(space)
            val browserPkg = defaultBrowser()
            val dialerPkg = defaultDialer()
            val messagingPkg = Telephony.Sms.getDefaultSmsPackage(context)
            val pack = ThemedIconPack.find(context)
            withContext(Dispatchers.Main) {
                if (pack != iconPack || packStale) {
                    iconPack = pack
                    packStale = false
                    packChanged()
                }
                browser = browserPkg
                dialer = dialerPkg
                messaging = messagingPkg
                syncMonochromes(themedKeys(list), list)
                all = list
                privateSpace = space
                if (!prefs.initialized) applyDefaults(list)
            }
        }
    }

    private val density get() = context.resources.displayMetrics.densityDpi
    private val iconPx get() = (Sizes.AppIcon.value * context.resources.displayMetrics.density * prefs.layoutScale).toInt()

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

    private fun load(space: PrivateSpace?): List<App> {
        val density = density
        val sizePx = iconPx
        val collator = Collator.getInstance()
        val lockedUser = space?.takeIf { it.locked }?.user
        return launcherApps.profiles
            .filter { it != lockedUser }
            .flatMap { launcherApps.getActivityList(null, it) }
            .map { info ->
                val key = key(info.componentName, info.user)
                App(
                    key = key,
                    component = info.componentName,
                    user = info.user,
                    label = info.label.toString(),
                    icon = icons.getOrPut(key) { renderIcon(iconOf(info, density), sizePx, info.user) },
                    inPrivateSpace = info.user == space?.user,
                )
            }
            .sortedWith { a, b -> collator.compare(a.label, b.label) }
    }

    // Apps in the main profile keep the plain component as their key, so saved docks still match.
    private fun key(component: ComponentName, user: UserHandle): String =
        if (user == me) component.flattenToString() else "${component.flattenToString()}#${users.getSerialNumberForUser(user)}"

    private fun iconOf(info: LauncherActivityInfo, density: Int): Drawable = shippedIcon(info, density) ?: info.getIcon(density)

    // OEM icon themes (Samsung's, at least) replace what LauncherApps returns, not the app's own resources.
    private fun shippedIcon(info: LauncherActivityInfo, density: Int): Drawable? = runCatching {
        context.packageManager.getResourcesForApplication(info.applicationInfo)
            .getDrawableForDensity(info.activityInfo.iconResource, density, null)
    }.getOrNull()

    private fun renderIcon(icon: Drawable, size: Int, user: UserHandle): ImageBitmap {
        val bitmap = IconRenderer.render(icon, size)
        if (user != me) IconRenderer.drawNotched(bitmap, badge(user, size))
        return bitmap.toGpu()
    }

    private fun badge(user: UserHandle, size: Int) = badges.getOrPut(user) {
        val blank = createBitmap(size, size)
        val badged = context.packageManager.getUserBadgedIcon(blank.toDrawable(context.resources), user)
        IconRenderer.badge(badged, size).also { blank.recycle() }
    }

    private suspend fun syncMonochromes(themed: Set<String>, apps: List<App>) {
        val wanted = apps.filter { it.key in themed }
        (monochromes.keys - themed).forEach {
            monochromes.remove(it)
            fromPack -= it
        }
        val missing = wanted.filter { it.key in stale || (it.key !in monochromes && it.key !in noMonochrome) }
        if (missing.isEmpty()) return
        val packName = iconPack
        val generation = packGeneration
        val cachedPack = loadedPack
        val packages = apps.mapTo(HashSet()) { it.pkg }
        val (rendered, pack) = withContext(Dispatchers.Default) {
            val density = density
            val sizePx = iconPx
            val pack = lazy {
                packName?.let { name ->
                    cachedPack?.takeIf { it.pack == name && it.covers(packages) } ?: ThemedIconPack.load(context, name, packages)
                }
            }
            val rendered = missing.map { app ->
                val info = launcherApps.resolveActivity(Intent(Intent.ACTION_MAIN).setComponent(app.component), app.user)
                val native = info?.let { IconRenderer.renderMonochrome(iconOf(it, density), sizePx) }
                val glyph = if (info != null && native == null) {
                    pack.value?.glyph(app.pkg, density)?.let { IconRenderer.renderGlyph(it, sizePx) }
                } else {
                    null
                }
                Triple(app.key, native ?: glyph, glyph != null)
            }
            rendered to if (pack.isInitialized()) pack.value else cachedPack
        }
        if (generation != packGeneration) return
        loadedPack = pack
        rendered.forEach { (key, bitmap, packed) ->
            if (bitmap != null) {
                monochromes[key] = bitmap
                noMonochrome -= key
            } else {
                monochromes.remove(key)
                noMonochrome += key
            }
            if (packed) fromPack += key else fromPack -= key
            stale -= key
        }
    }

    fun resetSettings() {
        prefs.resetLooksAndSwitches()
        applyDefaults(all)
    }

    private fun applyDefaults(list: List<App>) {
        val hide = setOf(context.packageName, "com.android.stk")
        prefs.hidden = list.filter { it.pkg in hide }.map { it.key }.toSet()
        prefs.dock = defaultDockPackages().mapNotNull { pkg -> list.firstOrNull { it.pkg == pkg && it.user == me }?.key }
            .distinct().take(MAX_DOCK)
        prefs.initialized = true
    }

    private fun defaultBrowser(): String? = context.packageManager
        .resolveActivity(Intent(Intent.ACTION_VIEW, "https://example.com".toUri()), PackageManager.MATCH_DEFAULT_ONLY)
        ?.activityInfo?.packageName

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

    private fun changed(packageName: String, user: UserHandle) {
        icons.keys.removeAll { it.startsWith("$packageName/") }
        stale += monochromes.keys.filter { it.startsWith("$packageName/") }
        noMonochrome.removeAll { it.startsWith("$packageName/") }
        if (packageName == iconPack && user == me) packStale = true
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
        override fun onPackageRemoved(packageName: String, user: UserHandle) = changed(packageName, user)
        override fun onPackageAdded(packageName: String, user: UserHandle) = changed(packageName, user)
        override fun onPackageChanged(packageName: String, user: UserHandle) = changed(packageName, user)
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
    fun squircle(size: Float) = Path().apply {
        moveTo(.5f * size, 0f)
        cubicTo(.92f * size, 0f, size, .08f * size, size, .5f * size)
        cubicTo(size, .92f * size, .92f * size, size, .5f * size, size)
        cubicTo(.08f * size, size, 0f, .92f * size, 0f, .5f * size)
        cubicTo(0f, .08f * size, .08f * size, 0f, .5f * size, 0f)
        close()
    }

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
            canvas.drawBitmap(icon.fitted(size, 1 - 2 * LEGACY_INSET), 0f, 0f, null)
        }
        val outside = squircle(size.toFloat()).apply { fillType = Path.FillType.INVERSE_WINDING }
        canvas.drawPath(outside, Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) })
        return bitmap
    }

    class Badge(val image: BitmapShader, val disc: RectF?)

    fun badge(badged: Drawable, size: Int): Badge {
        val bitmap = createBitmap(size, size)
        badged.setBounds(0, 0, size, size)
        badged.draw(Canvas(bitmap))
        return Badge(BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP), bitmap.visibleBounds())
    }

    // Android's badge is a disc with a soft shadow. Only the disc is drawn, so the notch stays crisp.
    fun drawNotched(icon: Bitmap, badge: Badge) {
        val disc = badge.disc ?: return
        val canvas = Canvas(icon)
        val gap = NotchGap * icon.width
        val notch = RectF(disc).apply { inset(-gap, -gap) }
        canvas.drawOval(notch, Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) })
        canvas.drawOval(disc, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = badge.image })
    }

    private fun Bitmap.visibleBounds(): RectF? {
        val pixels = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }
        var left = width
        var top = height
        var right = -1
        var bottom = -1
        for (y in 0 until height) for (x in 0 until width) {
            if (pixels[y * width + x] ushr 24 < HALF_ALPHA) continue
            left = minOf(left, x)
            top = minOf(top, y)
            right = maxOf(right, x)
            bottom = maxOf(bottom, y)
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

