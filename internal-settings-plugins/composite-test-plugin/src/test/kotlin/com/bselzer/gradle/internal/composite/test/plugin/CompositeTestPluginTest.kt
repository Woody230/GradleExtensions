package com.bselzer.gradle.internal.composite.test.plugin

import com.bselzer.gradle.testing.ConfigurationCache
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.gradle.testkit.runner.GradleRunner
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class CompositeTestPluginTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    /** Verifies that a standalone build applies the plugin by id and registers testIncludedBuilds. */
    @Test
    fun standaloneBuild_appliesByPluginId_andRegistersTestIncludedBuilds() {
        // Arrange
        val dir = tempFolder.newFolder("standalone")
        File(dir, "settings.gradle.kts").writeText(
            """
            plugins {
                id("io.github.woody230.gradle.internal.composite-test")
            }
            rootProject.name = "standalone"
            """.trimIndent()
        )

        // Act
        val result = ConfigurationCache.assertReuses(
            { GradleRunner.create().withProjectDir(dir).withPluginClasspath() },
            "tasks",
            "--group=composite",
            "--stacktrace"
        )

        // Assert
        assertTrue(
            result.output.contains("testIncludedBuilds - Runs the tests for all targets within the included builds."),
            result.output
        )
        assertFalse(result.output.contains("testRecursively -"), result.output)
    }

    /** Verifies that testIncludedBuilds on the root executes testRecursively and allTests in included builds. */
    @Test
    fun testIncludedBuildsOnRoot_executesTestRecursivelyAndAllTests_inIncludedBuilds() {
        // Arrange
        val parent = tempFolder.newFolder("parent")
        val leaf = File(parent, "leaf").apply { mkdirs() }
        File(leaf, "sub").mkdirs()
        File(leaf, "settings.gradle").writeText(
            """
            plugins {
                id 'io.github.woody230.gradle.internal.composite-test'
            }
            rootProject.name = 'leaf'
            include('sub')
            """.trimIndent()
        )
        File(leaf, "build.gradle").writeText(
            """
            tasks.register('allTests') {
                group = 'verification'
                doLast { println 'EXECUTED_LEAF_ROOT_allTests' }
            }
            tasks.register('printLeafTasks') {
                doLast {
                    println 'TEST_RECURSIVELY_GROUP=' + tasks.getByName('testRecursively').group
                    println 'HAS_TEST_INCLUDED=' + (tasks.findByName('testIncludedBuilds') != null)
                }
            }
            """.trimIndent()
        )
        File(leaf, "sub/build.gradle").writeText(
            """
            tasks.register('allTests') {
                doLast { println 'EXECUTED_LEAF_SUB_allTests' }
            }
            """.trimIndent()
        )
        File(parent, "settings.gradle").writeText(
            """
            plugins {
                id 'io.github.woody230.gradle.internal.composite-test'
            }
            rootProject.name = 'parent'
            includeBuild('leaf')
            """.trimIndent()
        )
        File(parent, "build.gradle").writeText(
            """
            tasks.register('printRootTasks') {
                doLast {
                    def task = tasks.getByName('testIncludedBuilds')
                    println 'ROOT_TEST_GROUP=' + task.group
                    println 'ROOT_TEST_DESC=' + task.description
                }
            }
            """.trimIndent()
        )

        // Act
        val info = GradleRunner.create()
            .withProjectDir(parent)
            .withPluginClasspath()
            .withArguments("printRootTasks", ":leaf:printLeafTasks", "--stacktrace")
            .build()

        // Assert
        assertTrue(info.output.contains("ROOT_TEST_GROUP=composite"), info.output)
        assertTrue(
            info.output.contains("ROOT_TEST_DESC=Runs the tests for all targets within the included builds."),
            info.output
        )
        assertTrue(info.output.contains("TEST_RECURSIVELY_GROUP=composite"), info.output)
        assertTrue(info.output.contains("HAS_TEST_INCLUDED=false"), info.output)

        // Act
        val run = GradleRunner.create()
            .withProjectDir(parent)
            .withPluginClasspath()
            .withArguments("testIncludedBuilds", "--stacktrace")
            .build()

        // Assert
        assertTrue(run.output.contains("EXECUTED_LEAF_ROOT_allTests"), run.output)
        assertTrue(run.output.contains("EXECUTED_LEAF_SUB_allTests"), run.output)
    }
}
