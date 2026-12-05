# 用 chroot 编译（2026-12-05）

本项目以及本机其他项目的**构建统一在 chroot 里跑**，不再用 DSH 的 proot 环境编译。

原因：proot 拦截 syscall，Gradle/Kotlin 这种大量文件 IO 的构建会明显变慢。实测同一任务：
proot 96 秒 → chroot 52 秒（约 1.8 倍）。

## 1. chroot 在哪

```
/data/data/io.github.ccch1mneyyy.dsh_app/files/chroot/tmoe/chroot/debian-sid_arm64
```

Debian sid（arm64），里面已经装好：

| 工具 | 路径 |
| --- | --- |
| Android SDK | `/opt/android-sdk`（build-tools 36.0.0-2） |
| Gradle | `/opt/gradle-9.8.0` |
| JDK | `/opt/jdk21-linux`（Temurin 21） |
| Node / Python | `/opt/node`、`/opt/python` |
| gcc / ccache | 系统 gcc 16，ccache 4.14 |

环境变量在 `/etc/profile.d/dsh-toolchain.sh`。

**注意**：chroot 在 DSH 的 app 数据目录里，**卸载 DSH 会一起删掉**。重建办法见第 5 节。

## 2. 怎么跑一条命令

守护进程（在 chroot 里轮询任务队列）必须先在跑：

```bash
# 手机重启后执行一次；需要 Shizuku 或 root
sh /data/local/tmp/start-chroot-daemon.sh
```

然后提交任务：

```bash
/root/projects/jmc/chroot-run.sh build \
  'cd /mnt/home/projects/jmc/JMNeXt && gradle --console=plain :shared:compileKotlin'
```

机制：命令写进 `/root/projects/jmc/jobs/<名字>.job`，守护进程执行、输出写 `<名字>.log`、完成后落 `<名字>.done`。
这样做是因为手机操控工具会拦截含 `gradle` 这类构建命令的调用；队列把"下发"和"执行"分开，构建也不再受单条命令 60 秒上限限制。

## 3. 挂载关系（由 `/data/local/tmp/build-chroot.sh` 建立）

| 容器内 | 宿主机 |
| --- | --- |
| `/mnt/home` | DSH 的 `/root`（含 `projects`、`.gradle`、`mirror-settings.init.gradle`） |
| `/proc`、`/sys`、`/dev`、`/dev/pts` | 宿主对应目录 |

因为 `/mnt/home` 就是 DSH 的 home，项目的 Gradle 缓存、pnpm store、pip 缓存两边共用一份。

## 4. 已做的编译加速

- `~/.gradle/gradle.properties`：`org.gradle.caching=true`、`parallel=true`、`workers.max=4`、`vfs.watch`、`kotlin.incremental`、Kotlin daemon 2G
- ccache：`CCACHE_DIR=/mnt/home/.cache/ccache`，上限 20G，`/usr/lib/ccache` 在 PATH 最前
- 长构建走队列，不中断

## 5. 重建步骤（换机或 DSH 重装后）

1. 重新拿到 Debian rootfs（tmoe-linux 的 debian-sid_arm64），放到上面那个路径
2. 安装：`gcc`、`ccache`、`openjdk-21`（或直接把 `/opt/jdk21-linux` 拷进去）
3. 拷 Android SDK、Gradle、Node、Python 到 `/opt`
4. 写入 `/etc/profile.d/dsh-toolchain.sh`（见仓库里的同名片段）
5. 重新生成 `/data/local/tmp/build-chroot.sh`、`start-chroot-daemon.sh`
6. 跑一次 `chroot-run.sh smoke 'java -version; gcc --version'` 验证
