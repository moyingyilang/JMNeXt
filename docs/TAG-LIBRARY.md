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

---

# 修订 A：命名空间 + 别名表（对齐 E-Hentai 的思路）

上一版把"标签"当成一个扁平字符串集合，`bg` 这种缩写根本没法处理：
可能是 boy×girl、background，也可能是拼音首字母。E-Hentai 的解法不是"猜"，
而是**命名空间 + 受控别名表 + 蕴含规则**三件套，我们照这个结构来。

## 1. 一切标签带命名空间

```
tag_namespace(id PK, name, display, sort, builtin)
tag(id PK, namespace_id, canonical, display, description)
```

内置命名空间（对应 EH 的分类）：

| 命名空间 | 用途 | 例子 |
|---|---|---|
| `artist` | 作者 | `artist:as109` |
| `circle` | 社团 | `circle:...` |
| `parody` | 原作 | `parody:fate` |
| `character` | 角色 | `character:saber` |
| `female` / `male` / `mixed` | 角色性别分类下的属性 | `female:yuri`、`male:bg` |
| `language` | 语言 | `language:chinese` |
| `other` | 主题/玩法 | `other:school`、`other:nakadashi` |
| `reclass` | 重分类 | `reclass:...` |
| `location` | 地点 | `location:onsen` |

外加我们自己的两个：`theme`（用户自定义维度）、`meta`（"已读""待补"这类本地状态）。

**`bg` 的歧义在这里被消解**：`male:bg` 是异性恋；`other:background` 是背景；
拼音缩写必须落到某个命名空间才有意义，裸词不自动解释。

## 2. 别名是「命名空间内的多对一」

```
tag_alias(id PK, namespace_id, alias_norm, tag_id,
          source,      -- builtin / user / imported
          weight,      -- 置信度：内置 1.0，用户手填也 1.0，导入可降权
          UNIQUE(namespace_id, alias_norm))
```

- 同一别名在**不同命名空间**可以指向不同标签（这就是消歧的落点）
- 同一别名在**同一命名空间**只能指向一个标签——多对一由约束保证
- `alias_norm` 只做机械规范化：NFKC、trim、ASCII 小写、全角转半角、连续空格折叠；
  **不做**繁简转换、不做翻译、不做拼音展开

## 3. 歧义输入的处理流程

```
输入 "bg"
  → 规范化
  → 查 tag_alias：male:bg → 命中
  → 若同一 alias_norm 在多个命名空间命中 → 不自动选，弹「按命名空间分组」的选择器
  → 用户选择后可存为「个人别名」（tag_local_alias，按账号同步）
```

关键原则：**宁可每次都问，也不自动猜**。自动猜错一次，用户要在一堆错误关联里找半小时。

## 4. 蕴含与关系（EH 的 tag implication）

```
tag_implication(from_tag, to_tag)   -- 打上 from 自动带上 to
tag_relation(a, b, kind)            -- related / opposed / deprecated
```

例：`other:sole female` 蕴含 `female:yuri`。
只在**写入/查询时展开一层**，不递归到爆炸；循环蕴含在写入时检测并拒绝。

## 5. 原始字符串永远保留

```
tag_link(aid, tag_id, raw, source, confidence, created_at)
```

`raw` 是接口原文（可能繁简混杂、带空格、日文原名）。标签库做展示与检索时用 `tag_id`，
排查归并错误时用 `raw` 回放。**没有 raw 的标签库是不可维护的。**

## 6. 别名表怎么来

| 来源 | 说明 |
|---|---|
| 内置 | 人工整理的约 100–300 条高频同义（简繁、英日、常见玩法词），随版本更新 |
| 用户 | 标签详情页「设别名/合并」，只影响本机（可同步） |
| 导入 | JSONL：`{"ns":"male","alias":"bg","canonical":"bg"}`，可社区共享 |
| 抓取 | **不自动抓取第三方标签库**；EH 的词典是社区维护的，格式可参考，但不能直接搬 |

