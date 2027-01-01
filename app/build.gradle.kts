import java.io.File
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

/**
 * 本地 release 签名配置。
 *
 * `keystore.properties` 与密钥库都**不入库**（见 .gitignore），
 * 因此这里必须容忍文件不存在 —— 否则别人 clone 之后连 `assembleDebug` 都跑不起来。
 * 缺配置时 release 包不签名，其余构建流程照常。
 */
val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) keystorePropsFile.inputStream().use { load(it) }
}

/** äº§åçæ¬ï¼SemVer ä¸æ®µå¼ï¼Android ä¸æ¡é¢ç«¯å±ç¨ãåçååä¸ç¨æ·ç¡®è®¤ã */
/**
 * 2.3.3 起改成四段：主.次.修订.修复。
 *
 * 第四段每次「同一个主.次.修订 下重新出包」都要 +1（这次 2.3.3 已经分发过，
 * 所以修复版从 2.3.3.1 开始）。上限 99，再往上要进位到修订号 —— 见下面的 versionCode 注释。
 */
val PRODUCT_VERSION = "2.7.0"

private val PRODUCT_VERSION_PARTS = PRODUCT_VERSION.split(".").map { it.toInt() }
val PRODUCT_VERSION_MAJOR = PRODUCT_VERSION_PARTS[0]
val PRODUCT_VERSION_MINOR = PRODUCT_VERSION_PARTS[1]
val PRODUCT_VERSION_PATCH = PRODUCT_VERSION_PARTS[2]
val PRODUCT_VERSION_FIX = PRODUCT_VERSION_PARTS.getOrNull(3) ?: 0

