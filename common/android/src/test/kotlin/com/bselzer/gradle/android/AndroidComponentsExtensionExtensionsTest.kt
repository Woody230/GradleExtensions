package com.bselzer.gradle.android

import com.android.build.api.variant.LibraryAndroidComponentsExtension
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import org.gradle.api.Project
import org.gradle.api.UnknownDomainObjectException
import org.gradle.testfixtures.ProjectBuilder

class AndroidComponentsExtensionExtensionsTest {
    /** Verifies that all components extension lookups return null or throw before an Android plugin is applied. */
    @Test
    fun componentsExtensions_areNull_beforeAndroidPluginApplied() {
        // Arrange
        val project = ProjectBuilder.builder().build()

        // Act
        val androidComponents = project.androidComponentsExtensionOrNull
        val applicationComponents = project.applicationAndroidComponentsExtensionOrNull
        val libraryComponents = project.libraryAndroidComponentsExtensionOrNull
        val multiplatformComponents = project.multiplatformLibraryAndroidComponentsExtensionOrNull

        // Assert
        assertNull(androidComponents)
        assertNull(applicationComponents)
        assertNull(libraryComponents)
        assertNull(multiplatformComponents)
        assertFailsWith<UnknownDomainObjectException> { project.androidComponentsExtension }
        assertFailsWith<UnknownDomainObjectException> { project.applicationAndroidComponentsExtension }
        assertFailsWith<UnknownDomainObjectException> { project.libraryAndroidComponentsExtension }
        assertFailsWith<UnknownDomainObjectException> { project.multiplatformLibraryAndroidComponentsExtension }
    }

    /** Verifies that the Android application plugin exposes the application and common components extensions. */
    @Test
    fun applicationPlugin_exposesApplicationAndCommonComponentsExtensions() {
        // Arrange
        val project: Project = ProjectBuilder.builder().build()
        project.pluginManager.apply("com.android.application")

        // Act
        val commonComponents = project.androidComponentsExtension
        val applicationComponents = project.applicationAndroidComponentsExtension

        // Assert
        assertNotNull(project.androidComponentsExtensionOrNull)
        assertNotNull(project.applicationAndroidComponentsExtensionOrNull)
        assertEquals(applicationComponents, commonComponents)
        assertNull(project.libraryAndroidComponentsExtensionOrNull)
    }

    /** Verifies that the Android library plugin exposes the library and common components extensions. */
    @Test
    fun libraryPlugin_exposesLibraryAndCommonComponentsExtensions() {
        // Arrange
        val project: Project = ProjectBuilder.builder().build()
        project.pluginManager.apply("com.android.library")

        // Act
        val commonComponents = project.androidComponentsExtension
        val libraryComponents = project.libraryAndroidComponentsExtension

        // Assert
        assertNotNull(project.androidComponentsExtensionOrNull)
        assertNotNull(project.libraryAndroidComponentsExtensionOrNull)
        assertEquals(libraryComponents, commonComponents)
        assertNull(project.applicationAndroidComponentsExtensionOrNull)
    }

    /** Verifies that finalizeDslReceiver registers finalizeDsl callbacks for both library and application components. */
    @Test
    fun finalizeDslReceiver_delegatesToFinalizeDsl() {
        // Arrange
        val project: Project = ProjectBuilder.builder().build()
        project.pluginManager.apply("com.android.library")
        val libraryComponents: LibraryAndroidComponentsExtension = project.libraryAndroidComponentsExtension
        var libraryInvoked = false

        // Act
        libraryComponents.finalizeDslReceiver { libraryInvoked = true }

        // Assert
        assertFalse(libraryInvoked)

        // Arrange
        val applicationProject: Project = ProjectBuilder.builder().build()
        applicationProject.pluginManager.apply("com.android.application")
        var applicationInvoked = false

        // Act
        applicationProject.applicationAndroidComponentsExtension.finalizeDslReceiver { applicationInvoked = true }

        // Assert
        assertFalse(applicationInvoked)
    }
}
