package com.bselzer.gradle.internal.multiplatform.test.plugin

import io.github.woody230.gradle.internal.build.configuration.BuildConfiguration
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.gradle.api.Project
import org.gradle.api.tasks.testing.AbstractTestTask
import org.gradle.testfixtures.ProjectBuilder
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

class MultiplatformTestPluginTest {
    /** Verifies that the plugin adds commonTest and jvmTest dependencies and disables failOnNoDiscoveredTests. */
    @Test
    fun plugin_addsCommonTestAndJvmTestDependencies_andDisablesFailOnNoDiscoveredTests() {
        // Arrange
        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply("org.jetbrains.kotlin.multiplatform")
        project.extensions.getByType(KotlinMultiplatformExtension::class.java).jvm()

        // Act
        project.pluginManager.apply(MultiplatformTestPlugin::class.java)

        // Assert
        val commonTestDeps = depsFor(project, "commonTestImplementation")
        val expectedCommon = listOf(
            BuildConfiguration.libs_kotlin_test,
            BuildConfiguration.libs_kotlin_test_annotations,
            BuildConfiguration.libs_kotlin_reflect
        )
        for (coordinate in expectedCommon) {
            assertTrue(commonTestDeps.contains(coordinate.substringBeforeLast(":")), commonTestDeps.toString())
        }
        val jvmTestDeps = depsFor(project, "jvmTestImplementation")
        val expectedJvm = listOf(
            BuildConfiguration.libs_kotlin_test_junit,
            BuildConfiguration.libs_kotlin_reflect
        )
        for (coordinate in expectedJvm) {
            assertTrue(jvmTestDeps.contains(coordinate.substringBeforeLast(":")), jvmTestDeps.toString())
        }
        val testTasks = project.tasks.withType(AbstractTestTask::class.java).toList()
        assertTrue(testTasks.isNotEmpty())
        for (task in testTasks) {
            assertEquals(false, task.failOnNoDiscoveredTests.get(), "Expected failOnNoDiscoveredTests=false for ${task.name}")
        }
    }

    /** Verifies that GenerateRobolectricPropertiesTask writes the sdk version to a robolectric.properties file. */
    @Test
    fun generateRobolectricPropertiesTask_writesSdkVersion_toPropertiesFile() {
        // Arrange
        val project = ProjectBuilder.builder().build()
        val outputDir = File(project.projectDir, "custom-robolectric")
        val task = project.tasks
            .register("testGenerateProps", MultiplatformTestPlugin.GenerateRobolectricPropertiesTask::class.java)
            .get()
        task.sdk.set(34)
        task.outputDir.set(outputDir)

        // Act
        task.generate()

        // Assert
        val file = File(outputDir, "robolectric.properties")
        assertTrue(file.isFile)
        assertEquals("sdk=34", file.readText())
    }

    private fun depsFor(project: Project, configurationName: String): Set<String> = project.configurations
        .getByName(configurationName)
        .dependencies
        .mapNotNull { dependency -> dependency.group?.let { group -> "$group:${dependency.name}" } }
        .toSet()
}
