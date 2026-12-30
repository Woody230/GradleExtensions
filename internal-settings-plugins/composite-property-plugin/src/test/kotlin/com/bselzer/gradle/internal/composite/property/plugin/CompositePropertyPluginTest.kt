package com.bselzer.gradle.internal.composite.property.plugin

import com.bselzer.gradle.testing.ConfigurationCache
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.gradle.testkit.runner.GradleRunner
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class CompositePropertyPluginTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    /** Verifies that composite properties are added without overriding existing ones and local properties are copied. */
    @Test
    fun addsCompositePropertiesWithoutOverridingExisting_andCopiesLocalPropertiesToIncludedBuilds() {
        // Arrange
        val root = tempFolder.newFolder("root")
        val childA = File(root, "childA").apply { mkdirs() }
        val childB = File(root, "childB").apply { mkdirs() }
        File(root, "composite.properties").writeText("sharedKey=fromComposite\nkeepKey=shouldNotWin\n")
        File(root, "local.properties").writeText("sdk.dir=/custom/sdk\nextra.flag=true\n")
        File(root, "gradle.properties").writeText("keepKey=fromGradleProperties\n")
        File(childA, "settings.gradle").writeText("rootProject.name = 'childA'\n")
        File(childB, "settings.gradle").writeText("rootProject.name = 'childB'\n")
        File(childB, "local.properties").writeText("stale=value\n")
        File(root, "settings.gradle").writeText(
            """
            plugins {
                id 'io.github.woody230.gradle.internal.composite-property'
            }
            rootProject.name = 'root'
            includeBuild('childA')
            includeBuild('childB')
            """.trimIndent()
        )
        File(root, "build.gradle").writeText(
            """
            subprojects { apply plugin: 'java' }
            apply plugin: 'java'
            tasks.register('printProps') {
                doLast {
                    println 'PROP_sharedKey=' + rootProject.findProperty('sharedKey')
                    println 'PROP_keepKey=' + rootProject.findProperty('keepKey')
                }
            }
            """.trimIndent()
        )

        // Act
        val result = GradleRunner.create()
            .withProjectDir(root)
            .withPluginClasspath()
            .withArguments("printProps", "--stacktrace")
            .build()

        // Assert
        assertTrue(result.output.contains("PROP_sharedKey=fromComposite"), result.output)
        assertTrue(result.output.contains("PROP_keepKey=fromGradleProperties"), result.output)
        val expectedContent = "sdk.dir=/custom/sdk\nextra.flag=true\n"
        assertEquals(expectedContent, File(childA, "local.properties").readText())
        assertEquals(expectedContent, File(childB, "local.properties").readText())
    }

    /** Verifies that local properties preserve their exact content and are not rewritten when unchanged. */
    @Test
    fun preservesLocalPropertiesContent_andDoesNotRewriteUnchangedIncludedBuilds() {
        // Arrange
        val root = tempFolder.newFolder("unchangedRoot")
        val child = File(root, "child").apply { mkdirs() }
        val content = "sdk.dir=C:\\custom\\sp\u00E4ce\r\nextra.flag=true\r\n"
        File(root, "local.properties").writeBytes(content.toByteArray())
        val childLocalProperties = File(child, "local.properties").apply { writeBytes(content.toByteArray()) }
        val fixedModifiedTime = 1_000_000_000_000L
        assertTrue(childLocalProperties.setLastModified(fixedModifiedTime))
        File(child, "settings.gradle").writeText("rootProject.name = 'child'\n")
        File(root, "settings.gradle").writeText(
            """
            plugins {
                id 'io.github.woody230.gradle.internal.composite-property'
            }
            rootProject.name = 'root'
            includeBuild('child')
            """.trimIndent()
        )

        // Act
        val result = GradleRunner.create()
            .withProjectDir(root)
            .withPluginClasspath()
            .withArguments("help", "--stacktrace")
            .build()

        // Assert
        assertTrue(result.output.contains("BUILD SUCCESSFUL"), result.output)
        assertTrue(content.toByteArray().contentEquals(childLocalProperties.readBytes()))
        assertEquals(fixedModifiedTime, childLocalProperties.lastModified())
    }

    /** Verifies that composite and local properties are found from an enclosing composite root. */
    @Test
    fun findsCompositeAndLocalProperties_fromEnclosingCompositeRoot() {
        // Arrange
        val outer = tempFolder.newFolder("outer")
        val inner = File(outer, "inner").apply { mkdirs() }
        val leaf = File(inner, "leaf").apply { mkdirs() }
        File(outer, "composite.properties").writeText("outerProp=fromOuter\n")
        File(outer, "local.properties").writeText("outerLocal=yes\n")
        File(outer, "settings.gradle").writeText("rootProject.name = 'outer'\nincludeBuild('inner')")
        File(outer, "build.gradle").writeText("apply plugin: 'java'\n")
        File(leaf, "settings.gradle").writeText("rootProject.name = 'leaf'\n")
        File(inner, "settings.gradle").writeText(
            """
            plugins {
                id 'io.github.woody230.gradle.internal.composite-property'
            }
            rootProject.name = 'inner'
            includeBuild('leaf')
            """.trimIndent()
        )
        File(inner, "build.gradle").writeText(
            """
            apply plugin: 'java'
            tasks.register('printInnerProps') {
                doLast {
                    println 'INNER_OUTER_PROP=' + rootProject.findProperty('outerProp')
                }
            }
            """.trimIndent()
        )

        // Act
        val result = GradleRunner.create()
            .withProjectDir(outer)
            .withPluginClasspath()
            .withArguments(":inner:printInnerProps", "--stacktrace")
            .build()

        // Assert
        assertTrue(result.output.contains("BUILD SUCCESSFUL"), result.output)
        assertTrue(result.output.contains("INNER_OUTER_PROP=fromOuter"), result.output)
        assertEquals("outerLocal=yes\n", File(leaf, "local.properties").readText())
    }

    /** Verifies that missing local properties skip copying and missing composite properties are a no-op. */
    @Test
    fun missingLocalProperties_skipsCopying_andMissingCompositePropertiesIsNoOp() {
        // Arrange
        val root = tempFolder.newFolder("emptyRoot")
        val child = File(root, "child").apply { mkdirs() }
        File(child, "settings.gradle").writeText("rootProject.name = 'child'\n")
        File(root, "settings.gradle").writeText(
            """
            plugins {
                id 'io.github.woody230.gradle.internal.composite-property'
            }
            rootProject.name = 'root'
            includeBuild('child')
            """.trimIndent()
        )

        // Act
        val result = GradleRunner.create()
            .withProjectDir(root)
            .withPluginClasspath()
            .withArguments("help", "--stacktrace")
            .build()

        // Assert
        assertTrue(result.output.contains("BUILD SUCCESSFUL"), result.output)
        assertFalse(File(child, "local.properties").exists())
    }

    /** Verifies that a build applying the plugin reuses the configuration cache. */
    @Test
    fun build_reusesConfigurationCache() {
        // Arrange
        val root = tempFolder.newFolder("cacheRoot")
        val child = File(root, "child").apply { mkdirs() }
        File(root, "local.properties").writeText("shared=value\n")

        // Pre-populate the included build's copy with identical content so the first run does not
        // create a new file (file creation itself invalidates the next configuration-cache entry).
        File(child, "local.properties").writeText("shared=value\n")
        File(child, "settings.gradle").writeText("rootProject.name = 'child'\n")
        File(root, "settings.gradle").writeText(
            """
            plugins {
                id 'io.github.woody230.gradle.internal.composite-property'
            }
            rootProject.name = 'cacheRoot'
            includeBuild('child')
            """.trimIndent()
        )

        // Act and Assert
        ConfigurationCache.assertReuses(
            { GradleRunner.create().withProjectDir(root).withPluginClasspath() },
            "help",
            "--stacktrace"
        )
    }
}
