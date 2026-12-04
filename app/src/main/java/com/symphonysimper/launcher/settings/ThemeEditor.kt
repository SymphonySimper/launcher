package com.symphonysimper.launcher.settings

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.symphonysimper.launcher.LAWNICONS_URL
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.Look
import com.symphonysimper.launcher.Mode
import com.symphonysimper.launcher.Place
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.Screen
import com.symphonysimper.launcher.Theme
import com.symphonysimper.launcher.Tone
import com.symphonysimper.launcher.launch
import com.symphonysimper.launcher.openUrl
import com.symphonysimper.launcher.ui.AppIcon
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.theme.LocalTones
import com.symphonysimper.launcher.ui.theme.Scaled
import com.symphonysimper.launcher.ui.theme.Sizes
import com.symphonysimper.launcher.ui.theme.seedScheme
import com.symphonysimper.launcher.ui.theme.tones
import com.symphonysimper.launcher.ui.theme.systemScheme
import java.util.Date
import kotlin.math.ceil

@Composable
internal fun ThemeEditor(session: ThemeSession, onBack: () -> Unit, openFraming: () -> Unit) {
    val theme = session.draft ?: return
    val mode = session.mode
    val look = theme.look(mode)
    val setLook = { next: Look -> session.draft = theme.withLook(mode, next) }
    var picking by rememberSaveable { mutableStateOf(false) }
    PageScaffold(
        theme.name,
        onBack,
        actions = {
            ConnectedToggles(
                Mode.entries, mode,
                Modifier.width(Sizes.MinTouch * 2 + 8.dp).padding(end = 8.dp),
                height = Sizes.MinTouch,
                onSelect = { session.mode = it },
            ) { Icon(if (it == Mode.Light) Ic.sun else Ic.moon, stringResource(if (it == Mode.Light) R.string.light else R.string.dark)) }
        },
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            EditorPreview(theme, session.place, look, Modifier.align(Alignment.CenterHorizontally), openFraming)
            ConnectedToggles(
                Screen.entries, session.screen,
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 16.dp),
                onSelect = { session.screen = it },
            ) { Text(stringResource(if (it == Screen.Home) R.string.target_home else R.string.target_lock)) }
            Group {
                val themed = look.themedDock || look.themedDrawer
                val rows = if (themed) 4 else 3
                SegmentedListItem(
                    onClick = { picking = true },
                    shapes = ListItemDefaults.segmentedShapes(0, rows),
                    colors = itemColors,
                    leadingContent = { SwatchLead(theme.seed(mode), Sizes.RowLead) },
                    trailingContent = { Icon(Ic.chevron, null) },
                ) { Title(stringResource(R.string.color)) }
                SwitchRow(1, rows, Ic.dock, stringResource(R.string.themed_dock), look.themedDock, { setLook(look.copy(themedDock = it)) })
                SwitchRow(2, rows, Ic.apps, stringResource(R.string.themed_drawer), look.themedDrawer, { setLook(look.copy(themedDrawer = it)) })
                if (themed) Lawnicons(3, rows)
            }
        }
    }
    if (picking) {
        val colors = theme.colors[mode].orEmpty()
        ColorSheet(colors, look.seed, onChoose = { setLook(look.copy(seed = it.takeUnless { seed -> seed == colors.firstOrNull() })) }) { picking = false }
    }
}

@Composable
private fun Lawnicons(i: Int, n: Int) {
    val context = LocalContext.current
    val apps = LauncherApp.instance.apps
    val installed = stringResource(R.string.installed).takeIf { apps.iconPack != null }
    NavRow(i, n, { BadgeLead(Ic.lawnicons, installed) }, stringResource(R.string.lawnicons), stringResource(R.string.lawnicons_about), Ic.openInNew) {
        apps.ofPackage(apps.iconPack)?.let { context.launch(it) } ?: context.openUrl(LAWNICONS_URL.toUri())
    }
}

