plugins {
    id("cromfortune.android.library")
    id("cromfortune.android.library.compose")
    id("cromfortune.android.library.jacoco")
}

android {
    namespace = "com.sundbybergsit.cromfortune.feature.home"
    buildFeatures {
        buildConfig = true
    }
    defaultConfig {
        buildConfigField("String", "LOGO_DEV_PUBLISHABLE_KEY", "\"\"")
    }
}

dependencies {
    implementation(projects.core.ui)
    implementation(projects.data.portfolio)
    implementation(projects.data.marketdata)
    implementation(projects.data.notifications)
    implementation(projects.data.preferences)
    implementation(projects.domain)
    implementation(projects.algorithm.algorithmApi)
    implementation(projects.algorithm.algorithmCore)
    implementation(projects.algorithm.cromFortuneV1)
    implementation(libs.androidxLifecycleViewmodel)
    implementation(libs.androidxLifecycleRuntimeCompose)
    implementation(libs.bundles.compose)
    implementation(libs.material3)
    implementation(libs.androidxComposeMaterialIconsExtended)
    implementation(libs.coilCompose)
    implementation(libs.coilNetworkOkhttp)
    implementation(libs.googlePlayAppUpdate)
    implementation(libs.googlePlayAppUpdateKtx)
    implementation(libs.androidxConstraintlayoutCompose)
    debugImplementation(libs.uiTestManifest)
    testImplementation(projects.core.database)
    testImplementation(libs.androidxComposeUiTestJunit)
    testImplementation(libs.androidxTestJunit)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinxCoroutinesTest)
    testImplementation(libs.robolectric)
}
