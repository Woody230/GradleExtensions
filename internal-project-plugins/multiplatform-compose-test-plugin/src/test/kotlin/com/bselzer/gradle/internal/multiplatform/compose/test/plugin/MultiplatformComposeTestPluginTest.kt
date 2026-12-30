package com.bselzer.gradle.internal.multiplatform.compose.test.plugin

import io.github.woody230.gradle.internal.build.configuration.BuildConfiguration
import kotlin.test.Test
import kotlin.test.assertTrue
import org.gradle.testfixtures.ProjectBuilder
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

class MultiplatformComposeTestPluginTest {
    /** Verifies that the plugin adds the Compose UI test dependencies to androidHostTest when it is present. */
    @Test
    fun plugin_addsComposeUiTestDependencies_toAndroidHostTest_whenPresent() {
        // Arrange
        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply("org.jetbrains.kotlin.multiplatform")
        project.extensions.getByType(KotlinMultiplatformExtension::class.java).sourceSets.create("androidHostTest")

        // Act
        project.pluginManager.apply(MultiplatformComposeTestPlugin::class.java)

        // Assert
        val dependencies = project.configurations.getByName("androidHostTestImplementation").dependencies
        val coordinates = dependencies
            .mapNotNull { dependency -> dependency.group?.let { group -> "$group:${dependency.name}" } }
            .toSet()
        val expected = listOf(
            BuildConfiguration.libs_androidx_test_compose_ui,
            BuildConfiguration.libs_androidx_test_compose_ui_junit,
            BuildConfiguration.libs_androidx_test_compose_ui_manifest
        )
        for (coordinate in expected) {
            val groupArtifact = coordinate.substringBeforeLast(":")
            assertTrue(coordinates.contains(groupArtifact), coordinates.toString())
        }
    }

    /** Verifies that the plugin skips configuration cleanly when the androidHostTest source set is absent. */
    @Test
    fun plugin_skipsCleanly_whenAndroidHostTestSourceSetIsAbsent() {
        // Arrange
        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply("org.jetbrains.kotlin.multiplatform")

        // Act
        project.pluginManager.apply(MultiplatformComposeTestPlugin::class.java)
        val configuration = project.configurations.findByName("androidHostTestImplementation")

        // Assert
        assertTrue(configuration == null || configuration.dependencies.isEmpty())
    }
}
