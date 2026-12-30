plugins {
    `kotlin-dsl`
}

repositories {
    google()
    mavenCentral()
    gradlePluginPortal()
}

dependencies {
    implementation(libs.kotlin.plugin)
    implementation(libs.publish.plugin)
    implementation(libs.dokka.plugin)
    implementation(libs.vanniktech.publish.plugin)
    testImplementation(libs.kotlin.test.junit)
    testImplementation(gradleTestKit())
}

// Compile the shared property key objects and common extensions directly to avoid a build cycle.
kotlin {
    sourceSets {
        val main by getting {
            kotlin.srcDir("../internal-common/properties/src/main/kotlin")
            kotlin.srcDir("../common/function/src/main/kotlin/com/bselzer/gradle/function/gradle")
            kotlin.srcDir("../common/function/src/main/kotlin/com/bselzer/gradle/function/properties")
        }
    }
}

apply(from = "../gradle/composite-tasks.gradle.kts")
apply(from = "../gradle/test-tasks.gradle.kts")