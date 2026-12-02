package com.symphonysimper.launcher.settings

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.Pebbles
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.decodeSampled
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
            decodeSampled(file, size.width.coerceAtLeast(1), size.height.coerceAtLeast(1))?.let { decoded ->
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
internal fun WallpaperArt(shown: Preview, panOf: (Boolean) -> MutableFloatState, onChoose: () -> Unit, modifier: Modifier) {
    Crossfade(shown, modifier, label = "wallpaper") { state ->
        when (state) {
            is Preview.Pebbles -> Canvas(Modifier.fillMaxSize()) {
                drawIntoCanvas { Pebbles.draw(it.nativeCanvas, size.width, size.height, state.dark) }
            }
            is Preview.Photo -> if (state.image != null) {
                PannedImage(state.image.bitmap, panOf(state.dark))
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

@Composable
private fun PannedImage(image: ImageBitmap, pan: MutableFloatState) {
    fun move(by: Float) {
        pan.floatValue = (pan.floatValue + by).coerceIn(0f, 1f)
    }
    val left = stringResource(R.string.move_image_left)
    val right = stringResource(R.string.move_image_right)
    Canvas(
        Modifier
            .fillMaxSize()
            .pointerInput(image, pan) {
                detectHorizontalDragGestures { change, dx ->
                    val spare = image.coverSize(size.toSize()).width - size.width
                    if (spare > 0f) {
                        change.consume()
                        move(-dx / spare)
                    }
                }
            }
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(left) { move(PanStep); true },
                    CustomAccessibilityAction(right) { move(-PanStep); true },
                )
            },
    ) {
        val cover = image.coverSize(size)
        drawImage(
            image,
            dstOffset = IntOffset(
                ((size.width - cover.width) * pan.floatValue).roundToInt(),
                ((size.height - cover.height) / 2).roundToInt(),
            ),
            dstSize = IntSize(ceil(cover.width).toInt(), ceil(cover.height).toInt()),
        )
    }
}

private fun ImageBitmap.coverSize(box: Size): Size {
    val scale = max(box.width / width, box.height / height)
    return Size(width * scale, height * scale)
}
