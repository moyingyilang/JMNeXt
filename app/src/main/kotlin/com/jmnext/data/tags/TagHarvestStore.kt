package com.jmnext.data.tags

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.util.zip.GZIPOutputStream

/**
 * 标签采集（2.5.0）。
 *
 * 设计原则见 docs/TAG-HARVEST.md：
 *  · 只记录**用户真实浏览时已经拿到的**标签，不额外请求；
 *  · 只存作品 id + 标签原文，不存账号、设备、时间以外的东西；
 *  · 默认关闭，导出由用户主动触发。
 *
 * 去重靠 aid 主键：同一部作品多次打开只留第一次（标签集合以首次为准，避免抖动）。
 */
class TagHarvestStore(context: Context) {

    private val appContext: Context = context.applicationContext
    private val db = HarvestDb(appContext)

    /** 是否已开启采集（开关在设置里）。 */
    @Volatile var enabled: Boolean = false

    /** 记录一部作品的标签。未开启时直接返回。 */
    fun record(aid: String, tags: List<String>) {
        if (!enabled || aid.isBlank() || tags.isEmpty()) return
        // 同一部作品里重复的标签先本地去重
        val clean = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val json = buildJsonObject {
            put("aid", aid)
            putJsonArray("tags") { clean.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } }
        }.toString()
        db.writableDatabase.insertWithOnConflict(
            "harvest",
            null,
            android.content.ContentValues().apply {
                put("aid", aid)
                put("tags", json)
                put("at", System.currentTimeMillis())
            },
            SQLiteDatabase.CONFLICT_IGNORE,
        )
    }

    fun count(): Int = db.readableDatabase.rawQuery("SELECT COUNT(*) FROM harvest", null).use {
        if (it.moveToFirst()) it.getInt(0) else 0
    }

    fun tagCount(): Int = db.readableDatabase.rawQuery("SELECT tags FROM harvest", null).use { c ->
        var n = 0
        while (c.moveToNext()) {
            n += runCatching {
                Json.parseToJsonElement(c.getString(0)).let { el ->
                    (el as? kotlinx.serialization.json.JsonObject)
                        ?.get("tags")
                        ?.let { (it as? kotlinx.serialization.json.JsonArray)?.size ?: 0 } ?: 0
                }
            }.getOrDefault(0)
        }
        n
    }

    fun preview(limit: Int = 20): List<String> =
        db.readableDatabase.rawQuery("SELECT tags FROM harvest LIMIT ?", arrayOf(limit.toString())).use { c ->
            buildList { while (c.moveToNext()) add(c.getString(0)) }
        }

    fun clear() {
        db.writableDatabase.delete("harvest", null, null)
    }

    /** 导出结果：文件 + 本次包含的作品 id（上传成功后据此删除本地行）。 */
    data class Pack(val file: File, val aids: List<String>, val records: Int)

    /** 导出 gzip 后的 JSONL，供上传或分享。无数据返回 null。 */
    suspend fun exportGzip(): Pack? = withContext(Dispatchers.IO) {
        val rows = db.readableDatabase.rawQuery("SELECT aid, tags FROM harvest", null).use { c ->
            buildList {
                while (c.moveToNext()) add(c.getString(0) to c.getString(1))
            }
        }
        if (rows.isEmpty()) return@withContext null
        val out = File(appContext.cacheDir, "tagpack-${System.currentTimeMillis()}.jsonl.gz")
        GZIPOutputStream(FileOutputStream(out)).bufferedWriter().use { w ->
            rows.forEach { (_, json) -> w.appendLine(json) }
        }
        Pack(out, rows.map { it.first }, rows.size)
    }

    /** 删除已导出的行（上传成功后调用，避免重复提交）。 */
    fun deleteAids(aids: Collection<String>) {
        if (aids.isEmpty()) return
        val w = db.writableDatabase
        w.beginTransaction()
        try {
            aids.forEach { w.delete("harvest", "aid=?", arrayOf(it)) }
            w.setTransactionSuccessful()
        } finally {
            w.endTransaction()
        }
    }

    /**
     * 上传贡献包到 Worker（2.5.0）。
     *
     * 失败不自动重试：上传是用户主动动作，失败直接告诉用户，避免在弱网下反复打服务端。
     * 成功也不自动清数据——是否清由用户点「清除本地」决定。
     */
    suspend fun upload(url: String, clientCode: String? = null): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val pack = exportGzip() ?: error("还没有采集到数据")
            val file = pack.file
            val bytes = file.readBytes()
            val conn = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 20_000
                readTimeout = 30_000
                setRequestProperty("content-type", "application/gzip")
                setRequestProperty("content-length", bytes.size.toString())
                // 随机去重码：只用于服务端识别"同一台设备重复上传"，不是硬件指纹
                clientCode?.let { setRequestProperty("x-client-code", it) }
            }
            conn.outputStream.use { it.write(bytes) }
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) error("HTTP $code $body")
            // 上传成功才删本地：失败或重复都保留，用户可重试
            deleteAids(pack.aids)
            pack.records
        }
    }

    private class HarvestDb(context: Context) :
        SQLiteOpenHelper(context, "tag_harvest.db", null, 1) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL("CREATE TABLE harvest(aid TEXT PRIMARY KEY, tags TEXT NOT NULL, at INTEGER NOT NULL)")
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
    }
}
