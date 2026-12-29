package com.bselzer.gradle.function.properties

import com.bselzer.gradle.function.gradle.compositeRoot
import com.bselzer.gradle.function.gradle.compositeSequence
import com.bselzer.gradle.function.gradle.isCompositeRoot
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class FilePropertyExtensionsTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    /** Verifies that local properties are read from the root directory and absent files produce empty properties. */
    @Test
    fun localPropertiesFileAndContents_areReadFromRootDirectory() {
        // Arrange
        val projectDir = tempFolder.newFolder("local")
        val project = ProjectBuilder.builder().withProjectDir(projectDir).build()

        // Act and Assert
        assertNull(project.localPropertiesFileOrNull)
        assertTrue(project.localProperties.isEmpty())
        assertNull(project.compositeLocalPropertiesFileOrNull)
        assertTrue(project.compositeLocalProperties.isEmpty())

        // Arrange
        val localFile = File(project.rootDir, "local.properties")
        localFile.writeText("sdk.dir=/sdk/path\n")

        // Act and Assert
        assertEquals(localFile, project.localPropertiesFileOrNull)
        assertEquals("/sdk/path", project.localProperties.getProperty("sdk.dir"))
        assertEquals(project.localPropertiesFileOrNull, project.compositeLocalPropertiesFileOrNull)
        assertEquals("/sdk/path", project.compositeLocalProperties.getProperty("sdk.dir"))
    }

    /** Verifies that composite properties are read from the root directory and absent files produce empty properties. */
    @Test
    fun compositePropertiesFileAndContents_areReadFromRootDirectory() {
        // Arrange
        val projectDir = tempFolder.newFolder("composite")
        val project = ProjectBuilder.builder().withProjectDir(projectDir).build()

        // Act and Assert
        assertNull(project.compositePropertiesFileOrNull)
        assertTrue(project.compositeProperties.isEmpty())
        assertNull(project.compositeCompositePropertiesFileOrNull)
        assertTrue(project.compositeCompositeProperties.isEmpty())

        // Arrange
        val compositeFile = File(project.rootDir, "composite.properties")
        compositeFile.writeText("shared.flag=true\n")

        // Act and Assert
        assertEquals(compositeFile, project.compositePropertiesFileOrNull)
        assertEquals("true", project.compositeProperties.getProperty("shared.flag"))
        assertEquals(project.compositePropertiesFileOrNull, project.compositeCompositePropertiesFileOrNull)
        assertEquals("true", project.compositeCompositeProperties.getProperty("shared.flag"))
    }

    /** Verifies that a standalone Gradle instance is its own composite root. */
    @Test
    fun singleGradleInstance_isCompositeRoot() {
        // Arrange
        val project = ProjectBuilder.builder().build()
        val gradle = project.gradle

        // Act
        val sequence = gradle.compositeSequence().toList()
        val root = gradle.compositeRoot
        val isRoot = gradle.isCompositeRoot

        // Assert
        assertEquals(listOf(gradle), sequence)
        assertEquals(gradle, root)
        assertTrue(isRoot)
    }
}
