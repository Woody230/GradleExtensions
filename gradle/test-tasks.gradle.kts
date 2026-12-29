import org.gradle.api.tasks.testing.Test

// TestKit defaults to a Gradle user home under each module's build/tmp/test/work directory.
// Keep those Gradle caches outside the workspace so they are not indexed/analyzed by IDEs.
// Each test task gets its own directory under the shared base to avoid concurrent TestKit
// daemons competing for the same Gradle user home while modules run in parallel.
val testKitBaseDir = providers.gradleProperty("testkit.dir")
    .orElse(gradle.gradleUserHomeDir.resolve("testkit").resolve("gradle-extensions").absolutePath)

allprojects {
    tasks.withType<Test>().configureEach {
        val moduleName = "${rootProject.name}${project.path.replace(':', '-')}"
        val testKitDir = File(testKitBaseDir.get(), moduleName)
        systemProperty("org.gradle.testkit.dir", testKitDir.absolutePath)

        // Gradle reflection requires java.lang to be opened on newer JDKs.
        jvmArgs("--add-opens=java.base/java.lang=ALL-UNNAMED")
    }
}
