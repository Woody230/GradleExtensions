import org.gradle.api.tasks.testing.Test

// TestKit defaults to a Gradle user home under each module's build/tmp/test/work directory.
// Sharing one directory outside the workspace avoids several gigabytes of duplicate caches
// per module and keeps Gradle caches out of IDE indexing/analysis.
val testKitDir = providers.gradleProperty("testkit.dir")
    .orElse(gradle.gradleUserHomeDir.resolve("testkit").resolve("gradle-extensions").absolutePath)

allprojects {
    tasks.withType<Test>().configureEach {
        systemProperty("org.gradle.testkit.dir", testKitDir.get())

        // Gradle reflection requires java.lang to be opened on newer JDKs.
        jvmArgs("--add-opens=java.base/java.lang=ALL-UNNAMED")
    }
}
