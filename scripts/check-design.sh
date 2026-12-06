#!/usr/bin/env bash
# 设计系统静态检查（两端）。用法：scripts/check-design.sh
# 规则来源见 docs/DESIGN-SYSTEM.md；与单测里的 DesignAuditTest / MotionAuditTest 互补：
# 这里检查桌面端（没有 JVM 测试）与 Android 的少数漏网模式。
set -uo pipefail
fail=0

echo "== Android：颜色/圆角/间距/动效字面量 =="
hits=$(grep -rEn "Color\(0x[0-9A-Fa-f]{8}\)|RoundedCornerShape\([1-9][0-9]*|spacedBy\([1-9][0-9]*\.dp\)|\.padding\([1-9][0-9]*\.dp\)|(tween|spring)[^(]*\(\s*(durationMillis\s*=\s*)?[0-9]" \
    app/src/main/kotlin/com/jmnext/ui 2>/dev/null \
  | grep -v "/theme/" \
  | grep -v "AmbientBackdrop.kt" \
  | grep -vE "JmNavHost.kt|ReduceMotion.kt|FloatingBottomBar.kt|ExpandableOptionRow.kt|JmSpring.kt" || true)
if [ -n "$hits" ]; then echo "$hits"; fail=1; else echo "  ok"; fi

echo "== 桌面：间距/圆角/动效字面量 =="
hits=$(grep -rEn "\.padding\([a-z]+ = [0-9]+\.dp\)|spacedBy\([1-9][0-9]*\.dp\)|RoundedCornerShape\([1-9][0-9]*|(tween|spring)\(([0-9]|dampingRatio = [0-9])" \
    desktop/src/main/kotlin 2>/dev/null \
  | grep -v "/JmSpec.kt" \
  | grep -v "JmComponents.kt" \
  | grep -vE "Main.kt|ExpandableOptionRow.kt|Motion.kt" || true)
if [ -n "$hits" ]; then echo "$hits"; fail=1; else echo "  ok"; fi

if [ "$fail" -ne 0 ]; then
  echo
  echo "存在绕开设计 token 的写法，规则见 docs/DESIGN-SYSTEM.md"
  exit 1
fi
echo
echo "设计检查通过"
