plugins {
    id("cromfortune.android.library")
    id("cromfortune.android.library.compose")
    id("cromfortune.android.library.jacoco")
}

android {
    namespace = "com.sundbybergsit.cromfortune.feature.notifications"
}

dependencies {
    implementation(project(":core:ui"))
    implementation(project(":data:notifications"))
    implementation(project(":domain"))
    implementation(libs.androidxLifecycleViewmodel)
    implementation(libs.androidxLifecycleRuntimeCompose)
    implementation(libs.androidxCore)
    implementation(libs.bundles.compose)
    implementation(libs.material3)
    implementation(libs.androidxComposeMaterialIconsExtended)

    debugImplementation(libs.uiTestManifest)

    testImplementation(libs.androidxComposeUiTestJunit)
    testImplementation(libs.androidxTestJunit)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinxCoroutinesTest)
    testImplementation(libs.robolectric)
}
