package com.symphonysimper.launcher

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
import com.symphonysimper.launcher.IconRenderer.toGpu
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

class AppRepository(private val context: Context, private val prefs: Prefs) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val users = context.getSystemService(UserManager::class.java)
    private val me = Process.myUserHandle()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val icons = ConcurrentHashMap<String, ImageBitmap>()
    private val badges = ConcurrentHashMap<UserHandle, IconRenderer.Badge>()
    private val monochromes = mutableStateMapOf<String, ImageBitmap>()
    private val noMonochrome = ConcurrentHashMap.newKeySet<String>()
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
        shownIconPx = px
        return true
    }

    fun monochrome(key: String): ImageBitmap? = monochromes[key]

    private fun themedKeys(apps: List<App>): Set<String> = when {
        prefs.themedDrawer -> apps.mapTo(HashSet()) { it.key }
        prefs.themedDock -> prefs.dock.toSet()
        else -> emptySet()
    }

    fun find(key: String): App? = all.firstOrNull { it.key == key }

    private fun reload() {
        loadJob?.cancel()
        loadJob = scope.launch {
            val space = findPrivateSpace()
            val list = load(space)
            val browserPkg = defaultBrowser()
            val dialerPkg = defaultDialer()
            withContext(Dispatchers.Main) {
                syncMonochromes(themedKeys(list), list)
                all = list
                privateSpace = space
                browser = browserPkg
                dialer = dialerPkg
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
        return launcherApps.profiles
            .filter { it != space?.user || !space.locked }
            .flatMap { launcherApps.getActivityList(null, it) }
            .map { info ->
                val key = key(info.componentName, info.user)
                App(
                    key = key,
                    component = info.componentName,
                    user = info.user,
                    label = info.label.toString(),
                    icon = icons.getOrPut(key) { renderIcon(info.getIcon(density), sizePx, info.user) },
                    inPrivateSpace = info.user == space?.user,
                )
            }
            .sortedWith { a, b -> collator.compare(a.label, b.label) }
    }

    // Apps in the main profile keep the plain component as their key, so saved docks still match.
    private fun key(component: ComponentName, user: UserHandle): String =
        if (user == me) component.flattenToString() else "${component.flattenToString()}#${users.getSerialNumberForUser(user)}"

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
        (monochromes.keys - themed).forEach { monochromes.remove(it) }
        val missing = wanted.filter { it.key !in monochromes && it.key !in noMonochrome }
        if (missing.isEmpty()) return
        val rendered = withContext(Dispatchers.Default) {
            val density = density
            val sizePx = iconPx
            missing.map { app ->
                val info = launcherApps.resolveActivity(Intent(Intent.ACTION_MAIN).setComponent(app.component), app.user)
                app.key to info?.getIcon(density)?.let { IconRenderer.renderMonochrome(it, sizePx) }
            }
        }
        rendered.forEach { (key, bitmap) -> if (bitmap != null) monochromes[key] = bitmap else noMonochrome += key }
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
            Telephony.Sms.getDefaultSmsPackage(context),
            camera,
        )
    }

    private fun changed(packageName: String) {
        icons.keys.removeAll { it.startsWith("$packageName/") }
        monochromes.keys.filter { it.startsWith("$packageName/") }.forEach { monochromes.remove(it) }
        noMonochrome.removeAll { it.startsWith("$packageName/") }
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
            val inset = (size * LEGACY_INSET).toInt()
            val glyph = createBitmap(size - 2 * inset, size - 2 * inset)
            icon.setBounds(0, 0, glyph.width, glyph.height)
            icon.draw(Canvas(glyph))
            canvas.drawColor(if (glyph.isFaintOnWhite()) DARK_PLATE else Color.WHITE)
            canvas.drawBitmap(glyph, inset.toFloat(), inset.toFloat(), null)
            glyph.recycle()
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
        return Badge(BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP), bitmap.discBounds())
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

    private fun Bitmap.discBounds(): RectF? {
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

    // Galaxy Themes give plain light outline icons, drawn with no plate on Samsung's home screen.
    private fun Bitmap.isFaintOnWhite(): Boolean {
        val pixels = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }
        var visible = 0
        var dark = 0
        for (pixel in pixels) {
            if (pixel ushr 24 < HALF_ALPHA) continue
            visible++
            val r = pixel shr 16 and 0xFF
            val g = pixel shr 8 and 0xFF
            val b = pixel and 0xFF
            if (0.2126f * r + 0.7152f * g + 0.0722f * b < DARK_LUMA) dark++
        }
        return visible > 0 && dark < visible * MIN_DARK_SHARE
    }

    fun renderMonochrome(icon: Drawable, size: Int): ImageBitmap? {
        val mono = (icon as? AdaptiveIconDrawable)?.monochrome ?: return null
        val bitmap = createBitmap(size, size)
        val canvas = Canvas(bitmap)
        val outset = (size * AdaptiveIconDrawable.getExtraInsetFraction()).toInt()
        mono.setBounds(-outset, -outset, size + outset, size + outset)
        mono.draw(canvas)
        canvas.drawColor(Color.WHITE, PorterDuff.Mode.SRC_IN)
        return bitmap.toGpu()
    }

    fun Bitmap.toGpu(): ImageBitmap {
        val hardware = copy(Bitmap.Config.HARDWARE, false) ?: return asImageBitmap().also { prepareToDraw() }
        recycle()
        return hardware.asImageBitmap()
    }

    private const val LEGACY_INSET = 0.17f
    private const val HALF_ALPHA = 0x80
    private const val DARK_LUMA = 150f
    private const val MIN_DARK_SHARE = 0.05f
    private val DARK_PLATE = Color.rgb(0x30, 0x30, 0x33)
}

