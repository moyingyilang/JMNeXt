package com.jmnext.data.download

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.jmnext.data.remote.userFacingErrorText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import java.io.FileInputStream

/**
 * 内置下载器（2.4.0）。
 *
 * 与系统 `DownloadManager` 的分工：
 *  · 系统下载器：交给系统排队/通知/断点续传，省事，但过程与应用无关，应用里看不到进度；
 *  · 内置下载器：应用内队列与进度，下载页能看、能取消重试。
 *
 * 这一版刻意小：**队列 + 进度 + 取消/重试 + 保存**，另加两项对"这个站点的包"专门的处理：
 *  · 服务端给的整部包**没有后缀**，靠文件头判断是不是 zip，是就补成 `.zip`；
 *  · `convertToStandardZip()`：把包里的 WebP 图片转成 PNG 并重新打包（见函数说明的取舍）。
 */
class BuiltInDownloader(
    private val context: Context,
    private val client: OkHttpClient,
    private val scope: CoroutineScope,
) {
    enum class State { Queued, Running, Done, Failed, Canceled, Converting }

    data class Task(
        val id: String,
        val aid: String,
        val title: String,
        val url: String,
        val state: State = State.Queued,
        val progress: Float = 0f,
        val bytes: Long = 0L,
        val total: Long = 0L,
        val error: String? = null,
        val path: String? = null,
        /** 转换后的标准 zip（WebP → PNG）。 */
        val convertedPath: String? = null,
        val createdAt: Long = System.currentTimeMillis(),
    )

    private val _tasks = MutableStateFlow<List<Task>>(emptyList())
    val tasks: StateFlow<List<Task>> = _tasks

    private val jobs = mutableMapOf<String, Job>()
    private val converterJobs = mutableMapOf<String, Job>()
    private val maxConcurrent = 2

    /** 下载目录：应用外部目录，卸载会一并删除；查看用「在文件夹中打开」。 */
    fun dir(): File = File(context.getExternalFilesDir(null), "download").apply { mkdirs() }

    fun enqueue(aid: String, title: String, url: String) {
        val task = Task(
            id = "dl-${System.currentTimeMillis()}-${aid.hashCode()}",
            aid = aid,
            title = title,
            url = url,
        )
        _tasks.update { it + task }
        pump()
    }

    fun cancel(id: String) {
        jobs.remove(id)?.cancel()
        _tasks.update { list ->
            list.map { if (it.id == id && it.state in setOf(State.Queued, State.Running)) it.copy(state = State.Canceled) else it }
        }
        pump()
    }

    fun retry(id: String) {
        _tasks.update { list ->
            list.map { if (it.id == id) it.copy(state = State.Queued, progress = 0f, error = null) else it }
        }
        pump()
    }

    fun clearFinished() {
        _tasks.update { list -> list.filter { it.state in setOf(State.Queued, State.Running, State.Converting) } }
    }

    /**
     * 转成"标准 zip"。
     *
     * 这个站点的整部包有三个很烦的现状：
     *  1. 文件名没有后缀（内容是 zip，靠文件头能认出来）；
     *  2. 里面是 WebP，部分看图软件不认；
     *  3. 可能混有**动图 WebP**。
     *
     * 做法：
     *  · 静态 WebP → 解码后按 PNG 重新压缩（PNG 无损；WebP 有损的情况下**只能保证视觉一致，
     *    不是逐字节无损** —— 真正无损要到源站拿原始图，客户端做不到）；
     *  · 动图 WebP（BitmapFactory 解不出多帧）→ **原样保留**为 .webp；
     *    不转成 GIF/APNG：Android 没有内置编码器，硬转必然掉帧或掉色。
     *  · 其它条目原样拷贝。输出 `<原名>-standard.zip`。
     */
    fun convertToStandardZip(id: String) {
        val task = _tasks.value.firstOrNull { it.id == id } ?: return
        val src = task.path?.let(::File)?.takeIf { it.isFile } ?: return
        if (converterJobs[id]?.isActive == true) return
        _tasks.update { list -> list.map { if (it.id == id) it.copy(state = State.Converting, error = null) else it } }
        converterJobs[id] = scope.launch(Dispatchers.IO) {
            runCatching {
                val out = File(dir(), src.nameWithoutExtension + "-standard.zip")
                var converted = 0
                var keptAnimated = 0
                ZipInputStream(src.inputStream().buffered()).use { zin ->
                    ZipOutputStream(FileOutputStream(out).buffered()).use { zout ->
                        var entry: ZipEntry? = zin.nextEntry
                        while (entry != null) {
                            if (!entry.isDirectory) {
                                val name = entry.name
                                val bytes = zin.readBytes()
                                if (name.endsWith(".webp", ignoreCase = true)) {
                                    val bmp = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
                                    if (bmp != null) {
                                        val png = ByteArrayOutputStream()
                                        bmp.compress(Bitmap.CompressFormat.PNG, 100, png)
                                        val newName = name.substringBeforeLast('.') + ".png"
                                        zout.putNextEntry(ZipEntry(newName))
                                        zout.write(png.toByteArray())
                                        zout.closeEntry()
                                        converted++
                                    } else {
                                        // 静态解码失败 → 多半是动图 WebP：用 awebp 解帧 + gifencoder 编成 GIF
                                        val gif = runCatching { animatedWebpToGif(bytes) }.getOrNull()
                                        if (gif != null) {
                                            // **两者都出一份**：GIF 给兼容性，原 WebP 给无损。
                                            // GIF 只有 256 色，动图必然掉色；保留原文件用户还能反悔。
                                            val base = name.substringBeforeLast('.')
                                            zout.putNextEntry(ZipEntry("$base.gif"))
                                            zout.write(gif)
                                            zout.closeEntry()
                                            zout.putNextEntry(ZipEntry(name))
                                            zout.write(bytes)
                                            zout.closeEntry()
                                            converted++
                                            keptAnimated++
                                        } else {
                                            // 真解不开：原样保留，并且**如实记下来**
                                            zout.putNextEntry(ZipEntry(name))
                                            zout.write(bytes)
                                            zout.closeEntry()
                                            keptAnimated++
                                        }
                                    }
                                } else {
                                    zout.putNextEntry(ZipEntry(name))
                                    zout.write(bytes)
                                    zout.closeEntry()
                                }
                            }
                            zin.closeEntry()
                            entry = zin.nextEntry
                        }
                    }
                }
                _tasks.update { list ->
                    list.map {
                        if (it.id == id) it.copy(state = State.Done, convertedPath = out.absolutePath) else it
                    }
                }
                converted to keptAnimated
            }.onFailure { e ->
                _tasks.update { list ->
                    list.map {
                        if (it.id == id) it.copy(state = State.Done, error = "转换失败，文件可能已损坏") else it
                    }
                }
            }
            converterJobs.remove(id)
        }
    }

    private fun pump() {
        val running = _tasks.value.count { it.state == State.Running }
        var free = maxConcurrent - running
        if (free <= 0) return
        _tasks.value.filter { it.state == State.Queued }.forEach { task ->
            if (free <= 0) return@forEach
            free--
            start(task)
        }
    }

    private fun start(task: Task) {
        jobs[task.id] = scope.launch(Dispatchers.IO) {
            _tasks.update { list -> list.map { if (it.id == task.id) it.copy(state = State.Running, progress = 0f) else it } }
            val safeName = task.title.ifBlank { "jmnext-${task.aid}" }
                .replace(Regex("""[/\\:*?"<>|]"""), "_")
                .take(80)
            // 先写到 .part，完成后再按文件头改名（服务端的包没有后缀）
            val part = File(dir(), "$safeName.part")
            runCatching {
                client.newCall(Request.Builder().url(task.url).get().build()).execute().use { resp ->
                    if (!resp.isSuccessful) error("下载失败：HTTP ${resp.code}")
                    val body = resp.body ?: error("空响应")
                    val total = body.contentLength()
                    body.byteStream().use { input ->
                        FileOutputStream(part).use { out ->
                            val buf = ByteArray(64 * 1024)
                            var read: Int
                            var sum = 0L
                            while (input.read(buf).also { read = it } > 0) {
                                out.write(buf, 0, read)
                                sum += read
                                _tasks.update { list ->
                                    list.map {
                                        if (it.id == task.id) {
                                            it.copy(
                                                bytes = sum,
                                                total = if (total > 0) total else it.total,
                                                progress = if (total > 0) (sum.toFloat() / total) else it.progress,
                                            )
                                        } else it
                                    }
                                }
                            }
                        }
                    }
                }
                // 文件头判定：PK\x03\x04 = zip。服务端的整部包正是这种，只是没后缀
                val magic = ByteArray(4)
                part.inputStream().use { it.read(magic) }
                val isZip = magic[0] == 'P'.code.toByte() && magic[1] == 'K'.code.toByte()
                val target = File(dir(), if (isZip) "$safeName.zip" else "$safeName.bin")
                part.renameTo(target)
                _tasks.update { list ->
                    list.map {
                        if (it.id == task.id) it.copy(state = State.Done, progress = 1f, path = target.absolutePath) else it
                    }
                }
            }.onFailure { e ->
                runCatching { part.delete() }
                _tasks.update { list ->
                    list.map {
                        if (it.id == task.id) it.copy(
                            state = State.Failed,
                            error = userFacingErrorText(e) ?: "下载失败",
                        ) else it
                    }
                }
            }
            jobs.remove(task.id)
            pump()
        }
    }
}