`builtin` 与 `user` 冲突时以 `user` 为准，并记录覆盖关系，字典升级不会覆盖用户选择。

## 7. 对分期的调整

| 阶段 | 增加的内容 |
|---|---|
| P0 | 命名空间 + 别名表 + 规范化器 + **歧义用例测试**（bg / 百合 / 繁體 / Fate/stay night / 空格变体） |
| P1 | 标签库页按命名空间分组；别名管理与合并 UI |
| P2 | 蕴含规则 + 多标签检索（先展开 implication） |
| P3 | JSONL 导入导出、同步、桌面端 |

## 8. 取舍

- 命名空间会让标签输入变重（要选分类）。缓解：常用标签记「上次使用的命名空间」，裸词命中唯一别名时直接接受
- 别名词典是长期维护成本，不做自动学习：自动学习会把错误扩散到所有设备
- EH 的具体页面/字段实现细节我没有照搬，照搬的是**结构**：namespace、alias、implication、raw 留存

---

# 修订 B（最终方案）：本地化键名唯一命中，点击即把标签当变量送进去

修订 A 的命名空间那套太重了，而且是我们自己凭空加的约束。实际要解决的问题只有两个：

1. 同一概念有很多写法（`bg` / `boy×girl` / `异性恋`）
2. 点标签时要知道**送什么给服务端**

解法：**我们维护一张本地化表，每个显示名在表里唯一**。

## 数据模型（就两张表）

```
tag(id PK, canonical TEXT UNIQUE, kind TEXT)
  canonical = 服务端认识的原始标签字符串（点击时送的就是它）

tag_name(tag_id, locale, name, PRIMARY KEY(tag_id, locale))
  显示名；UNIQUE(locale, name) 保证「一个显示名只有一个命中」
```

- 显示名冲突时**由我们改显示名**解决，而不是让用户选（例如 `bg` 显示为「异性恋」，背景显示为「背景」）
- 别名不需要单独一张表：同一个 tag 多语言名就是别名，多写法可以存成 `tag_name(locale="alias")` 的额外行
- 不做命名空间、不做蕴含、不做自动猜测

## 点击流程

```
标签 chip（显示「异性恋」）→ tag.id → canonical = "bg"
→ 搜索页 tag 参数 = "bg" → 直接发请求
```

变量就是标签本身，没有任何中间解析。

## 写入时机

| 时机 | 动作 |
|---|---|
| 详情页打开 | `album.tags` 原文逐条 upsert：能按原文命中 `canonical` 就复用，否则建新行并把原文同时写进 `tag_name(locale="raw")` |
| 用户手动 | 标签详情里改显示名 / 加别名，写 `tag_name`，唯一约束冲突时提示换成别的词 |
| 内置 | 随版本带一份高频标签的本地化表（JSON），首次启动导入 |

## 检索

- 单标签：直接带 canonical 请求服务端
- 多标签：本地索引（`tag_link`）上做集合运算，或逐标签请求后求交（先做前者）
- 排序、分页沿用现有列表

## UI

1. 详情页标签 chip：点击 = 搜索该标签（已有入口，补上 canonical 映射）
2. 标签库页：按本地化名分组展示，可改名、加别名、收藏
3. 搜索页：已选标签变成可关闭的 chip

## 迁移

现有 `BlockStore.tags` 是裸字符串，直接作为 `canonical` 导入，显示名先用原文。

## 分期（简化后）

| 阶段 | 内容 |
|---|---|
| P0 | 两张表 + 内置本地化表导入 + 详情页 upsert + 点击送 canonical |
| P1 | 标签库页：列表、改名/别名、收藏 |
| P2 | 多标签本地检索（依赖已有 tag_link 索引） |
| P3 | 同步与桌面端 |

这张表小到可以直接放进现有 SQLite（和 LibraryBackend 同一套迁移），不需要新后端。
