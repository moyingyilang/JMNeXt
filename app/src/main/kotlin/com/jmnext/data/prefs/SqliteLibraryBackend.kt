package com.jmnext.data.prefs

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.jmnext.data.remote.JmJson
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

/**
 * Android 的收藏 / 历史 / 屏蔽关系表后端。
 *
 * `shared` 不能依赖 `android.database`，所以 SQLite 实现放在 app；桌面端继续走
 * [JsonLibraryBackend]。表结构见 [LibraryDb]；旧的 SharedPreferences JSON 键在首次
 * 启动时一次性迁移，迁移完成写 `meta.json_migrated=1`，重复执行不会重复插入。
 */
class SqliteLibraryBackend(context: Context) : LibraryBackend {
    private val db = LibraryDb(context.applicationContext)

    override fun favorites(namespace: String): List<FavoriteEntry> = db.readableDatabase.query(
        TABLE_FAVORITES, null, "namespace=?", arrayOf(namespace), null, null, "added_at DESC",
    ).use { c ->
        buildList {
            while (c.moveToNext()) add(
                FavoriteEntry(
                    aid = c.getString(c.getColumnIndexOrThrow("aid")),
                    folderId = c.getString(c.getColumnIndexOrThrow("folder_id")).orEmpty(),
                    title = c.getString(c.getColumnIndexOrThrow("title")).orEmpty(),
                    cover = c.getString(c.getColumnIndexOrThrow("cover")),
                    addedAt = c.getLong(c.getColumnIndexOrThrow("added_at")),
                    source = c.getString(c.getColumnIndexOrThrow("source")) ?: "local",
                )
            )
        }
    }

    override fun replaceFavorites(namespace: String, list: List<FavoriteEntry>) {
        val w = db.writableDatabase
        w.beginTransaction()
        try {
            w.delete(TABLE_FAVORITES, "namespace=?", arrayOf(namespace))
            for (e in list) {
                if (e.aid.isBlank()) continue
                w.insertWithOnConflict(TABLE_FAVORITES, null, ContentValues().apply {
                    put("namespace", namespace)
                    put("aid", e.aid)
                    put("folder_id", e.folderId)
                    put("title", e.title)
                    put("cover", e.cover)
                    put("added_at", e.addedAt)
                    put("source", e.source)
                }, SQLiteDatabase.CONFLICT_REPLACE)
            }
            w.setTransactionSuccessful()
        } finally { w.endTransaction() }
    }

    override fun history(namespace: String): List<HistoryEntry> = db.readableDatabase.query(
        TABLE_HISTORY, null, "namespace=?", arrayOf(namespace), null, null, "updated_at DESC",
    ).use { c ->
        buildList {
            while (c.moveToNext()) add(
                HistoryEntry(
                    aid = c.getString(c.getColumnIndexOrThrow("aid")),
                    chapterId = c.getString(c.getColumnIndexOrThrow("chapter_id")).orEmpty(),
                    page = c.getInt(c.getColumnIndexOrThrow("page")),
                    title = c.getString(c.getColumnIndexOrThrow("title")).orEmpty(),
                    cover = c.getString(c.getColumnIndexOrThrow("cover")),
                    updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at")),
                    source = c.getString(c.getColumnIndexOrThrow("source")) ?: "local",
                )
            )
        }
    }

    override fun replaceHistory(namespace: String, list: List<HistoryEntry>) {
        val w = db.writableDatabase
        w.beginTransaction()
        try {
            w.delete(TABLE_HISTORY, "namespace=?", arrayOf(namespace))
            for (e in list) {
                if (e.aid.isBlank()) continue
                w.insertWithOnConflict(TABLE_HISTORY, null, ContentValues().apply {
                    put("namespace", namespace)
                    put("aid", e.aid)
                    put("chapter_id", e.chapterId)
                    put("page", e.page)
                    put("title", e.title)
                    put("cover", e.cover)
                    put("updated_at", e.updatedAt)
                    put("source", e.source)
                }, SQLiteDatabase.CONFLICT_REPLACE)
            }
            w.setTransactionSuccessful()
        } finally { w.endTransaction() }
    }

