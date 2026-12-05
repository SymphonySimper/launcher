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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import com.symphonysimper.launcher.WallpaperSlot
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.Screen
import com.symphonysimper.launcher.Theme
import com.symphonysimper.launcher.Tone
import com.symphonysimper.launcher.launch
import com.symphonysimper.launcher.openUrl
import com.symphonysimper.launcher.ui.AppIcon
import com.symphonysimper.launcher.ui.ClockStart
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.TimeSize
import com.symphonysimper.launcher.ui.TimeSpacing
import com.symphonysimper.launcher.ui.theme.LocalTones
import com.symphonysimper.launcher.ui.theme.Scaled
import com.symphonysimper.launcher.ui.theme.Sizes
import com.symphonysimper.launcher.ui.theme.seedScheme
import com.symphonysimper.launcher.ui.theme.tones
import com.symphonysimper.launcher.ui.theme.systemScheme
import java.util.Date
import kotlin.math.ceil

@Composable
internal fun Lawnicons(i: Int, n: Int) {
    val context = LocalContext.current
    val apps = LauncherApp.instance.apps
    val installed = apps.iconPack != null
    NavRow(i, n, { BadgeLead(Ic.lawnicons, Ic.check.takeIf { installed }, stringResource(R.string.installed)) }, stringResource(R.string.lawnicons), stringResource(R.string.lawnicons_about), Ic.openInNew) {
        apps.ofPackage(apps.iconPack)?.let { context.launch(it) } ?: context.openUrl(LAWNICONS_URL.toUri())
    }
}

@Composable
internal fun ThemePreview(theme: Theme, slot: WallpaperSlot, look: Look, modifier: Modifier, onEdit: () -> Unit) {
    val screen = windowSize()
    val screenWidth = screen.width
    val screenHeight = screen.height
    val framing = theme.framing(slot)
    var box by remember { mutableStateOf(IntSize.Zero) }
    val shape = RoundedCornerShape(PreviewCorner)
    val label = stringResource(if (theme.hasPicture) R.string.edit_framing else R.string.choose_picture)
    Box(modifier.padding(top = 8.dp)) {
        Box(
            Modifier
                .fillMaxWidth(PreviewWidth)
                .widthIn(max = PreviewMaxWidth)
                .aspectRatio(screenWidth / screenHeight)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .clickable(onClickLabel = label, onClick = onEdit)
                .onSizeChanged { box = it },
        ) {
            val photo = LauncherApp.instance.pictures.picture(theme, slot)
            val seed = theme.seed(slot.mode)
            val dark = slot.mode == Mode.Dark
            val scale = box.width / (screenWidth.value * LocalDensity.current.density)
            when {
                box == IntSize.Zero -> {}
                photo == null -> ModeTheme(seed, dark) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                        Scaled(scale) { MiniScreen(slot.screen, look, dark, screenWidth, screenHeight) }
                        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Ic.image, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(8.dp))
                            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                else -> {
                    val zoom = ceil(framing.zoom).toInt()
                    val image = rememberPicture(photo, IntSize(box.width * zoom, box.height * zoom))
                    val clock = rememberClockTone(photo, rememberUpdatedState(framing), seed, slot.screen)
                    if (image != null) {
                        Canvas(Modifier.fillMaxSize()) { drawFramed(image.bitmap, framing) }
                        ModeTheme(seed, dark) {
                            Scaled(scale) {
                                val lightText = clock?.let { it == Tone.Light } ?: image.darkUnderStatusBar
                                MiniScreen(slot.screen, look, lightText, screenWidth, screenHeight)
                            }
                        }
                    }
                }
            }
            if (theme.hasPicture && !theme.owns(slot)) {
                val same = if (theme.fallback(slot)?.screen == slot.screen) R.string.same_as_light else R.string.same_as_home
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
            if (theme.hasPicture) Ic.edit else Ic.add, label,
            size = Sizes.MinTouch,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.align(Alignment.BottomEnd).offset(BadgeOut, BadgeOut),
            onClick = onEdit,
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
        Screen.Home -> Text(time, color = ink, fontSize = TimeSize, letterSpacing = TimeSpacing, modifier = modifier.padding(start = ClockStart))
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
