plugins {
    id("cromfortune.android.library")
    id("cromfortune.android.library.jacoco")
    id("kotlinx-serialization")
}

android {
    namespace = "com.sundbybergsit.cromfortune.data.portfolio"
}

dependencies {
    api(projects.domain)

    implementation(libs.androidxAnnotation)
    implementation(libs.kotlinxCoroutinesCore)
    implementation(libs.kotlinxSerializationCore)
    implementation(libs.kotlinxSerializationJson)
    implementation(projects.core.database)
    implementation(projects.data.notifications)
    implementation(projects.data.marketdata)
    implementation(projects.algorithm.algorithmApi)
    implementation(projects.algorithm.algorithmCore)
    implementation(projects.algorithm.cromFortuneV1)

    testImplementation(libs.androidxTestJunit)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinxCoroutinesTest)
    testImplementation(libs.robolectric)
}