    override fun blocks(kind: BlockKind): Set<String> = db.readableDatabase.query(
        TABLE_BLOCKS, arrayOf("value"), "kind=?", arrayOf(kindKey(kind)), null, null, null,
    ).use { c ->
        buildSet { while (c.moveToNext()) add(c.getString(0)) }
    }

    override fun replaceBlocks(kind: BlockKind, values: Set<String>) {
        val w = db.writableDatabase
        w.beginTransaction()
        try {
            w.delete(TABLE_BLOCKS, "kind=?", arrayOf(kindKey(kind)))
            for (v in values) {
                if (v.isBlank()) continue
                w.insertWithOnConflict(TABLE_BLOCKS, null, ContentValues().apply {
                    put("kind", kindKey(kind)); put("value", v)
                }, SQLiteDatabase.CONFLICT_REPLACE)
            }
            w.setTransactionSuccessful()
        } finally { w.endTransaction() }
    }

    /**
     * 旧 SharedPreferences JSON → SQLite，一次性且幂等。
     * 旧键保留不删（回滚保险）；事务失败则标记不写。
     */
    fun migrateFromLegacy(context: Context) {
        val w = db.writableDatabase
        if (w.rawQuery("SELECT value FROM $TABLE_META WHERE key='json_migrated'", null).use { it.moveToFirst() }) return

        val favPrefs = context.getSharedPreferences("jm_favorites", Context.MODE_PRIVATE)
        val histPrefs = context.getSharedPreferences("jm_history", Context.MODE_PRIVATE)
        val blockPrefs = context.getSharedPreferences("jm_block", Context.MODE_PRIVATE)
        val favSer = ListSerializer(FavoriteEntry.serializer())
        val histSer = ListSerializer(HistoryEntry.serializer())
        val stringSer = ListSerializer(String.serializer())

        w.beginTransaction()
        try {
            favPrefs.all.forEach { (key, value) ->
                if (!key.startsWith("favorites_") || value !is String) return@forEach
                val ns = key.removePrefix("favorites_")
                val list = runCatching { JmJson.decodeFromString(favSer, value) }.getOrNull().orEmpty()
                for (e in list) {
                    w.insertWithOnConflict(TABLE_FAVORITES, null, ContentValues().apply {
                        put("namespace", ns); put("aid", e.aid); put("folder_id", e.folderId)
                        put("title", e.title); put("cover", e.cover); put("added_at", e.addedAt)
                        put("source", e.source)
                    }, SQLiteDatabase.CONFLICT_IGNORE)
                }
            }
            histPrefs.all.forEach { (key, value) ->
                if (!key.startsWith("history_") || value !is String) return@forEach
                val ns = key.removePrefix("history_")
                val list = runCatching { JmJson.decodeFromString(histSer, value) }.getOrNull().orEmpty()
                for (e in list) {
                    w.insertWithOnConflict(TABLE_HISTORY, null, ContentValues().apply {
                        put("namespace", ns); put("aid", e.aid); put("chapter_id", e.chapterId)
                        put("page", e.page); put("title", e.title); put("cover", e.cover)
                        put("updated_at", e.updatedAt); put("source", e.source)
                    }, SQLiteDatabase.CONFLICT_IGNORE)
                }
            }
            mapOf("words" to BlockKind.Word, "tags" to BlockKind.Tag, "categories" to BlockKind.Category)
                .forEach { (key, kind) ->
                    val raw = blockPrefs.getString(key, null) ?: return@forEach
                    val values = runCatching { JmJson.decodeFromString(stringSer, raw) }.getOrNull().orEmpty()
                    for (v in values) {
                        w.insertWithOnConflict(TABLE_BLOCKS, null, ContentValues().apply {
                            put("kind", kindKey(kind)); put("value", v)
                        }, SQLiteDatabase.CONFLICT_IGNORE)
                    }
                }
            w.insertWithOnConflict(TABLE_META, null, ContentValues().apply {
                put("key", "json_migrated"); put("value", "1")
            }, SQLiteDatabase.CONFLICT_REPLACE)
            w.setTransactionSuccessful()
        } finally { w.endTransaction() }
    }

