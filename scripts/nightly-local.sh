#!/usr/bin/env bash
# 本机 nightly 构建（在 chroot 里跑）：Android tracer + Linux arm64 便携包 + Windows universal exe。
# Linux x64 交给 CI 的 x86_64 runner 出（本机是 arm64，跨架构要额外的 x64 运行时）。
# 用法：scripts/nightly-local.sh [输出目录]（默认 dist-nightly）
set -uo pipefail
# chroot 里 TMPDIR 可能指向不存在/不可执行的目录（/data/local/tmp 是宿主的）
export TMPDIR=/tmp
cd "$(dirname "$0")/.."
OUT=${1:-dist-nightly}
mkdir -p "$OUT"
V=$(grep -oE 'PRODUCT_VERSION = "[0-9.]+' app/build.gradle.kts | head -1 | grep -oE '[0-9.]+')
echo "nightly 版本：$V"
fail=0

echo "== 1/3 Android full tracer =="
# 镜像初始化脚本是宿主环境可选提供的（旧 chroot 里挂在 /mnt/home）；
# 没有就正常走仓库自己的仓库配置，不要让 nightly 因为少一个可选项直接失败。
INIT_ARGS=()
if [ -f /mnt/home/mirror-settings.init.gradle ]; then
  INIT_ARGS=(--init-script /mnt/home/mirror-settings.init.gradle)
fi
if /opt/gradle-9.8.0/bin/gradle --console=plain "${INIT_ARGS[@]}" -Pnightly :app:assembleFullTracer; then
  cp -f app/build/outputs/apk/full/tracer/*.apk "$OUT/"
else
  echo "Android 构建失败"; fail=1
fi

echo "== 2/3 Linux arm64 便携包 =="
if (cd desktop && ./scripts/package-linux.sh "$PWD/../$OUT"); then
  echo "Linux arm64 通过"
else
  echo "Linux arm64 失败"; fail=1
fi

echo "== 3/3 Windows universal exe =="
if (cd desktop && ./scripts/package-windows-universal-exe.sh "$PWD/../dist-win-universal"); then
  cp -f desktop/dist-win-universal/*.exe "$OUT/" 2>/dev/null || true
else
  echo "Windows 打包失败"; fail=1
fi

echo "== 汇总 =="
ls -lh "$OUT" | sed 's/^/  /'
( cd "$OUT" && sha256sum * > SHA256SUMS.txt && echo "  SHA256SUMS.txt 已生成" )
[ "$fail" -eq 0 ] && echo "nightly 完成" || echo "nightly 有失败项"
exit "$fail"
