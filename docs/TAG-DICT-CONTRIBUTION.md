# 标签词典：让"不会写代码的人"也能贡献（2.5.0 设计）

约束很明确：二次元浓度高的人群里，能提 PR 的是少数。所以词典的贡献通道必须**分层**，
每一层都不要求装环境、不要求懂 Git。

## L0：应用内点选（零门槛，不需要账号）

标签详情页：

```
「这个译名不合适」→ 二选一
  A. 补充别名（输入一个词）
  B. 改成更好的译名（输入一个词）
→ 「生成贡献包」→ 一键复制 / 分享到任意聊天软件
```

生成的内容是**一段可读的 JSON 文本**，例如：

```json
{"v":1,"tag":"bg","locale":"zh-CN","want":"异性恋","action":"rename","note":"boy×girl"}
```

用户把这段发到群里；任何有 GitHub 账号的人把它贴进 Issue 表单（见 L1）即可。
不需要登录、不需要联网提交、不收集任何用户信息。

## L1：GitHub Issue 表单（有 GitHub 账号即可）

`.github/ISSUE_TEMPLATE/tag-translation.yml`，只有三个字段：

| 字段 | 必填 | 说明 |
|---|---|---|
| 标签原文 | ✅ | 服务端返回的 canonical |
| 建议 | ✅ | 译名或别名，一个词 |
| 说明 | ❌ | 为什么，可留空 |

Action 自动做三件事：
1. 校验（canonical 是否已存在、该 locale 下显示名是否冲突、格式是否合法）
2. 生成一个只改一行的 PR 并关联 Issue
3. 冲突时在 Issue 里回复已存在的条目，避免重复劳动

维护者只需要点 Merge。**贡献者全程不碰代码。**

## L2：直接改数据文件（会一点点 Git 的人）

```
tagdict/
  zh-CN.json   # canonical -> display + aliases
  zh-TW.json
  ja.json
  en.json
  schema.json  # 字段说明，给人看的
```

用 GitHub 网页版编辑器改一行、点 "Propose changes" 就是一个 PR。
CI 自动校验唯一性和格式，失败信息用中文写清楚哪个键冲突。

## 数据格式（简单到可以手写）

```json
{
  "bg":        {"display": {"zh-CN": "异性恋", "ja": "男女"}, "aliases": ["boy×girl"]},
  "background":{"display": {"zh-CN": "背景"}, "aliases": ["bg (背景)"]}
}
```

- 键 = `canonical`（服务端标签原文）
- `display` 按 locale 给唯一显示名
- `aliases` 只用于命中和搜索，不展示

## 词典怎么到用户手里

| 环节 | 做法 |
|---|---|
| 内置 | 打包时带一份 `tagdict.json`，离线可用 |
| 更新 | 启动异步拉 GitHub raw / jsDelivr，带 `sha256` 与 `version`，校验失败就继续用内置 |
| 镜像 | raw.githubusercontent 在部分网络不可达，备用 jsDelivr 与 ghproxy |
| 关闭 | 设置里可关自动更新 |

## 防滥用 / 防劣化

- 所有改动走 PR，默认需要维护者合并
- CI 校验：显示名唯一、canonical 非空、JSON 合法、单次改动行数上限（防大规模刷）
- 破坏性改动（重命名已发布译名）在 PR 里自动标 `breaking`，需要第二个维护者
- 词典是纯数据，可整体回滚到任意 tag

## 采纳率与激励

- 应用内「贡献者」页列出最近合并的贡献（GitHub 用户名，可选匿名）
- Issue 模板里说明"采用后会出现在下一版词典"
- 不做积分/排行榜，避免为刷而改

## 分阶段

| 阶段 | 内容 |
|---|---|
| P0 | `tagdict/` 目录 + schema + CI 校验 + 应用内加载内置词典 |
| P1 | Issue 表单 + 自动转 PR 的 Action |
| P2 | 应用内「生成贡献包」与「粘贴导入（本地覆盖）」 |
| P3 | 词典在线更新（多镜像）+ 贡献者页 |

## 明确不做

- 不做站内账号体系：贡献走 GitHub，应用内零登录
- 不做自动翻译/自动归并：错一次要回滚很久
- 不引入服务端数据库：词典就是仓库里的文件