/**
 * 动图 WebP → GIF（2.4.0）。
 *
 * 解码用 APNG4Android 的 `awebp`（同步解帧），编码用 square 的 `gifencoder`（纯 Java，不依赖 AWT）。
 * 动图只能转 GIF：GIF 的 256 色是有损的，这一步**必然掉色**；要真正无损只能保持 WebP 不动。
 * 因此转换包里动图会变成 `.gif`，并在应用内提示"动图有损"。
 */
private fun animatedWebpToGif(bytes: ByteArray): ByteArray? {
    val tmp = java.io.File.createTempFile("jmnext-webp", ".webp")
    return try {
        tmp.writeBytes(bytes)
        val frames = mutableListOf<Pair<android.graphics.Bitmap, Int>>()
        val decoder = ExposedWebPDecoder(
            com.github.penfeizhou.animation.loader.FileLoader(tmp.absolutePath),
        )
        frames += decoder.extractFrames()
        if (frames.isEmpty()) return null
        val w = frames.first().first.width
        val h = frames.first().first.height

        val out = java.io.ByteArrayOutputStream()
        val gif = com.squareup.gifencoder.GifEncoder(out, w, h, 0)
        for ((bitmap, durationMs) in frames) {
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            val options = com.squareup.gifencoder.ImageOptions()
                .setDelay(durationMs.toLong().coerceAtLeast(50L), java.util.concurrent.TimeUnit.MILLISECONDS)
            gif.addImage(pixels, bitmap.width, options)
        }
        gif.finishEncoding()
        frames.forEach { runCatching { it.first.recycle() } }
        out.toByteArray()
    } catch (t: Throwable) {
        null
    } finally {
        runCatching { tmp.delete() }
    }
}

