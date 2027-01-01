package com.jmnext.ui.screens.settings

import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.jmnext.R
import com.jmnext.ui.theme.Spacing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.haooz.nexioui.switch.Switch as NexioSwitch
import com.jmnext.ui.components.jmSwitchColors
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.jmnext.JmApp
import com.jmnext.data.sync.SyncConfig
import com.jmnext.data.sync.SyncReport
import kotlinx.coroutines.launch
import com.jmnext.ui.components.JmPrimaryButton
import com.jmnext.ui.components.JmProgressIndicator
import com.jmnext.ui.components.JmTextButton
import com.jmnext.ui.components.JmTextField

/**
 * WebDAV 同步页。
 *
 * 同步三类数据：阅读历史、收藏、屏蔽名单（关键词/标签/分类）。
 * 与 haka_comic 的交互保持一致：地址、用户名、密码（可显隐切换）、路径、自动同步开关，
 * 外加“立即同步”和一份可读的结果报告。
 *
 * 密码在本地以明文存在 KeyValueStore（见 SyncSettings 的注释），
 * 所以界面明确提示使用应用专用密码 —— 这是 Basic 认证的固有限制。
 */
@Composable
fun WebDavScreen(app: JmApp, onBack: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val settings = remember { app.syncSettings }
    var cfg by remember { mutableStateOf(settings.load()) }
    var showPass by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<SyncReport?>(null) }
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    fun save(next: SyncConfig) {
        cfg = next
        settings.save(next)
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            JmTextButton(onClick = onBack) { Text(stringResource(R.string.dav_back)) }
            Text(stringResource(R.string.dav_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 8.dp))
        }

        Text(
            stringResource(R.string.dav_desc),
            style = MaterialTheme.typography.bodySmall,
        )

        OutlinedTextField(
            value = cfg.url,
            onValueChange = { save(cfg.copy(url = it.trim())) },
            label = { Text(stringResource(R.string.dav_server)) },
            placeholder = { Text(stringResource(R.string.dav_server_hint)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = cfg.user,
            onValueChange = { save(cfg.copy(user = it)) },
            label = { Text(stringResource(R.string.dav_user)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = cfg.pass,
            onValueChange = { save(cfg.copy(pass = it)) },
            label = { Text(stringResource(R.string.dav_password)) },
            singleLine = true,
            visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
            trailingIcon = {
                JmTextButton(onClick = { showPass = !showPass }) { Text(if (showPass) stringResource(R.string.dav_hide) else stringResource(R.string.dav_show)) }
            },
            modifier = Modifier.fillMaxWidth(),
        )

        JmTextField(
            value = cfg.path,
            onValueChange = { save(cfg.copy(path = it.trim().ifBlank { "/JMNeXt/sync.json" })) },
            label = stringResource(R.string.dav_path),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.dav_auto_sync), modifier = Modifier.padding(end = 12.dp))
            NexioSwitch(checked = cfg.enabled, onCheckedChange = { save(cfg.copy(enabled = it)) }, colors = jmSwitchColors())
        }

        Text(
            "地址形如 https://dav.example.com/remote.php/dav/files/用户名（Nextcloud），" +
                "或 https://dav.jianguoyun.com/dav/（坚果云）。密码请用应用专用密码。",
            style = MaterialTheme.typography.labelSmall,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
            JmPrimaryButton(
                enabled = !busy && cfg.isUsable,
                onClick = {
                    busy = true; message = ""; report = null
                    scope.launch {
                        app.syncService().syncNow().fold(
                            onSuccess = { report = it; message = ctx.getString(R.string.dav_sync_done) },
                            onFailure = { message = ctx.getString(R.string.dav_sync_failed_fmt, it.message.orEmpty()) },
                        )
                        busy = false
                    }
                },
            ) { Text(if (busy) stringResource(R.string.dav_syncing) else stringResource(R.string.dav_sync_now)) }
            if (busy) JmProgressIndicator(modifier = Modifier.padding(Spacing.xs), size = 30.dp)
        }

        if (message.isNotEmpty()) {
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = if (report != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
        }

        report?.let { r ->
            Text(
                buildString {
                    appendLine(stringResource(R.string.dav_summary_fmt, r.historyCount, r.favoriteCount, r.blockedCount))
                    if (r.historyConflicts + r.favoriteConflicts > 0) {
                        appendLine(stringResource(R.string.dav_conflicts_fmt, r.historyConflicts, r.favoriteConflicts))
                    }
                    append(if (r.remoteExisted) stringResource(R.string.dav_merged) else stringResource(R.string.dav_created))
                },
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
