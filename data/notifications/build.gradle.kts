plugins {
    id("cromfortune.android.library")
    id("cromfortune.android.library.jacoco")
}

group = "com.sundbybergsit.cromfortune.data.notifications"

android {
    namespace = "com.sundbybergsit.cromfortune.data.notifications"
}

dependencies {
    implementation(projects.core.database)
    implementation(projects.domain)

    testImplementation(libs.androidxTestJunit)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
