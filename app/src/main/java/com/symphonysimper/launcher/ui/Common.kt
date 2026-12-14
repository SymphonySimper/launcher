package com.symphonysimper.launcher.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ColorProducer
import com.symphonysimper.launcher.openLauncherSettings
import com.symphonysimper.launcher.openSystemSettings
import com.symphonysimper.launcher.ui.theme.accent
import com.symphonysimper.launcher.ui.theme.plateColors
import com.symphonysimper.launcher.ui.theme.raised
import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Rect
import android.view.View
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.symphonysimper.launcher.App
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.appInfo
import com.symphonysimper.launcher.launch
import com.symphonysimper.launcher.open
import com.symphonysimper.launcher.ui.theme.Elevation
import com.symphonysimper.launcher.ui.theme.Sizes

class LaunchSource(private val view: View) {
    private var icon: LayoutCoordinates? = null

    val modifier = Modifier.onPlaced { icon = it }

    private val bounds get() = icon?.takeIf { it.isAttached }?.boundsInRoot()?.run { Rect(left.toInt(), top.toInt(), right.toInt(), bottom.toInt()) }

    fun launch(app: App) = view.context.launch(app, view, bounds)

    fun open(candidates: Sequence<Intent>) = view.context.open(candidates, view, bounds)
}

@Composable
fun rememberLaunchSource(): LaunchSource {
    val view = LocalView.current
    return remember(view) { LaunchSource(view) }
}

