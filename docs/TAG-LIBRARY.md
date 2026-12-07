# 增强标签库（2.5.0 设计稿）

现状：标签只是接口返回的字符串数组。列表页不返回标签，只有详情接口有；
`TagBlockResolver` 把「作品 → 标签」缓存下来仅用于屏蔽。除此之外没有任何标签资产沉淀。

## 目标

把标签从"字符串"变成**可管理的本地资产**：

1. 别名 / 同义合并：`百合` = `yuri` = `GL`，显示仍用你选的代表名
2. 维度分组：角色 / 玩法 / 画风 / 主题，可自定义
3. 收藏与权重：常用标签置顶，支持「标签夹」
4. 本地多标签检索：AND / OR / NOT，范围是本地已索引作品
5. 统计：读过的 / 收藏的作品里标签分布
6. 屏蔽联动：规范标签直接进屏蔽规则；别名自动命中

## 数据模型（SQLite，Android；桌面用 JSON 同构）

```
tag_entity(id TEXT PK, canonical TEXT, display TEXT, dimension TEXT, created_at INTEGER)
tag_alias(alias TEXT PK, entity_id TEXT)          -- 归一化后的别名 → 实体
tag_link(aid TEXT, entity_id TEXT, source TEXT, PRIMARY KEY(aid, entity_id))
tag_favorite(entity_id TEXT PK, sort INTEGER)
tag_dimension(name TEXT PK, sort INTEGER)
```

- `id` = `sha1(规范化(canonical))`，可跨设备稳定（同步时不冲突）
- 规范化：trim → NFKC → 小写 → 全角转半角；中日文不做繁简自动折叠，交给别名
- `tag_link.source`：`album`（详情页拿到的原始标签）/ `manual`（用户手动加）
- 沿用现有 `LibraryBackend` 思路：shared 定义接口，app 用 SQLite，desktop 用 JSON

## 写入时机（索引怎么来）

| 时机 | 动作 |
|---|---|
| 打开详情页 | `album.tags` 全部写入 `tag_link`，同时补齐 `tag_entity`（未知标签自动建实体） |
| 列表滚动 | 复用现有 `TagBlockResolver` 的异步抓取，顺带落库（只在开启"建立索引"时） |
| 收藏 / 历史 | 后台批量补索引（并发 3，失败留待下次） |
| 手动 | 详情页标签长按 → 「设别名 / 归入标签库 / 屏蔽」 |

明确边界：**索引只覆盖你接触过的作品**，不是全站倒排。多标签检索结果也会如实标注这一点。

## 查询

```
query(expr) = 在 tag_link 上求集合交并差
```

- AND：`SELECT aid ... GROUP BY aid HAVING COUNT(DISTINCT entity)=N`
- OR：`IN (...)` 并集
- NOT：全集（本地索引）减子集
- 结果再按 `updated_at` / 收藏数排序，分页在内存做

## UI

1. **标签库页**（我的 → 标签库）：分组列表；每行显示代表名、作品数、维度；右侧收藏/菜单
2. **标签详情**：别名管理、合并到其他标签、维度、屏蔽、作品列表
3. **检索页**：表达式构建器（AND/OR/NOT 分段），保存为"标签夹"
4. **详情页**：标签 chip 长按菜单接入
5. 设置：是否后台建索引、索引范围

## 同步

WebDAV 快照增加 `tags` 段：`tag_entity / tag_alias / tag_link / tag_favorite`。
`tag_link` 可能较大，按 `updated_at` 增量；冲突策略同现有收藏（本地优先 + 墓碑）。

## 分阶段

| 阶段 | 内容 |
|---|---|
| P0 | 表结构 + 详情页写入 + 规范化/别名引擎（无 UI） |
| P1 | 标签库页：列表、收藏、改名、维度 |
| P2 | 多标签检索 + 标签夹 |
| P3 | 统计、WebDAV 同步、桌面端 |

## 风险

- 服务端标签写法不稳定（简繁、空格、日文原名）→ 靠别名表兜底，不自动猜
- 索引只覆盖看过的作品 → UI 必须写清楚，不能暗示全站
- 别名字典是长期维护项：先内置 100 条高频同义，其余靠用户手动
