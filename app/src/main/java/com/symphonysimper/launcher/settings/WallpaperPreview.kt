package com.symphonysimper.launcher.settings

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.symphonysimper.launcher.CENTERED
import com.symphonysimper.launcher.Framing
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.MIN_ZOOM
import com.symphonysimper.launcher.Pebbles
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.decodeCovering
import com.symphonysimper.launcher.ui.Ic
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal sealed interface Preview {
    data class Pebbles(val dark: Boolean) : Preview
    data class Photo(val dark: Boolean, val image: PreviewImage?) : Preview
}

internal class PreviewImage(val bitmap: ImageBitmap, val darkUnderStatusBar: Boolean)

@Composable
internal fun rememberWallpaperImage(dark: Boolean, version: Int, picks: Int, size: IntSize): PreviewImage? {
    val image by produceState<PreviewImage?>(null, version, picks, dark, size) {
        value = withContext(Dispatchers.IO) {
            val file = LauncherApp.instance.wallpaper.draftOrPhoto(dark)
            decodeCovering(file, size.width.coerceAtLeast(1), size.height.coerceAtLeast(1))?.let { decoded ->
                val darkUnderStatusBar = decoded.isDarkUnderStatusBar()
                val onGpu = decoded.copy(Bitmap.Config.HARDWARE, false)
                decoded.recycle()
                PreviewImage(onGpu.asImageBitmap(), darkUnderStatusBar)
            }
        }
    }
    return image
}

private fun Bitmap.isDarkUnderStatusBar(): Boolean {
    var sum = 0f
    var n = 0
    for (x in 0 until 8) for (y in 0 until 3) {
        val c = getPixel(width * (2 * x + 1) / 16, height * (2 * y + 1) / 60)
        sum += Color(c).luminance()
        n++
    }
    return sum / n < 0.5f
}

@Composable
internal fun WallpaperArt(shown: Preview, framingOf: (Boolean) -> MutableState<Framing>, onChoose: () -> Unit, modifier: Modifier) {
    Crossfade(shown, modifier, label = "wallpaper") { state ->
        when (state) {
            is Preview.Pebbles -> Canvas(Modifier.fillMaxSize()) {
                drawIntoCanvas { Pebbles.draw(it.nativeCanvas, size.width, size.height, state.dark) }
            }
            is Preview.Photo -> if (state.image != null) {
                FramedImage(state.image.bitmap, framingOf(state.dark))
            } else {
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .clickable(onClick = onChoose),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Ic.add, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(if (state.dark) R.string.choose_dark_image else R.string.choose_image),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private const val PanStep = 0.1f
private const val ZoomStep = 1.25f
private const val MaxZoom = 4f

@Composable
private fun FramedImage(image: ImageBitmap, framing: MutableState<Framing>) {
    fun moveBy(x: Float = 0f, y: Float = 0f): Boolean {
        val now = framing.value
        framing.value = now.copy(x = (now.x + x).coerceIn(0f, 1f), y = (now.y + y).coerceIn(0f, 1f))
        return true
    }
    var box by remember { mutableStateOf(Size.Zero) }
    fun zoomBy(factor: Float): Boolean {
        framing.value = framing.value.transformed(image, box, box.center, Offset.Zero, factor)
        return true
    }
    val actions = listOf(
        CustomAccessibilityAction(stringResource(R.string.move_image_left)) { moveBy(x = PanStep) },
        CustomAccessibilityAction(stringResource(R.string.move_image_right)) { moveBy(x = -PanStep) },
        CustomAccessibilityAction(stringResource(R.string.move_image_up)) { moveBy(y = PanStep) },
        CustomAccessibilityAction(stringResource(R.string.move_image_down)) { moveBy(y = -PanStep) },
        CustomAccessibilityAction(stringResource(R.string.zoom_in)) { zoomBy(ZoomStep) },
        CustomAccessibilityAction(stringResource(R.string.zoom_out)) { zoomBy(1 / ZoomStep) },
    )
    Canvas(
        Modifier
            .fillMaxSize()
            .onSizeChanged { box = it.toSize() }
            .pointerInput(image, framing) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    framing.value = framing.value.transformed(image, size.toSize(), centroid, pan, zoom)
                }
            }
            .semantics { customActions = actions },
    ) {
        val shown = framing.value
        val scaled = image.coverSize(size) * shown.zoom
        drawImage(
            image,
            dstOffset = IntOffset(
                ((size.width - scaled.width) * shown.x).roundToInt(),
                ((size.height - scaled.height) * shown.y).roundToInt(),
            ),
            dstSize = IntSize(ceil(scaled.width).toInt(), ceil(scaled.height).toInt()),
        )
    }
}

private fun Framing.transformed(image: ImageBitmap, box: Size, centroid: Offset, pan: Offset, zoomBy: Float): Framing {
    val nextZoom = (zoom * zoomBy).coerceIn(MIN_ZOOM, MaxZoom)
    val cover = image.coverSize(box)
    val before = cover * zoom
    val after = cover * nextZoom
    fun along(at: Float, box: Float, before: Float, after: Float, centroid: Float, pan: Float): Float {
        val spare = after - box
        if (spare < 1f) return CENTERED
        val start = centroid + pan - (centroid - (box - before) * at) * (after / before)
        return (-start / spare).coerceIn(0f, 1f)
    }
    return Framing(
        along(x, box.width, before.width, after.width, centroid.x, pan.x),
        along(y, box.height, before.height, after.height, centroid.y, pan.y),
        nextZoom,
    )
}

private fun ImageBitmap.coverSize(box: Size): Size {
    val scale = max(box.width / width, box.height / height)
    return Size(width * scale, height * scale)
}