@Composable
fun AppIcon(
    app: App,
    size: Dp,
    modifier: Modifier = Modifier,
    iconModifier: Modifier = Modifier,
    badge: Boolean = false,
    highlight: Boolean = false,
) {
    val prefs = LauncherApp.instance.prefs
    val dot = badge && prefs.badges && BadgedApp(app.pkg, app.user) in Badges.apps
    val motion = MaterialTheme.motionScheme
    val dotScale = animateFloatAsState(if (dot) 1f else 0f, if (dot) motion.fastSpatialSpec() else motion.fastEffectsSpec())
    val color = MaterialTheme.colorScheme.accent
    Box(
        modifier.drawWithContent {
            drawContent()
            val s = dotScale.value
            if (s > 0f) drawCircle(color, DotRadius * this.size.width * s, dotCenter())
        },
    ) {
        @SuppressLint("HardcodedColor")
        val notched = iconModifier
            .size(size)
            // Its own layer, so the notch clears the icon only and shows what's behind.
            .graphicsLayer {
                compositingStrategy = if (dotScale.value > 0f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
            }
            .drawWithContent {
                drawContent()
                val s = dotScale.value
                if (s > 0f) drawCircle(Color.Black, (DotRadius + NotchGap) * this.size.width * s, dotCenter(), blendMode = BlendMode.Clear)
            }
        if (app.mono != null) {
            val (background, foreground) = plateColors(highlight)
            Image(
                app.mono,
                contentDescription = null,
                colorFilter = ColorFilter.tint(foreground),
                modifier = notched.background(background, IconShape),
            )
        } else if (app.icon != null) {
            Image(app.icon, contentDescription = null, modifier = notched)
        }
    }
}

@Composable
fun IconPlate(highlight: Boolean = false, content: @Composable BoxScope.() -> Unit) {
    val (background, foreground) = plateColors(highlight)
    CompositionLocalProvider(LocalContentColor provides foreground) {
        Box(Modifier.size(Sizes.RowLead).background(background, IconShape), contentAlignment = Alignment.Center, content = content)
    }
}

@Composable
fun Lead(icon: ImageVector, highlight: Boolean = false) = IconPlate(highlight) { Icon(icon, null) }

@Composable
fun InlineIconButton(icon: ImageVector, label: String, onClick: () -> Unit, tint: Color = LocalContentColor.current) {
    IconButton(onClick = onClick, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(Sizes.MinTouch)) {
        Icon(icon, label, tint = tint)
    }
}

val AppLabelGap = 10.dp

@Composable
fun AppLabel(label: String, modifier: Modifier = Modifier) {
    val wraps = ' ' in label && LocalDensity.current.fontScale >= LargeFont
    Text(
        label,
        style = MaterialTheme.typography.bodyMedium.copy(textAlign = TextAlign.Center, lineBreak = LineBreak.Heading),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = if (wraps) 2 else 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.padding(horizontal = LabelInset),
    )
}

private const val LargeFont = 1.15f

// Keeps a long label clear of a highlighted cell's rounded corners.
private val LabelInset = 4.dp

private const val DotRadius = 0.125f
const val NotchGap = 0.045f

private fun DrawScope.dotCenter() = Offset(size.width * (1 - DotRadius), size.height * DotRadius)

@Composable
fun keyboardOpen(): Boolean = hasBottom(WindowInsets.ime)

// Gesture navigation has no tappable inset. Only the button bar has one.
@Composable
private fun navigationButtons(): Boolean = hasBottom(WindowInsets.tappableElement)

@Composable
private fun hasBottom(insets: WindowInsets): Boolean {
    val density = LocalDensity.current
    return remember(insets, density) { derivedStateOf { insets.getBottom(density) > 0 } }.value
}

@Composable
fun bottomGap(): Dp = if (keyboardOpen() || navigationButtons()) BottomGapLow else ThumbLift

@Stable
class BottomFloor(private val bars: WindowInsets, private val ime: WindowInsets, private val lift: Dp) : WindowInsets {
    var frozen by mutableStateOf(false)
    private var last = 0

    override fun getLeft(density: Density, layoutDirection: LayoutDirection) = 0

    override fun getTop(density: Density) = 0

    override fun getRight(density: Density, layoutDirection: LayoutDirection) = 0

    override fun getBottom(density: Density): Int {
        if (frozen) return last
        val aboveKeyboard = ime.getBottom(density) + with(density) { BottomGapLow.roundToPx() }
        val aboveBar = bars.getBottom(density) + with(density) { lift.roundToPx() }
        return maxOf(aboveKeyboard, aboveBar).also { last = it }
    }
}

@Composable
fun rememberBottomFloor(): BottomFloor {
    val bars = WindowInsets.systemBars
    val ime = WindowInsets.ime
    val lift = if (navigationButtons()) BottomGapLow else ThumbLift
    val floor = remember(bars, ime, lift) { BottomFloor(bars, ime, lift) }
    LifecycleResumeEffect(floor) {
        floor.frozen = false
        onPauseOrDispose { floor.frozen = true }
    }
    return floor
}

private val BottomGapLow = 12.dp
private val ThumbLift = 40.dp

@Composable
fun SearchField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester = FocusRequester(),
    onSearch: () -> Unit = {},
    color: ColorProducer? = null,
    iconColor: ColorProducer? = null,
) {
    val colors = MaterialTheme.colorScheme
    val fill = colors.raised
    val iconFill = colors.onSurfaceVariant
    val searchIcon = rememberVectorPainter(Ic.search)
    val label = stringResource(R.string.search)
    BasicTextField(
        state = state,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.accent),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
        onKeyboardAction = { onSearch() },
        modifier = modifier.semantics { contentDescription = label }.focusRequester(focusRequester),
        decorator = { field ->
            Row(
                Modifier
                    .height(Sizes.Control)
                    .clip(CircleShape)
                    .drawBehind { drawRect(color?.invoke() ?: fill) }
                    .padding(start = 18.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(
                    Modifier.size(Sizes.Icon).drawBehind {
                        with(searchIcon) { draw(size, colorFilter = ColorFilter.tint(iconColor?.invoke() ?: iconFill)) }
                    },
                )
                Spacer(Modifier.width(14.dp))
                Box(Modifier.weight(1f)) { field() }
                if (state.text.isNotEmpty()) {
                    InlineIconButton(Ic.close, stringResource(R.string.clear), state::clearText, colors.onSurface)
                } else {
                    Spacer(Modifier.width(14.dp))
                }
            }
        },
    )
}

fun splitShape(top: Boolean = true, bottom: Boolean = true, start: Boolean = true, end: Boolean = true): Shape {
    val big = 16.dp
    val small = SplitJoint
    return RoundedCornerShape(
        topStart = if (top && start) big else small,
        topEnd = if (top && end) big else small,
        bottomStart = if (bottom && start) big else small,
        bottomEnd = if (bottom && end) big else small,
    )
}

val SplitJoint = 4.dp

val SplitGap = 2.dp

private val MenuMinWidth = 200.dp

private const val MenuFrom = 0.8f

// A focusable window takes input focus from the search field, and Android then hides the keyboard.
// FLAG_ALT_FOCUSABLE_IM keeps the field as the keyboard's target while the menu has focus.
private val OpenMenu = PopupProperties(flags = WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM)

private val ClosingMenu = PopupProperties(focusable = false)

private val ArrowSize = DpSize(22.dp, 10.dp)