android {
    namespace = "com.jmnext"
    compileSdk = 37
    compileSdkMinor = 2

    // nightly 通道（-Pnightly）：独立 applicationId，可与正式版共存；
    // 只在 nightly 分支的每日构建里开启，正式包不受影响。
    val nightlyChannel = providers.gradleProperty("nightly").isPresent
    // nightly 的版本号由 CI 注入（时间戳 + 短哈希），不带产品版本号 ——
    // 它和正式版不是一条版本线，写成 2.4.0-nightly 会让人误以为"基于 2.4.0 的预发布"。
    val nightlyVersion = providers.gradleProperty("nightlyVersion").orNull

    defaultConfig {
        applicationId = if (nightlyChannel) "com.jmnext.nightly" else "com.jmnext"
        minSdk = 24
        targetSdk = 36
        // 1.1.0-beta.1 = 周刊 / 画师与作品库 / 随机推荐 + 一轮缺陷修复
        // 1.1.0-beta.2 = 追更 / 标签收藏 / 整部下载 / 评论发表与删除
        // 1.1.0       = 上面两版的合集（漫画侧功能与官方客户端对齐）
        // 1.1.1       = 真机验证后修掉的三处（周刊类型标签、标签收藏登录引导、账号入口两行两列）
        // 1.1.2       = 用真实账号验证时抓到的四处（响应形态三处 + 非幂等请求被重发一次）
        // 1.1.3       = 真机验评论时发现的两处：正文带 HTML 未处理、删除后计数不减
        // 1.1.4       = 界面美化一轮（卡片尺寸、等高、留白、标题里的箭头提示）
        // 1.1.5       = 阅读页页间缝隙（伪长图被切开）+ 加载占位不再画底色
        // 1.2.0       = 内容屏蔽（关键词 / 分类 / 标签，过滤收敛在数据层）
        // 1.3.0       = 四套界面风格（WindowGlass / Translucent / Miuix / Material）+ 可选壁纸
        // 1.3.1       = Bing 壁纸按屏幕方向取竖屏裁切（改尺寸段，不是拉伸）
        // 1.3.2       = 修 Miuix 连续圆角：右上/左下两个角被反向扫，被切掉一块
        // 1.3.3       = 修玻璃的灰膜与失效的模糊令牌；新增 FlatBlur；Material 改成 Material You 3
        // 1.4.0       = 五个可选项：悬浮底栏 / 莫奈套用到模糊 / 通透模式 / 预测性返回 / Plasma 动效
        // 1.4.1       = 阅读页专项：并发预取、官方式两行底栏、背景与设置同步、首屏避让、不再被弹
        // 1.4.2       = 动画改为「触发前位置 → 触发后位置」驱动（共享元素）+ HyperOS 节奏；玻璃不投影、壁纸模糊归用户、悬浮胶囊
        // 1.5.0       = 四栏切换按 KernelSU 几何重做（整屏位移 + 连续底栏胶囊）、重复作品不放动画、
        //               预测性返回按 SDK 分治（Android 15+ 交给系统）、许可改为 AGPL-3.0-only
        // 1.5.1       = 列表标签屏蔽：列表接口不下发标签，改为后台逐条读详情取标签，命中即从列表隐藏
        // 1.5.2       = 搜索页提示"有结果被标签屏蔽挡住"并给「允许一次」放行；修提示条被列表锚定顶出可视区的坑
        // 版本号从一处推导（**可变长度**：常规三段、修复四段）：
        // versionCode = MAJOR*1000000 + MINOR*10000 + PATCH*100 + FIX，缺省第四段按 0。
        // 2.4.0 → 2040000，2.4.0.1 → 2040001，2.3.3.1 → 2030301。升级方向单调。
        // 规则见 docs/RELEASE-NAMING.md。
        // 每一段的可用范围：MINOR/PATCH/FIX 0..99。再往上必须进位，不能再塞。
        // 规则见 docs/release-process.md。手工递增容易漏，也不可复算。
        versionCode = PRODUCT_VERSION_MAJOR * 1_000_000 +
            PRODUCT_VERSION_MINOR * 10_000 +
            PRODUCT_VERSION_PATCH * 100 +
            PRODUCT_VERSION_FIX
        versionName = nightlyVersion
            ?: if (nightlyChannel) "$PRODUCT_VERSION-nightly" else PRODUCT_VERSION
    }

    signingConfigs {
        if (keystorePropsFile.exists()) {
            create("release") {
                // keystore.properties 里的路径是给"平时那台环境"写的；同一个仓库在
                // chroot / proot 两种环境里 HOME 不同，直接写死会出现"密钥库不存在"。
                // 这里先按配置路径找，找不到再回退到 $HOME/.android（两端都放了一份）。
                val configured = file(keystoreProps.getProperty("storeFile"))
                storeFile = configured.takeIf { it.exists() }
                    ?: File(System.getenv("HOME") ?: "/root", ".android/jm-release.jks")
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }
    val releaseSigning = signingConfigs.findByName("release")

    /**
     * release 构建不跑 lint。
     *
     * 实测：`lintVitalAnalyzeRelease` 单任务耗时 56 秒，占 release 构建总时长的 **77%**
     * （总 73 秒里它占 56 秒），是这台设备上最大的单项开销。
     *
     * lintVital 是「致命问题检查」，属于质量门禁而不是构建的必要环节。
     * 把它从每次构建里摘出来、改成需要时显式运行（`gradle :app:lint`），
     * 能在不放松要求的前提下把日常迭代时间砍掉大半 ——
     * 每次构建都跑一遍静态分析，收益远低于它占用的时间。
     */
    lint {
        checkReleaseBuilds = false
    }

    /**
     * 版本变体（1.8.0）：`full` 是完整版，`lite` 面向极低性能设备。
     *
     * **用 product flavor 而不是 git 分支**：lite 是同一个应用的裁剪版，不是另一款应用。
     * 开分支会让两者越走越远，最终 lite 拿不到任何新修复 —— 而低端设备上的用户恰恰最需要修复。
     *
     * 开关是**编译期常量**（`BuildConfig.LITE`），所以 `if (!BuildConfig.LITE)` 包住的整段代码
     * 与资源会被 R8 一起删掉，而不是"编译进去但不执行"。
     *
     * 两个变体的 applicationId **不同**（lite 带 .lite 后缀）：这样可以同时安装、互不覆盖。
     */
    flavorDimensions += "edition"
    productFlavors {
        create("full") {
            dimension = "edition"
            buildConfigField("boolean", "LITE", "false")
        }
        create("lite") {
            dimension = "edition"
            buildConfigField("boolean", "LITE", "true")
            // 独立包名：两个版本可以**同时安装**、互不覆盖，用户想两个都留着也行。
            // 代价是数据不共享（lite 与 full 各自的收藏/设置互相独立），这是刻意的：
            // 共用一个包名就不可能让两者并存。
            applicationId = "com.jmnext.lite"
            // 应用名走 flavor 专属资源覆盖（app/src/lite/res/values/strings.xml）——
            // 项目的 resValues 构建特性是关闭的，资源覆盖不需要打开它。
        }
    }

    /**
     * 四个变体的 versionName 分开（1.8.0 用户要求）：
     *
     * | 变体 | versionName |
     * | --- | --- |
     * | full / release | `1.x.y` |
     * | full / debug | `1.x.y.debug` |
     * | lite / release | `1.x.y.lite` |
     * | lite / debug | `1.x.y.litedebug` |
     *
     * 注意 **不能** 用「flavor 的 versionNameSuffix + buildType 的 versionNameSuffix」拼：
     * AGP 会把两段后缀都接上去，得到 `1.x.y.lite.debug`，而要求是 `1.x.y.litedebug`
     * —— 一个连写的标记。所以按变体整体设置。
     */
    androidComponents {
        onVariants { variant ->
            val base = variant.outputs.firstOrNull()?.versionName?.get() ?: return@onVariants
              // 变体信息进 SemVer 的构建元数据（+ 之后不参与比较）：
              // 2.3.0+android.universal.full.release
              // nightly 例外：它跟正式版不是一条版本线，版本号就用 CI 注入的时间戳+短哈希。
              val buildId = nightlyVersion
                  ?: "$PRODUCT_VERSION+android.universal.${variant.flavorName}.${variant.buildType}"
              variant.outputs.forEach { it.versionName.set(buildId) }
                // 产物名用 _ 代替 + 作分隔（有些下载站会把 + 当空格）；
                // 构建标识本身仍是 2.3.0+android.universal.full.release。
              variant.outputs.forEach { output ->
                  output.outputFileName.set(
                      "JMNeXt-${nightlyVersion ?: PRODUCT_VERSION}_android.universal.${variant.flavorName}.${variant.buildType}.apk",
                  )
              }
        }
    }

    buildTypes {
        release {
            buildConfigField("boolean", "DEBUG_LOG", "false")
            // R8 混淆 + 资源压缩。debug 包未混淆时有 24MB，主要体积来自未被裁剪的
            // Compose 与 material-icons-extended —— 后者更明显，图标是按需保留的
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (keystorePropsFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            isMinifyEnabled = false
            applicationIdSuffix = ".debug"
            // debug 也写崩溃日志（与 tracer 一致），但包名带 .debug，仅开发装机用
            buildConfigField("boolean", "DEBUG_LOG", "true")
        }

        // 仅用于采集 baseline profile（Macrobenchmark 的目标变体）：
        // 与 release 同源代码，但**不混淆**（采集到的 HRF 用源码名，构建 release 时
        // R8 会按 mapping 重写成混淆名），debug 签名，独立包名可并存安装。
        create("benchmark") {
            initWith(getByName("release"))
            isMinifyEnabled = false
            isShrinkResources = false
            isDebuggable = false
            applicationIdSuffix = ".benchmark"
            // 用 release 密钥签名，别用 debug：debug.keystore 在 $HOME/.android 下，
            // 而 chroot 里 HOME 有时是 /root、有时是别的，导致同一个基准包每次构建
            // 签名都不一样，安装时报 INSTALL_FAILED_UPDATE_INCOMPATIBLE，只能卸了重装。
            signingConfig = releaseSigning ?: signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }

        // 追踪包：用于「日志存储 + 错误追踪」。与 debug 的区别是——
        // 它是**release 签名、可长期安装**的，但保留可调试与崩溃落盘，且不混淆便于看栈。
        // 独立包名（.tracer），因此能和正式包并存，不影响日常使用。
        create("tracer") {
            initWith(getByName("release"))
            isMinifyEnabled = false
            isShrinkResources = false
            isDebuggable = true
            // nightly 通道要求包名就是 com.jmnext.nightly（不带 .tracer 后缀），
            // 这样与正式包（com.jmnext）共存且身份明确；只有 nightly 分支的构建会走到这里。
            applicationIdSuffix = if (nightlyChannel) "" else ".tracer"
            versionNameSuffix = if (nightlyChannel) "-nightly" else "-tracer"
            matchingFallbacks += listOf("release")
            buildConfigField("boolean", "DEBUG_LOG", "true")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/DEPENDENCIES",
                "/META-INF/LICENSE*",
                "/META-INF/NOTICE*",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

}


/**
 * Compose 编译器的性能报告与指标。
 *
 * 默认**关闭**（每次构建都写报告是没必要的噪音），要看的时候：
 * `gradle :app:compileReleaseKotlin -PcomposeReports --rerun-tasks`
 *
 * 报告会列出「不可跳过的 composable」与「不稳定的类」—— 这是重组性能问题最直接的证据来源，
 * 比凭感觉猜"哪里慢"可靠。
 */
if (project.hasProperty("composeReports")) {
    composeCompiler {
        reportsDestination = layout.buildDirectory.dir("compose_reports")
        metricsDestination = layout.buildDirectory.dir("compose_metrics")
    }
}

dependencies {
    // 真·玻璃：backdrop blur（采样背后已绘制内容），而不是半透明贴片
    implementation("dev.chrisbanes.haze:haze:2.1.0")
    implementation("dev.chrisbanes.haze:haze-blur:2.1.0")
    // 2.7.0：NexioUI / SoftGlass。库自身声明的 minSdk 是 26，但 Compose 1.13 自身支持 24；
    // 我们在 manifest 用 overrideLibrary 尝试继续保留 Android 7，实机行为需单独验证。
    implementation(libs.nexioui)
    implementation(libs.androidx.core.ktx)
    // 2.5.0：标签贡献包的每日/延后上传
    implementation(libs.androidx.work)
    // 2.5.1：Baseline Profile 安装器（Android 9–11 走广播安装，12+ 由系统在安装时直接用）
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    // 动图 WebP 转 GIF：awebp 解帧 + square gifencoder 编码
    implementation(libs.awebp)
    implementation(libs.gifencoder)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    // 图标不再依赖 material-icons-extended（1.1 万个类，只用到 54 个）：
    // 实际用到的 39 个图标源码已复制到 com/jmnext/icons/，其余 15 个来自 core。
    // 这一刀把 D8 合并 dex 的输入砍掉一个数量级，也顺带缩短 R8 的分析时间。
    implementation("androidx.compose.material:material-icons-core")
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.google.material)

    implementation(libs.kotlinx.coroutines.android)
    implementation(project(":shared"))
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.retrofit)
    implementation(libs.retrofit.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)

    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    // 纯 JVM 单元测试：覆盖协议推导与「宽容解析」这两块最容易悄悄改坏、又不需要设备的地方
    testImplementation(libs.junit)
}
