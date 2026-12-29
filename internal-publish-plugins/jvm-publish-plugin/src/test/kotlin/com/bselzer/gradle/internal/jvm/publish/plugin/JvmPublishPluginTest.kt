package com.bselzer.gradle.internal.jvm.publish.plugin

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import org.gradle.api.Project
import org.gradle.api.internal.project.ProjectInternal
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.api.publish.maven.internal.publication.MavenPomInternal
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class JvmPublishPluginTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    /** Verifies that the jvm publish extension getter reuses its instance and the config block applies changes. */
    @Test
    fun jvmPublishExtension_getterReusesInstance_andConfigBlockAppliesChanges() {
        // Arrange
        val project = ProjectBuilder.builder().build()

        // Act
        val first = project.jvmPublishExtension
        val second = project.jvmPublishExtension
        project.jvmPublishExtension {
            coordinates.category.set("gradle")
            version.set("3.1.4")
            description.set("Configured via lambda")
        }

        // Assert
        assertSame(first, second)
        assertEquals("gradle", project.jvmPublishExtension.coordinates.category.get())
        assertEquals("3.1.4", project.jvmPublishExtension.version.get())
        assertEquals("Configured via lambda", project.jvmPublishExtension.description.get())
    }

    /** Verifies that the plugin applies Dokka and vanniktech publishing and injects javadoc and sources properties. */
    @Test
    fun plugin_appliesDokkaVanniktech_andInjectsJavadocAndSourcesProperties() {
        // Arrange
        val dir = tempFolder.newFolder("jvmPublish")
        File(dir, "local.properties").writeText("signing.enabled=false\npublish.javadoc=false\npublish.sources=true")
        val project = ProjectBuilder.builder().withProjectDir(dir).build()
        project.pluginManager.apply("org.jetbrains.kotlin.jvm")

        // Act
        project.pluginManager.apply(JvmPublishPlugin::class.java)

        // Assert
        assertTrue(project.pluginManager.hasPlugin("org.jetbrains.dokka"))
        assertTrue(project.pluginManager.hasPlugin("com.vanniktech.maven.publish.base"))
        assertEquals("false", project.findProperty("RELEASE_JAVADOC_ENABLED"))
        assertEquals("true", project.findProperty("RELEASE_SOURCES_ENABLED"))

        // Act
        project.jvmPublishExtension {
            coordinates.category.set("gradle")
            coordinates.module.set("jvm-library")
            version.set("1.0.0")
            description.set("A JVM library")
            repository.set("https://github.com/Example/jvm-library")
        }
        project.evaluate()

        // Assert
        val publications = project.extensions.getByType(PublishingExtension::class.java)
            .publications
            .withType(MavenPublication::class.java)
        assertTrue(publications.isNotEmpty(), "Expected MavenPublication for KotlinJvm platform")
        val pom = publications.first().pom as MavenPomInternal
        assertEquals("A JVM library", pom.description.get())
        assertEquals("Gradle Jvm Library", pom.name.get())
        assertNotNull(pom.developers.firstOrNull { developer -> developer.id.get() == "Woody230" })
    }

    /** Verifies that enabling javadoc via local properties configures the Dokka javadoc jar without error. */
    @Test
    fun javadocEnabledViaLocalProperties_configuresDokkaJavadocJarWithoutError() {
        // Arrange
        val dir = tempFolder.newFolder("jvmPublishJavadoc")
        File(dir, "local.properties").writeText("signing.enabled=false\npublish.javadoc=true\npublish.sources=false")
        val project = ProjectBuilder.builder().withProjectDir(dir).build()
        project.pluginManager.apply("org.jetbrains.kotlin.jvm")
        project.pluginManager.apply(JvmPublishPlugin::class.java)

        // Assert
        assertEquals("true", project.findProperty("RELEASE_JAVADOC_ENABLED"))
        assertEquals("false", project.findProperty("RELEASE_SOURCES_ENABLED"))

        // Act
        project.jvmPublishExtension {
            coordinates.category.set("gradle")
            version.set("2.0.0")
            description.set("Javadoc enabled library")
            repository.set("https://github.com/Example/javadoc-lib")
        }
        project.evaluate()

        // Assert
        val publications = project.extensions.getByType(PublishingExtension::class.java)
            .publications
            .withType(MavenPublication::class.java)
        assertTrue(publications.isNotEmpty())
    }

    private fun Project.evaluate() {
        (this as ProjectInternal).evaluate()
    }
}
