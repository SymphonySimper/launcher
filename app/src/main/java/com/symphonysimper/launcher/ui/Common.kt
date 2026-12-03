package com.symphonysimper.launcher.ui

import android.content.Intent
import android.graphics.Rect
import android.view.View
import android.view.WindowManager
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.symphonysimper.launcher.App
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.launch
import com.symphonysimper.launcher.open
import com.symphonysimper.launcher.ui.theme.LocalTones
import com.symphonysimper.launcher.ui.theme.Sizes
import com.symphonysimper.launcher.ui.theme.isDark
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import kotlin.math.max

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
    themed: Boolean = false,
) {
    val prefs = LauncherApp.instance.prefs
    val dot = badge && prefs.badges && app.pkg in Badges.packages
    val motion = MaterialTheme.motionScheme
    val dotScale = animateFloatAsState(if (dot) 1f else 0f, if (dot) motion.fastSpatialSpec() else motion.fastEffectsSpec())
    val color = MaterialTheme.colorScheme.primary
    val mono = if (themed) LauncherApp.instance.apps.monochrome(app.key) else null
    Box(
        modifier.drawWithContent {
            drawContent()
            val s = dotScale.value
            if (s > 0f) drawCircle(color, DotRadius * this.size.width * s, dotCenter())
        },
    ) {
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
        if (mono != null) {
            val (background, foreground) = themedTileColors()
            Image(
                mono,
                contentDescription = null,
                colorFilter = ColorFilter.tint(foreground),
                modifier = notched.background(background, SquircleShape),
            )
        } else {
            Image(app.icon, contentDescription = null, modifier = notched)
        }
    }
}

@Composable
private fun themedTileColors(): Pair<Color, Color> {
    val dark = MaterialTheme.colorScheme.isDark
    val tones = LocalTones.current
    return if (dark) tones.neutral20 to tones.primary90 else tones.primary90 to tones.neutralVariant30
}

enum class ThemedGlyph { Ours, App }

@Composable
fun ContactButtonIcon(
    app: App?,
    glyph: ImageVector,
    themedGlyph: ThemedGlyph,
    size: Dp,
    modifier: Modifier,
    missing: @Composable () -> Unit,
) {
    val themed = LauncherApp.instance.prefs.themedContacts
    when {
        themed && themedGlyph == ThemedGlyph.Ours -> GlyphTile(glyph, size, modifier)
        app != null -> AppIcon(app, size, modifier, themed = themed)
        else -> missing()
    }
}

// An app's monochrome layer fills about this share of its icon tile.
private const val GLYPH_SHARE = 22f / 32f

@Composable
private fun GlyphTile(glyph: ImageVector, size: Dp, modifier: Modifier) {
    val (background, foreground) = themedTileColors()
    Box(modifier.size(size).background(background, SquircleShape), contentAlignment = Alignment.Center) {
        Icon(glyph, null, Modifier.size(size * GLYPH_SHARE), tint = foreground)
    }
}

@Composable
fun InlineIconButton(icon: ImageVector, label: String, onClick: () -> Unit, tint: Color = LocalContentColor.current) {
    IconButton(onClick = onClick, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(Sizes.MinTouch)) {
        Icon(icon, label, tint = tint)
    }
}

val AppLabelGap = 10.dp