@Composable
private fun EditorPreview(theme: Theme, place: Place, look: Look, modifier: Modifier, openFraming: () -> Unit) {
    val screen = windowSize()
    val screenWidth = screen.width
    val screenHeight = screen.height
    val framing = theme.framing(place)
    var box by remember { mutableStateOf(IntSize.Zero) }
    val shape = RoundedCornerShape(PreviewCorner)
    val label = stringResource(R.string.edit_framing)
    Box(modifier.padding(top = 8.dp)) {
        Box(
            Modifier
                .fillMaxWidth(PreviewWidth)
                .widthIn(max = PreviewMaxWidth)
                .aspectRatio(screenWidth / screenHeight)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .clickable(onClickLabel = label, onClick = openFraming)
                .onSizeChanged { box = it },
        ) {
            if (box != IntSize.Zero) {
                val zoom = ceil(framing.zoom).toInt()
                val photo = LauncherApp.instance.themes.picture(theme, place)
                val seed = theme.seed(place.mode)
                val image = rememberPicture(photo, IntSize(box.width * zoom, box.height * zoom))
                val clock = rememberClockTone(photo, rememberUpdatedState(framing), seed, place.screen)
                if (image != null) {
                    Canvas(Modifier.fillMaxSize()) { drawFramed(image.bitmap, framing) }
                    ModeTheme(seed, place.mode == Mode.Dark) {
                        Scaled(box.width / (screenWidth.value * LocalDensity.current.density)) {
                            val lightText = clock?.let { it == Tone.Light } ?: image.darkUnderStatusBar
                            MiniScreen(place.screen, look, lightText, screenWidth, screenHeight)
                        }
                    }
                }
            }
            if (!theme.owns(place)) {
                val same = if (theme.fallback(place)?.screen == place.screen) R.string.same_as_light else R.string.same_as_home
                Text(
                    stringResource(same),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 8.dp, bottom = 12.dp)
                        .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
        RoundButton(
            Ic.edit, label,
            size = Sizes.MinTouch,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.align(Alignment.BottomEnd).offset(BadgeOut, BadgeOut),
            onClick = openFraming,
        )
    }
}

@Composable
internal fun MiniScreen(screen: Screen, look: Look, lightText: Boolean, width: Dp, height: Dp) {
    Box(Modifier.requiredSize(width, height)) {
        when (screen) {
            Screen.Home -> {
                MiniClock(screen, lightText, Modifier.padding(top = 72.dp))
                val prefs = LauncherApp.instance.prefs
                val repo = LauncherApp.instance.apps
                val apps = remember(repo.all, prefs.dock) { prefs.dock.mapNotNull(repo::find).take(MiniDock) }
                Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 48.dp)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.SpaceAround) {
                        apps.forEach { AppIcon(it, Sizes.AppIcon, themed = look.themedDock) }
                    }
                    Spacer(Modifier.height(18.dp))
                    Box(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(Sizes.Control)
                            .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                    )
                }
            }
            Screen.Lock -> MiniClock(screen, lightText, Modifier.padding(top = 120.dp))
        }
    }
}

@Composable
internal fun MiniClock(screen: Screen, lightText: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    val tones = LocalTones.current
    val ink = if (lightText) tones.neutral90 else tones.neutral10
    val time = remember { DateFormat.getTimeFormat(context).format(Date()).substringBefore(' ') }
    when (screen) {
        Screen.Home -> Text(time, color = ink, fontSize = 84.sp, letterSpacing = (-3).sp, modifier = modifier.padding(start = 26.dp))
        Screen.Lock -> Text(time, color = ink, fontSize = 96.sp, textAlign = TextAlign.Center, modifier = modifier.fillMaxWidth())
    }
}

@Composable
internal fun ModeTheme(seed: Int?, dark: Boolean, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val scheme = if (seed == null) systemScheme(context, dark) else remember(seed, dark) { seedScheme(seed, dark) }
    val tones = remember(context, seed) { tones(context, seed) }
    CompositionLocalProvider(LocalTones provides tones) { MaterialTheme(colorScheme = scheme, content = content) }
}

private const val PreviewWidth = 0.5f
private const val MiniDock = 4
private val PreviewMaxWidth = 240.dp
private val PreviewCorner = 24.dp
private val BadgeOut = 12.dp
