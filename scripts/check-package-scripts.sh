#!/usr/bin/env bash
# 检查打包脚本是否还在用**旧一代产物命名**。
#
# 背景：桌面端资产命名经历过好几代（见 docs/RELEASE-NAMING.md）。2.5.1 发版时发现
# `package-windows-arm64-x.sh` 仍产出 `Windows-arm64-<版本>.zip`、`package-linux-universal.sh`
# 还在找 `Linux-aarch64-<版本>.tar.gz`——脚本本身能跑，只是名字对不上规范，一不留神就会
# 打出「看着像成品、命名全错」的包。这两个脚本已删，这个检查防止同类写法再长回来。
#
# 判定：以下旧名字只应出现在 docs/ 与历史记录里，不应出现在任何可执行脚本中。
#   Linux-aarch64-<v>、Linux-x86_64-<v>、Linux-universal-<v>、
#   Windows-x64-<v>、Windows-arm64-<v>、Windows-universal-<v>
#
# 用法：scripts/check-package-scripts.sh   退出码 0 = 干净，1 = 有命中
set -uo pipefail
cd "$(dirname "$0")/.." || exit 1

PATTERN='(Linux-(aarch64|x86_64|universal)|Windows-(x64|arm64|universal))-[^ "\x27]*\$?\{?V'
bad=0

while IFS= read -r hit; do
  echo "  ✗ $hit"
  bad=1
done < <(grep -rnE "$PATTERN" \
           --include='*.sh' \
           desktop/scripts tools/buildkit scripts 2>/dev/null)

if [ "$bad" = 0 ]; then
  echo "✓ 打包脚本命名：全部使用现行规范（JMNeXt-<版本>_<平台>.<架构>[.<类型>].<扩展名>）"
else
  echo "有脚本仍在产出旧命名，按 docs/RELEASE-NAMING.md 改成标准名后再打包"
fi
exit "$bad"
