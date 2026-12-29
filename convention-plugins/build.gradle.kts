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

tasks.withType<Test>().configureEach {
    // Gradle reflection requires java.lang to be opened on newer JDKs.
    jvmArgs("--add-opens=java.base/java.lang=ALL-UNNAMED")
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
    // Nothing needs to be published.
}

tasks.register("publishRecursivelyToMavenLocal") {
    // Nothing needs to be published.
}