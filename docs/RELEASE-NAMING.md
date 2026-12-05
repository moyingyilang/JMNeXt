# Release 命名规范（2026-12-02 定）

本文是**现状盘点 + 标准 + 迁移策略**。以后发版照「标准」执行，历史 release 不做文件名重传（原因见最后一节）。

## 一、现状盘点（截至 v2.3.2，共 60 个 release）

命名经历过四代，彼此完全不兼容：

| 世代 | 版本范围 | 资产名示例 | 问题 |
| --- | --- | --- | --- |
| A | 1.1.x–1.9.x | `jmcomic-next-1.9.153-linux-aarch64-portable.tar.gz` | 项目名还是 `jmcomic-next`，与现在的 `JMNeXt` 不一致 |
| B | 2.0.x | `jmnext-2.0.0-1.aarch64.rpm`、`JMNeXt-2.0.0.apk`、`jmnext_2.0.0_amd64.deb` | 同一版里 `jmnext` / `JMNeXt` 混用，分隔符 `-` 与 `_` 混用 |
| C | 2.1.x–2.3.2 | `Android-full-2.1.9.apk`、`Linux-aarch64-2.1.9.deb`、`Windows-universal-2.1.9.exe` | 平台名前缀、版本号放中间，与 Android 侧 `JMNeXt-` 前缀不一致；debug 包也进正式 release |
| D | 2.3.3（草稿，已撤） | `JMNeXt-2.3.3_android.universal.full.release.apk`、`Linux-x86_64-2.3.3.tar.gz` | Android 规范了，Linux/Windows 仍是旧样式，一版之内就有三种风格 |

release **标题**同样混乱，四种写法并存：

- `JMNeXt 2.3.1`、`JMNeXt 2.2.2`（带项目名）
- `2.3.2`、`2.1.8`（只有版本号）
- `2.3.0 — 桌面端七语言`（版本号 + 破折号描述）
- `1.4.1 · 阅读页专项：…`（版本号 + 间隔号描述）

**预发布标记**：1.9.x 全部正确标了 pre-release；2.x 没有预发布，全部直发。

**校验文件**：从 2.3.1 起才有 `SHA256SUMS.txt`，更早没有。

## 二、标准

### 1. tag

```
v<主>.<次>.<修订>[.<修复>]
例：v2.3.3、v2.3.3.1
```

- 只允许数字与点，不带 `release-` 前缀、不带构建元数据（`+sha…` 不进 tag）
- tag 与 `PRODUCT_VERSION` 必须一致，构建脚本里会校验

### 2. release 标题

```
JMNeXt <版本>
例：JMNeXt 2.3.3.1
```

- 不再把一句话描述塞进标题；描述放正文第一行（正文本来就以概述开头）
- 预构建/实验版：`JMNeXt <版本> (prebuild)`，并勾选 pre-release

### 3. 资产名

统一格式：

```
JMNeXt-<版本>_<平台>.<架构>[.<类型>].<扩展名>
```

| 产物 | 名称 |
| --- | --- |
| Android full release | `JMNeXt-2.3.3.1_android.universal.full.release.apk` |
| Android lite release | `JMNeXt-2.3.3.1_android.universal.lite.release.apk` |
| Android full tracer | `JMNeXt-2.3.3.1_android.universal.full.tracer.apk` |
| Android lite tracer | `JMNeXt-2.3.3.1_android.universal.lite.tracer.apk` |
| Linux arm64 便携包 | `JMNeXt-2.3.3.1_linux.arm64.standard.tar.gz` |
| Linux x86_64 便携包 | `JMNeXt-2.3.3.1_linux.x86_64.standard.tar.gz` |
| Windows x64 压缩包 | `JMNeXt-2.3.3.1_windows.x64.zip` |
| Windows x64 单体 | `JMNeXt-2.3.3.1_windows.x64.exe` |
| Windows arm64 压缩包 | `JMNeXt-2.3.3.1_windows.arm64.zip` |
| Windows arm64 单体 | `JMNeXt-2.3.3.1_windows.arm64.exe` |
| Windows 通用单体 | `JMNeXt-2.3.3.1_windows.universal.exe` |
| 校验文件 | `SHA256SUMS.txt`（固定名字，内含全部资产） |

