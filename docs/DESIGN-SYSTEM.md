# 设计系统：把「拼出来的」变成「长出来的」（2026-12-05）

用户的原话：**应有尽有，但太僵、太硬，像拼出来的。**
这份文档目标是把那句话拆成可执行的东西，而不是再调一轮颜色。

## 一、为什么会有"拼凑感"（对照证据）

| 现象 | 证据 |
| --- | --- |
| 五套风格并存，每套只覆盖一部分组件 | `ThemeStyle` 有 WindowGlass / FlatBlur / Miuix / Material；`GlassSurface` 21 个文件在用，而各屏幕自己还拼 12 处 `Card(` |
| 圆角到处手写 | 非 theme 目录里有 **38 处** `RoundedCornerShape(...)`，本该全部走 `Radius.*` |
| 颜色有 1 处脱离令牌 | `AmbientBackdrop.kt` 里还有 `Color(0x...)`，其余都在 theme（145 处里绝大部分是调色板定义，正常） |
| 组件形态不统一 | 顶栏 18 个屏都用 `GlassTopBar`（这块是好的），但卡片、分段、列表行各有各的画法 |
| 动效刚分档 | 2.3.4 才引入 `JmSpring`（press/snap/page/expand），此前全局一个 `springy` |
| 两端是两套实现 | Android 用 `JmTheme` + 玻璃；桌面用 `BlogTheme` + 自己的 `Motion.kt`，视觉靠"人肉对齐" |

**结论**：功能层面确实齐了，缺的是**一套所有页面都服从的几何、层级与节奏**。HyperOS 的"整"不是靠某个特效，而是靠"同一套 token + 同一族组件"。

## 二、HyperOS / Miuix 的做法（可直接抄的部分）

Miuix（小米社区的开源 HyperOS 风格 Compose 库）把自己的体系讲得很清楚：

- **53 个语义色槽 × 明暗两套**：不是"一堆色值"，而是按用途命名的角色（背景/容器/描边/强调…）
- **14 档字阶**：标题、正文、辅助各自固定，页面里不许临时定字号
- **20 项形状度量 + 超圆角（squircle）连续曲率**：卡片/按钮/弹层的圆角来自同一张表，且用连续曲率而不是简单圆弧
- **组件族 + 统一按压反馈**：Card / Button / Switch / TextField 等共享同一套 press 反馈（按压缩放 + 无过冲）
- **分层材质**：Surface（底层容器）与 Card（内容分组）职责分开，玻璃/模糊只是材质的一种

来源：<https://github.com/compose-miuix-ui/miuix>、<https://deepwiki.com/compose-miuix-ui/miuix/6.2-cards-and-surface>

## 三、我们该收敛成什么

### 3.1 WindowGlass 按 HyperOS 原则重做（Miuix 仍是可选项）

用户澄清：**Miuix 是一个主题选项，不是默认**；要做的是把默认的 WindowGlass 本身设计好。

已改（2.3.4.x）：

| 维度 | 旧 | 新 | 理由 |
| --- | --- | --- | --- |
| 圆角 | 2 / 4 / 6 / 8 / 12dp | 8 / 10 / 12 / 16 / 20dp | 旧值在手机上显得方、硬；新值贴近 HyperOS 的连续圆角手感，保留 Fluent 的克制 |
| 按压动效 | 纯 tween（`springy=false`） | 开弹簧（`JmSpring.press` 临界阻尼） | HyperOS 的按压是"按下即缩、抬起回位"，tween 会显得迟钝 |
| 颗粒 | 0.5 | 0.6 | 略增材质感，但不上到噪点明显的程度 |
| 正文行高 | 1.72 | **1.52** | 1.72 是博客正文的行高，用在界面控件上会显得松散、"一条条飘着" |

**几何仍然可辨识**：WindowGlass 的 xs/sm 比 Miuix 小一档，材质是 Acrylic（发丝描边 + 颗粒），
Miuix 是实心卡片 + 大圆角——两套风格不会撞成一样。

### 3.1.1 最高玻璃档做到极致

`GlassQuality.High` 原本只是 12dp 模糊。现在：

| 参数 | Medium | **High（极致）** |
| --- | --- | --- |
| 模糊半径 | 12dp | **24dp** |
| 饱和增强 | 1.5× | **1.8×**（模糊会把颜色平均掉，不提饱和就灰） |
| 颗粒 | 0.06 | **0.10** |

代价写清楚：真实 backdrop blur 是每帧重新采样，24dp 在低端机上更贵；
保持三档可选，默认仍是中档，用户自己开。

### 3.2 一份 token 合同（已有，补三条）

