package com.jmnext.data.download

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream

/**
 * 内置下载器（2.4.0）。
 *
 * 与系统 `DownloadManager` 的分工：
 *  · 系统下载器：交给系统排队/通知/断点续传，省事，但过程与应用无关，应用里看不到进度；
 *  · 内置下载器：应用内队列与进度，下载页能看、能暂停取消，代价是要自己管生命周期。
 *
 * 这一版做得刻意小：**只做队列 + 进度 + 取消/重试 + 保存到应用外部目录**。
 * 断点续传、后台前台 Service、通知栏进度都还没做 —— 先在应用内闭环。
 */
class BuiltInDownloader(
    private val context: Context,
    private val client: OkHttpClient,
    private val scope: CoroutineScope,
) {
    enum class State { Queued, Running, Done, Failed, Canceled }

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
        val createdAt: Long = System.currentTimeMillis(),
    )

    private val _tasks = MutableStateFlow<List<Task>>(emptyList())
    val tasks: StateFlow<List<Task>> = _tasks

    private val jobs = mutableMapOf<String, Job>()
    private val maxConcurrent = 2

    private fun dir(): File =
        File(context.getExternalFilesDir(null), "download").apply { mkdirs() }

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
        _tasks.update { list -> list.filter { it.state == State.Queued || it.state == State.Running } }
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
            val target = File(dir(), "$safeName.zip")
            runCatching {
                client.newCall(Request.Builder().url(task.url).get().build()).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    val body = resp.body ?: error("空响应")
                    val total = body.contentLength()
                    body.byteStream().use { input ->
                        FileOutputStream(target).use { out ->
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
                                        } else {
                                            it
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                _tasks.update { list ->
                    list.map { if (it.id == task.id) it.copy(state = State.Done, progress = 1f, path = target.absolutePath) else it }
                }
            }.onFailure { e ->
                _tasks.update { list ->
                    list.map {
                        if (it.id == task.id) it.copy(state = State.Failed, error = e.message ?: "下载失败") else it
                    }
                }
            }
            jobs.remove(task.id)
            pump()
        }
    }
}
