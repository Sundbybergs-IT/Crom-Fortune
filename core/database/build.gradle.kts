plugins {
    id("cromfortune.android.library")
    id("cromfortune.android.library.jacoco")
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.sundbybergsit.cromfortune.core.database"
}

dependencies {
    api(projects.domain)

    api(libs.roomRuntime)
    implementation(libs.roomKtx)

    ksp(libs.roomCompiler)

    testImplementation(libs.androidxTestJunit)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roomTesting)
}