| 维度 | 现状 | 补齐 |
| --- | --- | --- |
| 颜色 | `JmTheme.colors` 语义色 | 禁止 UI 层直接 `Color(0x...)`（`AmbientBackdrop` 唯一例外，写进白名单） |
| 字阶 | `MaterialTheme.typography` + 风格 spec | 固定 6 档（标题/小标题/正文/辅助/标签/等宽数值），不允许临时 `fontSize=` |
| 形状 | `Radius.xs..xl` + `pill` | 页面内一律用 `Radius.*`；38 处手写圆角逐步替换 |
| 间距 | `Spacing.xxs..xl` | 已有，补齐"页面级"两个常量：内容左右边距、段落间距 |
| 层级 | `GlassLevel`（Card/Raised/…） | 明确"一层只做一件事"：页面底 → 卡片 → 浮层，最多三层 |
| 动效 | `JmMotion` + 新增 `JmSpring` | 按交互分档（press/snap/page/expand），不允许页面自写弹簧 |

### 3.3 三个原语，所有页面都必须用

1. **页面骨架**：顶栏 + 内容区 + 可选底部操作区，统一处理状态栏内边距、返回、标题层级
2. **卡片**：`JmCard`（圆角、材质、press 反馈、内边距来自 token），替代各屏自己拼 `Card(` / `GlassSurface(`
3. **列表行**：`JmRow`（左图标/封面、主标题、次标题、右侧箭头/开关），统一行高、分隔、点击反馈

### 3.4 两端同源

桌面端不许再"照着 Android 重画一遍"：几何与色值必须来自同一份 token 定义（可以共享到 `shared` 的纯数据层，Compose 层各自渲染）。

## 3.5 已完成的第一批收敛（2.3.4.x）

| 动作 | 结果 |
| --- | --- |
| `JmSectionCard` | 设置页 `SettingCard` 与关于页 `InfoCard` 原是两份几乎一样的实现，现共用一份（标题 titleMedium、16dp 内边距、8dp 间距） |
| `JmCard` | 详情页 6 处「GlassSurface + 各自 padding」收敛为一种无标题卡片；内边距固定 Spacing.md，外层水平留白由列表统一给 |
| `JmInfoRow` | 两页的「标签 + 值」行合并；实心材质带 1px 分隔线，玻璃材质只靠间距——这条判断也只保留一处 |
| `DesignAuditTest` | UI 层出现颜色字面量、写死圆角或写死间距（`spacedBy(12.dp)` / `.padding(8.dp)`）即失败 |
| 间距 token 化 | Android UI 里写死间距清零；**桌面端 33 个文件、约 180 处**一次性间距全部换成 `Spacing`（2/4/6/8 → xxs/xs/sm，10/12 → md，14/16/18 → lg，20+ → xl/xxl） |
| `scripts/check-design.sh` | 两端静态检查：颜色、圆角、间距、动效字面量一次跑完，已全绿（白名单只留降级与物理弹簧文件） |
| `Radius.tiny` | 桌面细条/进度条（2–4dp）不再写死圆角 |
| 手写圆角清理 | 7 处（4 处 0dp → RectangleShape、Notices 10dp → Radius.sm、RealGlass 默认 16dp → Radius.glass） |

## 四、迁移顺序（按用户感知排序）

1. **默认风格切 Miuix**（已做）
2. **圆角与间距收敛**：把 38 处手写 `RoundedCornerShape` 换成 `Radius.*`；跑一遍截图对比
3. **卡片原语**：抽 `JmCard`，先替换设置页、关于页、详情页三处（用户最常看）
4. **列表行原语**：收藏/历史/搜索/分类四个列表统一行高与间距
5. **动效分档**：转场接 `JmSpring.page`、手势接速度继承（需真机验证）
6. **两端对齐**：桌面端复用 token，逐屏核对

## 五、收口证据（2026-12-05 验证）

| 检查 | 结果 |
| --- | --- |
| Android 编译 | `:app:compileFullDebugKotlin` 通过 |
| 桌面编译 | `:desktop:compileKotlin` 通过 |
| 单测 | 151 条，0 失败（含 `DesignAuditTest`、`MotionAuditTest`） |
| 两端设计检查 | `scripts/check-design.sh` 全绿（颜色/圆角/间距/动效） |
| 共享原语 | Android：`JmSectionCard`/`JmCard`/`JmInfoRow`；桌面：`JmSectionCard`/`JmInfoRow` |
| token 覆盖 | 色彩（语义色）、圆角（`Radius` 含 `tiny`/`glass`）、间距（4dp 栅格）、字阶（TypeScale）、层级（`GlassLevel`）、动效（`JmMotion` + `JmSpring` 四档）、反馈（临界阻尼按压、底栏速度继承） |

**已知仍可继续打磨**：阅读器的沉浸式表面、桌面详情/阅读页的个别自定义布局仍按页面写（间距已 token 化）；
页面转场的速度继承尚未做（Compose 的 AnimatedContent 不直接暴露初速度）。

## 六、判定标准（防止又回到"看着还行"）

1. `DesignAuditTest`：UI 层不允许出现 `Color(0x…)`（theme 与白名单除外）、不允许直接 `RoundedCornerShape(<数字>)`
2. 每个页面必须使用同一个页面骨架；新增页面不遵循就审查不过
3. 卡片/列表行只有两种实现（`JmCard` / `JmRow`），出现第三种就是回归
4. 动效只用 `JmMotion` / `JmSpring`，页面自写 `spring(` / `tween(` 报错
5. 桌面端每个界面元素在 Android 有对应 token 或组件
