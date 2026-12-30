package com.bselzer.gradle.internal.version.catalog.libs

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import org.gradle.testkit.runner.GradleRunner
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class LibsVersionCatalogTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    /** Verifies that the repository version catalog resolves as a Gradle version catalog. */
    @Test
    fun repositoryVersionCatalogTomlResolvesAsGradleVersionCatalog() {
        // Arrange
        var catalogFile: File? = null
        var cursor: File? = File(System.getProperty("user.dir")).canonicalFile
        while (cursor != null) {
            val candidate = File(cursor, "gradle/libs.versions.toml")
            if (candidate.isFile) {
                catalogFile = candidate
                break
            }
            cursor = cursor.parentFile
        }
        val canonicalCatalog = (catalogFile ?: File("missing/libs.versions.toml")).canonicalFile
        assertTrue(canonicalCatalog.isFile, "Expected repository libs.versions.toml at $canonicalCatalog")

        val expectedProjectVersion = Regex("^\\s*woody230-gradle\\s*=\\s*\"([^\"]+)\"", RegexOption.MULTILINE)
            .find(canonicalCatalog.readText())
            ?.groupValues
            ?.get(1)
        assertTrue(expectedProjectVersion != null, "Expected woody230-gradle version in $canonicalCatalog")

        val dir = tempFolder.newFolder("catalog-consumer")
        val escapedPath = canonicalCatalog.absolutePath.replace("\\", "\\\\")
        val settings = """
            dependencyResolutionManagement {
                versionCatalogs {
                    create("repoLibs") {
                        from(files("$escapedPath"))
                    }
                }
                repositories { mavenCentral() }
            }
            rootProject.name = "catalog-consumer"
        """.trimIndent()
        File(dir, "settings.gradle.kts").writeText(settings)

        val build = """
            plugins { java }
            tasks.register("verifyCatalog") {
                doLast {
                    val libs = project.extensions.getByType(org.gradle.api.artifacts.VersionCatalogsExtension::class.java).named("repoLibs")
                    val woodyVer = libs.findVersion("woody230-gradle").orElse(null)
                    check(woodyVer != null && woodyVer.requiredVersion == "$expectedProjectVersion") { "Unexpected woody230-gradle version: ${'$'}woodyVer" }
                    check(libs.findLibrary("kotlin-plugin").isPresent) { "kotlin-plugin alias missing" }
                    check(libs.findLibrary("kotlin-test-junit").isPresent) { "kotlin-test-junit alias missing" }
                    check(libs.findLibrary("android-plugin").isPresent) { "android-plugin alias missing" }
                    check(libs.findPlugin("multiplatform").orElse(null)?.get()?.pluginId == "org.jetbrains.kotlin.multiplatform") { "multiplatform plugin alias mismatch" }
                    check(libs.findPlugin("woody230-gradle-convention-jvm").isPresent) { "convention jvm plugin alias missing" }
                    val allLibs = libs.libraryAliases.size
                    check(allLibs >= 20) { "Expected many libraries in repo catalog, found ${'$'}allLibs" }
                    println("CATALOG_VERIFIED=true")
                }
            }
        """.trimIndent()
        File(dir, "build.gradle.kts").writeText(build)

        // Act
        val result = GradleRunner.create()
            .withProjectDir(dir)
            .withArguments("verifyCatalog", "--stacktrace")
            .build()

        // Assert
        assertTrue(result.output.contains("CATALOG_VERIFIED=true"), result.output)
        assertTrue(result.output.contains("BUILD SUCCESSFUL"), result.output)
    }
}
