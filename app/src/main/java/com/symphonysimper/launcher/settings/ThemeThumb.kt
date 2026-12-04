package com.symphonysimper.launcher.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.Theme
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.SplitGap
import kotlin.math.roundToInt

@Composable
internal fun ThemeThumb(theme: Theme, size: Dp, background: Color, active: String?, cache: android.util.LruCache<String, ImageBitmap>?) {
    val px = with(LocalDensity.current) { size.roundToPx() }
    val tiles = theme.tiles.size
    val key = "${theme.id}:${theme.tiles.joinToString { "${it.key}${theme.pictures[it]}${theme.framing(it)}" }}:$px"
    val image by produceState(cache?.get(key), key) {
        if (value != null) return@produceState
        value = LauncherApp.instance.themes.thumbnail(theme, px)?.also { cache?.put(key, it) }
    }
    val placeholder = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(Modifier.size(size)) {
        Canvas(Modifier.size(size).clip(RoundedCornerShape(size * ThumbCorner)).background(placeholder)) {
            image?.let { drawImage(it, dstSize = IntSize(this.size.width.roundToInt(), this.size.height.roundToInt())) }
            val gap = SplitGap.toPx()
            val w = this.size.width
            val h = this.size.height
            if (tiles >= 2) drawLine(background, Offset(w / 2, 0f), Offset(w / 2, h), gap)
            if (tiles == 3) drawLine(background, Offset(w / 2, h / 2), Offset(w, h / 2), gap)
            if (tiles >= 4) drawLine(background, Offset(0f, h / 2), Offset(w, h / 2), gap)
        }
        if (active != null) {
            Box(
                Modifier.align(Alignment.BottomEnd).offset(4.dp, 4.dp).size(20.dp).clip(CircleShape)
                    .background(background).padding(2.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) { Icon(Ic.check, active, Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onPrimary) }
        }
    }
}

private const val ThumbCorner = 0.25f
