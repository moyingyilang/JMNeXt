package com.jmnext.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * 检查更新（1.8.0 起；2.0.0 把取 tag 的网络调用也收到这里）。
 *
 * 数据来自 GitHub Releases（`releases/latest` 的 `tag_name`），比较逻辑是**纯函数**，
 * 因为这里有一个不显眼但一定会踩的坑：
 *
 * **Android 端的 versionName 带变体后缀**（`1.8.0.lite` / `1.8.0.debug` / `1.8.0.litedebug`），
 * 而 GitHub 的 tag 是干净的（`v1.8.0`）。直接字符串比较永远得出"有新版本"，
 * 直接按数字段比较又会因为多出来的段而判断错。
 *
 * 所以先**归一化**：去掉 `v` 前缀、只取前三段数字、忽略其余后缀。
 */
object UpdateCheck {

    /**
     * 把版本串归一化成可比较的数字段；解析不出来返回 null。
     *
     * 例：`v1.8.0` → `[1, 8, 0]`；`1.8.0.lite` → `[1, 8, 0]`；`1.8.0.litedebug` → `[1, 8, 0]`。
     */
    fun parts(raw: String?): List<Int>? {
        // 2.3.3 起版本号可能带构建元数据（2.3.3.1+sha.abc1234）：按 SemVer，+ 之后不参与比较
        val cleaned = raw?.trim()?.removePrefix("v")?.removePrefix("V")
            ?.substringBefore('+') ?: return null
        if (cleaned.isEmpty()) return null
        val numbers = cleaned.split('.', '-', '+')
            .takeWhile { it.isNotEmpty() && it.all(Char::isDigit) }
            .mapNotNull { it.toIntOrNull() }
        return numbers.takeIf { it.isNotEmpty() }
    }

    /**
     * 远端版本是否比当前版本新。
     *
     * 逐段比较，缺的段按 0 处理（`1.8` 与 `1.8.0` 视为相同）；任一侧解析不出来时返回 false ——
     * **宁可不说"有更新"**：误报会让用户去装一个并不存在的新版本，比漏报更糟。
     */
    fun isNewer(latest: String?, current: String?): Boolean {
        val remote = parts(latest) ?: return false
        val local = parts(current) ?: return false
        val size = maxOf(remote.size, local.size)
        for (i in 0 until size) {
            val r = remote.getOrElse(i) { 0 }
            val l = local.getOrElse(i) { 0 }
            if (r != l) return r > l
        }
        return false
    }

    // ---------------- nightly 通道 ----------------
    //
    // nightly 跟正式版**不是一条版本线**：版本号是 `nightly-20261213-0830-<短哈希>`，
    // 发布在固定的 rolling tag `nightly`（pre-release）。所以它不能去比 2.6.0，
    // 只能比时间戳 —— 否则 nightly 用户会被提示"升级"到更旧的正式版。

    /** nightly 的 rolling tag。 */
    const val NIGHTLY_TAG = "nightly"

    private val NIGHTLY_RE = Regex("""nightly-\d{8}-\d{4}-[0-9a-zA-Z]{4,}""")
    private val NIGHTLY_STAMP_RE = Regex("""nightly-(\d{8}-\d{4})""")

    /** 这个包是不是 nightly 通道（按包名判定，与构建时 -Pnightly 一致）。 */
    fun isNightlyBuild(applicationId: String?): Boolean =
        applicationId?.endsWith(".nightly") == true

    /** 从任意文本（标题/正文/附件名）里挖出 nightly 版本号。 */
    fun extractNightly(text: String?): String? =
        NIGHTLY_RE.find(text.orEmpty())?.value

    /** 取 nightly 的时间戳段（`20261213-0830`），用于比较新旧。 */
    fun nightlyStamp(version: String?): String? =
        NIGHTLY_STAMP_RE.find(version.orEmpty())?.groupValues?.getOrNull(1)

    /** 远端 nightly 是否比本地新。任一侧解析不出来就返回 false（宁可漏报不误报）。 */
    fun isNightlyNewer(remote: String?, local: String?): Boolean {
        val r = nightlyStamp(remote) ?: return false
        val l = nightlyStamp(local) ?: return false
        return r > l   // 固定宽度 `yyyyMMdd-HHmm`，字典序即时间序
    }

    /** 该把用户带到哪个页面：优先完整的 URL，其次按 tag 拼发布页。 */
    fun releaseUrl(tagOrUrl: String?, repo: String = REPO): String {
        val t = tagOrUrl?.trim().orEmpty()
        if (t.startsWith("http")) return t
        return if (t.isEmpty()) "https://github.com/$repo/releases" else "https://github.com/$repo/releases/tag/$t"
    }

