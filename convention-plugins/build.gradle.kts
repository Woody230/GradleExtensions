import org.gradle.api.tasks.testing.Test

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

// Share the property key objects with the internal modules without creating a build cycle.
kotlin {
    sourceSets {
        val main by getting {
            kotlin.srcDir("../internal-common/properties/src/main/kotlin")
        }
    }
}

tasks.withType<Test>().configureEach {
    // Gradle reflection requires java.lang to be opened on newer JDKs.
    jvmArgs("--add-opens=java.base/java.lang=ALL-UNNAMED")
}

apply(from = "../gradle/composite-tasks.gradle.kts")