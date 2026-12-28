package com.symphonysimper.launcher.ui

import androidx.compose.ui.draw.drawBehind
import com.symphonysimper.launcher.ui.theme.accent
import com.symphonysimper.launcher.ui.theme.plateColors
import com.symphonysimper.launcher.ui.theme.raised
import android.annotation.SuppressLint
import android.content.Intent
import android.view.View
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toAndroidRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.unit.toIntSize
import com.symphonysimper.launcher.App
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.Picture
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.launch
import com.symphonysimper.launcher.open
import com.symphonysimper.launcher.ui.theme.pageBackground
import com.symphonysimper.launcher.ui.theme.Sizes

class LaunchSource(private val view: View) {
    private var icon: LayoutCoordinates? = null

    val modifier = Modifier.onPlaced { icon = it }

    private val bounds get() = icon?.takeIf { it.isAttached }?.boundsInRoot()?.roundToIntRect()?.toAndroidRect()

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
    val dot = badge && app.showsBadge && prefs.badges && BadgedApp(app.pkg, app.user) in Badges.apps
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
        val owner = app.owner
        if (owner == null) {
            Face(app, notched, highlight)
        } else {
            Box(notched) {
                Face(app, Modifier.fillMaxSize(), highlight)
                Face(owner, Modifier.fillMaxSize(AppBadgeSpan).align(Alignment.BottomEnd), highlight)
            }
        }
    }
}

private fun Modifier.plate(cut: ImageBitmap?, color: Color) =
    if (cut == null) {
        background(color, IconShape)
    } else {
        drawBehind { drawImage(cut, dstSize = size.toIntSize(), colorFilter = ColorFilter.tint(color), filterQuality = FilterQuality.Medium) }
    }

@Composable
private fun Face(app: App, modifier: Modifier, highlight: Boolean) {
    val picture = app.picture
    val (background, foreground) = plateColors(highlight)
    when (picture?.kind) {
        Picture.Kind.FullColor -> Image(picture.image, contentDescription = null, modifier = modifier)
        Picture.Kind.Monochrome -> Image(
            picture.image,
            contentDescription = null,
            colorFilter = ColorFilter.tint(foreground),
            modifier = modifier.plate(picture.cutPlate, background),
        )
        null -> Spacer(modifier.background(background, IconShape))
    }
}

@Composable
fun IconPlate(highlight: Boolean, content: @Composable BoxScope.() -> Unit) {
    val (background, foreground) = plateColors(highlight)
    CompositionLocalProvider(LocalContentColor provides foreground) {
        Box(Modifier.size(Sizes.RowLead).background(background, IconShape), contentAlignment = Alignment.Center, content = content)
    }
}

@Composable
fun Lead(icon: ImageVector, highlight: Boolean = false) = IconPlate(highlight) { Icon(icon, null) }

val LeadGap = 12.dp

@Composable
fun InlineIconButton(icon: ImageVector, label: String, onClick: () -> Unit, tint: Color = LocalContentColor.current) {
    IconButton(onClick = onClick, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(Sizes.MinTouch)) {
        Icon(icon, label, tint = tint)
    }
}

val AppLabelGap = 10.dp

@Composable
fun AppLabel(label: String) {
    val wraps = ' ' in label && LocalDensity.current.fontScale >= LargeFont
    Text(
        label,
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = if (wraps) 2 else 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = CellCornerInset),
    )
}

private const val LargeFont = 1.3f

private val CellCornerInset = 4.dp

private const val DotRadius = 0.125f
const val NotchGap = 0.045f
const val AppBadgeSpan = 0.4f

private fun DrawScope.dotCenter() = Offset(size.width * (1 - DotRadius), size.height * DotRadius)

@Composable
fun SearchField(
    state: TextFieldState,
    modifier: Modifier,
    focusRequester: FocusRequester = remember { FocusRequester() },
    onSearch: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val (plate, onPlate) = plateColors()
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    val active = focused || state.text.isNotEmpty()
    val spec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val fill by animateColorAsState(if (active) colors.raised else plate, spec)
    val content by animateColorAsState(if (active) colors.onSurfaceVariant else onPlate, spec)
    val ring by animateDpAsState(if (active) SearchRing else 0.dp, MaterialTheme.motionScheme.fastEffectsSpec())
    val page = colors.pageBackground
    val searchIcon = rememberVectorPainter(Ic.search)
    val label = stringResource(R.string.search)
    BasicTextField(
        state = state,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.accent),
        interactionSource = interactions,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
        onKeyboardAction = { onSearch() },
        modifier = modifier.semantics { contentDescription = label }.focusRequester(focusRequester),
        decorator = { field ->
            Row(
                Modifier
                    .height(Sizes.Control)
                    .drawBehind {
                        val r = ring.toPx()
                        if (r > 0f) drawRoundRect(page, Offset(-r, -r), Size(size.width + 2 * r, size.height + 2 * r), CornerRadius(size.height / 2 + r))
                    }
                    .clip(CircleShape)
                    .drawBehind { drawRect(fill) }
                    .padding(start = 18.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(
                    Modifier.size(Sizes.Icon).drawBehind {
                        with(searchIcon) { draw(size, colorFilter = ColorFilter.tint(content)) }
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

private val SearchRing = 4.dp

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

@Composable
fun RowScope.ControlButton(label: String, colors: ButtonColors, icon: ImageVector? = null, border: BorderStroke? = null, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.weight(1f).heightIn(min = Sizes.Control),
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
