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

tasks.register("buildRecursively") {
    group = "composite"
    val tasks = getTasksByName("build", true)
    dependsOn(tasks)
}

tasks.register("testRecursively") {
    group = "composite"
    val tasks = getTasksByName("test", true)
    dependsOn(tasks)
}

tasks.register("publishRecursivelyToMavenCentral") {
    group = "composite"
    val tasks = getTasksByName("publishAllPublicationsToMavenCentralRepository", true)
    dependsOn(tasks)
}

tasks.register("publishRecursivelyToMavenLocal") {
    group = "composite"
    val tasks = getTasksByName("publishToMavenLocal", true)
    dependsOn(tasks)
}