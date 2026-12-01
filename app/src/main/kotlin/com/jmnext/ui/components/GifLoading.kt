package com.jmnext.ui.components

import android.graphics.Movie
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jmnext.R

/**
 * 经典加载动效（官方 App 那个 GIF），2.3.3。
 *
 * 为什么不用 Coil 的 GIF 支持：项目里没有 `coil-gif` 依赖，为了一个 36dp 的加载图标
 * 再引一个解码器不划算。`android.graphics.Movie` 是系统自带的 GIF 解码器（确实已废弃，
 * 但它就干这一件事、行为稳定），按帧时间手动播放即可。
 *
 * 帧驱动用 [withFrameNanos] 而不是固定 delay：跟着 VSync 走，慢帧时不会越播越慢，
 * 也不会因为 delay 累积导致循环卡顿。
 */
@Composable
fun GifLoading(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
) {
    val context = LocalContext.current
    val movie = remember {
        runCatching { Movie.decodeStream(context.resources.openRawResource(R.drawable.loading_classic)) }
            .getOrNull()
    }
    if (movie == null) {
        // 解码失败就退回圆环，别让加载态消失
        LoadingBox()
        return
    }

    var elapsedMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(movie) {
        val duration = movie.duration().coerceAtLeast(1)
        val start = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                elapsedMs = ((now - start) / 1_000_000L) % duration
            }
        }
    }

    Canvas(modifier.size(size)) {
        val scale = this.size.minDimension / movie.width().coerceAtLeast(1)
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            val save = native.save()
            native.scale(scale, scale)
            movie.setTime(elapsedMs.toInt())
            movie.draw(native, 0f, 0f)
            native.restoreToCount(save)
        }
    }
}
