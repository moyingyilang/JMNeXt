package com.jmnext.ui.screens.about

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import com.jmnext.R
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.jmnext.BuildConfig
import com.jmnext.LiteFeatures
import com.jmnext.data.UpdateCheck
import com.jmnext.data.UpdateSources
import com.jmnext.data.prefs.AppPrefs
import com.jmnext.data.prefs.SharedPrefsKeyValueStore
import com.jmnext.ui.components.ExpandableOptionRow
import com.jmnext.ui.LocalRepository
import com.jmnext.ui.components.GlassLevel
import com.jmnext.ui.components.GlassSurface
import com.jmnext.ui.components.GlassTopBar
import com.jmnext.ui.theme.JmTheme
import com.jmnext.ui.theme.Radius
import com.jmnext.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import com.jmnext.ui.components.JmPrimaryButton
import com.jmnext.ui.components.JmIconButton
import com.jmnext.ui.components.JmTextButton

/**
 * 「关于」页（1.8.0）。
 *
 * 参考 HyperCeiler 的关于页结构（版本信息 → 项目说明 → 链接 → 致谢），
 * 但内容按本项目的实际情况组织：这里最需要说清的是**变体**（full / lite、是否 debug），
 * 因为四个变体的版本号只差一个后缀，用户容易分不清自己装的是哪个。
 *
 * ## 检查更新为什么要自己发请求
 *
 * 应用的业务请求都走 `JmRepository` 的客户端（基址是 JM 的接口主机），
 * 而更新信息在 GitHub —— **不同主机**，所以这里直接用仓库那个 OkHttp
 * （复用连接池与超时设置，也不新建客户端）。
 *
 * 判定逻辑在 [UpdateCheck] 里（纯函数、有测试）；这里只负责取 `tag_name` 与呈现。
 */
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val c = JmTheme.colors
    // 文字是浅色就说明当前是深色主题，用它挑字标和徽章的版本
    val dark = c.text.luminance() > 0.5f
    val repo = LocalRepository.current
    val scope = rememberCoroutineScope()
    val uri = LocalUriHandler.current
    var checking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    var updatable by remember { mutableStateOf<String?>(null) }
    // 最新版的更新说明（新版才取得到），用于“这次更新了什么”
    var notes by remember { mutableStateOf("") }
    // 2.3.3：检查更新可换源（国内直连 GitHub 常常不通）
    val prefs = remember(ctx) { AppPrefs(SharedPrefsKeyValueStore(ctx, "jm_prefs")) }
    var sourceId by remember { mutableStateOf(prefs.updateSource) }
    var testing by remember { mutableStateOf(false) }
    // 调试导出（仅 tracer/debug 构建可见）
    var dumping by remember { mutableStateOf(false) }
    var dumpOut by remember { mutableStateOf<String?>(null) }

    val variant = buildString {
        append(if (LiteFeatures.ENABLED) "lite" else "full")
        if (BuildConfig.DEBUG) append(" · debug")
    }

    Column(modifier.fillMaxSize()) {
        GlassTopBar(
            title = stringResource(R.string.about_title),
            navigation = {
                JmIconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.about_back), tint = c.accent)
                }
            },
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg, vertical = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
              // 自上而下：字标、两枚徽章、版本行、一句介绍
              Column(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
              ) {
                  Image(
                      painter = painterResource(
                          if (dark) R.drawable.about_title_dark else R.drawable.about_title_light,
                      ),
                      contentDescription = "JMNeXt",
                      modifier = Modifier
                          .width(170.dp)
                          .aspectRatio(1280f / 300f),
                  )
                  Spacer(Modifier.height(Spacing.xxs))
                  // 这两枚是图，不是文字：内容分别是 Kotlin + Compose 和作者署名
                  Column(
                      horizontalAlignment = Alignment.CenterHorizontally,
                      verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
                  ) {
                      Image(
                          painter = painterResource(
                              if (dark) R.drawable.kotlin_compose_dark else R.drawable.kotlin_compose_light,
                          ),
                          contentDescription = "Powered by Kotlin and Compose",
                          modifier = Modifier.fillMaxWidth(0.9f).aspectRatio(1280f / 160f),
                      )
                      Image(
                          painter = painterResource(
                              if (dark) R.drawable.credit_dark else R.drawable.credit_light,
                          ),
                          contentDescription = "Developed by Lyau_Chisen6173 & DeepSeek V4.1 Flash",
                          modifier = Modifier.fillMaxWidth(0.9f).aspectRatio(1280f / 160f),
                      )
                  }
                  Spacer(Modifier.height(Spacing.xxs))
                  Text(
                      text = stringResource(R.string.about_version_line, BuildConfig.VERSION_NAME, variant),
                      style = MaterialTheme.typography.labelMedium,
                      color = c.textTertiary,
                  )
                  Text(
                      text = stringResource(R.string.about_tagline),
                      style = MaterialTheme.typography.labelSmall,
                      color = c.textTertiary,
                      textAlign = TextAlign.Center,
                  )
              }

            InfoCard(stringResource(R.string.about_version)) {
                InfoRow(stringResource(R.string.about_version_code), BuildConfig.VERSION_NAME)
                InfoRow(stringResource(R.string.about_variant), variant)
                if (LiteFeatures.ENABLED) {
                    Text(
                        text = stringResource(R.string.about_lite_note) + "" +
                            "",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textTertiary,
                    )
                }
            }

            InfoCard(stringResource(R.string.about_check_update)) {
                  // 不给说明文字，点了才发请求
                JmPrimaryButton(
                    enabled = !checking,
                    onClick = {
                        checking = true
                        result = null
                        updatable = null
                        scope.launch {
                            // nightly 包只跟 nightly 通道比，不能拿正式版当"新版本"
                            val nightly = UpdateCheck.isNightlyBuild(BuildConfig.APPLICATION_ID)
                            val latest = runCatching {
                                if (nightly) {
                                    com.jmnext.data.UpdateFetcher.nightly(repo.okHttp, sourceId)
                                } else {
                                    com.jmnext.data.UpdateFetcher.latest(repo.okHttp, sourceId)
                                }
                            }.getOrNull()
                            val tried = com.jmnext.data.UpdateFetcher.lastTried
                            val tag = latest?.tag
                            checking = false
                            val isNewer = if (nightly) {
                                UpdateCheck.isNightlyNewer(tag, BuildConfig.VERSION_NAME)
                            } else {
                                UpdateCheck.isNewer(tag, BuildConfig.VERSION_NAME)
                            }
                            result = when {
                                tag == null -> ctx.getString(R.string.about_check_failed_src, tried)
                                isNewer ->
                                    ctx.getString(R.string.about_check_new, tag).also {
                                        updatable = tag
                                        notes = latest?.notes.orEmpty()
                                    }
                                else -> ctx.getString(R.string.about_check_latest, tag)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (checking) stringResource(R.string.about_checking) else stringResource(R.string.about_check_update)) }

                ExpandableOptionRow(
                    title = stringResource(R.string.about_update_source),
                    options = UpdateSources.builtin.map { it.id to it.label },
                    selected = sourceId,
                    onSelect = {
                        sourceId = it
                        prefs.updateSource = it
                    },
                    modifier = Modifier.padding(top = Spacing.sm),
                )
                Text(
                    text = stringResource(R.string.about_update_source_desc),
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textTertiary,
                )
                JmTextButton(
                    enabled = !testing,
                    onClick = {
                        testing = true
                        result = null
                        scope.launch {
                            val started = System.currentTimeMillis()
                            // 测试要测"真实的检查路径"（先网页跳转、再 API），而不是只 ping 一个 API
                            val tag = runCatching {
                                if (UpdateCheck.isNightlyBuild(BuildConfig.APPLICATION_ID)) {
                                    com.jmnext.data.UpdateFetcher.nightly(repo.okHttp, sourceId)?.tag
                                } else {
                                    com.jmnext.data.UpdateFetcher.latest(repo.okHttp, sourceId)?.tag
                                }
                            }.getOrNull()
                            val ms = System.currentTimeMillis() - started
                            testing = false
                            result = if (tag != null) {
                                ctx.getString(R.string.about_update_source_ok, ms.toString()) + " · $tag"
                            } else {
                                ctx.getString(R.string.about_update_source_bad)
                            }
                        }
                    },
                ) {
                    Text(
                        text = stringResource(
                            if (testing) R.string.about_update_source_testing else R.string.about_update_source_test,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = c.accent,
                    )
                }

                result?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary,
                        modifier = Modifier.padding(top = Spacing.sm),
                    )
                }
                updatable?.let { tag ->
                    // 直接给「该变体的安装包」直链（issue #5 的症结）：
                    // 发布页上的附件名是 Android-full-<版本>.apk，**名字里没有架构**（一个包同时含
                    // arm64 与 x86_64 的 native 库），用户按"arm64 版"去找自然找不到。
                    val isLite = BuildConfig.APPLICATION_ID.endsWith(".lite")
                    val isNightly = UpdateCheck.isNightlyBuild(BuildConfig.APPLICATION_ID)
                    val asset = UpdateCheck.androidAssetName(tag, lite = isLite, nightly = isNightly)
                    // nightly 的版本号不是 tag：它挂在固定的 rolling tag `nightly` 下
                    val downloadTag = if (isNightly) UpdateCheck.NIGHTLY_TAG else tag
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        JmTextButton(onClick = {
                            uri.openUri(
                                UpdateSources.proxied(UpdateCheck.assetUrl(downloadTag, asset), sourceId),
                            )
                        }) {
                            Text(ctx.getString(R.string.about_download_pkg, asset))
                        }
                        Text(
                            text = ctx.getString(R.string.about_asset_note) + "" +
                                "",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textTertiary,
                        )
                        // 这次更新了什么（release 说明摘要，经代理抓取）
                        val brief = com.jmnext.data.UpdateFetcher.brief(notes)
                        if (brief.isNotEmpty()) {
                            Text(
                                text = ctx.getString(R.string.about_update_notes, brief),
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textSecondary,
                            )
                        }
                    }
                }
            }

            if (com.jmnext.data.DebugExport.available()) {
                InfoCard("调试：导出服务端原始响应") {
                    Text(
                        text = "登录后点下面的按钮，把「历史」和「收藏」的原始 JSON 写到手机「下载/JMNeXt-trace/」。",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                    )
                    JmPrimaryButton(
                        enabled = !dumping,
                        onClick = {
                            dumping = true
                            dumpOut = null
                            scope.launch {
                                val out = com.jmnext.data.DebugExport.dumpServerRaw(ctx, repo)
                                dumping = false
                                dumpOut = out.joinToString("\n").ifBlank { "没有拿到任何响应（未登录？）" }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
                    ) { Text(if (dumping) "导出中…" else "导出原始响应") }
                    dumpOut?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textSecondary,
                            modifier = Modifier.padding(top = Spacing.xs),
                        )
                    }
                }
            }

            InfoCard(stringResource(R.string.about_desc_title)) {
                Text(
                    text = stringResource(R.string.about_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
            }

            InfoCard(stringResource(R.string.about_links)) {
                LinkRow(stringResource(R.string.about_link_home)) { uri.openUri("https://github.com/${UpdateCheck.REPO}") }
                LinkRow(stringResource(R.string.about_link_releases)) { uri.openUri("https://github.com/${UpdateCheck.REPO}/releases") }
                LinkRow(stringResource(R.string.about_link_issues)) { uri.openUri("https://github.com/${UpdateCheck.REPO}/issues") }
            }


            InfoCard(stringResource(R.string.about_license_title)) {
                Text(
                    text = stringResource(R.string.about_license),
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textTertiary,
                )
            }
        }
    }
}

