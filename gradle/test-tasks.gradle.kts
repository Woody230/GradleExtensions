import org.gradle.api.NamedDomainObjectContainer
import org.gradle.api.file.SourceDirectorySet
import org.gradle.api.plugins.ExtensionAware
import org.gradle.api.tasks.testing.Test

// TestKit defaults to a Gradle user home under each module's build/tmp/test/work directory.
// Keep those Gradle caches outside the workspace so they are not indexed/analyzed by IDEs.
// Each test task gets its own directory under the shared base to avoid concurrent TestKit
// daemons competing for the same Gradle user home while modules run in parallel.
val testKitBaseDir = providers.gradleProperty("testkit.dir")
    .orElse(gradle.gradleUserHomeDir.resolve("testkit").resolve("gradle-extensions").absolutePath)

// Shared Kotlin test utilities (configuration-cache runner, Android SDK lookup, internal catalog fixture).
val repositoryRoot = generateSequence(rootDir) { it.parentFile }
    .firstOrNull { it.resolve("gradle/composite-tasks.gradle.kts").isFile }
    ?: error("Could not locate the repository root from $rootDir")
val sharedTestSourcesDir = repositoryRoot.resolve("gradle/test-utils/src")

fun Project.addSharedTestSources() {
    // Only add shared helpers to modules that actually have tests, otherwise Gradle 9
    // treats modules without tests as misconfigured test tasks.
    if (!file("src/test").isDirectory || extra.has("sharedTestSourcesAdded")) {
        return
    }

    val kotlinExtension = extensions.findByName("kotlin") as? ExtensionAware
        ?: error("Kotlin extension is not available in $path")
    val sourceSets = kotlinExtension.extensions.findByName("sourceSets") as? NamedDomainObjectContainer<*>
        ?: error("Kotlin sourceSets extension is not available in $path")
    val testSourceSet = sourceSets.findByName("test") ?: return
    val getKotlin = testSourceSet.javaClass.methods.firstOrNull { method ->
        method.name == "getKotlin" && method.parameterCount == 0
    } ?: error("KotlinSourceSet.kotlin is not available in $path")
    val kotlinSources = getKotlin.invoke(testSourceSet) as? SourceDirectorySet
        ?: error("KotlinSourceSet.kotlin is not a SourceDirectorySet in $path")

    kotlinSources.srcDir(sharedTestSourcesDir)
    extra["sharedTestSourcesAdded"] = true
}

allprojects {
    plugins.withId("org.jetbrains.kotlin.jvm") {
        addSharedTestSources()
    }

    tasks.withType<Test>().configureEach {
        val moduleName = "${rootProject.name}${project.path.replace(':', '-')}"
        val testKitDir = File(testKitBaseDir.get(), moduleName)
        systemProperty("org.gradle.testkit.dir", testKitDir.absolutePath)

        // Gradle reflection requires java.lang to be opened on newer JDKs.
        jvmArgs("--add-opens=java.base/java.lang=ALL-UNNAMED")
    }
}
