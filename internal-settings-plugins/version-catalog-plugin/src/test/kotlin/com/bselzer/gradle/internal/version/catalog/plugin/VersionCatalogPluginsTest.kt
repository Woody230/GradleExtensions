package com.bselzer.gradle.internal.version.catalog.plugin

import com.bselzer.gradle.testing.ConfigurationCache
import com.bselzer.gradle.testing.InternalCatalogArtifact
import io.github.woody230.gradle.internal.build.configuration.BuildConfiguration
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import org.gradle.testkit.runner.GradleRunner
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class VersionCatalogPluginsTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    /** Verifies that the version catalog plugin creates the libs catalog from a parent gradle folder. */
    @Test
    fun versionCatalogPlugin_createsLibsCatalog_fromParentGradleFolder() {
        // Arrange
        val parent = tempFolder.newFolder("parent")
        File(parent, "gradle").mkdirs()
        File(parent, "gradle/libs.versions.toml").writeText(
            """
            [versions]
            demo = "1.2.3"
            [libraries]
            demo-lib = { module = "com.example:demo", version.ref = "demo" }
            """.trimIndent()
        )
        val projectDir = File(parent, "project").apply { mkdirs() }
        File(projectDir, "settings.gradle").writeText(
            """
            plugins {
                id 'io.github.woody230.gradle.internal.version-catalog'
            }
            rootProject.name = 'project'
            """.trimIndent()
        )
        File(projectDir, "build.gradle").writeText(
            """
            tasks.register('printCatalog') {
                doLast {
                    def catalogs = project.extensions.getByType(org.gradle.api.artifacts.VersionCatalogsExtension)
                    def libs = catalogs.named('libs')
                    println 'FOUND_VERSION=' + libs.findVersion('demo').orElse(null)?.requiredVersion
                    println 'FOUND_LIB=' + libs.findLibrary('demo-lib').orElse(null)?.get()?.toString()
                }
            }
            """.trimIndent()
        )

        // Act
        val result = GradleRunner.create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withArguments("printCatalog", "--stacktrace")
            .build()

        // Assert
        assertTrue(result.output.contains("FOUND_VERSION=1.2.3"), result.output)
        assertTrue(result.output.contains("com.example:demo:1.2.3"), result.output)
    }

    /** Verifies that the version catalog plugin skips creating libs when the file is inside the root directory. */
    @Test
    fun versionCatalogPlugin_skipsCreatingLibs_whenFileIsInsideRootDir() {
        // Arrange
        val dir = tempFolder.newFolder("rootHasToml")
        File(dir, "gradle").mkdirs()
        File(dir, "gradle/libs.versions.toml").writeText(
            """
            [versions]
            local = "9.9.9"
            [libraries]
            local-lib = { module = "com.local:lib", version.ref = "local" }
            """.trimIndent()
        )
        File(dir, "settings.gradle").writeText(
            """
            plugins {
                id 'io.github.woody230.gradle.internal.version-catalog'
            }
            rootProject.name = 'rootHasToml'
            """.trimIndent()
        )
        File(dir, "build.gradle").writeText(
            """
            tasks.register('printCatalog') {
                doLast {
                    def libs = project.extensions.getByType(org.gradle.api.artifacts.VersionCatalogsExtension).named('libs')
                    println 'LOCAL_VERSION=' + libs.findVersion('local').orElse(null)?.requiredVersion
                }
            }
            """.trimIndent()
        )

        // Act
        val result = GradleRunner.create()
            .withProjectDir(dir)
            .withPluginClasspath()
            .withArguments("printCatalog", "--stacktrace")
            .build()

        // Assert
        assertTrue(result.output.contains("LOCAL_VERSION=9.9.9"), result.output)
    }

    /** Verifies that the version catalog plugin skips creating libs when the libs catalog is already registered. */
    @Test
    fun versionCatalogPlugin_skipsCreatingLibs_whenLibsCatalogAlreadyRegistered() {
        // Arrange
        val parent = tempFolder.newFolder("alreadyRegistered")
        File(parent, "gradle").mkdirs()
        File(parent, "gradle/libs.versions.toml").writeText("[versions]\nparent = \"1.0.0\"")
        val projectDir = File(parent, "project").apply { mkdirs() }
        File(projectDir, "custom.versions.toml").writeText("[versions]\nmine = \"5.5.5\"")
        File(projectDir, "settings.gradle").writeText(
            """
            plugins {
                id 'io.github.woody230.gradle.internal.version-catalog'
            }
            dependencyResolutionManagement {
                versionCatalogs {
                    create('libs') {
                        from(files('custom.versions.toml'))
                    }
                }
            }
            rootProject.name = 'project'
            """.trimIndent()
        )
        File(projectDir, "build.gradle").writeText(
            """
            tasks.register('printCatalog') {
                doLast {
                    def libs = project.extensions.getByType(org.gradle.api.artifacts.VersionCatalogsExtension).named('libs')
                    println 'MINE_VERSION=' + libs.findVersion('mine').orElse(null)?.requiredVersion
                }
            }
            """.trimIndent()
        )

        // Act
        val result = GradleRunner.create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withArguments("printCatalog", "--stacktrace")
            .build()

        // Assert
        assertTrue(result.output.contains("MINE_VERSION=5.5.5"), result.output)
    }

    /** Verifies that the version catalog plugin fails clearly when libs.versions.toml cannot be found. */
    @Test
    fun versionCatalogPlugin_failsClearly_whenLibsVersionsTomlCannotBeFound() {
        // Arrange
        val dir = tempFolder.newFolder("noToml")
        File(dir, "settings.gradle").writeText(
            """
            plugins {
                id 'io.github.woody230.gradle.internal.version-catalog'
            }
            rootProject.name = 'noToml'
            """.trimIndent()
        )

        // Act
        val result = GradleRunner.create()
            .withProjectDir(dir)
            .withPluginClasspath()
            .withArguments("help", "--stacktrace")
            .buildAndFail()

        // Assert
        assertTrue(result.output.contains("Unable to find the libs.versions.toml file"), result.output)
    }

    /** Verifies that the internal version catalog plugin registers the internal libs catalog and repositories. */
    @Test
    fun internalVersionCatalogPlugin_registersIoGithubWoody230GradleInternalLibsCatalogAndRepositories() {
        // Arrange
        val dir = tempFolder.newFolder("internalCatalog")
        val localRepository = tempFolder.newFolder("internalCatalogM2")
        InternalCatalogArtifact.publish(localRepository, BuildConfiguration.libs_woody230_gradle_internal_libs)
        File(dir, "settings.gradle").writeText(
            """
            plugins {
                id 'io.github.woody230.gradle.internal.internal-version-catalog'
            }
            dependencyResolutionManagement.repositories.each { println 'SETTINGS_REPO=' + it.name }
            rootProject.name = 'internalCatalog'
            """.trimIndent()
        )
        File(dir, "build.gradle").writeText(
            """
            tasks.register('printInternalCatalog') {
                doLast {
                    def catalogs = project.extensions.getByType(org.gradle.api.artifacts.VersionCatalogsExtension)
                    println 'HAS_INTERNAL_CATALOG=' + catalogs.catalogNames.contains('ioGithubWoody230GradleInternalLibs')
                    def internalLibs = catalogs.named('ioGithubWoody230GradleInternalLibs')
                    println 'INTERNAL_LIB_PRESENT=' + internalLibs.findLibrary('sample').isPresent()
                }
            }
            """.trimIndent()
        )

        // Act
        val result = GradleRunner.create()
            .withProjectDir(dir)
            .withPluginClasspath()
            .withArguments("-Dmaven.repo.local=${localRepository.absolutePath}", "printInternalCatalog", "--stacktrace")
            .build()

        // Assert
        assertTrue(result.output.contains("HAS_INTERNAL_CATALOG=true"), result.output)
        assertTrue(result.output.contains("INTERNAL_LIB_PRESENT=true"), result.output)
        assertTrue(result.output.contains("SETTINGS_REPO=MavenRepo"), result.output)
        assertTrue(result.output.contains("SETTINGS_REPO=MavenLocal"), result.output)
    }

    /** Verifies that a build applying the version catalog plugin reuses the configuration cache. */
    @Test
    fun versionCatalogPlugin_buildReusesConfigurationCache() {
        // Arrange
        val parent = tempFolder.newFolder("cacheParent")
        File(parent, "gradle").mkdirs()
        File(parent, "gradle/libs.versions.toml").writeText("[versions]\ndemo = \"1.2.3\"\n")
        val projectDir = File(parent, "project").apply { mkdirs() }
        File(projectDir, "settings.gradle").writeText(
            """
            plugins {
                id 'io.github.woody230.gradle.internal.version-catalog'
            }
            rootProject.name = 'cacheProject'
            """.trimIndent()
        )

        // Act and Assert
        ConfigurationCache.assertReuses(
            { GradleRunner.create().withProjectDir(projectDir).withPluginClasspath() },
            "help",
            "--stacktrace"
        )
    }
}
