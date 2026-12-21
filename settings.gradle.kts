rootProject.buildFileName = "build.gradle.kts"
rootProject.name = "crom-fortune"

pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

include(
    ":app",
    ":core:database",
    ":core:ui",
    ":data:marketdata",
    ":data:notifications",
    ":data:portfolio",
    ":data:preferences",
    ":data:ai",
    ":feature:dashboard",
    ":feature:home",
    ":feature:notifications",
    ":feature:settings",
    ":algorithm:algorithmApi",
    ":algorithm:algorithmCore",
    ":algorithm:cromFortuneV1",
    ":domain"
)
project(":core:ui").projectDir = file("$rootDir/core/ui")
project(":data:portfolio").projectDir = file("$rootDir/data/portfolio")
project(":core:database").projectDir = file("$rootDir/core/database")
project(":data:preferences").projectDir = file("$rootDir/data/preferences")
project(":data:notifications").projectDir = file("$rootDir/data/notifications")
project(":data:marketdata").projectDir = file("$rootDir/data/marketdata")
project(":data:ai").projectDir = file("$rootDir/data/ai")
project(":feature:settings").projectDir = file("$rootDir/feature/settings")
project(":feature:dashboard").projectDir = file("$rootDir/feature/dashboard")
project(":feature:home").projectDir = file("$rootDir/feature/home")
project(":feature:notifications").projectDir = file("$rootDir/feature/notifications")
project(":algorithm:algorithmApi").projectDir = file("$rootDir/algorithm/algorithm-api")
project(":algorithm:algorithmCore").projectDir = file("$rootDir/algorithm/algorithm-core")
project(":algorithm:cromFortuneV1").projectDir = file("$rootDir/algorithm/crom-fortune-v1")

