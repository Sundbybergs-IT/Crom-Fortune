plugins {
    id("cromfortune.android.library")
    id("cromfortune.android.library.compose")
    id("cromfortune.android.library.jacoco")
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "com.sundbybergsit.cromfortune.feature.dashboard"
}

dependencies {
    implementation(projects.core.ui)
    implementation(projects.data.marketdata)
    implementation(projects.data.ai)
    implementation(projects.data.portfolio)
    implementation(projects.domain)
    implementation(projects.algorithm.algorithmApi)
    implementation(projects.algorithm.algorithmCore)
    implementation(projects.algorithm.cromFortuneV1)
    implementation(libs.androidxLifecycleViewmodel)
    implementation(libs.androidxLifecycleRuntimeCompose)
    implementation(libs.bundles.compose)
    implementation(libs.material3)
    implementation(libs.androidxComposeMaterialIconsExtended)

    debugImplementation(libs.uiTestManifest)

    testImplementation(libs.androidxComposeUiTestJunit)
    testImplementation(libs.androidxTestJunit)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
