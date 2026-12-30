package io.github.woody230.gradle.convention

import com.bselzer.gradle.function.properties.*
import java.io.File
import java.io.FileNotFoundException
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class PropertyExtensionsTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    /** Verifies that Properties.containsKeys requires every supplied key to exist. */
    @Test
    fun propertiesContainsKeys_checksAllKeys() {
        // Arrange
        val properties = Properties().apply {
            setProperty("a", "1")
            setProperty("b", "2")
        }

        // Act and Assert
        assertTrue(properties.containsKeys())
        assertTrue(properties.containsKeys("a"))
        assertTrue(properties.containsKeys("a", "b"))
        assertFalse(properties.containsKeys("a", "c"))
    }

    /** Verifies the project property lookup helpers and boolean parsing with false default. */
    @Test
    fun projectHasProperties_getProperty_and_getBooleanPropertyOrFalse() {
        // Arrange
        val project = ProjectBuilder.builder().build()
        project.extensions.extraProperties.set("customKey", "42")
        project.extensions.extraProperties.set("flag", "TRUE")
        project.extensions.extraProperties.set("offFlag", "false")

        // Act and Assert
        assertTrue(project.hasProperties())
        assertTrue(project.hasProperties("customKey", "flag"))
        assertFalse(project.hasProperties("customKey", "absent"))
        assertEquals("42", project.getProperty("customKey"))
        val error = assertFailsWith<Error> { project.getProperty("absent") }
        assertEquals("Gradle property absent does not exist.", error.message)
        assertTrue(project.getBooleanPropertyOrFalse("flag"))
        assertFalse(project.getBooleanPropertyOrFalse("offFlag"))
        assertFalse(project.getBooleanPropertyOrFalse("absent"))
    }

    /** Verifies that the addOrSkip and addOrReplace property helpers respect existing values. */
    @Test
    fun addOrSkipAndAddOrReplacePropertyVariants_respectExistingValues() {
        // Arrange
        val project = ProjectBuilder.builder().build()
        project.extensions.extraProperties.set("existing", "original")

        // Act
        project.addOrSkipProperty("existing", "ignored")
        project.addOrSkipProperty("added", "new-value")
        val skipProperties = Properties().apply {
            setProperty("existing", "ignored-too")
            setProperty("fromProps", "yes")
        }
        project.addOrSkipProperties(skipProperties)

        // Assert
        assertEquals("original", project.findProperty("existing"))
        assertEquals("new-value", project.findProperty("added"))
        assertEquals("yes", project.findProperty("fromProps"))

        // Act
        project.addOrReplaceProperty("existing", "replaced")
        project.addOrReplaceProperty("brandNew", "first")
        val replaceProperties = Properties().apply {
            setProperty("brandNew", "second")
            setProperty("thirdKey", "third")
        }
        project.addOrReplaceProperties(replaceProperties)

        // Assert
        assertEquals("replaced", project.findProperty("existing"))
        assertEquals("second", project.findProperty("brandNew"))
        assertEquals("third", project.findProperty("thirdKey"))
    }

    /** Verifies that loading properties handles null files, missing files, and UTF-8 content. */
    @Test
    fun loadExtension_handlesNullFileMissingFile_andUtf8Content() {
        // Arrange
        val nullFile: File? = null

        // Act
        val empty = nullFile.load()

        // Assert
        assertTrue(empty.isEmpty())
        val missing = File(tempFolder.root, "does-not-exist.properties")
        assertFailsWith<FileNotFoundException> { missing.load() }

        // Arrange
        val utf8File = tempFolder.newFile("utf8.properties")
        utf8File.writeText("greeting=h\u00E9llo\nplain=value\n", Charsets.UTF_8)

        // Act
        val loaded = utf8File.load()

        // Assert
        assertEquals("h\u00E9llo", loaded.getProperty("greeting"))
        assertEquals("value", loaded.getProperty("plain"))
    }

    /** Verifies local and composite property file lookups and loading on a root project. */
    @Test
    fun localAndCompositePropertyFileLookups_onRootProject() {
        // Arrange
        val dir = tempFolder.newFolder("propRoot")
        val project = ProjectBuilder.builder().withProjectDir(dir).withName("propRoot").build()

        // Act and Assert
        assertNull(project.localPropertiesFileOrNull)
        assertNull(project.compositePropertiesFileOrNull)
        assertTrue(project.localProperties.isEmpty())
        assertTrue(project.compositeProperties.isEmpty())
        assertTrue(project.compositeLocalProperties.isEmpty())
        assertTrue(project.compositeCompositeProperties.isEmpty())

        // Arrange
        val localFile = File(project.rootDir, "local.properties")
        localFile.writeText("local.key=localValue\n")
        val compositeFile = File(project.rootDir, "composite.properties")
        compositeFile.writeText("comp.key=compValue\n")

        // Act and Assert
        assertEquals(localFile, project.localPropertiesFileOrNull)
        assertEquals(localFile, project.compositeLocalPropertiesFileOrNull)
        assertEquals("localValue", project.localProperties.getProperty("local.key"))
        assertEquals("localValue", project.compositeLocalProperties.getProperty("local.key"))
        assertEquals(compositeFile, project.compositePropertiesFileOrNull)
        assertEquals(compositeFile, project.compositeCompositePropertiesFileOrNull)
        assertEquals("compValue", project.compositeProperties.getProperty("comp.key"))
        assertEquals("compValue", project.compositeCompositeProperties.getProperty("comp.key"))
    }

    /** Verifies that injectLocalProperty injects with an identity or custom transform only when the key is present. */
    @Test
    fun injectLocalProperty_injectsWithIdentityAndCustomTransform_onlyWhenKeyPresent() {
        // Arrange
        val dir = tempFolder.newFolder("injectProps")
        File(dir, "local.properties").writeText("publish.javadoc=true\npublish.user=brandon\n")
        val project = ProjectBuilder.builder().withProjectDir(dir).withName("injectProps").build()

        // Act
        project.injectLocalProperty("publish.javadoc", "RELEASE_JAVADOC_ENABLED")
        project.injectLocalProperty("publish.user", "RELEASE_USER") { value -> value.uppercase() }
        project.injectLocalProperty("publish.missing", "RELEASE_MISSING")

        // Assert
        assertEquals("true", project.findProperty("RELEASE_JAVADOC_ENABLED"))
        assertEquals("BRANDON", project.findProperty("RELEASE_USER"))
        assertNull(project.findProperty("RELEASE_MISSING"))

        // Act
        project.extensions.extraProperties.set("RELEASE_JAVADOC_ENABLED", "false")
        project.injectLocalProperty("publish.javadoc", "RELEASE_JAVADOC_ENABLED")

        // Assert
        assertEquals("true", project.findProperty("RELEASE_JAVADOC_ENABLED"))
    }
}
