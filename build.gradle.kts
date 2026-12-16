buildscript {
    repositories {
        google()
    }
    dependencies {
        classpath(libs.pluginAndroidGradle)
        classpath(libs.pluginFirebaseCrashlyticsGradle)
        classpath(libs.pluginGoogleServices)
        classpath(libs.pluginKotlinGradle)
    }
}

plugins {
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.serialization)
    alias(libs.plugins.sonarqube)
    id("jacoco")
}

val baseVersionName = "1.0.11"

allprojects {

    val snapshotVersion = isSnapshotVersion()

    group = "com.sundbybergsit.cromfortune"
    version = "$baseVersionName${if (snapshotVersion) "-SNAPSHOT" else ""}"
    description = "Make a fortune - With Crom Fortune!"

    extra.apply {
        set("baseVersionName", baseVersionName)
        set("snapshotVersion", snapshotVersion)
    }

    repositories {
        mavenCentral()
        google()
    }

}

val jacocoAggregateReport = tasks.register<JacocoReport>("jacocoAggregateReport") {
    group = "Reporting"
    description = "Generate the aggregate JaCoCo XML report for SonarCloud"
    reports {
        xml.required.set(true)
        xml.outputLocation.set(layout.buildDirectory.file("reports/jacoco/aggregate/jacoco.xml"))
        html.required.set(false)
        csv.required.set(false)
    }
}

gradle.projectsEvaluated {
    val jacocoProjects = subprojects.filter { it.plugins.hasPlugin("jacoco") }
    jacocoAggregateReport.configure {
        dependsOn(jacocoProjects.map { it.tasks.named("jacocoTestReport") })
        sourceDirectories.setFrom(jacocoProjects.flatMap { project ->
            listOf(project.file("src/main/kotlin"), project.file("src/main/java"))
                .filter(File::isDirectory)
        })
        classDirectories.setFrom(jacocoProjects.map { project ->
            project.fileTree(project.layout.buildDirectory) {
                include(
                    "classes/kotlin/main/**/*.class",
                    "intermediates/javac/debug/classes/**/*.class",
                    "tmp/kotlin-classes/debug/**/*.class",
                    "intermediates/kotlin-classes/debug/**/*.class",
                    "intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes/**/*.class"
                )
            }
        })
        executionData.setFrom(jacocoProjects.map { project ->
            project.fileTree(project.layout.buildDirectory) {
                include("**/*.exec", "**/*.ec")
            }
        })
    }
}

fun isSnapshotVersion(): Boolean {
    val envSnapshotVersion = System.getenv("snapshotVersion")
    return envSnapshotVersion?.toBoolean() ?: true
}

val sonarSourceDirectories = subprojects.flatMap { project ->
    listOf(project.file("src/main/kotlin"), project.file("src/main/java"))
        .filter(File::isDirectory)
}

val sonarTestDirectories = subprojects.flatMap { project ->
    listOf(project.file("src/test/kotlin"), project.file("src/test/java"))
        .filter(File::isDirectory)
}

sonar {

    properties {
        property("sonar.sources", sonarSourceDirectories.joinToString(",") { it.relativeTo(rootDir).path })
        property("sonar.tests", sonarTestDirectories.joinToString(",") { it.relativeTo(rootDir).path })
        property("sonar.java.binaries", subprojects.flatMap { project ->
            listOf(
                "classes/kotlin/main",
                "intermediates/javac/debug/classes",
                "tmp/kotlin-classes/debug",
                "intermediates/kotlin-classes/debug",
                "intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes"
            ).map { project.file("build/$it") }.filter(File::isDirectory)
        }.joinToString(",") { it.absolutePath })
        property("sonar.projectKey", "Sundbybergs-IT_Crom-Fortune")
        property("sonar.organization", "sundbybergs-it")
        property("sonar.host.url", "https://sonarcloud.io")
        property("sonar.projectName", "Crom Fortune :: Android")
        property("sonar.sourceEncoding", "UTF-8")
        property("sonar.coverage.exclusions", "**/build.gradle.kts,**/R.class,**/R\$*.class,**/BuildConfig.*,**/Manifest*.*,**/BR.class,**/DataBinderMapperImpl.class,**/DataBindingInfo.class,**/databinding/*Binding.class")
        property("sonar.qualitygate.wait", "true")
        property("sonar.java.coveragePlugin", "jacoco")
        property("sonar.coverage.jacoco.xmlReportPaths", "${layout.buildDirectory.get().asFile.absolutePath}/reports/jacoco/aggregate/jacoco.xml")
    }

}