规则细节：

- 平台名全小写：`android` / `linux` / `windows`
- 架构名用 `.` 分隔：`arm64` / `x86_64` / `x64` / `universal`
- 版本块与平台块之间用 `_` 分隔，其余用 `.`
- 不带 `debug` / `dev` 字样进正式 release；debug 包只进 Actions artifact
- 每版必须有 `SHA256SUMS.txt`，内容覆盖该版全部包

### 4. 发布形态

| 通道 | tag | pre-release | 位置 |
| --- | --- | --- | --- |
| 正式版（功能/修订） | `v<主.次.修订>`（三段） | 否 | Release |
| 正式版（修复） | `v<主.次.修订.修复>`（四段） | 否 | Release |
| 预构建/实验 | 同版号，第四段 +1 | 是 | Release |
| nightly | rolling tag `nightly`（版本号 = `nightly-<UTC时间戳>-<短哈希>`） | 是 | Release（入口由 README 徽章导向） |

- **可变长度 semver**：正常发布用三段（`2.4.0`）；只有在已发布版本上做修复才加第四段（`2.3.3.1`）。
  这是有意的——三段一眼能看出"这是常规版本"，四段则表示"这是补丁"。
- 同一版本要重打（内容更新但版本不变），用第四段 +1，**不覆盖已发布的包**（覆盖会改变校验值，用户无法比对）
- versionCode 对缺省第四段按 0 计算（`2.4.0` → `2040000`，`2.4.0.1` → `2040001`），升级方向单调不回退
- 草案（draft）不对外可见，可放心反复构建

### 4.1 产物矩阵：正式版与 nightly 不同

| 通道 | 产物 |
| --- | --- |
| 正式版 | **全矩阵**：Android 4 个（full/lite × release/tracer）、Linux aarch64 4 个 + Linux x86_64 4 个、Windows 5 个（x64/arm64 的 zip+exe、universal exe） |
| nightly | **只出 3 个**：Android full tracer APK、Linux aarch64 便携包 tar.gz、Windows universal exe |

早期有一次把「三件」当成了正式版的矩阵，导致 2.3.3.0 只发了三件——正式版必须全矩阵，三件是 nightly 的规格。

### 5. 正文

固定结构，顺序不变：

1. 一句话概述（这版干了什么）
2. `## 新增` / `## 变更` / `## 修复` / `## 升级注意`（没有的段落整段删掉）
3. `## 产物` 表格（与资产名逐一对得上）
4. 校验值指向 `SHA256SUMS.txt`

## 三、迁移策略

**历史 release 不改资产名。** 理由：改名必须重新上传，旧的下载链接会全部失效，而历史包对用户仍有比对价值（尤其 `SHA256SUMS.txt` 里记录的校验值）；60 个 release、上百个附件，重传成本远大于收益。

只在两处做「可逆的元数据修正」：

1. 把 2.x 里标题只剩版本号的（如 `2.3.2`）统一成 `JMNeXt 2.3.2`——标题不是链接的一部分，改动零风险
2. 把标题里的一句话描述移到正文首行（仅当正文没有重复时）

**从 2.3.3.1 起**，新产出一律按本规范，脚本内置校验。

## 四、校验

`scripts/check-release-naming.sh <tag>` 会检查：

- tag 格式符合 `v<2-4 段数字>`
- release 标题等于 `JMNeXt <版本>`（预构建允许后缀 ` (prebuild)`）
- 每个资产的名称符合上表格式之一
- 存在 `SHA256SUMS.txt`，且列出的文件与资产一一对应
