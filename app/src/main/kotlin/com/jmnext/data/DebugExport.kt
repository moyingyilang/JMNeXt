package com.jmnext.data

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.jmnext.BuildConfig
import com.jmnext.data.remote.JmPaths
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 调试用：把服务端原始响应导出到「下载」目录（2.3.3.x）。
 *
 * 只对 debug / tracer 构建开放 —— 里面是账号数据（历史、收藏），正式版绝不能出现这个入口。
 *
 * 用途：`history` / `favorite` 的实际字段目前只能从保守 DTO 反推，无法确定服务端是否给了
 * 时间、顺序、总量。先抓一份真实响应，再定「无时间戳时怎么排序/合并」的规则。
 */
object DebugExport {

    /** 带重试的请求：服务端在连续导出时会偶发 500（实测），重试三次再放弃。 */
    private suspend fun fetch(repo: JmRepository, path: String, params: Map<String, String>): String {
        var last: Throwable? = null
        repeat(3) { attempt ->
            runCatching { repo.rawResponse(path, params) }
                .onSuccess { return it }
                .onFailure {
                    last = it
                    runCatching { kotlinx.coroutines.delay(1500L * (attempt + 1)) }
                }
        }
        throw last ?: IllegalStateException("未知错误")
    }

    /** 是否允许导出：debug 或 tracer 变体。 */
    fun available(): Boolean =
        BuildConfig.DEBUG || BuildConfig.APPLICATION_ID.endsWith(".tracer")

    /** 导出历史与收藏的前几页原始响应，返回写出的文件名列表。 */
    suspend fun dumpServerRaw(context: Context, repo: JmRepository): List<String> =
        withContext(Dispatchers.IO) {
            val stamp = System.currentTimeMillis()
            val out = mutableListOf<String>()

            fun put(name: String, text: String) {
                runCatching { writeDownload(context, name, text) }
                    .onSuccess { out += "$name（${text.length} 字符）" }
                    .onFailure { out += "$name 失败：${it.message}" }
            }

            // 历史：前 10 页。失败时把异常写进文件而不是静默 break —— 上一版就是这么丢掉了历史。
            for (page in 1..10) {
                val res = runCatching {
                    fetch(repo, JmPaths.WATCH_LIST, mapOf("page" to page.toString()))
                }
                val body = res.getOrNull()
                if (body == null) {
                    put(
                        "jmnext-trace-$stamp-history-p$page.error.txt",
                        "第 $page 页失败：" + (res.exceptionOrNull()?.toString() ?: "返回为 null"),
                    )
                    break
                }
                put("jmnext-trace-$stamp-history-p$page.json", body)
                // 空列表就没必要继续翻
                if (body.length < 24 || body.contains("\"list\":[]")) break
            }

            // 收藏：前 3 页（带 folder_list 的那一页最关键）
            var firstFavoriteBody: String? = null
            for (page in 1..3) {
                val res = runCatching {
                    repo.rawResponse(
                        JmPaths.FAVORITE,
                        mapOf("page" to page.toString(), "o" to "mr"),
                    )
                }
                val body = res.getOrNull()
                if (body == null) {
                    put(
                        "jmnext-trace-$stamp-favorite-p$page.error.txt",
                        "第 $page 页失败：" + (res.exceptionOrNull()?.toString() ?: "返回为 null"),
                    )
                    break
                }
                if (page == 1) firstFavoriteBody = body
                put("jmnext-trace-$stamp-favorite-p$page.json", body)
            }

            // 取前三个收藏作品的下载响应：验证 download_url 是否支持 Range（决定要不要多连接）
            firstFavoriteBody?.let { body ->
                val ids = runCatching {
                    val root = kotlinx.serialization.json.Json.parseToJsonElement(body)
                    val list = (root as? kotlinx.serialization.json.JsonObject)
                        ?.get("list") as? kotlinx.serialization.json.JsonArray
                    list?.take(3)?.mapNotNull { item ->
                        ((item as? kotlinx.serialization.json.JsonObject)
                            ?.get("id") as? kotlinx.serialization.json.JsonPrimitive)?.content
                    }.orEmpty()
                }.getOrDefault(emptyList())
                // 服务端对这些作品的打包下载不稳定（实测连续 500、"dir missing!"）。
                // 多试几个：成功一个就够我们判定 Range 支持。
                for (aid in ids.take(6)) {
                    val res = runCatching {
                        fetch(repo, "${JmPaths.ALBUM_DOWNLOAD}/$aid", emptyMap())
                    }
                    val b = res.getOrNull()
                    put(
                        "jmnext-trace-$stamp-download-$aid.json",
                        b ?: ("失败：" + (res.exceptionOrNull()?.toString() ?: "返回为 null")),
                    )
                    // 链接只有 ~2 分钟有效期（expires 参数），必须拿到后立刻探测
                    val url = b?.let {
                        runCatching {
                            (kotlinx.serialization.json.Json.parseToJsonElement(it)
                                as kotlinx.serialization.json.JsonObject)["download_url"]
                                ?.let { v -> (v as kotlinx.serialization.json.JsonPrimitive).content }
                        }.getOrNull()
                    }
                    if (!url.isNullOrBlank()) {
                        val probe = runCatching {
                            val req = okhttp3.Request.Builder()
                                .url(url)
                                .header("Range", "bytes=0-1023")
                                .build()
                            repo.okHttp.newCall(req).execute().use { r ->
                                "status=${r.code}\n" +
                                    "content-length=${r.header("Content-Length")}\n" +
                                    "content-range=${r.header("Content-Range")}\n" +
                                    "accept-ranges=${r.header("Accept-Ranges")}\n" +
                                    "content-type=${r.header("Content-Type")}\n" +
                                    "final-url=${r.request.url}\n" +
                                    "protocol=${r.protocol}"
                            }
                        }
                        put(
                            "jmnext-trace-$stamp-download-probe-$aid.txt",
                            probe.getOrElse { "探测失败：" + it.toString() },
                        )
                    }
                }
            }

            // 每个收藏夹各自拉一页：条目本身没有 folder_id，归属只能靠"按夹查询"判断
            firstFavoriteBody?.let { body ->
                val fids = runCatching {
                    val root = kotlinx.serialization.json.Json.parseToJsonElement(body)
                    val arr = root as? kotlinx.serialization.json.JsonObject
                    val folders = arr?.get("folder_list") as? kotlinx.serialization.json.JsonArray
                    folders?.mapNotNull { f ->
                        (f as? kotlinx.serialization.json.JsonObject)
                            ?.get("FID")?.let { it as? kotlinx.serialization.json.JsonPrimitive }?.content
                    }.orEmpty()
                }.getOrDefault(emptyList())
                for (fid in fids) {
                    val res = runCatching {
                        fetch(repo,
                            JmPaths.FAVORITE,
                            mapOf("page" to "1", "o" to "mr", "folder_id" to fid),
                        )
                    }
                    val b = res.getOrNull()
                    put(
                        "jmnext-trace-$stamp-favorite-folder-$fid.json",
                        b ?: ("失败：" + (res.exceptionOrNull()?.toString() ?: "返回为 null")),
                    )
                }
            }

            out
        }

    private fun writeDownload(context: Context, name: String, text: String) {
        val bytes = text.toByteArray()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, "application/json")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/JMNeXt-trace")
            }
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("MediaStore 插入失败")
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: error("打开输出流失败")
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "JMNeXt-trace")
            dir.mkdirs()
            File(dir, name).writeBytes(bytes)
        }
    }
}
