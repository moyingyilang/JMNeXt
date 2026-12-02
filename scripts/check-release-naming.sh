#!/usr/bin/env bash
# 校验某个 release 是否符合 docs/RELEASE-NAMING.md 的规范。
#   ./scripts/check-release-naming.sh v2.3.3.1
set -uo pipefail
cd "$(dirname "$0")/.." || exit 1
TAG=${1:?用法: check-release-naming.sh <tag>}
REPO=moyingyilang/JMNeXt
bad=0
say() { printf '%s\n' "$*"; }
fail() { say "  ✗ $*"; bad=1; }

# 1) tag 形如 v2.3.3 或 v2.3.3.1
if [[ "$TAG" =~ ^v[0-9]+\.[0-9]+\.[0-9]+(\.[0-9]+)?$ ]]; then
    say "✓ tag 格式：$TAG"
else
    fail "tag 不合规：$TAG（应为 v主.次.修订[.修复]）"
fi
VER=${TAG#v}

# 2) 标题：JMNeXt <版本>[ (prebuild)]
info=$(gh release view "$TAG" --repo "$REPO" --json name,isPrerelease,assets 2>/dev/null) || { fail "取不到 release $TAG"; exit 1; }
TITLE=$(printf '%s' "$info" | python3 -c 'import json,sys;print(json.load(sys.stdin)["name"])')
if [ "$TITLE" = "JMNeXt $VER" ] || [ "$TITLE" = "JMNeXt $VER (prebuild)" ]; then
    say "✓ 标题：$TITLE"
else
    fail "标题不合规：$TITLE（应为 JMNeXt $VER 或加 (prebuild)）"
fi

# 3) 资产名 + SHA256SUMS
ASSETS=$(printf '%s' "$info" | python3 -c 'import json,sys;[print(a["name"]) for a in json.load(sys.stdin)["assets"]]')
ALLOWED='^JMNeXt-[0-9.]+_(android\.universal\.(full|lite)\.(release|tracer)\.apk|linux\.(arm64|x86_64)\.standard\.(tar\.gz|deb|rpm|AppImage)|windows\.(x64|arm64|universal)\.(zip|exe))$|^SHA256SUMS\.txt$'
while IFS= read -r a; do
    [ -n "$a" ] || continue
    if [[ "$a" =~ $ALLOWED ]]; then say "  ✓ $a"; else fail "资产名不合规：$a"; fi
done <<< "$ASSETS"
grep -qx 'SHA256SUMS.txt' <<< "$ASSETS" || fail "缺少 SHA256SUMS.txt"

exit $bad
