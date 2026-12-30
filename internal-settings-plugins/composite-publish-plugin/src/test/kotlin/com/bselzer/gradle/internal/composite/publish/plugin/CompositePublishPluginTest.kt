package com.bselzer.gradle.internal.composite.publish.plugin

import com.bselzer.gradle.testing.ConfigurationCache
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import org.gradle.testkit.runner.GradleRunner
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class CompositePublishPluginTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    /** Verifies that publish root and leaf tasks are registered in the correct scopes with descriptions. */
    @Test
    fun publishRootAndLeafTasks_areRegisteredInCorrectScopes_withDescriptions() {
        // Arrange
        val dir = tempFolder.newFolder("standalone")
        File(dir, "settings.gradle").writeText(
            """
            plugins {
                id 'io.github.woody230.gradle.internal.composite-publish'
            }
            rootProject.name = 'standalone'
            """.trimIndent()
        )
        File(dir, "build.gradle").writeText(
            """
            tasks.register('printTasks') {
                doLast {
                    ['publishIncludedBuildsToMavenCentral', 'publishIncludedBuildsToMavenLocal'].each { name ->
                        def t = tasks.getByName(name)
                        println name + '|' + t.group + '|' + t.description
                    }
                    println 'HAS_RECURSIVE_LOCAL=' + (tasks.findByName('publishRecursivelyToMavenLocal') != null)
                    println 'HAS_RECURSIVE_CENTRAL=' + (tasks.findByName('publishRecursivelyToMavenCentral') != null)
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
            result.output.contains("publishIncludedBuildsToMavenCentral|composite|Publishes all projects within the included builds to the Maven Central repository."),
            result.output
        )
        assertTrue(
            result.output.contains("publishIncludedBuildsToMavenLocal|composite|Publishes all projects within the included builds to the Maven local repository."),
            result.output
        )
        assertTrue(result.output.contains("HAS_RECURSIVE_LOCAL=false"), result.output)
        assertTrue(result.output.contains("HAS_RECURSIVE_CENTRAL=false"), result.output)
    }

    /** Verifies that publish tasks cascade to recursive tasks and underlying publish tasks. */
    @Test
    fun publishTasks_cascadeToRecursiveTasks_andUnderlyingPublishTasks() {
        // Arrange
        val parent = tempFolder.newFolder("parent")
        val leaf = File(parent, "leaf").apply { mkdirs() }
        File(leaf, "sub").mkdirs()
        File(leaf, "settings.gradle").writeText(
            """
            plugins {
                id 'io.github.woody230.gradle.internal.composite-publish'
            }
            rootProject.name = 'leaf'
            include('sub')
            """.trimIndent()
        )
        File(leaf, "build.gradle").writeText(
            """
            tasks.register('printLeafTasks') {
                doLast {
                    ['publishRecursivelyToMavenCentral', 'publishRecursivelyToMavenLocal'].each { name ->
                        def t = tasks.getByName(name)
                        println name + '|' + t.group + '|' + t.description
                    }
                    println 'LEAF_HAS_INCLUDED_CENTRAL=' + (tasks.findByName('publishIncludedBuildsToMavenCentral') != null)
                }
            }
            tasks.register('publishAllPublicationsToMavenCentralRepository') {
                doLast { println 'LEAF_ROOT_PUBLISH_CENTRAL' }
            }
            tasks.register('publishToMavenLocal') {
                doLast { println 'LEAF_ROOT_PUBLISH_LOCAL' }
            }
            """.trimIndent()
        )
        File(leaf, "sub/build.gradle").writeText(
            """
            tasks.register('publishAllPublicationsToMavenCentralRepository') {
                doLast { println 'LEAF_SUB_PUBLISH_CENTRAL' }
            }
            tasks.register('publishToMavenLocal') {
                doLast { println 'LEAF_SUB_PUBLISH_LOCAL' }
            }
            """.trimIndent()
        )
        File(parent, "settings.gradle").writeText(
            """
            plugins {
                id 'io.github.woody230.gradle.internal.composite-publish'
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
            info.output.contains("publishRecursivelyToMavenCentral|composite|Publishes this project and all subprojects to the Maven Central repository."),
            info.output
        )
        assertTrue(
            info.output.contains("publishRecursivelyToMavenLocal|composite|Publishes this project and all subprojects to the Maven local repository."),
            info.output
        )
        assertTrue(info.output.contains("LEAF_HAS_INCLUDED_CENTRAL=false"), info.output)

        // Act
        val local = GradleRunner.create()
            .withProjectDir(parent)
            .withPluginClasspath()
            .withArguments("publishIncludedBuildsToMavenLocal", "--stacktrace")
            .build()

        // Assert
        assertTrue(local.output.contains("LEAF_ROOT_PUBLISH_LOCAL"), local.output)
        assertTrue(local.output.contains("LEAF_SUB_PUBLISH_LOCAL"), local.output)

        // Act
        val central = GradleRunner.create()
            .withProjectDir(parent)
            .withPluginClasspath()
            .withArguments("publishIncludedBuildsToMavenCentral", "--stacktrace")
            .build()

        // Assert
        assertTrue(central.output.contains("LEAF_ROOT_PUBLISH_CENTRAL"), central.output)
        assertTrue(central.output.contains("LEAF_SUB_PUBLISH_CENTRAL"), central.output)
    }

    /** Verifies that a build applying the plugin reuses the configuration cache. */
    @Test
    fun standaloneBuild_reusesConfigurationCache() {
        // Arrange
        val dir = tempFolder.newFolder("cacheStandalone")
        File(dir, "settings.gradle").writeText(
            """
            plugins {
                id 'io.github.woody230.gradle.internal.composite-publish'
            }
            rootProject.name = 'cacheStandalone'
            """.trimIndent()
        )

        // Act and Assert
        ConfigurationCache.assertReuses(
            { GradleRunner.create().withProjectDir(dir).withPluginClasspath() },
            "help",
            "--stacktrace"
        )
    }
}
