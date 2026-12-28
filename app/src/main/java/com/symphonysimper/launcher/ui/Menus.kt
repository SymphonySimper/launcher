package com.symphonysimper.launcher.ui

import android.content.Context
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.activity.compose.LocalActivity
import androidx.annotation.StringRes
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.lifecycle.compose.LifecycleStartEffect
import com.symphonysimper.launcher.App
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.Shortcut
import com.symphonysimper.launcher.appInfo
import com.symphonysimper.launcher.openClockSettings
import com.symphonysimper.launcher.openDockSettings
import com.symphonysimper.launcher.openHiddenSettings
import com.symphonysimper.launcher.openLauncherSettings
import com.symphonysimper.launcher.openShortcutSettings
import com.symphonysimper.launcher.openSystemSettings
import com.symphonysimper.launcher.openWallpaperPicker
import com.symphonysimper.launcher.ui.theme.Elevation
import com.symphonysimper.launcher.ui.theme.Sizes
import com.symphonysimper.launcher.ui.theme.raised

sealed interface MenuInteraction : Interaction {
    data object Open : MenuInteraction
    data object Close : MenuInteraction
}

@Stable
class MenuHost {
    var menu by mutableStateOf<Menu?>(null)
        private set

    fun show(next: Menu) {
        dismiss()
        menu = next
    }

    fun dismiss() {
        menu?.dismiss()
    }

    fun clear() {
        dismiss()
        menu = null
    }
}

val LocalMenuHost = staticCompositionLocalOf<MenuHost> { error("The launcher's root sets the menu host") }

@Stable
sealed class Menu(private val host: MenuHost) {
    val press = MutableInteractionSource()

    var open by mutableStateOf(false)
        private set

    var anchor by mutableStateOf<IntRect?>(null)

    protected fun showAt(place: IntRect?) {
        if (open) return
        host.show(this)
        anchor = place
        open = true
        press.tryEmit(MenuInteraction.Open)
    }

    fun dismiss() {
        if (!open) return
        open = false
        press.tryEmit(MenuInteraction.Close)
    }
}

sealed class ItemMenu(host: MenuHost) : Menu(host) {
    fun show() = showAt(null)
}

enum class AppPlace { Dock, Drawer }

class AppMenu(host: MenuHost, app: App, val place: AppPlace) : ItemMenu(host) {
    var app by mutableStateOf(app)
}

class ClockMenu(host: MenuHost) : ItemMenu(host)

class HomeMenu(host: MenuHost) : Menu(host) {
    fun show(finger: Offset) = showAt(IntRect(finger.round(), IntSize.Zero))
}

@Composable
fun rememberAppMenu(app: App, place: AppPlace): AppMenu {
    val host = LocalMenuHost.current
    val menu = remember(host, app.key, place) { AppMenu(host, app, place) }
    SideEffect { menu.app = app }
    DisposableEffect(menu) { onDispose { menu.dismiss() } }
    return menu
}

@Composable
fun rememberHomeMenu(): HomeMenu {
    val host = LocalMenuHost.current
    return remember(host) { HomeMenu(host) }
}

@Composable
fun rememberClockMenu(): ClockMenu {
    val host = LocalMenuHost.current
    return remember(host) { ClockMenu(host) }
}

fun Modifier.menuAnchor(menu: ItemMenu) =
    if (menu.open) onGloballyPositioned { menu.anchor = IntRect(it.positionInRoot().round(), it.size) } else this

fun Modifier.launchOrShowMenu(menu: AppMenu, onLaunch: () -> Unit) =
    combinedClickable(menu.press, indication = null, onLongClick = menu::show, onClick = onLaunch)

@Composable
fun WithMenus(content: @Composable () -> Unit) {
    val host = remember { MenuHost() }
    CompositionLocalProvider(LocalMenuHost provides host) {
        Box {
            content()
            MenuLayer(host)
        }
    }
}

@Composable
private fun MenuLayer(host: MenuHost) {
    val menu = host.menu ?: return
    val anchor = menu.anchor ?: return
    key(menu) {
        when (menu) {
            is AppMenu -> MenuPopup(menu, anchor, menu.app.label, gap = 2.dp, hug = true) { ItemCards(menu, appEntries(menu), it) }
            is ClockMenu -> MenuPopup(menu, anchor, stringResource(R.string.clock_date), gap = 2.dp, hug = true) { ItemCards(menu, ClockEntries, it) }
            is HomeMenu -> MenuPopup(menu, anchor, stringResource(R.string.app_name), gap = FingerGap, hug = false) { HomeCards(menu, it) }
        }
    }
}

private class MenuEntry(val icon: () -> ImageVector, @param:StringRes val label: Int, val open: Context.() -> Unit)

