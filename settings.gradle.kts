pluginManagement {
    repositories {
        // Regional mirrors first for reliability; official repositories remain as fallback.
        maven { url = uri("https://maven.aliyun.com/repository/google") }
        maven { url = uri("https://maven.aliyun.com/repository/gradle-plugin") }
        maven { url = uri("https://maven.aliyun.com/repository/public") }
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven { url = uri("https://maven.aliyun.com/repository/google") }
        maven { url = uri("https://maven.aliyun.com/repository/public") }
        google()
        mavenCentral()
    }
}

rootProject.name = "Refract"
include(
    ":app",
    ":designsystem",
    ":core",
    ":feature:library",
    ":feature:editor",
    ":feature:search",
    ":feature:organize",
    ":feature:views",
    ":feature:bubble",
    ":feature:pomodoro",
    ":feature:settings",
)
