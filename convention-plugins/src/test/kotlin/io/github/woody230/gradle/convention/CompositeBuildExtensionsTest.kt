package io.github.woody230.gradle.convention

import com.bselzer.gradle.function.gradle.compositeRoot
import com.bselzer.gradle.function.gradle.compositeSequence
import com.bselzer.gradle.function.gradle.isCompositeRoot
import com.bselzer.gradle.testing.ConfigurationCache
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.gradle.testfixtures.ProjectBuilder
import org.gradle.testkit.runner.GradleRunner
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class CompositeBuildExtensionsTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    /** Verifies that a standalone Gradle instance is the composite root and its sequence contains only itself. */
    @Test
    fun standaloneGradleInstance_isCompositeRoot_andSequenceContainsOnlyItself() {
        // Arrange
        val project = ProjectBuilder.builder().build()
        val gradle = project.gradle

        // Act
        val isCompositeRoot = gradle.isCompositeRoot
        val compositeRoot = gradle.compositeRoot
        val sequence = gradle.compositeSequence().toList()

        // Assert
        assertTrue(isCompositeRoot)
        assertEquals(gradle, compositeRoot)
        assertEquals(listOf(gradle), sequence)
    }

    /** Verifies that an included build walks the parent chain for the composite root and parent property files. */
    @Test
    fun includedBuild_walksParentChain_forCompositeRootAndParentLocalProperties() {
        // Arrange
        val outer = tempFolder.newFolder("outerBuild")
        File(outer, "gradle").mkdirs()
        val repoRoot = File(conventionPluginsDir()).parentFile
        File(repoRoot, "gradle/libs.versions.toml").copyTo(File(outer, "gradle/libs.versions.toml"), overwrite = true)
        val inner = File(outer, "inner")
        assertTrue(inner.mkdirs())
        File(outer, "local.properties").writeText("outer.shared=fromOuter\n")
        File(outer, "composite.properties").writeText("outer.composite=yes\n")
        File(outer, "settings.gradle").writeText("rootProject.name = 'outerBuild'\nincludeBuild('inner')\n")
        File(outer, "build.gradle").writeText("")
        val pluginClasspath = System.getProperty("java.class.path")
            .split(File.pathSeparator)
            .filter { it.isNotBlank() }
            .joinToString(", ") { path -> "'${path.replace("\\", "\\\\")}'" }
        File(inner, "settings.gradle").writeText("rootProject.name = 'inner'\n")
        val escapedOuterPath = outer.absolutePath.replace("\\", "\\\\")
        File(inner, "build.gradle").writeText(
            """
            import com.bselzer.gradle.function.gradle.CompositeBuildExtensionsKt
            import com.bselzer.gradle.function.properties.LocalPropertyExtensionsKt
            import com.bselzer.gradle.function.properties.CompositePropertyExtensionsKt

            buildscript {
                dependencies {
                    classpath files($pluginClasspath)
                }
            }

            tasks.register('inspectComposite') {
                doLast {
                    println("PARENT_IS_NULL=" + (gradle.parent == null))
                    println("IS_COMPOSITE_ROOT=" + CompositeBuildExtensionsKt.isCompositeRoot(gradle))
                    def seqIterator = CompositeBuildExtensionsKt.compositeSequence(gradle).iterator()
                    def seqCount = 0
                    while (seqIterator.hasNext()) { seqIterator.next(); seqCount++ }
                    println("SEQUENCE_COUNT=" + seqCount)
                    println("ROOT_DIR_MATCH=" + (CompositeBuildExtensionsKt.getCompositeRoot(gradle).rootProject.rootDir.canonicalFile == new File('$escapedOuterPath').canonicalFile))
                    def localFile = LocalPropertyExtensionsKt.getCompositeLocalPropertiesFileOrNull(project)
                    println("LOCAL_FILE_PARENT=" + (localFile != null ? localFile.parentFile.canonicalPath : 'null'))
                    println("LOCAL_PROP=" + LocalPropertyExtensionsKt.getCompositeLocalProperties(project).getProperty('outer.shared'))
                    println("COMP_PROP=" + CompositePropertyExtensionsKt.getCompositeCompositeProperties(project).getProperty('outer.composite'))
                    println("LOCAL_ONLY_FILE=" + (LocalPropertyExtensionsKt.getLocalPropertiesFileOrNull(project) != null))
                    println("LOCAL_ONLY_PROPS=" + LocalPropertyExtensionsKt.getLocalProperties(project).size())
                }
            }
            """.trimIndent()
        )

        // Act
        val result = GradleRunner.create()
            .withProjectDir(outer)
            .withArguments(":inner:inspectComposite", "--stacktrace")
            .build()

        // Assert
        assertTrue(result.output.contains("PARENT_IS_NULL=false"), result.output)
        assertTrue(result.output.contains("IS_COMPOSITE_ROOT=false"), result.output)
        assertTrue(result.output.contains("SEQUENCE_COUNT=2"), result.output)
        assertTrue(result.output.contains("ROOT_DIR_MATCH=true"), result.output)
        assertTrue(result.output.contains("LOCAL_PROP=fromOuter"), result.output)
        assertTrue(result.output.contains("COMP_PROP=yes"), result.output)
        assertTrue(result.output.contains("LOCAL_ONLY_FILE=false"), result.output)
        assertTrue(result.output.contains("LOCAL_ONLY_PROPS=0"), result.output)
        val canonicalOuter = outer.canonicalPath.replace("\\", "/")
        val localParentMatch = result.output.lineSequence()
            .firstOrNull { line -> line.startsWith("LOCAL_FILE_PARENT=") }
            ?.removePrefix("LOCAL_FILE_PARENT=")
            ?.replace("\\", "/")
        assertEquals(canonicalOuter, localParentMatch, result.output)
    }

    /** Verifies that a composite build using the extensions reuses the configuration cache. */
    @Test
    fun compositeBuild_reusesConfigurationCache() {
        // Arrange
        val outer = tempFolder.newFolder("cacheOuter")
        val inner = File(outer, "inner").apply { mkdirs() }
        File(outer, "settings.gradle").writeText("rootProject.name = 'cacheOuter'\nincludeBuild('inner')\n")
        File(outer, "build.gradle").writeText("")
        File(inner, "settings.gradle").writeText("rootProject.name = 'inner'\n")
        File(inner, "build.gradle").writeText("")

        // Act and Assert
        ConfigurationCache.assertReuses(
            { GradleRunner.create().withProjectDir(outer) },
            "help",
            "--stacktrace"
        )
    }

    private fun conventionPluginsDir(): String {
        var cursor: File? = File(System.getProperty("user.dir")).absoluteFile
        while (cursor != null) {
            val candidate = File(cursor, "convention-plugins/settings.gradle.kts")
            if (candidate.isFile) {
                return candidate.parentFile.absolutePath.replace("\\", "/")
            }
            cursor = cursor.parentFile
        }

        error("Could not locate convention-plugins directory")
    }
}
