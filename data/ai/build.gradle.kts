plugins {
    id("cromfortune.android.library")
    id("cromfortune.android.library.jacoco")
}

android {
    namespace = "com.sundbybergsit.cromfortune.data.ai"
}

dependencies {
    implementation(projects.algorithm.algorithmApi)
    implementation(projects.algorithm.algorithmCore)
    implementation(projects.algorithm.cromFortuneV1)
    implementation(projects.data.marketdata)
    implementation(projects.data.portfolio)
    implementation(projects.domain)
    implementation(libs.kotlinxCoroutinesCore)
    implementation(libs.genaiPrompt)

    testImplementation(libs.androidxTestJunit)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
