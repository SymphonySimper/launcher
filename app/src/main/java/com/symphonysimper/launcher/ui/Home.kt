package com.symphonysimper.launcher.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import com.symphonysimper.launcher.App
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.Tone
import com.symphonysimper.launcher.appInfo
import com.symphonysimper.launcher.calendarIntents
import com.symphonysimper.launcher.clockIntents
import com.symphonysimper.launcher.expandNotifications
import com.symphonysimper.launcher.openDockSettings
import com.symphonysimper.launcher.ui.theme.LocalTones
import com.symphonysimper.launcher.ui.theme.Sizes
import java.text.SimpleDateFormat
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun Home(
    dock: List<App>,
    drawer: DrawerState,
    onSystemSettings: () -> Unit,
    onLauncherSettings: () -> Unit,
    onStyleSettings: () -> Unit,
) {
    var menuAt by remember { mutableStateOf(Offset.Zero) }
    var menuOpen by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var canPullShade by remember { mutableStateOf(false) }
    var shadePulled by remember { mutableStateOf(false) }
    val windowInfo = LocalWindowInfo.current
    val haptics = LocalHapticFeedback.current
    val squish = rememberSquish()
    val settle = rememberHomeSettle()
    val place = remember { ClockPlace() }
    LaunchedEffect(shadePulled) {
        if (!shadePulled) return@LaunchedEffect
        // SystemUI opens the shade asynchronously, so swipes still land on home for a moment after the
        // call. The shade takes window focus once it's shown and hands it back when it closes.
        withTimeoutOrNull(ShadeOpenTimeout) { snapshotFlow { windowInfo.isWindowFocused }.first { !it } }
        snapshotFlow { windowInfo.isWindowFocused }.first { it }
        shadePulled = false
    }
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures(onLongPress = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuAt = it
                    menuOpen = true
                }) }
            .draggable(
                rememberDraggableState { dy ->
                    drawer.drag(dy)
                    if (drawer.progress > 0f) canPullShade = false
                    // Android only lets the system drag the shade with a finger. The next best thing is to
                    // open it as soon as the swipe is known to go down (past the touch slop).
                    if (canPullShade && dy > 0f) {
                        canPullShade = false
                        shadePulled = true
                        context.expandNotifications()
                    }
                },
                Orientation.Vertical,
                enabled = !shadePulled,
                onDragStarted = { canPullShade = drawer.progress <= 0f },
                onDragStopped = { drawer.release(it) },
            ),
    ) {
        ClockScrim(drawer)
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val p = drawer.progress
                translationY = -HomeLift.toPx() * p
                scaleX = (1f - HomeShrink * p) * settle.value
                scaleY = scaleX
                // The open drawer covers home, and a layer at zero alpha isn't drawn at all.
                alpha = if (p < 1f) 1f else 0f
            }.onPlaced {
                place.home = it
                place.report()
            },
        ) {
            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                Clock(Modifier.padding(start = ClockStart - ClockTapPadding, top = 36.dp), place)
                Spacer(Modifier.weight(1f))
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                ) {
                    dock.forEach { DockIcon(it, squish) }
                }
                Spacer(Modifier.height(18.dp + searchBarSpace()))
            }

            Box(Modifier.offset { IntOffset(menuAt.x.roundToInt(), menuAt.y.roundToInt()) }) {
                LauncherMenu(
                    menuOpen,
                    listOf(
                        MenuEntry(Ic.settings, stringResource(R.string.system_settings), onSystemSettings),
                        MenuEntry(Ic.tune, stringResource(R.string.settings_label), onLauncherSettings),
                        MenuEntry(Ic.palette, stringResource(R.string.wallpaper_style), onStyleSettings),
                    ),
                    arrow = false,
                    onDismiss = { menuOpen = false },
                )
            }
        }
    }
}

@Composable
private fun DockIcon(app: App, squish: Squish) {
    val context = LocalContext.current
    val source = rememberLaunchSource()
    val press = remember { MutableInteractionSource() }
    var menu by remember { mutableStateOf(false) }
    Box {
        AppIcon(
            app, Sizes.AppIcon, source.modifier.indication(press, squish),
            iconModifier = Modifier.semantics { contentDescription = app.label }.combinedClickable(
                press,
                indication = null,
                onLongClick = {
                    menu = true
                    press.tryEmit(MenuInteraction.Open)
                },
            ) { source.launch(app) },
            badge = true,
            themed = LauncherApp.instance.prefs.themedDock,
        )
        LauncherMenu(
            menu,
            listOf(
                MenuEntry(Ic.dock, stringResource(R.string.edit_dock)) { context.openDockSettings() },
                MenuEntry(Ic.info, stringResource(R.string.app_info)) { context.appInfo(app) },
            ),
            arrow = true,
            onDismiss = {
                menu = false
                press.tryEmit(MenuInteraction.Close)
            },
        )
    }
}

