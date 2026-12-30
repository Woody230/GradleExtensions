package com.bselzer.gradle.function.settings

import com.bselzer.gradle.testing.ConfigurationCache
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import org.gradle.testkit.runner.GradleRunner
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class SettingsExtensionsTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    /** Verifies that fileOperations and files resolve paths relative to the settings root directory. */
    @Test
    fun settingsFileOperationsAndFiles_resolvePathsRelativeToSettingsRoot() {
        // Arrange
        val dir = tempFolder.newFolder("files")
        File(dir, "a.txt").writeText("a")
        File(dir, "b.txt").writeText("b")
        dir.resolve("settings.gradle").writeText(
            """
            buildscript {
                dependencies {
                    classpath files(${classpathFiles()})
                }
            }
            import com.bselzer.gradle.function.settings.FileOperationsExtensionsKt

            def ops = FileOperationsExtensionsKt.getFileOperations(settings)
            assert ops != null

            def byString = FileOperationsExtensionsKt.files(settings, 'a.txt', 'b.txt')
            def byFile = FileOperationsExtensionsKt.files(settings, new File(rootDir, 'b.txt'))
            println "BY_STRING=" + byString.files.collect { it.name }.sort().join(',')
            println "BY_FILE=" + byFile.files.collect { it.name }.join(',')
            rootProject.name = 'files-test'
            """.trimIndent()
        )

        // Act
        val result = ConfigurationCache.assertReuses(
            { GradleRunner.create().withProjectDir(dir) },
            "help",
            "--stacktrace"
        )

        // Assert
        assertTrue(result.output.contains("BY_STRING=a.txt,b.txt"), result.output)
        assertTrue(result.output.contains("BY_FILE=b.txt"), result.output)
    }

    /** Verifies that substituteModulesUsingProjects replaces a module dependency with an included build project. */
    @Test
    fun substituteModulesUsingProjects_substitutesModuleForIncludedProject() {
        // Arrange
        val dir = tempFolder.newFolder("substitution")
        val leaf = File(dir, "leaf").apply { mkdirs() }
        File(leaf, "settings.gradle").writeText("rootProject.name = 'leaf'\ninclude(':sub')")
        File(leaf, "sub").mkdirs()
        File(leaf, "sub/build.gradle").writeText("apply plugin: 'java'\n")
        dir.resolve("settings.gradle").writeText(
            """
            buildscript {
                dependencies {
                    classpath files(${classpathFiles()})
                }
            }
            import com.bselzer.gradle.function.settings.IncludedBuildExtensionsKt

            rootProject.name = 'parent'
            includeBuild('leaf') {
                IncludedBuildExtensionsKt.substituteModulesUsingProjects(delegate, new kotlin.Pair('com.example:lib', ':sub'))
            }
            """.trimIndent()
        )
        dir.resolve("build.gradle").writeText(
            """
            configurations { sample }
            dependencies { sample 'com.example:lib:1.0' }
            tasks.register('verifySubstitution') {
                doLast {
                    def deps = configurations.sample.incoming.resolutionResult.root.dependencies
                    assert deps.size() == 1
                    def selected = deps[0].selected
                    println "SELECTED_IS_PROJECT=" + (selected.id instanceof org.gradle.api.artifacts.component.ProjectComponentIdentifier)
                    println "SELECTED_PROJECT=" + selected.id.projectPath
                }
            }
            """.trimIndent()
        )

        // Act
        val result = GradleRunner.create()
            .withProjectDir(dir)
            .withArguments("verifySubstitution", "--stacktrace")
            .build()

        // Assert
        assertTrue(result.output.contains("SELECTED_IS_PROJECT=true"), result.output)
        assertTrue(result.output.contains("SELECTED_PROJECT=:sub"), result.output)
    }

    private fun classpathFiles(): String = System.getProperty("java.class.path")
        .split(File.pathSeparator)
        .filter { it.isNotBlank() }
        .joinToString(", ") { path -> "'${path.replace("\\", "\\\\")}'" }
}
