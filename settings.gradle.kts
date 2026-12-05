pluginManagement {
    repositories {
        // 阿里云镜像排在前面：CI runner 访问 Maven Central 偶发 429，
        // 国内本地构建也更快；镜像缺包时会自动回落到官方源。
        maven("https://maven.aliyun.com/repository/google")
        maven("https://maven.aliyun.com/repository/public")
        maven("https://maven.aliyun.com/repository/gradle-plugin")
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    repositories {
        maven("https://maven.aliyun.com/repository/google")
        maven("https://maven.aliyun.com/repository/public")
        google()
        mavenCentral()
        // Kotlin/Wasm 需要 Node 运行时；官方的 node 分发不在 Maven Central，
        // 而在 nodejs.org/dist。PREFER_SETTINGS 模式下必须在这里显式声明。
        ivy("https://nodejs.org/dist") {
            patternLayout {
                artifact("/dist/v[revision]/[artifact]-v[revision]-[classifier].[ext]")
            }
            metadataSources { artifact() }
        }
    }
}

rootProject.name = "JMNeXt"

include(":app")
include(":shared")