private val ShadeOpenTimeout = 1.seconds

private const val SettleFrom = 0.94f

// Android starts the launcher as the home gesture ends, while the app's window is still shrinking away.
@Composable
private fun rememberHomeSettle(): Animatable<Float, AnimationVector1D> {
    val settle = remember { Animatable(1f) }
    val spec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val scope = rememberCoroutineScope()
    LifecycleStartEffect(spec) {
        scope.launch {
            settle.snapTo(SettleFrom)
            settle.animateTo(1f, spec)
        }
        onStopOrDispose {}
    }
    return settle
}

private val HomeLift = 40.dp
private const val HomeShrink = 0.04f

private val ClockStart = 26.dp

private val DateIndent = 3.dp

private val ClockTapPadding = 8.dp

@Composable
private fun Clock(modifier: Modifier, place: ClockPlace) {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LifecycleStartEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                now = System.currentTimeMillis()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        now = System.currentTimeMillis()
        onStopOrDispose { context.unregisterReceiver(receiver) }
    }
    val locale = LocalLocale.current.platformLocale
    val is24 = DateFormat.is24HourFormat(context)
    val time = remember(locale, is24) { SimpleDateFormat(if (is24) "HH:mm" else "h:mm", locale) }
    val date = remember(locale) { SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM"), locale) }
    val color = toneColor(LauncherApp.instance.wallpaper.tones.clock)
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val timeInk = remember(time, density) {
        with(density) { widestTimeInk(time, locale, textPaint(TimeSize.toPx(), TimeSpacing.toPx())) }
    }
    val dateInk = remember(date, density) { with(density) { widestDateInk(date, locale, textPaint(DateSize.toPx())) } }
    LaunchedEffect(timeInk, dateInk, rtl) {
        place.time.ink = timeInk
        place.date.ink = dateInk
        place.rtl = rtl
        place.report()
    }
    val clockSource = rememberLaunchSource()
    val calendarSource = rememberLaunchSource()
    // Skia keeps the text's glyphs once per scale. In an offscreen layer they're drawn once while home scales.
    Column(modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        Text(
            time.format(now),
            color = color,
            style = MaterialTheme.typography.displayLarge,
            fontSize = TimeSize,
            lineHeight = 88.sp,
            letterSpacing = TimeSpacing,
            onTextLayout = {
                place.time.baseline = it.firstBaseline
                place.report()
            },
            modifier = Modifier
                .then(clockSource.modifier)
                .clip(ClockTapShape)
                .clickable { clockSource.open(context.clockIntents()) }
                .padding(horizontal = ClockTapPadding)
                .onPlaced {
                    place.time.coordinates = it
                    place.report()
                },
        )
        Text(
            date.format(now),
            color = color,
            style = TextStyle.Default,
            fontSize = DateSize,
            onTextLayout = {
                place.date.baseline = it.firstBaseline
                place.report()
            },
            modifier = Modifier
                .padding(start = DateIndent)
                .then(calendarSource.modifier)
                .clip(ClockTapShape)
                .clickable { calendarSource.open(context.calendarIntents(System.currentTimeMillis())) }
                // Compose widens the touch area of small targets to 48dp, so this only sizes the highlight.
                .padding(horizontal = ClockTapPadding, vertical = 4.dp)
                .onPlaced {
                    place.date.coordinates = it
                    place.report()
                },
        )
    }
}

private val ClockTapShape = RoundedCornerShape(16.dp)

private val TimeSize = 84.sp
private val TimeSpacing = (-3).sp
private val DateSize = 19.sp

@Composable
private fun toneColor(tone: Tone) = when (tone) {
    Tone.Dark -> LocalTones.current.neutral10
    Tone.Light -> LocalTones.current.neutral90
}

@Composable
private fun ClockScrim(drawer: DrawerState) {
    val tones = LauncherApp.instance.wallpaper.tones
    if (!tones.clockScrim) return
    val color = if (tones.clock == Tone.Dark) toneColor(Tone.Light) else MaterialTheme.colorScheme.scrim
    val fade = remember(color) {
        Brush.verticalGradient(*ScrimFade.map { (at, alpha) -> at to color.copy(alpha = alpha) }.toTypedArray())
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(ClockScrimHeight)
            .graphicsLayer { alpha = if (drawer.progress < 1f) 1f else 0f }
            .background(fade),
    )
}

private val ClockScrimHeight = 300.dp

private val ScrimFade = listOf(0f to 0.55f, 0.65f to 0.45f, 0.8f to 0.2f, 0.92f to 0.05f, 1f to 0f)