@Composable
fun AppLabel(label: String, modifier: Modifier = Modifier) {
    Text(
        label,
        style = MaterialTheme.typography.bodyMedium.copy(letterSpacing = 0.sp),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

private const val DotRadius = 0.125f
const val NotchGap = 0.045f

private fun DrawScope.dotCenter() = Offset(size.width * (1 - DotRadius), size.height * DotRadius)

@Composable
fun keyboardOpen(): Boolean = WindowInsets.ime.getBottom(LocalDensity.current) > 0

// Gesture navigation has no tappable inset. Only the button bar has one.
@Composable
private fun navigationButtons(): Boolean = WindowInsets.tappableElement.getBottom(LocalDensity.current) > 0

@Composable
fun searchBarBottom(): Dp = if (keyboardOpen() || navigationButtons()) SearchBarGap else 24.dp

@Composable
fun searchBarSpace(): Dp = SearchBarGap + Sizes.Control + searchBarBottom()

val SearchBarGap = 10.dp

@Composable
fun SearchField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester = FocusRequester(),
    onSearch: () -> Unit = {},
    color: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    iconColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val colors = MaterialTheme.colorScheme
    BasicTextField(
        state = state,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = contentColor),
        cursorBrush = SolidColor(colors.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
        onKeyboardAction = { onSearch() },
        modifier = modifier.focusRequester(focusRequester),
        decorator = { field ->
            Row(
                Modifier
                    .height(Sizes.Control)
                    .clip(CircleShape)
                    .background(color)
                    .padding(start = 18.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Ic.search, null, tint = iconColor)
                Spacer(Modifier.width(14.dp))
                Box(Modifier.weight(1f)) { field() }
                if (state.text.isNotEmpty()) {
                    InlineIconButton(Ic.close, stringResource(R.string.clear), state::clearText, contentColor)
                } else {
                    Spacer(Modifier.width(14.dp))
                }
            }
        },
    )
}

class MenuEntry(val icon: ImageVector, val text: String, val onClick: () -> Unit)

private val MenuMinWidth = 200.dp

private const val MenuFrom = 0.8f

// A focusable window takes input focus from the search field, and Android then hides the keyboard.
// FLAG_ALT_FOCUSABLE_IM keeps the field as the keyboard's target while the menu has focus.
private val OpenMenu = PopupProperties(flags = WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM)

private val ClosingMenu = PopupProperties(focusable = false)

private val ArrowSize = DpSize(22.dp, 10.dp)

private class MenuPosition(val inset: Int, val gap: Int, val margin: Int, val top: Int) : PopupPositionProvider {
    var below by mutableStateOf(false)
    var arrowX by mutableIntStateOf(0)

    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val cx = anchorBounds.center.x
        val w = popupContentSize.width
        val left = if (cx - inset + w <= windowSize.width - margin) cx - inset else cx + inset - w
        val x = left.coerceIn(margin, (windowSize.width - margin - w).coerceAtLeast(margin))
        val above = anchorBounds.top - gap - popupContentSize.height
        below = above < top
        arrowX = cx - x
        return IntOffset(x, if (below) anchorBounds.bottom + gap else above)
    }
}

fun splitShape(top: Boolean = true, bottom: Boolean = true, start: Boolean = true, end: Boolean = true): Shape {
    val big = 24.dp
    val small = SplitJoint
    return RoundedCornerShape(
        topStart = if (top && start) big else small,
        topEnd = if (top && end) big else small,
        bottomStart = if (bottom && start) big else small,
        bottomEnd = if (bottom && end) big else small,
    )
}

fun splitPill(start: Boolean = true, end: Boolean = true): Shape {
    val round = CornerSize(50)
    val joint = CornerSize(SplitJoint)
    return RoundedCornerShape(
        topStart = if (start) round else joint,
        topEnd = if (end) round else joint,
        bottomEnd = if (end) round else joint,
        bottomStart = if (start) round else joint,
    )
}

val SplitJoint = 4.dp

val SplitGap = 2.dp