/** 从 GitHub 的 `releases/latest` 里取 `tag_name`；失败返回 null。 */
private suspend fun fetchLatestTag(client: okhttp3.OkHttpClient): String? = withContext(Dispatchers.IO) {
    val req = Request.Builder()
        .url(UpdateCheck.LATEST_RELEASE_API)
        .header("Accept", "application/vnd.github+json")
        .build()
    runCatching {
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val body = resp.body.string()
            Json.parseToJsonElement(body).jsonObject["tag_name"]?.jsonPrimitive?.content
        }
    }.getOrNull()
}

@Composable
private fun InfoCard(title: String, content: @Composable () -> Unit) {
    // 2.4.0：关于页也走**扁平分组**，和设置页同一套排法（标题在面上、无卡片）
    com.jmnext.ui.components.JmSettingsSection(title = title) { content() }
}

@Composable
private fun InfoRow(label: String, value: String) {
    com.jmnext.ui.components.JmInfoRow(label, value)
}

@Composable
private fun LinkRow(label: String, onClick: () -> Unit) {
    val c = JmTheme.colors
    // 行式链接（参考 HyperCeiler 的列表项）：文字在左、箭头在右，整行可点，高度 ≥48dp
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = c.text,
            modifier = Modifier.weight(1f),
        )
        Text("›", style = MaterialTheme.typography.bodyLarge, color = c.textTertiary)
    }
}



