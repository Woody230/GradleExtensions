package com.bselzer.gradle.function.properties

import java.io.File
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.gradle.api.Project
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class PropertyExtensionsTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    /** Verifies that containsKeys requires every supplied key to exist. */
    @Test
    fun containsKeys_checksAllKeys() {
        // Arrange
        val properties = Properties().apply {
            setProperty("a", "1")
            setProperty("b", "2")
        }

        // Act and Assert
        assertTrue(properties.containsKeys())
        assertTrue(properties.containsKeys("a"))
        assertTrue(properties.containsKeys("a", "b"))
        assertFalse(properties.containsKeys("a", "missing"))
    }

    /** Verifies that hasProperties requires every supplied key to exist on the project. */
    @Test
    fun hasProperties_checksProjectProperties() {
        // Arrange
        val project: Project = ProjectBuilder.builder().build()
        project.extensions.extraProperties.set("foo", "bar")

        // Act and Assert
        assertTrue(project.hasProperties("foo"))
        assertFalse(project.hasProperties("foo", "missing"))
    }

    /** Verifies that getProperty returns the stringified value or throws when the property is missing. */
    @Test
    fun getProperty_returnsValueOrThrows() {
        // Arrange
        val project = ProjectBuilder.builder().build()
        project.extensions.extraProperties.set("key", 42)

        // Act
        val value = project.getProperty("key")

        // Assert
        assertEquals("42", value)
        val error = assertFailsWith<Error> { project.getProperty("doesNotExist") }
        assertEquals("Gradle property doesNotExist does not exist.", error.message)
    }

    /** Verifies that getBooleanPropertyOrFalse parses boolean strings and defaults to false. */
    @Test
    fun getBooleanPropertyOrFalse_parsesBooleansWithFalseDefault() {
        // Arrange
        val project = ProjectBuilder.builder().build()

        // Act and Assert
        assertFalse(project.getBooleanPropertyOrFalse("flag"))
        project.extensions.extraProperties.set("flag", "true")
        assertTrue(project.getBooleanPropertyOrFalse("flag"))
        project.extensions.extraProperties.set("flag", "false")
        assertFalse(project.getBooleanPropertyOrFalse("flag"))
    }

    /** Verifies that addOrSkipProperty only sets the property when it is absent. */
    @Test
    fun addOrSkipProperty_onlySetsWhenAbsent() {
        // Arrange
        val project = ProjectBuilder.builder().build()

        // Act
        project.addOrSkipProperty("prop", "initial")
        project.addOrSkipProperty("prop", "ignored")
        project.extensions.extraProperties.set("existing", "old")
        project.addOrSkipProperty("existing", "new")

        // Assert
        assertEquals("initial", project.findProperty("prop"))
        assertEquals("old", project.findProperty("existing"))
    }

    /** Verifies that addOrReplaceProperty overwrites existing properties and adds new extra properties. */
    @Test
    fun addOrReplaceProperty_overwritesExistingOrSetsExtraProperty() {
        // Arrange
        val project = ProjectBuilder.builder().withProjectDir(tempFolder.newFolder()).build()
        project.extensions.extraProperties.set("extra", "old")

        // Act
        project.addOrReplaceProperty("extra", "new")
        project.addOrReplaceProperty("brandNew", "value")

        // Assert
        assertEquals("new", project.findProperty("extra"))
        assertEquals("new", project.extensions.extraProperties.get("extra"))
        assertEquals("value", project.findProperty("brandNew"))
    }

    /** Verifies that the bulk property helpers apply each entry according to skip or replace semantics. */
    @Test
    fun bulkPropertyHelpers_applyEntries() {
        // Arrange
        val project = ProjectBuilder.builder().build()
        project.extensions.extraProperties.set("kept", "original")
        val skipProperties = Properties().apply {
            setProperty("kept", "changed")
            setProperty("added", "yes")
        }

        // Act
        project.addOrSkipProperties(skipProperties)

        // Assert
        assertEquals("original", project.findProperty("kept"))
        assertEquals("yes", project.findProperty("added"))

        // Arrange
        val replaceProperties = Properties().apply {
            setProperty("kept", "replaced")
        }

        // Act
        project.addOrReplaceProperties(replaceProperties)

        // Assert
        assertEquals("replaced", project.findProperty("kept"))
    }

    /** Verifies that injectLocalProperty reads keys from local properties and applies the optional transform. */
    @Test
    fun injectLocalProperty_readsLocalPropertiesFromRootDir() {
        // Arrange
        val projectDir = tempFolder.newFolder("project")
        val project = ProjectBuilder.builder().withProjectDir(projectDir).build()
        val localFile = File(project.rootDir, "local.properties")

        // Act
        project.injectLocalProperty("local.key", "INJECTED")

        // Assert
        assertNull(project.findProperty("INJECTED"))

        // Arrange
        localFile.writeText("local.key=value\nother.prop=42\n")

        // Act
        project.injectLocalProperty("local.key", "INJECTED")
        project.injectLocalProperty("other.prop", "UPPER") { value -> "${value.uppercase()}!" }
        project.injectLocalProperty("absent", "INJECTED")

        // Assert
        assertEquals("value", project.findProperty("INJECTED"))
        assertNull(project.findProperty("other.prop"))
        assertEquals("42!", project.findProperty("UPPER"))
    }
}