private class MenuPosition(val inset: Int?, val gap: Int, val margin: Int, val top: Int) : PopupPositionProvider {
    var below by mutableStateOf(false)
    var arrowX by mutableIntStateOf(0)

    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val cx = anchorBounds.center.x
        val w = popupContentSize.width
        val left = when {
            inset == null -> cx - w / 2
            cx - inset + w <= windowSize.width - margin -> cx - inset
            else -> cx + inset - w
        }
        val x = left.coerceIn(margin, (windowSize.width - margin - w).coerceAtLeast(margin))
        val above = anchorBounds.top - gap - popupContentSize.height
        below = above < top
        arrowX = cx - x
        return IntOffset(x, if (below) anchorBounds.bottom + gap else above)
    }
}

@Composable
fun AppMenu(app: App, menu: IconMenu) {
    val context = LocalContext.current
    MenuPopup(menu.open, gap = 2.dp, onDismiss = menu::dismiss, hug = true) { position ->
        val shape = remember(position.below, position.arrowX) { MenuShape(position.arrowX.toFloat(), arrowUp = position.below) }
        MenuCard(
            icon = Ic.info,
            label = stringResource(R.string.app_info),
            shape = shape,
            arrowRoom = if (position.below) PaddingValues(top = ArrowSize.height) else PaddingValues(bottom = ArrowSize.height),
            enabled = menu.open,
        ) {
            menu.dismiss()
            context.appInfo(app)
        }
    }
}

private class MenuEntry(val icon: ImageVector, @param:StringRes val label: Int, val onClick: () -> Unit)

@Composable
fun HomeMenu(open: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    MenuPopup(open, gap = FingerGap, onDismiss = onDismiss) { position ->
        val entries = listOf(
            MenuEntry(Ic.settings, R.string.system_settings) { context.openSystemSettings() },
            MenuEntry(Ic.tune, R.string.settings_label) { context.openLauncherSettings() },
        )
        val ordered = if (position.below) entries.asReversed() else entries
        ordered.forEachIndexed { i, entry ->
            MenuCard(
                icon = entry.icon,
                label = stringResource(entry.label),
                shape = splitShape(top = i == 0, bottom = i == ordered.lastIndex),
                arrowRoom = PaddingValues(),
                enabled = open,
            ) {
                onDismiss()
                entry.onClick()
            }
        }
    }
}

private val FingerGap = 32.dp

@Composable
private fun MenuPopup(open: Boolean, gap: Dp, onDismiss: () -> Unit, hug: Boolean = false, cards: @Composable (MenuPosition) -> Unit) {
    val shown = remember { MutableTransitionState(false) }
    shown.targetState = open
    if (!shown.currentState && !shown.targetState) return
    val density = LocalDensity.current
    val statusBar = WindowInsets.statusBars.getTop(density)
    val position = remember(statusBar, hug) {
        with(density) {
            MenuPosition(
                inset = if (hug) null else 40.dp.roundToPx(),
                gap = gap.roundToPx(),
                margin = 8.dp.roundToPx(),
                top = statusBar + 8.dp.roundToPx(),
            )
        }
    }
    val motion = MaterialTheme.motionScheme
    val transition = rememberTransition(shown, label = "menu")
    val grow = transition.animateFloat({ if (targetState) motion.fastSpatialSpec() else motion.fastEffectsSpec() }, label = "grow") {
        if (it) 1f else MenuFrom
    }
    val fade = transition.animateFloat({ motion.fastEffectsSpec() }, label = "fade") { if (it) 1f else 0f }
    Popup(popupPositionProvider = position, onDismissRequest = onDismiss, properties = if (open) OpenMenu else ClosingMenu) {
        Column(
            Modifier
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

private class MenuShape(private val arrowX: Float, private val arrowUp: Boolean) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = with(density) { ArrowSize.width.toPx() } / 2
        val h = with(density) { ArrowSize.height.toPx() }
        val fillet = with(density) { 4.dp.toPx() }
        val corner = CornerRadius(with(density) { MenuCorner.toPx() })
        val cardTop = if (arrowUp) h else 0f
        val card = Path().apply { addRoundRect(RoundRect(0f, cardTop, size.width, cardTop + size.height - h, corner)) }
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

@Composable
fun RowScope.ControlButton(label: String, colors: ButtonColors, icon: ImageVector? = null, border: BorderStroke? = null, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.weight(1f).height(Sizes.Control),
        shapes = ButtonDefaults.shapesFor(Sizes.Control),
        colors = colors,
        elevation = null,
        border = border,
        contentPadding = ButtonDefaults.contentPaddingFor(Sizes.Control),
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(ButtonDefaults.iconSizeFor(Sizes.Control)))
            Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(Sizes.Control)))
        }
        ProvideTextStyle(ButtonDefaults.textStyleFor(Sizes.Control)) { Text(label) }
    }
}
