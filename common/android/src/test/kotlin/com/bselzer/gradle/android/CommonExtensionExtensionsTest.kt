package com.bselzer.gradle.android

import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.LibraryExtension
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import org.gradle.api.Project
import org.gradle.testfixtures.ProjectBuilder

class CommonExtensionExtensionsTest {
    /** Verifies that the extension lookups are null and throw when no Android plugin has been applied. */
    @Test
    fun androidExtensionOrNull_isNull_and_androidExtension_throws_whenNoAndroidPluginApplied() {
        // Arrange
        val project = ProjectBuilder.builder().build()

        // Act
        val extensionOrNull = project.androidExtensionOrNull

        // Assert
        assertNull(extensionOrNull)
        assertFailsWith<NotImplementedError> { project.androidExtension }
    }

    /** Verifies that the application extension is returned when the Android application plugin is applied. */
    @Test
    fun androidExtension_returnsApplicationExtension_whenApplicationPluginApplied() {
        // Arrange
        val project: Project = ProjectBuilder.builder().build()
        project.pluginManager.apply("com.android.application")

        // Act
        val extension = project.androidExtensionOrNull

        // Assert
        assertNotNull(extension)
        assertIs<ApplicationExtension>(extension)
        assertSame(extension, project.androidExtension)
    }

    /** Verifies that the library extension is returned when the Android library plugin is applied. */
    @Test
    fun androidExtension_returnsLibraryExtension_whenLibraryPluginApplied() {
        // Arrange
        val project: Project = ProjectBuilder.builder().build()
        project.pluginManager.apply("com.android.library")

        // Act
        val extension = project.androidExtensionOrNull

        // Assert
        assertNotNull(extension)
        assertIs<LibraryExtension>(extension)
        assertSame(extension, project.androidExtension)
    }
}
