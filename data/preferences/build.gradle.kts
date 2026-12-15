plugins {
    id("cromfortune.android.library")
    id("cromfortune.android.library.jacoco")
}

android {
    namespace = "com.sundbybergsit.cromfortune.data.preferences"
}

dependencies {
    implementation(projects.core.database)
    implementation(libs.androidxDatastorePreferences)
    implementation(libs.kotlinxCoroutinesCore)
    implementation(libs.roomRuntime)

    testImplementation(libs.androidxTestJunit)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinxCoroutinesTest)
    testImplementation(libs.robolectric)
}
