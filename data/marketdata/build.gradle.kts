plugins {
    id("cromfortune.android.library")
    id("cromfortune.android.library.jacoco")
}

android {
    namespace = "com.sundbybergsit.cromfortune.data.marketdata"
}

dependencies {
    implementation(projects.core.database)
    implementation(projects.domain)
    implementation(libs.androidxAnnotation)
    implementation(libs.kotlinxCoroutinesCore)
    implementation(libs.yahooFinance)

    testImplementation(libs.androidxTestJunit)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
