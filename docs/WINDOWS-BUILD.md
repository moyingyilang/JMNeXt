# 在 Windows 上构建 JMNeXt

这份文档来自一次真实的 Windows 构建记录（2026-11-27，Gradle 9.8.2 + AGP 9.4.1，
78 个任务、11 分 47 秒、产物 25.61 MB）。记下来是因为四个坑全都会让新手卡一整天。

## 一、先解决 clone

仓库 `desktop/` 目录里曾经混进过一个**文件名含控制字符**的文件（`dc4d10c` 引入，
是个一次性误操作留下的垃圾），NTFS 无法表示这种名字，`git clone` 在 checkout 阶段
直接失败：`error: invalid path`。

该文件已在 HEAD 移除。**新克隆不受影响**；如果你 checkout 到 `dc4d10c` 及更早的
提交，仍会踩到，绕法是：

```bash
git clone <repo> && cd JMNeXt
git checkout HEAD -- . ':(exclude)desktop'
# 或只 checkout 需要的提交
```

## 二、Gradle 版本：不要用 wrapper 里那个

`gradle/wrapper/gradle-wrapper.properties` 现已指向 9.8.0。此前是 9.0.0，
AGP 9.4.1 要求 **≥ 9.6.0**，用 wrapper 会直接报：

```
Minimum supported Gradle version is 9.6.0. Current version is 9.0.0.
```

Windows 上要么用本地安装的 Gradle 9.8.x，要么让 wrapper 下载（见下一条）。

## 三、镜像：国内网络下必须换

实测直接连官方源会握手失败，且报错形式各不相同：

| 源 | 现象 |
| --- | --- |
| `repo.maven.apache.org` | `Remote host terminated the handshake` |
| `plugins.gradle.org` | 同上 |
| `services.gradle.org`（wrapper 下载） | 卡 10 秒后超时，有时 120 秒 |

做法是把仓库换到阿里云镜像，**只改本地、不提交**：

```kotlin
// settings.gradle.kts（本地临时改动，不要提交）
pluginManagement {
    repositories {
        maven("https://maven.aliyun.com/repository/gradle-plugin")
        maven("https://maven.aliyun.com/repository/google")
        maven("https://maven.aliyun.com/repository/public")
        google()
        mavenCentral()
    }
}
```

wrapper 的 `distributionUrl` 若下载不下来，可以先手动下载
`gradle-9.8.0-bin.zip` 放进 `~/.gradle/wrapper/dists/` 对应目录，或用本地 Gradle。

## 四、aapt2：仓库不再写死 Termux 路径

以前的 `gradle.properties` 把 aapt2 覆盖写死成：

```
android.aapt2FromMavenOverride=/data/data/com.termux/files/home/android-sdk/build-tools/35.0.1/aapt2
```

在 Windows 上这行必然失败：路径不存在，`assemble` 直接崩。

现在这份文件里**不再有**这行；需要覆盖的机器（Termux / aarch64）把它放进机器级配置：

```bash
# ~/.gradle/gradle.properties（不随仓库分发）
android.aapt2FromMavenOverride=/path/to/build-tools/35.0.1/aapt2
```

Windows 与 x86_64 机器什么都不用做，AGP 会从 Maven 取自己的 aapt2。
注意：一旦从 Maven 取了 aapt2，`compileFullDebugNavigationResources` 这类任务需要
`aapt2-<agp 版本>-linux.jar` 在 Gradle 缓存里；离线构建前先联网跑一次让缓存落地。

## 五、产物命名（与版本规则一致）

```
JMNeXt-2.3.0_android.universal.full.debug.apk
JMNeXt-2.3.0_android.universal.lite.debug.apk
```

`versionName` 是 `2.3.0+android.universal.full.debug`，`versionCode` 由公式得出。
规则见 [release-process.md](release-process.md)。

## 六、验证清单

- `aapt2 dump badging` 看 package、versionName、compileSdk/minSdk/targetSdk
- 安装后确认「关于」页版本号与 APK 名一致
- 桌面端在 Windows 上另走 `desktop/` 的打包脚本，不在本文范围
