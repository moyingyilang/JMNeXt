# 主流动效怎么做的（调研笔记，2026-12-05）

目的：给 JMNeXt 的动效找一套**可判定**的参照，而不是继续凭手感调曲线。
范围：Apple（iOS / HIG）、Xiaomi HyperOS、HarmonyOS 手势动效，以及它们在 Compose 里怎么落地。

> 已有实现与 token 见 `MOTION.md`；本文只补「为什么这么定」和「还差什么」。

## 一、Apple：动效只做三件事，而且可以关掉

[Apple HIG：动态效果](https://developer.apple.com/design/human-interface-guidelines/motion) 的几条硬要求：

1. **有目的地添加**：不要为动画而动画；多余动画会让人分心甚至生理不适
2. **必须可关闭**：不能把动效当作传达重要信息的唯一手段，要配合触感、声音
3. **贴近真实**：反馈要和用户手势、预期一致（从顶部下滑出现的东西，不该从侧边消失）
4. **简短精确**：简洁的反馈通常比夸张动画更有效
5. **高频交互尽量不加动画**：系统已经给标准控件做了精细动画，自定义控件别每次都演一遍
6. **液玻璃（Liquid Glass）按输入方式调整**：直接触摸时动得更明显，触控板交互则更轻

**机制层面**（[SwiftUI spring(response:dampingFraction:blendDuration:)](https://developer.apple.com/documentation/swiftui/animation/spring(response:dampingfraction:blendduration:))）：

- `response` ≈ 弹簧刚度，用"大致时长（秒）"表达；`dampingFraction` 是阻尼比
- `bounce = 1 - dampingFraction`：0 表示临界阻尼（不回弹），>0 才有过冲
- **可打断**：同一属性上新动画会替换旧动画，并**继承速度**；`blendDuration` 控制两个弹簧参数之间的过渡时间
- 手势驱动用 `interactiveSpring`，松手后把手势速度交给弹簧继续跑（这就是"跟手"）
- 系统按「每个属性、每个弹簧」独立计算，所以多个属性可以并行、互不阻塞

**对 JMNeXt 的含义**：我们的 `MotionStyle` 已经是"可选动效"（标准/Plasma），要补的是**打断**与**速度继承**，以及"高频交互不加多余动画"的克制。

## 二、HyperOS：重点在"打断"和"连续"，不在加动画

从官方与媒体整理的信息看（[IT之家：OS2 首次 OTA](https://m.ithome.com/html/820607.htm)、[OS2 年中升级](https://www.163.com/dy/article/K0LGH4JP0511B8LM.html)）：

- **多场景连续打断**：打开/退出应用、进入二级页、横屏关闭都能在动画中途打断并顺势改写方向
- **并行景深**：多应用同时打开/退出时用模糊材质表达前后层次
- **甩尾动画**：退出时保留惯性，而不是线性匀速走完
- **跟手**：小白条上滑跟随窗口移动、边缘横滑返回
- 时长尺度约 **280ms** 量级；HyperOS 4 的方向反而是**收敛**：减少过量动画，文件夹展开从"弹簧弹跳"改为"阻尼平移 + 淡入"（[相关报道](https://www.163.com/dy/article/K0LGH4JP0511B8LM.html)）

社区实现（[MiuixMotion](https://pub.dev/documentation/flutter_miuix/latest/miuix/MiuixMotion-class.html)）把两类弹簧分得很清楚：

- **pressSpring**：临界阻尼、无过冲、响应快 → 按压反馈、状态切换
- **bouncySpring**：轻微欠阻尼、有自然回弹 → 需要"活"的切换（但别用在高频）

**对 JMNeXt 的含义**：我们目前不少地方用同一个 `springy` 弹簧包打天下；应该按「按压 / 转场 / 展开 / 吸附」分开，并且**只给需要跟手的交互接速度**。

## 三、HarmonyOS：把物理量写进规范

[华为：手势动效](https://developer.huawei.com/consumer/cn/doc/doccenter-ux-design/gesture-animation-0000001797038213) 明确用摩擦力、弹性、碰撞来描述跟手感，核心是「无阻塞感」：手势进行中界面必须逐帧跟随，松手后才交给物理模型收尾。

## 四、落到 Compose（我们两端的实际 API）

| 场景 | 做法 | 关键点 |
| --- | --- | --- |
| 按压反馈 | `animateFloatAsState(spring(dampingRatio = 1f, stiffness = 800f))` 或 tween 90ms | 临界阻尼，别过冲 |
| 页面转场 | `AnimatedContent` / 自定义 `transitionSpec`，`spring(0.85f–0.9f, 400f)` | 时长落在 240–300ms |
| 手势跟手 | `Animatable.snapTo()` 逐帧 + `animateTo(initialVelocity = tracker.calculateVelocity())` | 松手交速度，这是"跟手"的实质 |
| 甩尾 | `rememberSplineBasedDecay()` + `splineBasedDecay` | 位置随速度自然衰减 |
| 展开/收起 | `spring(dampingRatio = 0.8f, stiffness = 300f)` | 别超过 0.9，否则像果冻 |
| 共享元素 | 已有 `SharedTransitionLayout` | 弹簧与转场同参，避免两种节奏 |
| 列表增删 | `Modifier.animateItem()` | 用默认参数即可 |
| 打断 | 所有状态变更走 `Animatable`（不要直接用 `animateTo` 的 `tween` 从头来） | 打断时保留当前位置与速度 |

## 五、给 JMNeXt 的建议参数（待实测）

| 交互 | 类型 | 参数 | 备注 |
| --- | --- | --- | --- |
| 按下/抬起 | 临界阻尼 | stiffness 800, damping 1.0 | 只缩放 0.98，不加阴影 |
| 底部栏拖拽吸附 | 跟手 + 速度继承 | stiffness 500, damping 0.9 | 用 `VelocityTracker` 交初速 |
| 页面进入/返回 | 欠阻尼 | stiffness 400, damping 0.85 | 与共享元素同参 |
| 展开/收起 | 轻回弹 | stiffness 300, damping 0.8 | 长内容用 tween 更稳 |
| 滚动甩尾 | 物理衰减 | splineBasedDecay | 不手写曲线 |
| 加载态 | 线性 | 现有骨架 1200ms | 唯一允许线性处 |

判定标准（可测，不靠"看着还行"）：

1. 60Hz 下无掉帧：单帧 CPU 时间 < 8ms；120Hz 设备上关键转场 < 6ms
2. 打断：动画中途再次点击/反向滑动，画面**不跳变**（位置与速度连续）
3. 减少动效：系统「移除动画」或我们自己的"关闭动效"档下，全部转为 tween(0) 或淡入淡出
4. lite 变体：所有弹簧退化为 0 时长（现状已如此，别破）

## 六、我们目前缺的

1. **按压反馈**用的是 tween 缩放，HyperOS/Apple 都是临界阻尼弹簧
2. **手势速度继承**只在底部栏有，页面返回/共享元素没接
3. **转场参数没有按场景分档**，全部走同一个 `springy`
4. **没有帧率判定**：改完只有"编译通过"，没有一条可测的验收
5. **HyperOS 4 的"收敛"方向**值得抄：先把过量动画减掉，再谈加

## 七、落地顺序（建议）

1. 按场景分档参数（按压 / 转场 / 展开 / 吸附），替换全局 `springy`
2. 给返回手势、共享元素接速度继承；用 `Animatable` 保证可打断
3. 加一条"动效验收"：转场帧时间 + 打断不跳变 + 减少动效档
4. 桌面端同步（它有自己的 `Motion.kt`，参数要一一对应）

## 引用

- Apple HIG Motion：<https://developer.apple.com/design/human-interface-guidelines/motion>
- SwiftUI spring：<https://developer.apple.com/documentation/swiftui/animation/spring(response:dampingfraction:blendduration:)>
- 华为手势动效：<https://developer.huawei.com/consumer/cn/doc/doccenter-ux-design/gesture-animation-0000001797038213>
- HyperOS 2 OTA 动效（打断 / 并行景深 / 甩尾）：<https://m.ithome.com/html/820607.htm>
- HyperOS 2 年中升级（二级页打断动画）：<https://www.163.com/dy/article/K0LGH4JP0511B8LM.html>
- MiuixMotion（press/bouncy 两类弹簧）：<https://pub.dev/documentation/flutter_miuix/latest/miuix/MiuixMotion-class.html>

## 2.6.1.2 补充：M3 motion physics 与 Miuix 官方弹簧

两条来源，各自的适用面不同，一起用：

- **Material 3 motion physics**（2025-05 起）：运动分 spatial（位置/尺寸/缩放/旋转/形状，允许过冲）
  与 effects（颜色/透明度/海拔，**绝不**过冲）。弹簧取值见
  [`ExpressiveMotionTokens.kt`](https://android.googlesource.com/platform/frameworks/support/+/refs/heads/androidx-main/compose/material3/material3/src/commonMain/kotlin/androidx/compose/material3/tokens/ExpressiveMotionTokens.kt)：
  fast 0.6/800、default 0.8/380、slow 0.8/200，effects 一律 ζ=1（3800 / 1600 / 800）。
  实现见 `ui/theme/M3Motion.kt`。
- **Miuix / HyperOS 官方控件参数**：滑块位移 0.7/987、滑块缩放 0.6/987、
  轨道颜色 0.99/438.6、越界回弹 1.0/280、手势 settle 1.0/146、按压下沉 94%。
  实现见 `ui/theme/MiuixMotion.kt`。

映射（本仓库现状）：

| 交互 | 之前 | 现在 | 依据 |
| --- | --- | --- | --- |
| 按压缩放 | 3%（2.6.1.2 起 4%） | **94% 下沉** | Miuix pressable |
| 底栏胶囊位移 | 0.78/420 点击、0.85/450 拖拽 | **0.7/987（两者同一组）** | Miuix Switch thumb |
| 越界回弹 | 0.85 / StiffnessMedium | **1.0/280（临界阻尼）** | Miuix overscroll |
| 页面转场 | 0.88/400 | **0.8/380** | M3 default spatial |
| 展开/收起 | 0.8/300 | **0.8/200** | M3 slow spatial |
| 阅读页页码回弹 | 0.7/600 | **0.6/800** | M3 fast spatial |

两个最容易做错的地方（写进代码注释了）：

1. **不要全局压欠阻尼**。按压与手势 settle 必须临界阻尼（不过冲、干脆），
   只有切换、弹窗形变这类展示性小元素才允许 ζ 0.6–0.8。全局压到 0.6 以下会显得浮夸。
2. **手势驱动的动画必须把松手速度作为种子**（`Animatable.animateTo(initialVelocity=…)`）。
   丢掉速度，"跟手"就退化成"播放一段预设动画"——底栏拖拽与越界回弹都已带上。
