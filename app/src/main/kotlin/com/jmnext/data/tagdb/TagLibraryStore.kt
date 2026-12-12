package com.jmnext.data.tagdb

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

/**
 * 增强标签库（jmnext-tagdb 的 `jm.sqlite3`）。
 *
 * 只做三件事，不碰任何业务键：
 *  1. 从 Release 下载整库（固定地址 `releases/latest/download/jm.sqlite3`）；
 *  2. **导入**到 App 自己的 `tag_library.db`（不是直接打开外部文件，更新后无需重开）；
 *  3. 提供「原始标签 → 中文显示名」的映射。
 *
 * 边界（很重要）：
 *  · 搜索、屏蔽、标签收藏仍然用**源站原始字符串**（canonical），这里只负责显示；
 *  · 没有库 / 下载失败 → 全部回退原文，界面不受影响；
 *  · 同一个中文名可以对应多个 canonical（NTR / ntr 等），不是冲突。
 */
class TagLibraryStore(
    context: Context,
    private val client: OkHttpClient,
) {

    /** 解析结果：canonical 精确映射 + 归一化（小写、繁转简）后的兜底映射。 */
    class Names(
        private val exact: Map<String, String>,
        private val normalized: Map<String, String>,
        private val normalize: (String) -> String,
    ) {
        /** 原始标签 → 显示名。查不到就原样返回。 */
        fun display(raw: String): String {
            if (raw.isEmpty()) return raw
            exact[raw]?.let { return it }
            normalized[normalize(raw)]?.let { return it }
            return raw
        }

        val isEmpty: Boolean get() = exact.isEmpty()

        companion object {
            val EMPTY = Names(emptyMap(), emptyMap()) { it.lowercase() }
        }
    }

    /** 词库状态，给设置页显示。 */
    data class Info(
        val generatedAt: String,
        val tags: Int,
        val names: Int,
        val commit: String,
        val checkedAt: Long,
    )

    private val appContext = context.applicationContext
    private val db = LibDb(appContext)
    private val t2s by lazy { TraditionalToSimplified.load(appContext) }
    private val prefs = appContext.getSharedPreferences("tag_library", Context.MODE_PRIVATE)

    private val _names = MutableStateFlow(Names.EMPTY)
    val names: StateFlow<Names> = _names.asStateFlow()

    private val _info = MutableStateFlow<Info?>(null)
    val info: StateFlow<Info?> = _info.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    /** 把 disk 上的库读进内存映射（启动时调用一次，约 600 条，很快）。 */
    fun loadFromDisk() {
        val names = HashMap<String, String>(1024)
        val norm = HashMap<String, String>(1024)
        db.readableDatabase.rawQuery(
            """
            SELECT t.canonical, COALESCE(zh.name, raw.name)
            FROM lib_tag t
            LEFT JOIN lib_tag_name zh ON zh.tag_id = t.id AND zh.locale = 'zh-CN'
            LEFT JOIN lib_tag_name raw ON raw.tag_id = t.id AND raw.locale = 'raw'
            """.trimIndent(),
            null,
        ).use { c ->
            while (c.moveToNext()) {
                val canonical = c.getString(0) ?: continue
                val name = c.getString(1) ?: continue
                names[canonical] = name
                norm[normalize(canonical)] = name
            }
        }
        _names.value = Names(names, norm) { normalize(it) }
        _info.value = readInfo()
    }

    /**
     * 每次启动检查一次（用户选的策略）：
     * 带 `If-None-Match`，没变就 304 直接返回；变了才下 2MB 并导入。
     */
    suspend fun syncOnLaunch() = withContext(Dispatchers.IO) {
        if (_names.value.isEmpty) loadFromDisk()
        runCatching { refresh(force = false) }
        Unit
    }

    /** 手动「立即更新」。 */
    suspend fun refreshNow(): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching { refresh(force = true) }
    }

    private fun refresh(force: Boolean): Boolean {
        if (_busy.value) return false
        _busy.value = true
        try {
            val etag = prefs.getString(KEY_ETAG, null)
            val req = Request.Builder()
                .url(DB_URL)
                .apply { if (!force && etag != null) header("If-None-Match", etag) }
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.code == 304) return false
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val body = resp.body ?: error("空响应")
                val tmp = File(appContext.cacheDir, "tag_library_new.sqlite3")
                body.byteStream().use { input ->
                    tmp.outputStream().use { out -> input.copyTo(out) }
                }
                if (tmp.length() < 4096) error("文件过小：${tmp.length()} 字节")
                importFrom(tmp)
                resp.header("ETag")?.let { prefs.edit().putString(KEY_ETAG, it).apply() }
                prefs.edit().putLong(KEY_CHECKED_AT, System.currentTimeMillis()).apply()
                tmp.delete()
                loadFromDisk()
                return true
            }
        } finally {
            _busy.value = false
        }
    }

    /** ATTACH 下载好的库，整表覆盖导入；先校验 schema_version 与行数。 */
    private fun importFrom(file: File) {
        val w = db.writableDatabase
        val path = file.absolutePath.replace("'", "''")
        w.execSQL("ATTACH DATABASE '$path' AS src")
        try {
            val version = w.rawQuery("SELECT value FROM src.meta WHERE key='schema_version'", null)
                .use { if (it.moveToFirst()) it.getString(0) else null }
            require(version == "1") { "库里 schema_version=$version，本版只认 1" }
            val tagCount = w.rawQuery("SELECT COUNT(*) FROM src.tag", null)
                .use { if (it.moveToFirst()) it.getInt(0) else 0 }
            require(tagCount > 0) { "库里没有标签" }
            w.beginTransaction()
            try {
                w.execSQL("DELETE FROM lib_tag")
                w.execSQL("DELETE FROM lib_tag_name")
                w.execSQL("DELETE FROM lib_meta")
                w.execSQL("INSERT INTO lib_tag(id,canonical,kind) SELECT id,canonical,kind FROM src.tag")
                w.execSQL(
                    "INSERT INTO lib_tag_name(tag_id,locale,name) " +
                        "SELECT tag_id,locale,name FROM src.tag_name",
                )
                w.execSQL("INSERT INTO lib_meta(key,value) SELECT key,value FROM src.meta")
                w.setTransactionSuccessful()
            } finally {
                w.endTransaction()
            }
        } finally {
            w.execSQL("DETACH DATABASE src")
        }
    }

    private fun readInfo(): Info? = runCatching {
        db.readableDatabase.rawQuery(
            "SELECT key,value FROM lib_meta WHERE key IN ('generated_at','tags','names_zh_cn','source_commit')",
            null,
        ).use { c ->
            val m = HashMap<String, String>()
            while (c.moveToNext()) m[c.getString(0)] = c.getString(1)
            if (m.isEmpty()) return null
            Info(
                generatedAt = m["generated_at"] ?: "-",
                tags = m["tags"]?.toIntOrNull() ?: 0,
                names = m["names_zh_cn"]?.toIntOrNull() ?: 0,
                commit = m["source_commit"] ?: "-",
                checkedAt = prefs.getLong(KEY_CHECKED_AT, 0L),
            )
        }
    }.getOrNull()

    private fun normalize(s: String): String {
        val lower = s.lowercase()
        if (lower.all { it.code < 0x2E80 }) return lower
        return t2s.convert(lower)
    }

    private class LibDb(context: Context) : SQLiteOpenHelper(context, "tag_library.db", null, 1) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE lib_tag(id TEXT PRIMARY KEY, canonical TEXT NOT NULL, kind TEXT)",
            )
            db.execSQL(
                "CREATE TABLE lib_tag_name(tag_id TEXT NOT NULL, locale TEXT NOT NULL, " +
                    "name TEXT NOT NULL, PRIMARY KEY(tag_id, locale))",
            )
            db.execSQL("CREATE TABLE lib_meta(key TEXT PRIMARY KEY, value TEXT NOT NULL)")
            db.execSQL("CREATE INDEX idx_lib_tag_canonical ON lib_tag(canonical)")
            db.execSQL("CREATE INDEX idx_lib_name_lookup ON lib_tag_name(locale, name)")
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
    }

    private companion object {
        // 固定地址：永远指向最新一版的数据 Release
        const val DB_URL =
            "https://github.com/moyingyilang/jmnext-tagdb/releases/latest/download/jm.sqlite3"
        const val KEY_ETAG = "etag"
        const val KEY_CHECKED_AT = "checked_at"
    }
}