@Composable
fun LauncherMenu(
    open: Boolean,
    arrow: Boolean,
    onDismiss: () -> Unit,
    entries: @Composable () -> List<MenuEntry>,
) {
    val shown = remember { MutableTransitionState(false) }
    shown.targetState = open
    if (!shown.currentState && !shown.targetState) return
    val items = entries()
    val density = LocalDensity.current
    val statusBar = WindowInsets.statusBars.getTop(density)
    val position = remember(arrow, statusBar) {
        with(density) {
            MenuPosition(
                inset = 40.dp.roundToPx(),
                gap = (if (arrow) 2.dp else 32.dp).roundToPx(),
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
    val color = MaterialTheme.colorScheme.surfaceBright
    Popup(popupPositionProvider = position, onDismissRequest = onDismiss, properties = if (open) OpenMenu else ClosingMenu) {
        Column(
            Modifier
                .widthIn(min = MenuMinWidth)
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
            val ordered = if (position.below) items.asReversed() else items
            ordered.forEachIndexed { i, entry ->
                val shape = splitShape(top = i == 0, bottom = i == ordered.lastIndex)
                val cardArrow = when {
                    arrow && position.below && i == 0 -> MenuArrow.Up
                    arrow && !position.below && i == ordered.lastIndex -> MenuArrow.Down
                    else -> MenuArrow.None
                }
                MenuCard(shape, color, Modifier.clickable(enabled = open) { onDismiss(); entry.onClick() }, cardArrow, position.arrowX) {
                    MenuRow(entry)
                }
            }
        }
    }
}

private enum class MenuArrow { None, Up, Down }

@Composable
private fun MenuCard(
    shape: Shape,
    color: Color,
    modifier: Modifier,
    arrow: MenuArrow,
    arrowX: Int,
    content: @Composable ColumnScope.() -> Unit,
) {
    val outline = when (arrow) {
        MenuArrow.None -> shape
        else -> remember(shape, arrow, arrowX) { ArrowShape(shape, arrowX.toFloat(), up = arrow == MenuArrow.Up) }
    }
    val room = when (arrow) {
        MenuArrow.None -> PaddingValues()
        MenuArrow.Up -> PaddingValues(top = ArrowSize.height)
        MenuArrow.Down -> PaddingValues(bottom = ArrowSize.height)
    }
    Column(Modifier.fillMaxWidth().shadow(3.dp, outline).background(color, outline).clip(outline).then(modifier).padding(room), content = content)
}

private class ArrowShape(private val base: Shape, private val arrowX: Float, private val up: Boolean) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = with(density) { ArrowSize.width.toPx() } / 2
        val h = with(density) { ArrowSize.height.toPx() }
        val fillet = with(density) { 4.dp.toPx() }
        val body = Path().apply {
            addOutline(base.createOutline(Size(size.width, size.height - h), layoutDirection, density))
            if (up) translate(Offset(0f, h))
        }
        val out = if (up) -1f else 1f
        val edge = if (up) h else size.height - h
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
        return Outline.Generic(Path.combine(PathOperation.Union, body, arrow))
    }
}

@Composable
private fun MenuRow(entry: MenuEntry) {
    val color = MaterialTheme.colorScheme.onSurface
    Row(
        Modifier
            .fillMaxWidth()
            .height(Sizes.Control)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(entry.icon, null, Modifier.size(Sizes.Icon), tint = color)
        Text(entry.text, style = MaterialTheme.typography.bodyLarge, color = color, maxLines = 1, softWrap = false)
    }
}

private val IconGap = 8.dp

@Composable
fun IconLabel(icon: ImageVector, text: String, group: List<String> = listOf(text)) {
    val measurer = rememberTextMeasurer()
    val style = LocalTextStyle.current
    Layout({
        Icon(icon, text, Modifier.size(Sizes.Icon))
        Text(text, Modifier.clearAndSetSemantics {}, maxLines = 1)
    }) { (iconPart, textPart), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val shownIcon = iconPart.measure(loose)
        val gap = IconGap.roundToPx()
        val widest = group.maxOf { measurer.measure(it, style, maxLines = 1, layoutDirection = layoutDirection, density = this).size.width }
        val label = textPart.measure(loose.copy(maxWidth = Constraints.Infinity))
        val fits = shownIcon.width + gap + widest <= constraints.maxWidth
        val width = if (fits) shownIcon.width + gap + label.width else shownIcon.width
        val height = if (fits) max(shownIcon.height, label.height) else shownIcon.height
        layout(width, height) {
            shownIcon.placeRelative(0, (height - shownIcon.height) / 2)
            if (fits) label.placeRelative(shownIcon.width + gap, (height - label.height) / 2)
        }
    }
}
