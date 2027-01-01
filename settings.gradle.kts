pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    repositories {
        google()
        mavenCentral()
        // NexioUI / SoftGlass 的 KMP 制品只发布在库里自己的 maven-repo 分支
        maven("https://raw.githubusercontent.com/HaoZai000/NexioUI/maven-repo") {
            content {
                includeGroup("com.github.HaoZai000.NexioUI")
                includeGroup("com.github.HaoZai000.SoftGlass")
            }
        }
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
include(":baselineprofile")
