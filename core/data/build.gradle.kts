plugins {
    id("cromfortune.android.library")
    id("cromfortune.android.library.jacoco")
    id("kotlinx-serialization")
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.sundbybergsit.cromfortune.core.data"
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

    testImplementation(projects.data.marketdata)
    testImplementation(libs.androidxTestJunit)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinxCoroutinesTest)
    testImplementation(libs.robolectric)
}
