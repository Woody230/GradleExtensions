package com.bselzer.gradle.internal.aboutlibraries.plugin

import com.bselzer.gradle.multiplatform.mainSourceSets
import io.github.woody230.gradle.internal.build.configuration.BuildConfiguration
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.gradle.testfixtures.ProjectBuilder
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.dsl.kotlinExtension

class AboutLibrariesPluginTest {
    /** Verifies that the plugin applies the AboutLibraries plugin without registering resource tasks when Moko is absent. */
    @Test
    fun appliesAboutLibrariesPlugin() {
        // Arrange
        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply("java")

        // Act
        project.pluginManager.apply(AboutLibrariesPlugin::class.java)

        // Assert
        assertTrue(project.pluginManager.hasPlugin("com.mikepenz.aboutlibraries.plugin"))
        assertFalse(project.tasks.names.contains("aboutLibrariesResource"))
    }

    /** Verifies that the plugin adds the AboutLibraries core dependency to the main source sets of a multiplatform project. */
    @Test
    fun addsAboutLibrariesCoreDependency_toMainSourceSets_whenMultiplatformApplied() {
        // Arrange
        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply("org.jetbrains.kotlin.multiplatform")
        project.extensions.getByType(KotlinMultiplatformExtension::class.java).jvm()

        // Act
        project.pluginManager.apply(AboutLibrariesPlugin::class.java)

        // Assert
        val groupArtifact = BuildConfiguration.libs_aboutlibraries_core.substringBeforeLast(":")
        val expectedGroup = groupArtifact.substringBefore(":")
        val expectedName = groupArtifact.substringAfter(":")
        val mainNames = project.kotlinExtension.mainSourceSets.map { it.name }
        assertTrue(mainNames.contains("commonMain") && mainNames.contains("jvmMain"), mainNames.toString())
        for (sourceSetName in mainNames) {
            val sourceSet = project.kotlinExtension.sourceSets.getByName(sourceSetName)
            val dependencies = project.configurations
                .getByName(sourceSet.implementationConfigurationName)
                .dependencies
            val hasDependency = dependencies.any { dependency ->
                dependency.group == expectedGroup && dependency.name == expectedName
            }
            val found = dependencies.map { dependency -> "${dependency.group}:${dependency.name}" }
            assertTrue(hasDependency, "Expected aboutlibraries-core in $sourceSetName, found: $found")
        }
    }
}
