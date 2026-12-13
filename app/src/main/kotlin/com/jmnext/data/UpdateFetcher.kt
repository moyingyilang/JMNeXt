package com.jmnext.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * 拉取「最新 Release」的信息（tag + 更新说明）。
 *
 * 为什么带代理：`api.github.com` 在部分网络下不可达（DNS 污染 / 超时），
 * 而 GitHub Release 的更新是**低频**操作，走公共镜像完全够用。
 * 依次尝试，第一个成功的胜出；全部失败返回 null（调用方按“没取到”处理，不打扰用户）。
 */
object UpdateFetcher {

    /** 结果：版本号 + 更新说明（release body）。 */
    data class Latest(val tag: String, val notes: String)

    /**
     * GitHub API 的镜像前缀。顺序 = 优先级：
     * 先官方，再几个常用公共代理（它们在不可达时会快速失败，不会拖太久）。
     */
    /**
     * 上一次检查实际试了几个源。0 表示还没试过。
     *
     * 给失败提示用：此前全部失败时只显示「检查失败」，用户不知道是网络问题还是根本没请求出去。
     */
    @Volatile
    var lastTried: Int = 0
        private set

    /**
     * nighty 通道：取 rolling tag `nightly` 那一份里记录的版本号。
     *
     * 版本号只出现在**附件名**（`JMNeXt-nightly-20261213-0830-abc1234_android…apk`）里，
     * 标题是 `Nightly 2026-12-13`（没有时间），所以从 assets 的 name 里挖；
     * 正文与标题也扫一遍兜底。全失败返回 null。
     */
    suspend fun nightly(
        client: OkHttpClient,
        sourceId: String = UpdateSources.AUTO,
    ): Latest? = withContext(Dispatchers.IO) {
        lastTried = 0
        val client = client.newBuilder()
            .callTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
            .build()
        val sources = UpdateSources.apiCandidatesForTag(
            UpdateCheck.REPO, UpdateCheck.NIGHTLY_TAG, sourceId,
        )
        for (url in sources) {
            lastTried += 1
            val got = runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("Accept", "application/vnd.github+json")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val obj = runCatching {
                        Json.parseToJsonElement(resp.body.string()).jsonObject
                    }.getOrNull() ?: return@use null
                    val assets = obj["assets"]?.toString().orEmpty()
                    val hit = UpdateCheck.extractNightly(assets)
                        ?: UpdateCheck.extractNightly(obj["body"]?.jsonPrimitive?.content)
                        ?: UpdateCheck.extractNightly(obj["name"]?.jsonPrimitive?.content)
                    hit?.let { Latest(tag = it, notes = obj["body"]?.jsonPrimitive?.content.orEmpty()) }
                }
            }.getOrNull()
            if (got != null) return@withContext got
        }
        null
    }

    suspend fun latest(
        client: OkHttpClient,
        sourceId: String = UpdateSources.AUTO,
    ): Latest? = withContext(Dispatchers.IO) {
        lastTried = 0
        // 每个源最多 8 秒：死掉的代理不该把"检查更新"拖成半分钟
        val client = client.newBuilder()
            .callTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
            .build()

        // 方案 1：发布页跳转（不限流）。302 的最终 URL 形如 .../releases/tag/v2.3.3.0
        for (url in UpdateSources.webCandidates(UpdateCheck.REPO, sourceId)) {
            lastTried += 1
            val tag = runCatching {
                val req = Request.Builder().url(url).header("Accept", "text/html").build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    // 跟随跳转后，最终地址里带 tag；没有跳转（直接 200）就说明取不到
                    val finalUrl = resp.request.url.toString()
                    finalUrl.substringAfter("/tag/", "")
                        .takeIf { it.isNotBlank() }
                }
            }.getOrNull()
            if (tag != null) {
                // 说明文本尽力而为：拿不到就留空，不影响"有新版本"这个结论
                val notes = runCatching { fetchNotes(client, sourceId) }.getOrNull().orEmpty()
                return@withContext Latest(tag = tag, notes = notes)
            }
        }

        // 方案 2：API（官方 + 镜像）。gh-proxy 这类代理会把整个 release JSON 包一层，但字段仍在。
        for (url in UpdateSources.apiCandidates(UpdateCheck.REPO, sourceId)) {
            lastTried += 1
            val got = runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("Accept", "application/vnd.github+json")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val text = resp.body.string()
                    val obj = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull()
                        ?: return@use null
                    val tag = obj["tag_name"]?.jsonPrimitive?.content ?: return@use null
                    val body = obj["body"]?.jsonPrimitive?.content.orEmpty()
                    Latest(tag = tag, notes = body)
                }
            }.getOrNull()
            if (got != null) return@withContext got
        }

        null
    }

    /** 只取更新说明（发布页跳转方案里没有正文，用它补一次，失败就当没有）。 */
    private suspend fun fetchNotes(client: OkHttpClient, sourceId: String): String? {
        for (url in UpdateSources.apiCandidates(UpdateCheck.REPO, sourceId)) {
            val notes = runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("Accept", "application/vnd.github+json")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    Json.parseToJsonElement(resp.body.string()).jsonObject["body"]
                        ?.jsonPrimitive?.content
                }
            }.getOrNull()
            if (notes != null) return notes
        }
        return null
    }

    /** 把 release 说明压成一段适合塞进提示条的短文本（去掉 Markdown 标题与多余空行）。 */
    fun brief(notes: String, maxChars: Int = 160): String {
        val lines = notes.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("|") && !it.startsWith("---") }
            .toList()
        val text = lines.joinToString(" ")
            .replace("**", "")
            .replace("`", "")
        return if (text.length <= maxChars) text else text.take(maxChars).trimEnd() + "…"
    }
}
