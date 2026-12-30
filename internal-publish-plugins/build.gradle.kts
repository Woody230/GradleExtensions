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
        classpath(libs.kotlin.dsl.plugin)
    }
}

// NOTE must use root project: extension libs does not exist https://github.com/gradle/gradle/issues/18237
subprojects {
    apply(plugin = rootProject.libs.plugins.kotlin.dsl.get().pluginId)

    dependencies {
        add("testImplementation", rootProject.libs.kotlin.test.junit.get())
        add("testImplementation", gradleTestKit())
    }
}

apply(from = "../gradle/composite-tasks.gradle.kts")
apply(from = "../gradle/test-tasks.gradle.kts")