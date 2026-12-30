package com.bselzer.gradle.internal.version.catalog.publish.plugin

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import org.gradle.api.Project
import org.gradle.api.internal.project.ProjectInternal
import org.gradle.api.plugins.catalog.CatalogPluginExtension
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.api.publish.maven.internal.publication.MavenPomInternal
import org.gradle.testfixtures.ProjectBuilder
import org.gradle.testkit.runner.GradleRunner
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class VersionCatalogPublishPluginTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    /** Verifies that the version catalog publish extension getter reuses its instance and collects from files. */
    @Test
    fun versionCatalogPublishExtension_getterReusesInstance_andCollectsFromFiles() {
        // Arrange
        val project = ProjectBuilder.builder().build()

        // Act
        val extension = project.versionCatalogPublishExtension
        val second = project.versionCatalogPublishExtension

        // Assert
        assertSame(extension, second)
        assertTrue(extension.from.files.isEmpty())

        // Arrange
        val toml = File(project.projectDir, "custom.versions.toml").apply {
            writeText("[versions]\na = \"1.0\"\n")
        }

        // Act
        project.versionCatalogPublishExtension {
            from.from(toml)
        }

        // Assert
        assertEquals(setOf(toml), project.versionCatalogPublishExtension.from.files)
    }

    /** Verifies that the plugin applies version catalog and Maven publishing plugins and configures the POM. */
    @Test
    fun plugin_appliesVersionCatalogAndMavenPublishPlugins_andConfiguresPom() {
        // Arrange
        val dir = tempFolder.newFolder("catalogPublish")
        File(dir, "local.properties").writeText("signing.enabled=false\n")
        val toml = File(dir, "custom.versions.toml")
        toml.writeText(
            """
            [versions]
            customVersion = "4.5.6"
            [libraries]
            custom-lib = { module = "com.example:custom-lib", version.ref = "customVersion" }
            """.trimIndent()
        )
        val project = ProjectBuilder.builder().withProjectDir(dir).build()

        // Act
        project.pluginManager.apply(VersionCatalogPublishPlugin::class.java)

        // Assert
        assertTrue(project.pluginManager.hasPlugin("version-catalog"))
        assertTrue(project.pluginManager.hasPlugin("com.vanniktech.maven.publish.base"))

        // Act
        project.versionCatalogPublishExtension {
            from.from(toml)
            coordinates.category.set("gradle.internal")
            version.set("1.2.3")
            description.set("Published version catalog")
            repository.set("https://github.com/Example/catalog")
        }
        project.evaluate()

        // Assert
        assertNotNull(project.extensions.findByType(CatalogPluginExtension::class.java))
        val publications = project.extensions.getByType(PublishingExtension::class.java)
            .publications
            .withType(MavenPublication::class.java)
        assertTrue(publications.isNotEmpty())
        val pom = publications.first().pom as MavenPomInternal
        assertEquals("Published version catalog", pom.description.get())
        assertTrue(pom.name.get().startsWith("Gradle Internal"), pom.name.get())
    }

    /** Verifies that generateCatalogAsToml uses the configured from file. */
    @Test
    fun generateCatalogAsToml_usesConfiguredFromFile() {
        // Arrange
        val dir = tempFolder.newFolder("catalogTestKit")
        File(dir, "local.properties").writeText("signing.enabled=false\n")
        File(dir, "custom.versions.toml").writeText(
            """
            [versions]
            myver = "7.7.7"
            [libraries]
            mylib = { module = "com.acme:mylib", version.ref = "myver" }
            """.trimIndent()
        )
        File(dir, "settings.gradle.kts").writeText(
            """
            pluginManagement {
                repositories {
                    mavenCentral()
                    google()
                    gradlePluginPortal()
                }
            }
            dependencyResolutionManagement {
                repositories {
                    mavenCentral()
                    google()
                    gradlePluginPortal()
                }
            }
            rootProject.name = "catalog-testkit"
            """.trimIndent()
        )
        File(dir, "build.gradle.kts").writeText(
            """
            import com.bselzer.gradle.internal.version.catalog.publish.plugin.versionCatalogPublishExtension

            plugins {
                id("io.github.woody230.gradle.internal.version-catalog-publish")
            }

            versionCatalogPublishExtension {
                from.from(file("custom.versions.toml"))
                coordinates.category.set("gradle.internal")
                version.set("1.0.0")
                description.set("Catalog for testing")
                repository.set("https://github.com/Example/catalog")
            }
            """.trimIndent()
        )

        // Act
        val arguments = arrayOf("generateCatalogAsToml", "--configuration-cache", "--stacktrace")
        val result = GradleRunner.create()
            .withProjectDir(dir)
            .withPluginClasspath()
            .withArguments(*arguments)
            .build()
        val secondResult = GradleRunner.create()
            .withProjectDir(dir)
            .withPluginClasspath()
            .withArguments(*arguments)
            .build()

        // Assert
        assertTrue(result.output.contains("BUILD SUCCESSFUL"), result.output)
        assertTrue(result.output.contains("Configuration cache entry stored."), result.output)
        assertTrue(secondResult.output.contains("Reusing configuration cache."), secondResult.output)
        val generated = File(dir, "build/version-catalog/custom.versions.toml")
        val outputToml = if (generated.exists()) {
            generated.readText()
        } else {
            val candidates = File(dir, "build").walkTopDown()
                .filter { file -> file.isFile && file.extension == "toml" }
                .toList()
            assertTrue(candidates.isNotEmpty(), "No generated TOML found under build/")
            candidates.first().readText()
        }
        assertTrue(outputToml.contains("group = \"com.acme\""), outputToml)
        assertTrue(outputToml.contains("name = \"mylib\""), outputToml)
        assertTrue(outputToml.contains("7.7.7"), outputToml)
    }

    private fun Project.evaluate() {
        (this as ProjectInternal).evaluate()
    }
}
