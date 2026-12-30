package com.bselzer.gradle.internal.composite.task.plugin

import com.bselzer.gradle.testing.ConfigurationCache
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import org.gradle.testkit.runner.GradleRunner
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class CompositeTaskPluginTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    /** Verifies that a standalone root build registers root tasks with the composite group and included build dependencies. */
    @Test
    fun standaloneRootBuild_registersRootTasks_withCompositeGroupAndIncludedBuildDependencies() {
        // Arrange
        val dir = tempFolder.newFolder("standalone")
        val included = File(dir, "included").apply { mkdirs() }
        File(included, "settings.gradle").writeText("rootProject.name = 'included'\n")
        File(included, "build.gradle").writeText("tasks.register('leafTarget')\n")
        File(dir, "settings.gradle").writeText(
            """
            ${applyPluginScript()}
            rootProject.name = 'standalone'
            includeBuild('included')
            """.trimIndent()
        )
        File(dir, "build.gradle").writeText(
            """
            subprojects { tasks.register('subTarget') }
            tasks.register('printInfo') {
                doLast {
                    def rootTask = tasks.getByName('rootOnlyTask')
                    println "ROOT_GROUP=" + rootTask.group
                    println "ROOT_DESC=" + rootTask.description
                    println "HAS_LEAF_ONLY=" + (tasks.findByName('leafOnlyTask') != null)
                    println "HAS_ROOT_ONLY=" + (tasks.findByName('rootOnlyTask') != null)
                }
            }
            """.trimIndent()
        )

        // Act
        val info = GradleRunner.create()
            .withProjectDir(dir)
            .withArguments("printInfo", "--stacktrace")
            .build()

        // Assert
        assertTrue(info.output.contains("ROOT_GROUP=composite"), info.output)
        assertTrue(info.output.contains("ROOT_DESC=Root task from plugin."), info.output)
        assertTrue(info.output.contains("HAS_LEAF_ONLY=false"), info.output)
        assertTrue(info.output.contains("HAS_ROOT_ONLY=true"), info.output)

        // Act
        val dryRun = GradleRunner.create()
            .withProjectDir(dir)
            .withArguments("rootDependOnIncluded", "--dry-run", "--stacktrace")
            .build()

        // Assert
        assertTrue(dryRun.output.contains("leafTarget"), dryRun.output)
    }

    /** Verifies that an included build registers leaf tasks and aggregates subproject tasks. */
    @Test
    fun includedBuild_registersLeafTasks_andAggregatesSubprojectTasks() {
        // Arrange
        val parent = tempFolder.newFolder("parent")
        val child = File(parent, "child").apply { mkdirs() }
        File(child, "sub").mkdirs()
        File(child, "settings.gradle").writeText("rootProject.name = 'child'\ninclude('sub')")
        File(child, "settings.gradle").appendText("\n${applyPluginScript()}\n")
        File(child, "build.gradle").writeText(
            """
            tasks.register('subTarget')
            tasks.register('printLeafInfo') {
                doLast {
                    println "LEAF_GROUP=" + tasks.getByName('leafOnlyTask').group
                    println "HAS_ROOT_ONLY=" + (tasks.findByName('rootOnlyTask') != null)
                }
            }
            """.trimIndent()
        )
        File(child, "sub/build.gradle").writeText("tasks.register('subTarget')\n")
        File(parent, "settings.gradle").writeText("rootProject.name = 'parent'\nincludeBuild('child')")

        // Act
        val info = GradleRunner.create()
            .withProjectDir(parent)
            .withArguments(":child:printLeafInfo", "--stacktrace")
            .build()

        // Assert
        assertTrue(info.output.contains("LEAF_GROUP=composite"), info.output)
        assertTrue(info.output.contains("HAS_ROOT_ONLY=false"), info.output)

        // Act
        val dryRun = GradleRunner.create()
            .withProjectDir(parent)
            .withArguments(":child:leafAggregate", "--dry-run", "--stacktrace")
            .build()

        // Assert
        val occurrences = Regex("subTarget").findAll(dryRun.output).count()
        assertTrue(occurrences >= 2, "Expected multiple subTarget dependencies in:\n${dryRun.output}")
    }

    /** Verifies that a build applying the plugin reuses the configuration cache. */
    @Test
    fun standaloneRootBuild_reusesConfigurationCache() {
        // Arrange
        val dir = tempFolder.newFolder("cacheStandalone")
        val included = File(dir, "included").apply { mkdirs() }
        File(included, "settings.gradle").writeText("rootProject.name = 'included'\n")
        File(dir, "settings.gradle").writeText(
            """
            ${applyPluginScript()}
            rootProject.name = 'cacheStandalone'
            includeBuild('included')
            """.trimIndent()
        )

        // Act and Assert
        ConfigurationCache.assertReuses(
            { GradleRunner.create().withProjectDir(dir) },
            "help",
            "--stacktrace"
        )
    }

    private fun classpathFiles(): String = System.getProperty("java.class.path")
        .split(File.pathSeparator)
        .filter { it.isNotBlank() }
        .joinToString(", ") { path -> "'${path.replace("\\", "\\\\")}'" }

    private fun applyPluginScript(): String = """
        buildscript {
            dependencies {
                classpath files(${classpathFiles()})
            }
        }
        apply plugin: com.bselzer.gradle.internal.composite.task.plugin.RecordingRootOrLeafCompositePlugin
    """.trimIndent()
}
