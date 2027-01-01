# JMNeXt

[![Nightly 下载](https://img.shields.io/badge/nightly-%E6%AF%8F%E6%97%A5%E6%9E%84%E5%BB%BA-2ea44f?logo=github)](https://github.com/moyingyilang/JMNeXt/releases/tag/nightly)

JMComic 的第三方客户端，Kotlin + Compose 写的。Android 是主项目，桌面端（Linux / Windows）从 Android 移植出去，两边共用一个 `shared` 数据层。

起因很简单：官方客户端的广告和推荐位太吵，桌面端又没有。顺手也想拿 Compose Multiplatform 练个手，于是就变成了现在这样。

## 维护阶段（2026-12 起）

**JMNeXt 从 2026-12 起进入维护阶段。** 功能新增会明显放慢，之后以修 bug、跟协议、修界面细节为主；
不保证发版频率，也不承诺路线图。

激进的数据结构演进（多内容源统一、跨源收藏/历史、能力位等）**转到 [MultiComiX](https://github.com/moyingyilang/MultiComiX)** ——
它是 JMNeXt 的衍生/继承项目：沿用同一套界面、主题与组件（同一作者、同一许可证 AGPL-3.0），
但数据层从"单源"走向"多源可插拔"。JMNeXt 这边**不引入多源架构**，保持单源、稳定优先。

两边的关系是"接棒"而不是"替代"：JMNeXt 继续按现有形态维护与发布；想要多源、想试新数据结构去 MultiComiX。

## 能干什么

- 看：阅读页、章节切换、预取、横翻与纵滚，图片反切片还原
- 找：首页分区、分类、周刊、随机、标签、画师作品库；搜索支持排序、检索字段、年月筛选、历史与热门
- 账号：登录、注册、找回密码。不登录也能浏览和阅读
- 存：收藏夹、追更、历史。进度以本地为主，也能通过 WebDAV 同步到你自己的网盘
- 说：评论、点赞、通知（未读角标、标记已读）
- 挡：关键词 / 标签 / 分类三类屏蔽，命中就从列表里消失
- 换皮：四套风格（Nexio / Miuix / FlatBlur / Material），背景可以是渐变、本地图或在线壁纸；lite 只保留 Miuix / Material

桌面端形态上有点不一样：左侧常驻导航、顶栏常驻账号状态、方向键和 PageUp/PageDown 翻页。

## 下载

都在 [Releases](https://github.com/moyingyilang/JMNeXt/releases)。附件名统一为
`JMNeXt-<版本>_<平台>.<架构>[.<类型>].<扩展名>`，每个版本 18 个附件：

- Android：`_android.universal.{full,lite}.{release,tracer}.apk`（4 个；`release` 是正式包，`tracer` 是同代码不混淆的排障包，可并存）
- Linux：`_linux.{arm64,x86_64}.standard.{AppImage,deb,rpm,tar.gz}`（8 个）
- Windows：`_windows.{arm64,x64}.{zip,exe}`、`_windows.universal.exe`（5 个）
- `SHA256SUMS.txt`（1 个）

Linux 便携包：

```bash
tar xzf JMNeXt-2.3.1_linux.arm64.standard.tar.gz && ./bin/jmnext
```

deb、rpm、AppImage：

```bash
sudo dpkg -i JMNeXt-2.3.1_linux.arm64.standard.deb && jmnext
sudo rpm -i JMNeXt-2.3.1_linux.arm64.standard.rpm && jmnext
chmod +x JMNeXt-2.3.1_linux.arm64.standard.AppImage && ./JMNeXt-2.3.1_linux.arm64.standard.AppImage
```

AppImage 提示缺 `libfuse.so.2` 时加 `--appimage-extract-and-run`。运行时要有图形环境和 OpenGL，纯无头环境会在建窗口那步失败——这是 Compose Desktop 的脾气，不是本项目的问题。

Windows 解压后双击 `jmnext.bat`，或者直接双击单体 exe。包里自带 JRE，不用另装 Java。

Android 装上就能用。`full` 和 `lite` 的包名不同，可以同时装；数据不共享，这点是故意的。

## 里程碑

按真实发布记录整理，细节见 [CHANGELOG.md](CHANGELOG.md)。

| 时间 | 版本 | 里程碑 |
| --- | --- | --- |
| 2026-10 | 1.1.2 | 漫画侧功能与官方客户端对齐（首个合并的 PR） |
| 2026-10-25 | 2.2.0 | **动效体系化**：时长/曲线收成 token，尊重系统"减少动画"；跟随官方 2.1.12 协议 |
| 2026-11-14 | 2.3.0 | **双端多语言**：安卓全文案迁入字符串资源，新增 6 个语言；桌面端七语言 |
| 2026-11 | 2.3.1 / 2.3.2 | 搜索语法、屏蔽命中就地移除、双端分享/复制 |
| 2026-12-06 | 2.4.0 | **内置下载器 + 下载页**、整部包格式处理、首页 Bento、hero 视差、分组列表 |
| 2026-12-08 | 2.5.0 | **标签采集**：默认关闭，只上传作品 id + 标签原文 + 随机去重码 |
| 2026-12-13 | 2.5.1 | 标准化桌面打包（18 件资产）；修 2.5.0 启动崩溃（R8 strip Room 构造） |
| 2026-12-13 | 2.6.0 | **增强标签库**（标签显示中文名）与**按本子号屏蔽** |
| 2026-12-13 | 2.6.1 | 错误提示说人话、数字缩写、阅读页副标题、桌面端非中文默认英文（回应 AppImage 目录收录 PR） |
| 2026-12 | 2.6.1.1 / 2.6.1.2 / 2.6.1.3 / 2.6.2 / 2.6.3 | 修玻璃栏发雾、详情 hero、页面转场改滑移、去掉预测性返回窗口缩小动画、动效令牌化；修横向翻页手势冲突；下载提示主题化并跟随官方 2.1.15；自定义主页、按角色/IP 相关推荐、右缘左滑评论 |
| 2027-01 | 2.6.4 | 对齐官方 2.1.17 客户端协议（Tokenparam）；官方站内信问卷不跟 |
| **2026-12** | — | **转入维护阶段**；数据结构演进转入衍生项目 [MultiComiX](https://github.com/moyingyilang/MultiComiX) |

## 赞助支持

如果这个项目对你有帮助，可以通过爱发电支持维护：

https://ifdian.net/a/luyaoqisen6173

也欢迎从[个人主页的支持页](https://moyingyilang.github.io/support/)了解项目与赞赏方式。目前主要成本是 DSH（DeepSeek Harness）的使用费用；赞助完全自愿，不影响任何功能，也不承诺固定更新节奏。项目仍以 AGPL-3.0 开源，不接受定制破解或任何侵犯第三方权利的内容。

## 哪些没做完、哪些没验证

- 首页的「连载更新表」（按类型和星期筛）还没做
- Windows arm64 的包没在真机跑过
- 界面观感和启动图标没有逐机型核对
- 点赞、标记已读、评论这些写操作，只确认到「接口返回什么就显示什么」，账号里到底生效没有，没核对
- 桌面端十几个包只验了产物形态，我一个都没实际运行过

架构和构建那堆细节写得比这里细，见 [docs/STATE.md](docs/STATE.md)；不过那份是 1.9.x 时期写的快照，看的时候留个心眼。

以上是**截至进入维护阶段**的状态；之后新功能会慢很多，多源方向的功能不在这里做，见 [MultiComiX](https://github.com/moyingyilang/MultiComiX)。

## 怎么编

需要 JDK 21 和 Gradle 9。仓库根只管 Android 和 shared，桌面端是独立的 Gradle 构建：

- `app/`：Android 主项目，full / lite 两个变体
- `shared/`：两端共用的数据层（网络、DTO、prefs、屏蔽规则）
- `desktop/`：Compose Multiplatform 桌面端

`desktop/` 用 `kotlin.srcDir("../shared/src/main/kotlin")` 直接吃 shared 的源码，所以不需要 Android SDK，代价是 shared 会被编两遍。好处是桌面端能在纯 JVM 上编过，这本身就说明数据层没偷偷依赖 Android。

日常出 Android 包：

```bash
./scripts/build-fast.sh apk       # 先 check 再出包，默认离线
```

桌面端的打包脚本在 `desktop/scripts/`，四个平台各一个，Windows 的 exe 需要先有对应的 fat jar。

构建慢在哪、哪些开关试过没用，写在 [docs/BUILD-SPEED.md](docs/BUILD-SPEED.md)。

## 版本
## 语言 / Languages

这几门是我们自己在维护的：

| 语言 | 目录 | 说明 |
| --- | --- | --- |
| 简体中文 | `values/` | 默认，其余语言的基准 |
| 繁体中文（台湾） | `values-zh-rTW/` | 由脚本从简中生成，词表覆盖过 |
| 繁体中文（香港） | `values-zh-rHK/` | 同上，用 `s2hk` |
| English | `values-en/` | 人工译，`i18n/translations/en.tsv` |
| 日本語 | `values-ja/` | 人工译，`i18n/translations/ja.tsv` |
| Русский | `values-ru/` | 人工译，`i18n/translations/ru.tsv` |
| 한국어 | `values-ko/` | 人工译，`i18n/translations/ko.tsv` |

英日俄韩四门是我译的，**没过母语者眼**。哪句读着别扭，直接改 `i18n/translations/<代码>.tsv` 再跑一遍生成脚本，比改 XML 省事。

其余语言欢迎你翻。步骤就三步：

1. 复制 `i18n/translations/en.tsv` 成 `<你的语言代码>.tsv`，逐行把值换成译文。键别动，`%1$s`、`%2$d` 这类占位符和 `\n` 也照抄
2. `./scripts/i18n-from-tsv.sh <代码>` 生成 `values-<代码>/strings.xml`；TSV 少键或多键会直接拒绝，不会产出半份翻译
3. `./scripts/i18n-check.sh` 确认键和占位符都对齐，然后提 PR

语言代码按 Android 的规矩写：`de`、`fr`、`es`、`pt-BR`（地区要带 `r` 前缀，脚本会自动处理）。细节在 [docs/I18N.md](docs/I18N.md)。

翻译一门语言大约 544 条，建议先翻界面主路径（底部导航、我的、设置、详情、阅读器），长文案可以留中文，缺的键会回落到简中。



跟官方客户端版本走。官方 2.1.17 对应我们的 2.6.4：客户端上报版本（Tokenparam）对齐到 2.1.17；官方 2.1.16 新增的站内信问卷不跟（我们只做漫画）。

有更新就两端一起出包，版本号保持一致——哪怕这次只改了 Android。这条是硬性要求，写在发版手册里。

（维护阶段这条不变：改了什么仍然两端一起发；只是"有多少要改"变少了。）

逐版本细节见 [CHANGELOG.md](CHANGELOG.md)。

## 文档

| 文档 | 一句话 |
| --- | --- |
| [CHANGELOG](CHANGELOG.md) | 每个版本改了什么、没验证什么 |
| [docs/BUILD-SPEED.md](docs/BUILD-SPEED.md) | 构建实测数字与日常用法 |
| [docs/RELEASE-RUNBOOK.md](docs/RELEASE-RUNBOOK.md) | 发版步骤与踩过的坑 |
| [docs/OFFICIAL-PARITY.md](docs/OFFICIAL-PARITY.md) | 跟官方版本的对齐记录 |
| [docs/PARITY-AUDIT.md](docs/PARITY-AUDIT.md) | Android 与桌面端的功能缺口审计 |
| [docs/VIRTUAL-DISPLAY.md](docs/VIRTUAL-DISPLAY.md) | 虚拟屏抓帧与隔离截图 |
| [docs/branding/README.md](docs/branding/README.md) | 图标与关于页素材的设计说明 |

## 致谢

界面与数据层的实现离不开 Kotlin、Compose、Skiko 这些上游。官方客户端提供协议，社区库里的一些 PR 帮我们对齐过版本号，见 [docs/ACKNOWLEDGEMENTS.md](docs/ACKNOWLEDGEMENTS.md)。

## 许可

AGPL-3.0-only。禁漫、JMComic 及相关内容的权利归权利人所有；本项目与官方无关，只是另一份客户端实现。
