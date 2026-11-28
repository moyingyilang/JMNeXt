# 收藏 / 历史 / 屏蔽的存储后端（2026-11-28）

## 结构

```
shared  LibraryBackend（接口）
├─ JsonLibraryBackend   ← 桌面端 / 旧测试（KeyValueStore + JSON）
└─ app  SqliteLibraryBackend ← Android（jmnext.db 关系表）
```

- `FavoriteStore` / `HistoryStore` / `BlockStore` 只依赖 `LibraryBackend`；
  仍保留 `(KeyValueStore)` 二级构造，桌面端与既有测试不用改。
- Android 表（`jmnext.db`）：

```sql
favorites(namespace, aid, folder_id, title, cover, added_at, source,
          PRIMARY KEY(namespace, aid))
history(namespace, aid, chapter_id, page, title, cover, updated_at, source,
        PRIMARY KEY(namespace, aid))
blocks(kind, value, PRIMARY KEY(kind, value))   -- kind: word/tag/category
meta(key, value)                                -- json_migrated=1
```

索引：`favorites(namespace, added_at DESC)`、`history(namespace, updated_at DESC)`。

## 迁移

首次取用任一 store 时（`JmApp.libraryBackend` 懒加载）：

1. 读旧 SharedPreferences：`jm_favorites` 的 `favorites_<ns>`、
   `jm_history` 的 `history_<ns>`、`jm_block` 的 `words` / `tags` / `categories`；
2. 在一个事务里 `INSERT OR IGNORE` 到对应表；
3. 写 `meta.json_migrated=1`；
4. **旧键保留不删**（回滚保险）；事务失败则整体回滚、不写标记，下次重试。

迁移是幂等的：重复执行遇到标记直接返回，且插入使用 `OR IGNORE` 兜底。

## 桌面端

桌面端没有 SQLite 依赖，继续用 `JsonLibraryBackend`（`PreferencesKeyValueStore`），
键名和迁移前一致；因此桌面与 Android 的行为/格式保持可对照，不引入第二个 SQLite 依赖。

## 测试

- `:app:compileFullDebugKotlin --rerun-tasks` 通过；
- `:shared:test` 通过（原有 LocalStoresTest 走二级构造，行为未变）；
- `desktop:compileKotlin` 通过（确认 shared 没有漏进 Android 依赖）。
- SQLite 迁移目前没有 Robolectric/仪器测试；本机只做了编译验证，真机迁移冒烟需在设备上补。