    /**
     * 取 GitHub 最新发布的 tag；失败返回 null。
     *
     * 放在共享层而不是各端页面里：Android 与桌面都要做同一件事，
     * 各写一份的话，改 UA、改超时、改错误处理都得记住改两处。
     */
    /**
     * 拉取最新 release 的 tag。
     *
     * 依次尝试官方 API 与几个公共镜像（`api.github.com` 在部分网络下不可达），
     * 第一个成功的胜出；全部失败返回 null（调用方按“没取到”处理，不打扰用户）。
     * 更新是低频操作，走镜像完全够用。
     */
    suspend fun fetchLatestTag(
        client: OkHttpClient,
        sourceId: String = UpdateSources.AUTO,
    ): String? = withContext(Dispatchers.IO) {
        lastTried = 0

        // 先走发布页 302 跳转（GitHub API 对共享出口 IP 限流很紧，网页跳转几乎不限）
        for (url in UpdateSources.webCandidates(REPO, sourceId)) {
            lastTried += 1
            val tag = runCatching {
                val request = Request.Builder().url(url).header("Accept", "text/html").build()
                client.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    resp.request.url.toString().substringAfter("/tag/", "").takeIf { it.isNotBlank() }
                }
            }.getOrNull()
            if (tag != null) return@withContext tag
        }

        val candidates = if (sourceId == UpdateSources.AUTO) {
            LATEST_RELEASE_APIS
        } else {
            UpdateSources.apiCandidates(REPO, sourceId)
        }
        for (url in candidates) {
            lastTried += 1
            val tag = runCatching {
                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "application/vnd.github+json")
                    .build()
                client.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val body = resp.body.string()
                    Json.parseToJsonElement(body).jsonObject["tag_name"]?.jsonPrimitive?.content
                }
            }.getOrNull()
            if (tag != null) return@withContext tag
        }
        null
    }

    /**
     * 版本号归一化成纯数字段（去掉 v 前缀与变体后缀），用于拼附件名。
     * 例：`v2.1.7` → `2.1.7`；`2.1.7.lite` → `2.1.7`。
     */
    fun cleanVersion(raw: String?): String =
        parts(raw)?.joinToString(".") ?: raw?.trim()?.removePrefix("v").orEmpty()

    /** 发布 tag 的规范形式（带 v 前缀）。附件直链里必须用它。 */
    fun tagOf(raw: String?): String {
        val t = raw?.trim().orEmpty()
        return if (t.startsWith("v") || t.startsWith("V")) t else "v" + cleanVersion(t)
    }

    /**
     * Android 该下哪个包 —— 与发布脚本的命名严格对应。
     *
     * 这里正是 issue #5 的症结：发布页的附件名是 `Android-full-<版本>.apk`，
     * **名字里没有架构**（一个包同时含 arm64 与 x86_64 的 native 库）。
     * 用户按"arm64 版"去找，自然找不到。
     */
    fun androidAssetName(version: String?, lite: Boolean, nightly: Boolean = false): String =
        // 2.3.x 起的实际命名：JMNeXt-<v>_android.universal.<变体>.<类型>.apk。
        // 旧写法 "Android-full-<v>.apk" 在 2.3.0 之后就不存在了，检查更新给的直链会 404。
        // nightly 只产出 tracer：不混淆、可长期安装（与 workflow 的 assembleFullTracer 对应）。
        "JMNeXt-" + cleanVersion(version) + "_android.universal." +
            (if (lite) "lite" else "full") + "." + (if (nightly) "tracer" else "release") + ".apk"

    /**
     * 桌面端按系统与架构给出候选附件名，**第一个是最推荐的**（统一包，内含两套运行时，不用分辨架构）。
     */
    fun desktopAssetNames(version: String?, os: String?, arch: String?): List<String> {
        val v = cleanVersion(version)
        val o = os.orEmpty().lowercase()
        val a = arch.orEmpty().lowercase()
        val isArm = a.contains("arm") || a.contains("aarch64")
        val isWin = o.contains("win")
        return if (isWin) {
            // 统一包（两套运行时）排第一：用户不用分辨架构
            listOf(
                "JMNeXt-${v}_windows.universal.exe",
                "JMNeXt-${v}_windows." + (if (isArm) "arm64" else "x64") + ".zip",
            )
        } else if (isArm) {
            // Linux aarch64 的实际命名带 _linux.arm64.standard 后缀
            listOf("JMNeXt-${v}_linux.arm64.standard.tar.gz")
        } else {
            listOf("JMNeXt-${v}_linux.x86_64.standard.tar.gz")
        }
    }

    /** release 里某个附件的直链。 */
    fun assetUrl(tag: String?, assetName: String, repo: String = REPO): String =
        "https://github.com/" + repo + "/releases/download/" + tagOf(tag) + "/" + assetName

    const val REPO = "moyingyilang/JMNeXt"

    /** GitHub 的"最新发布"接口。 */
    const val LATEST_RELEASE_API = "https://api.github.com/repos/$REPO/releases/latest"

    /** 拉取 release 的候选地址：官方 + 常用公共镜像（顺序即优先级）。 */
    val LATEST_RELEASE_APIS: List<String> = UpdateSources.apiCandidates(REPO, UpdateSources.AUTO)

    /**
     * 最近一次 [fetchLatestTag] 实际试了几个源（2.3.3）。
     *
     * 失败时给调用方拼"已试过 N 个源"用 —— 只报一句"检查失败"，用户分不清是网络问题还是没发请求。
     */
    @Volatile
    var lastTried: Int = 0
        private set
}