    private fun kindKey(kind: BlockKind): String = when (kind) {
        BlockKind.Word -> "word"
        BlockKind.Tag -> "tag"
        BlockKind.Category -> "category"
        BlockKind.Work -> "work"
    }

    private class LibraryDb(context: Context) : SQLiteOpenHelper(context, "jmnext.db", null, 2) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                """CREATE TABLE $TABLE_FAVORITES(
                    namespace TEXT NOT NULL, aid TEXT NOT NULL, folder_id TEXT,
                    title TEXT, cover TEXT, added_at INTEGER NOT NULL,
                    source TEXT NOT NULL DEFAULT 'local',
                    PRIMARY KEY(namespace, aid))""".trimIndent()
            )
            db.execSQL("CREATE INDEX idx_fav_ns_added ON $TABLE_FAVORITES(namespace, added_at DESC)")
            db.execSQL(
                """CREATE TABLE $TABLE_HISTORY(
                    namespace TEXT NOT NULL, aid TEXT NOT NULL, chapter_id TEXT, page INTEGER,
                    title TEXT, cover TEXT, updated_at INTEGER NOT NULL,
                    source TEXT NOT NULL DEFAULT 'local',
                    PRIMARY KEY(namespace, aid))""".trimIndent()
            )
            db.execSQL("CREATE INDEX idx_hist_ns_updated ON $TABLE_HISTORY(namespace, updated_at DESC)")
            db.execSQL("""CREATE TABLE $TABLE_BLOCKS(
                kind TEXT NOT NULL, value TEXT NOT NULL, PRIMARY KEY(kind, value))""".trimIndent())
            db.execSQL("CREATE TABLE $TABLE_META(key TEXT PRIMARY KEY, value TEXT)")
            db.execSQL(
                """CREATE TABLE $TABLE_DELETED(
                    namespace TEXT NOT NULL, aid TEXT NOT NULL, deleted_at INTEGER NOT NULL,
                    PRIMARY KEY(namespace, aid))""".trimIndent()
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            // v2：删除墓碑表（2.3.4.0）。只加表，不动已有数据。
            if (oldVersion < 2) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS $TABLE_DELETED(
                        namespace TEXT NOT NULL, aid TEXT NOT NULL, deleted_at INTEGER NOT NULL,
                        PRIMARY KEY(namespace, aid))""".trimIndent()
                )
            }
        }
    }

    override fun deletedAids(namespace: String): Set<String> =
        db.readableDatabase.query(TABLE_DELETED, arrayOf("aid"), "namespace=?", arrayOf(namespace), null, null, null).use { c ->
            buildSet { while (c.moveToNext()) add(c.getString(0)) }
        }

    override fun markDeleted(namespace: String, aid: String) {
        if (aid.isBlank()) return
        db.writableDatabase.insertWithOnConflict(TABLE_DELETED, null, ContentValues().apply {
            put("namespace", namespace)
            put("aid", aid)
            put("deleted_at", System.currentTimeMillis())
        }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    override fun clearDeleted(namespace: String, aid: String) {
        db.writableDatabase.delete(TABLE_DELETED, "namespace=? AND aid=?", arrayOf(namespace, aid))
    }

    private companion object {
        const val TABLE_FAVORITES = "favorites"
        const val TABLE_HISTORY = "history"
        const val TABLE_BLOCKS = "blocks"
        const val TABLE_META = "meta"
        const val TABLE_DELETED = "deleted"
    }
}
