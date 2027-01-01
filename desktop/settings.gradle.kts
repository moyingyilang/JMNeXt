pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven("https://raw.githubusercontent.com/HaoZai000/NexioUI/maven-repo") {
            content {
                includeGroup("com.github.HaoZai000.NexioUI")
                includeGroup("com.github.HaoZai000.SoftGlass")
            }
        }
    }
}
rootProject.name = "JMNeXt-Desktop"
