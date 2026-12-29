import org.gradle.api.tasks.testing.Test

allprojects {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }

    tasks.withType<Test>().configureEach {
        // Gradle reflection requires java.lang to be opened on newer JDKs.
        jvmArgs("--add-opens=java.base/java.lang=ALL-UNNAMED")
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