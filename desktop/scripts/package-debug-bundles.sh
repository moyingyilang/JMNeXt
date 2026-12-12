#!/bin/bash
# 从已打好的标准包里生成 4 个调试包：内容相同，多一个 debug.sh / debug.bat。
# 调试包不是重新编译，只是把 JMNEXT_VERBOSE=1 写进启动脚本，方便用户抓日志。
set -eu
cd "$(dirname "$0")/.." || exit 1
V=$(grep -oE '[0-9]+\.[0-9]+\.[0-9]+(\.[0-9]+)?' src/main/kotlin/com/jmnext/desktop/Version.kt | tail -1)
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT

for a in aarch64 x86_64; do
  case $a in
    aarch64) src="dist/JMNeXt-${V}_linux.arm64.standard.tar.gz";  out="dist";  name="linux.arm64.standard" ;;
    *)       src="dist-x64/JMNeXt-${V}_linux.x86_64.standard.tar.gz"; out="dist-x64"; name="linux.x86_64.standard" ;;
  esac
  [ -f "$src" ] || { echo "  跳过：缺 $src"; continue; }
  rm -rf "$T/l"; mkdir -p "$T/l"; tar xzf "$src" -C "$T/l"
  cat > "$T/l/debug.sh" <<'EOF'
#!/bin/sh
# 带详细日志启动：日志同时打到终端与 debug.log
cd "$(dirname "$0")" || exit 1
JMNEXT_VERBOSE=1 ./bin/jmnext "$@" 2>&1 | tee debug.log
EOF
  chmod +x "$T/l/debug.sh"
  ( cd "$T/l" && tar czf "/tmp/JMNeXt-${V}_$name.debug.tar.gz" . )
  mv "/tmp/JMNeXt-${V}_$name.debug.tar.gz" "$out/"
  echo "  $name 调试包完成"
done

for a in x64 arm64; do
  case $a in
    x64)   src="dist-win64/JMNeXt-${V}_windows.x64.zip";   out="dist-win64" ;;
    *)     src="dist-win/JMNeXt-${V}_windows.arm64.zip";   out="dist-win" ;;
  esac
  [ -f "$src" ] || { echo "  跳过：缺 $src"; continue; }
  rm -rf "$T/w"; mkdir -p "$T/w"; unzip -q "$src" -d "$T/w"
  first=$(ls "$T/w" | head -1)
  if [ -d "$T/w/$first" ] && [ "$(ls "$T/w" | wc -l)" = "1" ]; then base="$T/w/$first"; else base="$T/w"; fi
  printf '@echo off\r\ncd /d "%%~dp0"\r\nset JMNEXT_VERBOSE=1\r\nruntime\\bin\\java.exe -cp "jmnext.jar;skiko-windows-%s.jar" com.jmnext.desktop.MainKt > debug.log 2>&1\r\ntype debug.log\r\npause\r\n' "$a" > "$base/debug.bat"
  ( cd "$T/w" && zip -qr "$(cd "$OLDPWD" >/dev/null; pwd)/$out/JMNeXt-${V}_windows.$a.debug.zip" . )
  echo "  Windows $a 调试包完成"
done
