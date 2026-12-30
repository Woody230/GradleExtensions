package com.bselzer.gradle.internal.composite.build.plugin

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.gradle.testkit.runner.GradleRunner
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class CompositeBuildPluginTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    /** Verifies that a root build registers build and clean root tasks with descriptions and the composite group. */
    @Test
    fun rootBuild_registersBuildAndCleanRootTasks_withDescriptionsAndCompositeGroup() {
        // Arrange
        val dir = tempFolder.newFolder("standalone")
        File(dir, "settings.gradle").writeText(
            """
            plugins {
                id 'io.github.woody230.gradle.internal.composite-build'
            }
            rootProject.name = 'standalone'
            """.trimIndent()
        )
        File(dir, "build.gradle").writeText(
            """
            tasks.register('printTasks') {
                doLast {
                    ['assembleIncludedBuilds', 'buildIncludedBuilds', 'cleanIncludedBuilds'].each { name ->
                        def t = tasks.getByName(name)
                        println name + '|' + t.group + '|' + t.description
                    }
                    println 'HAS_LEAF_ASSEMBLE=' + (tasks.findByName('assemblyRecursively') != null)
                }
            }
            """.trimIndent()
        )

        // Act
        val result = GradleRunner.create()
            .withProjectDir(dir)
            .withPluginClasspath()
            .withArguments("printTasks", "--stacktrace")
            .build()

        // Assert
        assertTrue(
            result.output.contains("assembleIncludedBuilds|composite|Assembles the projects in the included builds."),
            result.output
        )
        assertTrue(
            result.output.contains("buildIncludedBuilds|composite|Assembles and tests the projects in the included builds."),
            result.output
        )
        assertTrue(
            result.output.contains("cleanIncludedBuilds|composite|Cleans the projects in the included builds."),
            result.output
        )
        assertTrue(result.output.contains("HAS_LEAF_ASSEMBLE=false"), result.output)
    }

    /** Verifies that root tasks aggregate assemble, build, and clean tasks from included build leaf tasks. */
    @Test
    fun rootTasks_aggregateAssembleBuildAndClean_fromIncludedBuildLeafTasks() {
        // Arrange
        val parent = tempFolder.newFolder("parent")
        val leaf = File(parent, "leaf").apply { mkdirs() }
        File(leaf, "sub").mkdirs()
        File(leaf, "settings.gradle").writeText(
            """
            plugins {
                id 'io.github.woody230.gradle.internal.composite-build'
            }
            rootProject.name = 'leaf'
            include('sub')
            """.trimIndent()
        )
        File(leaf, "build.gradle").writeText(
            """
            ['assemble', 'build', 'clean'].each { taskName ->
                tasks.register(taskName) {
                    doLast { println 'LEAF_ROOT_' + taskName.toUpperCase() }
                }
            }
            tasks.register('printLeafTasks') {
                doLast {
                    ['assembleRecursively', 'buildRecursively', 'cleanRecursively'].each { name ->
                        def t = tasks.getByName(name)
                        println name + '|' + t.group + '|' + t.description
                    }
                    println 'LEAF_HAS_ASSEMBLE_INCLUDED=' + (tasks.findByName('assembleIncludedBuilds') != null)
                }
            }
            """.trimIndent()
        )
        File(leaf, "sub/build.gradle").writeText(
            """
            ['assemble', 'build', 'clean'].each { taskName ->
                tasks.register(taskName) {
                    doLast { println 'LEAF_SUB_' + taskName.toUpperCase() }
                }
            }
            """.trimIndent()
        )
        File(parent, "settings.gradle").writeText(
            """
            plugins {
                id 'io.github.woody230.gradle.internal.composite-build'
            }
            rootProject.name = 'parent'
            includeBuild('leaf')
            """.trimIndent()
        )

        // Act
        val info = GradleRunner.create()
            .withProjectDir(parent)
            .withPluginClasspath()
            .withArguments(":leaf:printLeafTasks", "--stacktrace")
            .build()

        // Assert
        assertTrue(
            info.output.contains("assembleRecursively|composite|Assembles this project and all subprojects."),
            info.output
        )
        assertTrue(
            info.output.contains("buildRecursively|composite|Assembles and tests this project and all subprojects."),
            info.output
        )
        assertTrue(
            info.output.contains("cleanRecursively|composite|Cleans this project and all subprojects."),
            info.output
        )
        assertTrue(info.output.contains("LEAF_HAS_ASSEMBLE_INCLUDED=false"), info.output)

        // Act
        val assemble = GradleRunner.create()
            .withProjectDir(parent)
            .withPluginClasspath()
            .withArguments("assembleIncludedBuilds", "--stacktrace")
            .build()

        // Assert
        assertTrue(assemble.output.contains("LEAF_ROOT_ASSEMBLE"), assemble.output)
        assertTrue(assemble.output.contains("LEAF_SUB_ASSEMBLE"), assemble.output)

        // Act
        val build = GradleRunner.create()
            .withProjectDir(parent)
            .withPluginClasspath()
            .withArguments("buildIncludedBuilds", "--stacktrace")
            .build()

        // Assert
        assertTrue(build.output.contains("LEAF_ROOT_BUILD"), build.output)
        assertTrue(build.output.contains("LEAF_SUB_BUILD"), build.output)

        // Act
        val clean = GradleRunner.create()
            .withProjectDir(parent)
            .withPluginClasspath()
            .withArguments("cleanIncludedBuilds", "--stacktrace")
            .build()

        // Assert
        assertTrue(clean.output.contains("LEAF_ROOT_CLEAN"), clean.output)
        assertTrue(clean.output.contains("LEAF_SUB_CLEAN"), clean.output)
        assertFalse(clean.output.contains("LEAF_ROOT_BUILD"), clean.output)
    }
}