/** 暴露 `frames` 与 writer 的子类：awebp 没有公开"同步取帧"的 API。 */
private class ExposedWebPDecoder(loader: com.github.penfeizhou.animation.loader.Loader) :
    com.github.penfeizhou.animation.webp.decode.WebPDecoder(
        loader,
        object : com.github.penfeizhou.animation.decode.FrameSeqDecoder.RenderListener {
            override fun onStart() {}
            override fun onRender(pixels: java.nio.ByteBuffer) {}
            override fun onEnd() {}
        },
    ) {
    /** 同步取帧：awebp 只提供异步播放，这里直接用它的 frames 逐帧合成。 */
    fun extractFrames(): List<Pair<android.graphics.Bitmap, Int>> {
        val rect = bounds ?: return emptyList()
        val w = rect.width()
        val h = rect.height()
        if (w <= 0 || h <= 0) return emptyList()
        val writer = getWriter()
        var composed = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(composed)
        val paint = android.graphics.Paint()
        val out = ArrayList<Pair<android.graphics.Bitmap, Int>>()
        frames?.forEachIndexed { index, frame ->
            val next = frame.draw(canvas, paint, index, composed, writer)
            if (next != null) composed = next
            out += composed.copy(android.graphics.Bitmap.Config.ARGB_8888, false) to frame.frameDuration
        }
        return out
    }
}
