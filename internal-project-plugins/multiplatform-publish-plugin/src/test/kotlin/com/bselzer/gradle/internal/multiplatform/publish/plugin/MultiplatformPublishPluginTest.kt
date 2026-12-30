package com.bselzer.gradle.internal.multiplatform.publish.plugin

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue
import org.gradle.api.Project
import org.gradle.api.internal.project.ProjectInternal
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.api.publish.maven.internal.publication.MavenPomInternal
import org.gradle.testfixtures.ProjectBuilder
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class MultiplatformPublishPluginTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    /** Verifies that the multiplatform publish extension getter reuses its instance and the lambda applies values. */
    @Test
    fun multiplatformPublishExtension_getterReusesInstance_andLambdaAppliesValues() {
        // Arrange
        val project = ProjectBuilder.builder().build()

        // Act
        val first = project.multiplatformPublishExtension
        val second = project.multiplatformPublishExtension
        project.multiplatformPublishExtension {
            version.set("5.6.7")
            description.set("Custom multiplatform description")
        }

        // Assert
        assertSame(first, second)
        assertEquals("5.6.7", project.multiplatformPublishExtension.version.get())
        assertEquals("Custom multiplatform description", project.multiplatformPublishExtension.description.get())
    }

    /** Verifies that the plugin applies Dokka and Maven publishing and injects the javadoc and sources flags. */
    @Test
    fun plugin_appliesDokkaAndMavenPublish_andInjectsJavadocAndSourcesFlags() {
        // Arrange
        val project = newKmpPublishProject("kmp-no-javadoc", javadoc = false, sources = true)

        // Act and Assert
        assertTrue(project.pluginManager.hasPlugin("org.jetbrains.dokka"))
        assertTrue(project.pluginManager.hasPlugin("com.vanniktech.maven.publish.base"))
        assertEquals("false", project.findProperty("RELEASE_JAVADOC_ENABLED"))
        assertEquals("true", project.findProperty("RELEASE_SOURCES_ENABLED"))

        // Act
        project.multiplatformPublishExtension {
            coordinates.category.set("gradle.internal")
            coordinates.module.set("kmp-no-javadoc")
            version.set("1.0.0")
            description.set("KMP publication without javadoc")
            repository.set("https://github.com/Example/kmp")
        }
        project.evaluate()

        // Assert
        val publications = project.extensions.getByType(PublishingExtension::class.java)
            .publications
            .withType(MavenPublication::class.java)
        assertTrue(publications.isNotEmpty(), "Expected publications from KotlinMultiplatform platform")
        val pom = publications.first().pom as MavenPomInternal
        assertEquals("KMP publication without javadoc", pom.description.get())
        assertEquals("Gradle Internal Kmp No Javadoc", pom.name.get())
    }

    /** Verifies that enabling javadoc and sources configures Dokka javadoc and sources jars without error. */
    @Test
    fun plugin_configuresDokkaJavadocAndSourcesJars_whenEnabled() {
        // Arrange
        val project = newKmpPublishProject("kmp-javadoc", javadoc = true, sources = true)
        assertEquals("true", project.findProperty("RELEASE_JAVADOC_ENABLED"))
        assertEquals("true", project.findProperty("RELEASE_SOURCES_ENABLED"))

        // Act
        project.multiplatformPublishExtension {
            coordinates.category.set("gradle")
            coordinates.module.set("kmp-javadoc")
            version.set("2.0.0")
            description.set("KMP publication with javadoc")
            repository.set("https://github.com/Example/kmp-doc")
        }
        project.evaluate()

        // Assert
        val publications = project.extensions.getByType(PublishingExtension::class.java)
            .publications
            .withType(MavenPublication::class.java)
        assertTrue(publications.isNotEmpty())
    }

    private fun newKmpPublishProject(name: String, javadoc: Boolean, sources: Boolean): Project {
        val dir = tempFolder.newFolder(name)
        File(dir, "local.properties").writeText(
            """
            signing.enabled=false
            publish.javadoc=$javadoc
            publish.sources=$sources
            """.trimIndent()
        )
        val project = ProjectBuilder.builder().withName(name).withProjectDir(dir).build()
        project.pluginManager.apply("org.jetbrains.kotlin.multiplatform")
        project.extensions.getByType(KotlinMultiplatformExtension::class.java).jvm()
        project.pluginManager.apply(MultiplatformPublishPlugin::class.java)
        return project
    }

    private fun Project.evaluate() {
        (this as ProjectInternal).evaluate()
    }
}
