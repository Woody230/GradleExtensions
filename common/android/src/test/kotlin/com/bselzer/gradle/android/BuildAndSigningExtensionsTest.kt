package com.bselzer.gradle.android

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import org.gradle.api.UnknownDomainObjectException
import org.gradle.testfixtures.ProjectBuilder

class BuildAndSigningExtensionsTest {
    /** Verifies that the debug and release build type getters and configure functions operate on the container. */
    @Test
    fun buildTypes_debugAndReleaseGettersAndConfigureFunctions() {
        // Arrange
        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply("com.android.library")
        val buildTypes = project.androidExtension.buildTypes

        // Act
        val debug = buildTypes.debug
        val release = buildTypes.release

        // Assert
        assertSame(buildTypes.getByName("debug"), debug)
        assertSame(buildTypes.getByName("release"), release)
        assertFalse(buildTypes.debug.isMinifyEnabled)
        buildTypes.debug { isMinifyEnabled = true }
        assertTrue(buildTypes.debug.isMinifyEnabled)
        val configuredRelease = buildTypes.release { isMinifyEnabled = true }
        assertTrue(configuredRelease.isMinifyEnabled)
        assertTrue(buildTypes.release.isMinifyEnabled)
    }

    /** Verifies that the release signing config getter and configure function create or reuse the config. */
    @Test
    fun signingConfigs_release_createsOrConfiguresRelease() {
        // Arrange
        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply("com.android.library")
        val signingConfigs = project.androidExtension.signingConfigs

        // Act
        assertFailsWith<UnknownDomainObjectException> { signingConfigs.release }
        val created = signingConfigs.release { storePassword = "password" }

        // Assert
        assertEquals("password", created.storePassword)
        assertSame(created, signingConfigs.release)
        assertNotNull(signingConfigs.findByName("release"))

        // Act
        val updated = signingConfigs.release { keyAlias = "my-alias" }

        // Assert
        assertSame(created, updated)
        assertEquals("my-alias", updated.keyAlias)
        assertEquals("password", updated.storePassword)
    }
}
