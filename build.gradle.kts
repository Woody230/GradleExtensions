allprojects {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

apply(from = "gradle/composite-tasks.gradle.kts")
apply(from = "gradle/test-tasks.gradle.kts")