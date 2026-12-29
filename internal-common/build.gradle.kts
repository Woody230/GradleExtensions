allprojects {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

buildscript {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }

    dependencies {
        classpath(libs.buildkonfig.plugin)
    }
}

subprojects {
    pluginManager.withPlugin("java") {
        dependencies {
            add("testImplementation", rootProject.libs.kotlin.test.junit.get())
            add("testImplementation", gradleTestKit())
        }
    }
}

apply(from = "../gradle/composite-tasks.gradle.kts")
apply(from = "../gradle/test-tasks.gradle.kts")