private fun appEntries(menu: AppMenu): List<MenuEntry> {
    val edit = when {
        menu.place == AppPlace.Dock -> MenuEntry(Ic::dock, R.string.edit_dock) { openDockSettings(menu.app) }
        menu.app is Shortcut -> MenuEntry(Ic::remove, R.string.remove_shortcut) { openShortcutSettings(menu.app) }
        menu.app.key in LauncherApp.instance.prefs.hidden -> MenuEntry(Ic::unhide, R.string.unhide_app) { openHiddenSettings(menu.app) }
        else -> MenuEntry(Ic::hide, R.string.hide_app) { openHiddenSettings(menu.app) }
    }
    return listOf(edit, MenuEntry(Ic::info, R.string.app_info) { appInfo(menu.app) })
}

private val ClockEntries = listOf(MenuEntry(Ic::clock, R.string.clock_settings) { openClockSettings() })

private val HomeEntries = listOf(
    MenuEntry(Ic::settings, R.string.system_settings) { openSystemSettings() },
    MenuEntry(Ic::tune, R.string.settings_label) { openLauncherSettings() },
    MenuEntry(Ic::wallpaper, R.string.change_wallpaper) { openWallpaperPicker() },
)

@Composable
fun Modifier.homeMenuActions(): Modifier {
    val context = LocalContext.current
    val actions = HomeEntries.map { entry ->
        CustomAccessibilityAction(stringResource(entry.label)) {
            entry.open(context)
            true
        }
    }
    return semantics { customActions = actions }
}

@Composable
private fun ItemCards(menu: ItemMenu, entries: List<MenuEntry>, position: MenuPosition) {
    val below = position.below
    val arrowRoom = if (below) PaddingValues(top = ArrowSize.height) else PaddingValues(bottom = ArrowSize.height)
    val pointed = remember(below, position.arrowX, entries.size) { MenuShape(position.arrowX.toFloat(), arrowUp = below, joined = entries.size > 1) }
    EntryCards(menu, entries, below) { top, bottom ->
        if (if (below) top else bottom) pointed to arrowRoom else splitShape(top, bottom) to PaddingValues()
    }
}

@Composable
private fun HomeCards(menu: HomeMenu, position: MenuPosition) =
    EntryCards(menu, HomeEntries, position.below) { top, bottom -> splitShape(top, bottom) to PaddingValues() }

@Composable
private fun EntryCards(menu: Menu, entries: List<MenuEntry>, below: Boolean, look: (top: Boolean, bottom: Boolean) -> Pair<Shape, PaddingValues>) {
    val context = LocalContext.current
    val ordered = if (below) entries.asReversed() else entries
    ordered.forEachIndexed { i, entry ->
        val (shape, arrowRoom) = look(i == 0, i == ordered.lastIndex)
        MenuCard(entry.icon(), stringResource(entry.label), shape, arrowRoom, enabled = menu.open) {
            menu.dismiss()
            entry.open(context)
        }
    }
}

private val FingerGap = 32.dp

private val MenuMinWidth = 200.dp

private const val MenuFrom = 0.8f

private val ArrowSize = DpSize(22.dp, 10.dp)

private val ScreenMargin = 8.dp

private val FingerInset = 40.dp

@Stable
private class MenuPosition {
    var below by mutableStateOf(false)
        private set
    var arrowX by mutableIntStateOf(0)
        private set

    fun place(anchor: IntRect, card: IntSize, free: IntRect, gap: Int, inset: Int?): IntOffset {
        val cx = anchor.center.x
        val left = when {
            inset == null -> cx - card.width / 2
            cx - inset + card.width <= free.right -> cx - inset
            else -> cx + inset - card.width
        }
        val x = left.coerceIn(free.left, (free.right - card.width).coerceAtLeast(free.left))
        val above = anchor.top - gap - card.height
        below = above < free.top
        arrowX = cx - x
        val y = if (below) anchor.bottom + gap else above
        return IntOffset(x, y.coerceAtMost(free.bottom - card.height))
    }
}

