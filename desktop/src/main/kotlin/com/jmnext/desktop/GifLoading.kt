package com.jmnext.desktop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import javax.imageio.ImageIO
import javax.imageio.ImageReader
import javax.imageio.metadata.IIOMetadataNode
import javax.imageio.stream.ImageInputStream

/**
 * 经典加载动效（GIF，2.3.3）。
 *
 * 桌面端没有 `android.graphics.Movie`，所以自己用 ImageIO 解帧：GIF 的帧延时在
 * metadata 的 GraphicControlExtension.delayTime 里（单位 1/100 秒），解完一次性放进
 * ImageBitmap 列表，播放时按累计时间选帧。
 *
 * 解码失败（缺文件/格式怪）就返回 null，调用方退回圆环 —— 加载态不能因为一个动效消失。
 */
private data class GifFrame(val image: ImageBitmap, val delayMs: Int)

private val framesCache = mutableMapOf<String, List<GifFrame>?>()

private fun loadGif(resource: String): List<GifFrame>? = framesCache.getOrPut(resource) {
    runCatching {
        // 用匿名类的 classloader 取资源：源码里没有"资源宿主"对象，这个写法最省事
        val bytes = object {}.javaClass.getResourceAsStream("/$resource")?.use { it.readBytes() }
            ?: return@runCatching null
        val stream = javax.imageio.ImageIO.createImageInputStream(bytes.inputStream())
        val reader: ImageReader = ImageIO.getImageReadersByFormatName("gif").next()
        reader.setInput(stream)
        val count = reader.getNumImages(true)
        val out = ArrayList<GifFrame>(count)
        for (i in 0 until count) {
            val img = reader.read(i).toComposeImageBitmap()
            val meta = reader.getImageMetadata(i)
            val root = meta.getAsTree("javax_imageio_gif_image_1.0") as IIOMetadataNode
            val gce = root.getElementsByTagName("GraphicControlExtension").item(0) as? IIOMetadataNode
            val delay = gce?.getAttribute("delayTime")?.toIntOrNull() ?: 10
            out += GifFrame(img, (delay * 10).coerceAtLeast(20))
        }
        reader.dispose()
        stream.close()
        out.ifEmpty { null }
    }.getOrNull()
}

@Composable
fun GifLoading(
    modifier: Modifier = Modifier,
    size: Dp = 16.dp,
) {
    val frames = remember { loadGif("loading_classic.gif") }
    if (frames == null) {
        // 解不出来就什么都不画（调用处还有文案），别把布局撑歪
        return
    }
    var index by remember { mutableIntStateOf(0) }
    LaunchedEffect(frames) {
        var start = withFrameNanos { it }
        var acc = 0
        while (true) {
            withFrameNanos { now ->
                acc = ((now - start) / 1_000_000L).toInt()
                var i = 0
                var t = 0
                while (i < frames.size - 1 && t + frames[i].delayMs <= acc) {
                    t += frames[i].delayMs
                    i++
                }
                if (acc >= frames.sumOf { it.delayMs }) {
                    // 一轮结束，重置基准，避免 int 越界与越来越大的比较
                    start = now
                    acc = 0
                    index = 0
                } else {
                    index = i
                }
            }
        }
    }
    Canvas(modifier.size(size)) {
        val frame = frames[index.coerceIn(0, frames.size - 1)]
        drawImage(
            image = frame.image,
            srcOffset = androidx.compose.ui.unit.IntOffset.Zero,
            srcSize = androidx.compose.ui.unit.IntSize(frame.image.width, frame.image.height),
            dstOffset = androidx.compose.ui.unit.IntOffset.Zero,
            dstSize = androidx.compose.ui.unit.IntSize(
                this.size.width.toInt().coerceAtLeast(1),
                this.size.height.toInt().coerceAtLeast(1),
            ),
        )
    }
}
