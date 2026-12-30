package com.bselzer.gradle.internal.plugin.publish.plugin

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import org.gradle.api.Project
import org.gradle.api.internal.project.ProjectInternal
import org.gradle.plugin.devel.GradlePluginDevelopmentExtension
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class PluginPublishPluginTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    /** Verifies that the plugin publish extension getter reuses its instance and tags default to an empty list. */
    @Test
    fun pluginPublishExtension_getterReusesInstance_andTagsHaveEmptyConvention() {
        // Arrange
        val project = ProjectBuilder.builder().build()

        // Act
        val extension = project.pluginPublishExtension
        val second = project.pluginPublishExtension

        // Assert
        assertSame(extension, second)
        assertTrue(extension.tags.get().isEmpty())

        // Act
        project.pluginPublishExtension {
            tags.set(listOf("one", "two"))
        }

        // Assert
        assertEquals(listOf("one", "two"), project.pluginPublishExtension.tags.get())
    }

    /** Verifies that a single plugin applies the name, display name, and description conventions. */
    @Test
    fun singlePlugin_appliesNameDisplayNameAndDescriptionConventions() {
        // Arrange
        val project = newProject("my-sample-plugin")
        project.pluginPublishExtension {
            coordinates.category.set("gradle.custom")
            version.set("1.0.0")
            description.set("Sample plugin description")
            repository.set("https://github.com/Example/sample")
            tags.set(listOf("common-tag"))
        }
        val extension = project.pluginPublishExtension
        with(extension) {
            project.plugin {
                className.set("com.example.SamplePlugin")
                tags.set(listOf("special"))
            }
        }

        // Assert
        assertEquals("portal-key", project.findProperty("gradle.publish.key"))
        assertEquals("portal-secret", project.findProperty("gradle.publish.secret"))

        // Act
        project.evaluate()

        // Assert
        assertEquals("io.github.woody230.gradle.custom", project.group)
        assertEquals("1.0.0", project.version)
        val gradlePlugin = project.extensions.getByType(GradlePluginDevelopmentExtension::class.java)
        assertEquals("https://github.com/Example/sample", gradlePlugin.website.orNull)
        assertEquals("https://github.com/Example/sample.git", gradlePlugin.vcsUrl.orNull)
        val expectedId = "io.github.woody230.gradle.custom.my-sample"
        val declaration = gradlePlugin.plugins.getByName(expectedId)
        assertEquals(expectedId, declaration.id)
        assertEquals("My Sample Plugin", declaration.displayName)
        assertEquals("Sample plugin description", declaration.description)
        assertEquals("com.example.SamplePlugin", declaration.implementationClass)
        assertEquals(setOf("common-tag", "special"), declaration.tags.get())
    }

    /** Verifies that multiple plugins use explicit declarations without applying the single plugin name convention. */
    @Test
    fun multiplePlugins_useExplicitDeclarations_withoutSinglePluginNameConvention() {
        // Arrange
        val project = newProject("multi-bundle-plugin")
        project.pluginPublishExtension {
            coordinates.group.set("org.example")
            coordinates.category.set("plugins")
            version.set("2.5.0")
            description.set("Bundle description")
            repository.set("https://github.com/Example/multi")
        }
        val extension = project.pluginPublishExtension
        with(extension) {
            project.plugin {
                name.set("alpha")
                displayName.set("Alpha Plugin")
                description.set("Alpha description")
                className.set("com.example.AlphaPlugin")
                tags.set(listOf("alpha-tag"))
            }
            project.plugin {
                name.set("beta")
                displayName.set("Beta Plugin")
                description.set("Beta description")
                className.set("com.example.BetaPlugin")
                tags.set(emptyList())
            }
        }

        // Act
        project.evaluate()

        // Assert
        val gradlePlugin = project.extensions.getByType(GradlePluginDevelopmentExtension::class.java)
        assertEquals(2, gradlePlugin.plugins.size)
        val alpha = gradlePlugin.plugins.getByName("org.example.plugins.alpha")
        assertEquals("Alpha Plugin", alpha.displayName)
        assertEquals("Alpha description", alpha.description)
        assertEquals("com.example.AlphaPlugin", alpha.implementationClass)
        assertEquals(setOf("alpha-tag"), alpha.tags.get())
        val beta = gradlePlugin.plugins.getByName("org.example.plugins.beta")
        assertEquals("Beta Plugin", beta.displayName)
        assertEquals("Beta description", beta.description)
        assertEquals("com.example.BetaPlugin", beta.implementationClass)
    }

    /** Verifies that publishing zero plugins fails with a descriptive check message. */
    @Test
    fun publishingZeroPlugins_failsWithDescriptiveCheckMessage() {
        // Arrange
        val project = newProject("empty-plugin")
        project.pluginPublishExtension {
            coordinates.category.set("gradle.custom")
            version.set("1.0.0")
            description.set("No plugins declared")
            repository.set("https://github.com/Example/empty")
        }

        // Act
        val error = try {
            project.evaluate()
            null
        } catch (throwable: Throwable) {
            throwable
        }

        // Assert
        assertNotNull(error, "Expected evaluation to fail when no plugins are declared")
        val messages = generateSequence(error) { throwable -> throwable.cause }
            .mapNotNull { throwable -> throwable.message }
            .toList()
        assertTrue(messages.any { message -> message.contains("At least one plugin must be published.") }, messages.toString())
    }

    private fun newProject(name: String): Project {
        val dir = tempFolder.newFolder(name)
        File(dir, "local.properties").writeText("signing.enabled=false\ngradle.key=portal-key\ngradle.secret=portal-secret")
        val project = ProjectBuilder.builder().withName(name).withProjectDir(dir).build()
        project.pluginManager.apply("java-gradle-plugin")
        project.pluginManager.apply(PluginPublishPlugin::class.java)
        return project
    }

    private fun Project.evaluate() {
        (this as ProjectInternal).evaluate()
    }
}
