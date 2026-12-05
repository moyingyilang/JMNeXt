#!/usr/bin/env bash
# CI 交叉打 Linux arm64 便携包（跑在 x86_64 runner 上）。
# 思路：fatJar 选 arm64 的 skiko 原生库（jar 本身跨平台），再配一份 aarch64 Temurin JRE，
# 用 run.sh 启动；不打 deb/rpm/AppImage —— 那些的架构写在包元数据里，交叉打不划算。
set -euo pipefail
export TMPDIR=/tmp
cd "$(dirname "$0")/../desktop"
OUT_DIR=${1:-"$PWD/../dist-nightly"}
mkdir -p "$OUT_DIR"
V=$(grep -oE '[0-9]+\.[0-9]+\.[0-9]+(\.[0-9]+)?' src/main/kotlin/com/jmnext/desktop/Version.kt | tail -1)
GRADLE=${GRADLE:-gradle}

echo "== fatJar（linux-arm64）=="
"$GRADLE" --no-daemon --console=plain fatJar -Ptarget=linux-arm64 >/dev/null
JAR=build/libs/jmnext-linux-arm64.jar
[ -f "$JAR" ] || { echo "找不到 $JAR"; exit 1; }

W=$(mktemp -d); trap 'rm -rf "$W"' EXIT
mkdir -p "$W/jmnext/bin"
cp "$JAR" "$W/jmnext/jmnext.jar"

echo "== aarch64 JRE =="
JRE="$W/jre.tar.gz"
for url in \
  "https://mirrors.tuna.tsinghua.edu.cn/Adoptium/21/jre/aarch64/linux/OpenJDK21U-jre_aarch64_linux_hotspot_21.0.9_10.tar.gz" \
  "https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.9%2B10/OpenJDK21U-jre_aarch64_linux_hotspot_21.0.9_10.tar.gz"; do
  echo "  尝试 $url"
  curl -fsSL --retry 3 -o "$JRE" "$url" && break || true
done
mkdir -p "$W/jre-extract"
tar -xzf "$JRE" -C "$W/jre-extract"
# 目标目录不能预先存在，否则 mv 会把它套一层（runtime/jdk-…/bin）
mv "$W"/jre-extract/*/ "$W/jmnext/runtime"
[ -x "$W/jmnext/runtime/bin/java" ] || { echo "JRE 解压后没有 bin/java"; exit 1; }

cat > "$W/jmnext/bin/jmnext" <<'LAUNCH'
#!/bin/sh
DIR=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
exec "$DIR/runtime/bin/java" -XX:+DisableAttachMechanism -Dfile.encoding=UTF-8 \
  -cp "$DIR/jmnext.jar" com.jmnext.desktop.MainKt "$@"
LAUNCH
chmod +x "$W/jmnext/bin/jmnext"

tar -czf "$OUT_DIR/JMNeXt-${V}_linux.arm64.standard.tar.gz" -C "$W/jmnext" .
echo "  $(ls -lh "$OUT_DIR/JMNeXt-${V}_linux.arm64.standard.tar.gz" | awk '{print $5}')"
