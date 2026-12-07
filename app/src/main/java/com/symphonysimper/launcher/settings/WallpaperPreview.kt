package com.symphonysimper.launcher.settings

import android.graphics.ImageDecoder
import java.io.File
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import com.symphonysimper.launcher.CENTERED
import com.symphonysimper.launcher.Framing
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.MAX_ZOOM
import com.symphonysimper.launcher.MIN_ZOOM
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.Screen
import com.symphonysimper.launcher.WallpaperTones
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext

@Composable
internal fun rememberPicture(file: File, size: IntSize): ImageBitmap? {
    var image by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(file, size) {
        image = withContext(Dispatchers.IO) { decodeCovering(file, size.width.coerceAtLeast(1), size.height.coerceAtLeast(1)) }
    }
    return image
}

private fun decodeCovering(file: File, w: Int, h: Int): ImageBitmap? {
    if (!file.exists()) return null
    return runCatching {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
            val scale = max(w / info.size.width.toFloat(), h / info.size.height.toFloat())
            if (scale < 1f) decoder.setTargetSize(ceil(info.size.width * scale).toInt(), ceil(info.size.height * scale).toInt())
        }.asImageBitmap()
    }.getOrNull()
}

@Composable
internal fun rememberPreviewTones(photo: File, framing: State<Framing>, screen: Screen): WallpaperTones? {
    var tones by remember { mutableStateOf<WallpaperTones?>(null) }
    LaunchedEffect(photo, screen) {
        snapshotFlow { framing.value }.collectLatest {
            delay(MeasureSettle)
            tones = LauncherApp.instance.wallpaper.previewTones(photo, it, screen)
        }
    }
    return tones
}

private const val MeasureSettle = 150L

private const val PanStep = 0.1f
private const val ZoomStep = 1.25f

@Composable
internal fun FramedImage(image: ImageBitmap, framing: MutableState<Framing>) {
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
    ) { drawFramed(image, framing.value) }
}

internal fun DrawScope.drawFramed(image: ImageBitmap, framing: Framing) {
    val scaled = image.coverSize(size) * framing.zoom
    drawImage(
        image,
        dstOffset = IntOffset(
            ((size.width - scaled.width) * framing.x).roundToInt(),
            ((size.height - scaled.height) * framing.y).roundToInt(),
        ),
        dstSize = IntSize(ceil(scaled.width).toInt(), ceil(scaled.height).toInt()),
    )
}

private fun Framing.transformed(image: ImageBitmap, box: Size, centroid: Offset, pan: Offset, zoomBy: Float): Framing {
    val nextZoom = (zoom * zoomBy).coerceIn(MIN_ZOOM, MAX_ZOOM)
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