@Composable
private fun MenuPopup(menu: Menu, anchor: IntRect, title: String, gap: Dp, hug: Boolean, cards: @Composable (MenuPosition) -> Unit) {
    val shown = remember { MutableTransitionState(false) }
    shown.targetState = menu.open
    if (!shown.currentState && !shown.targetState) return
    val position = remember { MenuPosition() }
    val bars = WindowInsets.systemBars
    val motion = MaterialTheme.motionScheme
    val transition = rememberTransition(shown, label = "menu")
    val grow = transition.animateFloat({ if (targetState) motion.fastSpatialSpec() else motion.fastEffectsSpec() }, label = "grow") {
        if (it) 1f else MenuFrom
    }
    val fade = transition.animateFloat({ motion.fastEffectsSpec() }, label = "fade") { if (it) 1f else 0f }
    if (menu.open) {
        BackCloses(menu)
        OutsideCloses(menu)
    }
    Column(
        Modifier
            .layout { measurable, constraints ->
                val card = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                val margin = ScreenMargin.roundToPx()
                val free = IntRect(
                    left = bars.getLeft(this, layoutDirection) + margin,
                    top = bars.getTop(this) + margin,
                    right = constraints.maxWidth - bars.getRight(this, layoutDirection) - margin,
                    bottom = constraints.maxHeight - bars.getBottom(this),
                )
                val at = position.place(anchor, IntSize(card.width, card.height), free, gap.roundToPx(), if (hug) null else FingerInset.roundToPx())
                layout(constraints.maxWidth, constraints.maxHeight) { card.place(at) }
            }
            .semantics { paneTitle = title }
            .widthIn(min = if (hug) 0.dp else MenuMinWidth)
            .width(IntrinsicSize.Max)
            .padding(vertical = 4.dp)
            .graphicsLayer {
                alpha = fade.value
                scaleX = grow.value
                scaleY = scaleX
                transformOrigin = TransformOrigin(position.arrowX / size.width, if (position.below) 0f else 1f)
            },
        verticalArrangement = Arrangement.spacedBy(SplitGap),
    ) {
        cards(position)
    }
}

// The keyboard hides on back before the activity's own handlers run. Only an overlay callback comes first.
@Composable
private fun BackCloses(menu: Menu) {
    val dispatcher = LocalActivity.current?.onBackInvokedDispatcher ?: return
    LifecycleStartEffect(dispatcher, menu) {
        val close = OnBackInvokedCallback(menu::dismiss)
        dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_OVERLAY, close)
        onStopOrDispose { dispatcher.unregisterOnBackInvokedCallback(close) }
    }
}

// Screen readers skip what a later element covers, so this also keeps them inside the menu.
@Composable
private fun OutsideCloses(menu: Menu) {
    val label = stringResource(R.string.close_menu)
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(menu) {
                awaitEachGesture {
                    awaitFirstDown()
                    menu.dismiss()
                }
            }
            .semantics {
                contentDescription = label
                onClick {
                    menu.dismiss()
                    true
                }
            },
    )
}

@Composable
private fun MenuCard(icon: ImageVector, label: String, shape: Shape, arrowRoom: PaddingValues, enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .shadow(Elevation.Level2, shape)
            .background(colors.raised, shape)
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(arrowRoom)
            .height(Sizes.Control)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, null, Modifier.size(Sizes.Icon), tint = colors.onSurface)
        Text(label, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface, maxLines = 1, softWrap = false)
    }
}

private val MenuCorner = 16.dp

private class MenuShape(private val arrowX: Float, private val arrowUp: Boolean, private val joined: Boolean) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = with(density) { ArrowSize.width.toPx() } / 2
        val h = with(density) { ArrowSize.height.toPx() }
        val fillet = with(density) { 4.dp.toPx() }
        val corner = CornerRadius(with(density) { MenuCorner.toPx() })
        val cardTop = if (arrowUp) h else 0f
        val joint = if (joined) CornerRadius(with(density) { SplitJoint.toPx() }) else corner
        val top = if (arrowUp) corner else joint
        val bottom = if (arrowUp) joint else corner
        val card = Path().apply { addRoundRect(RoundRect(Rect(0f, cardTop, size.width, cardTop + size.height - h), top, top, bottom, bottom)) }
        val out = if (arrowUp) -1f else 1f
        val edge = if (arrowUp) h else size.height - h
        val tip = Offset(arrowX, edge + out * h)
        val left = Offset(arrowX - w, edge)
        val right = Offset(arrowX + w, edge)
        fun Offset.towards(to: Offset, t: Float) = this + (to - this) * t
        val arrow = Path().apply {
            moveTo(left.x - fillet, edge)
            left.towards(tip, 0.35f).let { quadraticTo(left.x, left.y, it.x, it.y) }
            tip.towards(left, 0.35f).let { lineTo(it.x, it.y) }
            tip.towards(right, 0.35f).let { quadraticTo(tip.x, tip.y, it.x, it.y) }
            right.towards(tip, 0.35f).let { lineTo(it.x, it.y) }
            quadraticTo(right.x, right.y, right.x + fillet, edge)
            lineTo(right.x + fillet, edge - out * fillet)
            lineTo(left.x - fillet, edge - out * fillet)
            close()
        }
        return Outline.Generic(Path.combine(PathOperation.Union, card, arrow))
    }
}
