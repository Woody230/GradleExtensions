package com.bselzer.gradle.multiplatform

import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import org.gradle.api.Project
import org.gradle.api.UnknownDomainObjectException
import org.gradle.testfixtures.ProjectBuilder

class KotlinMultiplatformExtensionExtensionsTest {
    /** Verifies that extension lookups fail or skip when the Kotlin Multiplatform plugin is not applied. */
    @Test
    fun extensionLookups_beforeMultiplatformPluginApplied() {
        // Arrange
        val project = ProjectBuilder.builder().build()
        var invoked = false

        // Act
        val extensionOrNull = project.kotlinMultiplatformExtensionOrNull
        val failure = assertFailsWith<UnknownDomainObjectException> { project.kotlinMultiplatformExtension }
        project.maybeKotlinMultiplatformExtension { invoked = true }

        // Assert
        assertNull(extensionOrNull)
        assertNotNull(failure)
        assertFalse(invoked)
    }

    /** Verifies that extension lookups return and configure the extension once the plugin is applied. */
    @Test
    fun extensionLookups_afterMultiplatformPluginApplied() {
        // Arrange
        val project: Project = ProjectBuilder.builder().build()
        project.pluginManager.apply("org.jetbrains.kotlin.multiplatform")
        var invoked = false

        // Act
        val extensionOrNull = project.kotlinMultiplatformExtensionOrNull
        val extension = project.kotlinMultiplatformExtension
        project.kotlinMultiplatformExtension {
            jvm()
        }
        project.maybeKotlinMultiplatformExtension { invoked = true }

        // Assert
        assertNotNull(extensionOrNull)
        assertSame(extensionOrNull, extension)
        assertNotNull(project.kotlinMultiplatformExtension.targets.findByName("jvm"))
        assertTrue(invoked)
    }
}
