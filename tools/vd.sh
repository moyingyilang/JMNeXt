#!/data/data/com.termux/files/usr/bin/bash
# SPDX-License-Identifier: MPL-2.0
#
# 虚拟显示器的安全操作封装：建、看、截、点。
#
# 为什么需要它：`input -d` 不做校验 —— `input -d 999 tap 10 10` 也返回 0。
# 目标 id 写错或换算错时，点击会**直接落到主屏**。这个脚本的原则是：
# 任何一步对不上就退出，绝不回落到 display 0。
set -uo pipefail

OVERLAY_SETTING=global/overlay_display_devices
SPEC=${VD_SPEC:-1280x800/213}

die() { echo "错误：$*" >&2; exit 2; }
need_root() { su -c true 2>/dev/null || die "需要 root（su）"; }

list_displays() {
  su -c "dumpsys display" 2>/dev/null | grep -E 'DisplayDeviceInfo\{' |
    sed -n 's/.*DisplayDeviceInfo{"\([^"]*\)": uniqueId="\([^"]*\)", \([0-9]*\) x \([0-9]*\).*/\1|\2|\3x\4/p'
}

logical_id_of() {
  local uid=$1
  # 只从同一行 DisplayViewport 里取 displayId：uniqueId 末位数字不是 displayId，
  # 隔行 grep 又会串到别的显示器，两种错法都会把点击打到主屏。
  su -c "dumpsys display" 2>/dev/null |
    grep -F "DisplayViewport" | grep -F "uniqueId='$uid'" |
    sed -n 's/.*displayId=\([0-9]*\).*/\1/p' | head -1
}

sf_id_of() {
  local name=$1
  su -c "dumpsys SurfaceFlinger --display-id" 2>/dev/null |
    grep -F "displayName=\"$name\"" | sed -n 's/^Display \([0-9]*\).*/\1/p' | tail -1
}

cmd_ls() {
  while IFS='|' read -r name uid size; do
    local id sf
    id=$(logical_id_of "$uid")
    sf=$(sf_id_of "$name")
    printf '  %-14s %-28s 逻辑 id=%-3s SF id=%-22s %s\n' "$name" "$uid" "${id:-?}" "${sf:-?}" "$size"
  done < <(list_displays)
}

cmd_up() {
  need_root
  su -c "settings put $OVERLAY_SETTING '$SPEC'"
  sleep 2
  cmd_ls
}

cmd_down() {
  need_root
  su -c "settings delete $OVERLAY_SETTING" >/dev/null
  echo "已关闭叠加显示器"
}

# 输出四段：name \t uid \t logicalId \t size
resolve_overlay() {
  local row name uid size id
  row=$(list_displays | grep '|overlay:' | head -1)
  [ -n "$row" ] || die "没有叠加显示器，先执行 $(basename "$0") up"
  name=$(printf '%s' "$row" | cut -d'|' -f1)
  uid=$(printf '%s' "$row" | cut -d'|' -f2)
  size=$(printf '%s' "$row" | cut -d'|' -f3)
  id=$(logical_id_of "$uid")
  [ -n "${id:-}" ] || die "拿不到逻辑 id（uniqueId=$uid）"
  [ "$id" != "0" ] || die "解析出的逻辑 id 是 0，拒绝继续"
  printf '%s\t%s\t%s\t%s\n' "$name" "$uid" "$id" "$size"
}

cmd_shot() {
  local out=${1:-/data/local/tmp/vd.png}
  local rec name uid id size sf got want
  rec=$(resolve_overlay)
  name=$(printf '%s' "$rec" | cut -f1)
  id=$(printf '%s' "$rec" | cut -f3)
  size=$(printf '%s' "$rec" | cut -f4)
  sf=$(sf_id_of "$name")
  [ -n "${sf:-}" ] || die "拿不到 SurfaceFlinger id（$name）"
  su -c "screencap -d $sf -p '$out'" || die "截图失败"
  got=$(su -c "file '$out'" | sed -n 's/.*PNG image data, \([0-9]*\) x \([0-9]*\).*/\1x\2/p')
  want=$(printf '%s' "$size" | tr -d ' ')
  [ "$got" = "$want" ] || die "截图尺寸 $got 与显示尺寸 $want 不一致"
  echo "已截图：$out（$got，display=$id sf=$sf）"
}

cmd_tap() {
  local x=$1 y=$2
  local rec name uid id size
  rec=$(resolve_overlay)
  name=$(printf '%s' "$rec" | cut -f1)
  id=$(printf '%s' "$rec" | cut -f3)
  su -c "dumpsys input" 2>/dev/null | grep -q "Viewport VIRTUAL: displayId=$id," ||
    die "dumpsys input 里没有 displayId=$id 的虚拟视口，拒绝注入"
  if su -c "dumpsys input" 2>/dev/null | grep -qE "PrimaryDisplayId: $id\b"; then
    die "displayId=$id 是主显示器，拒绝注入"
  fi
  echo "注入 tap ($x,$y) → display=$id（$name）"
  su -c "input -d $id tap $x $y" || die "input 失败"
}

case ${1:-} in
  up) cmd_up ;;
  down) cmd_down ;;
  ls) need_root; cmd_ls ;;
  shot) shift; cmd_shot "${1:-/data/local/tmp/vd.png}" ;;
  tap) shift; [ $# -eq 2 ] || die "用法：$(basename "$0") tap X Y"; cmd_tap "$1" "$2" ;;
  *) echo "用法：$(basename "$0") up|down|ls|shot [out.png]|tap X Y"; echo "环境变量 VD_SPEC 指定分辨率，默认 1280x800/213"; exit 1 ;;
esac
