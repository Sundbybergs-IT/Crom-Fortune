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

subprojects {

    sonar {

        properties {
            val buildDir = layout.buildDirectory.get().asFile
            val sourceDirectories = listOf("src/main/kotlin", "src/main/java")
                .filter { file(it).isDirectory }
                .joinToString(",")
            val testDirectories = listOf("src/test/kotlin", "src/test/java")
                .filter { file(it).isDirectory }
                .joinToString(",")
            if (sourceDirectories.isNotEmpty()) {
                property("sonar.sources", sourceDirectories)
            }
            if (testDirectories.isNotEmpty()) {
                property("sonar.tests", testDirectories)
            }
            property("sonar.java.binaries", listOf(
                "${buildDir}/classes/kotlin/main",
                "${buildDir}/intermediates/javac/debug/classes",
                "${buildDir}/tmp/kotlin-classes/debug",
                "${buildDir}/intermediates/kotlin-classes/debug",
                "${buildDir}/intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes"
            ).joinToString(","))
            property(
                "sonar.coverage.jacoco.xmlReportPaths",
                file("${buildDir}/reports/jacoco/jacocoTestReport/jacocoTestReport.xml").absolutePath
            )
            property("sonar.junit.reportPaths", listOf(
                "${buildDir}/test-results/testDebugUnitTest",
                "${buildDir}/test-results/test"
            ).joinToString(","))
        }

    }

}

fun isSnapshotVersion(): Boolean {
    val envSnapshotVersion = System.getenv("snapshotVersion")
    return envSnapshotVersion?.toBoolean() ?: true
}

sonar {

    properties {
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
