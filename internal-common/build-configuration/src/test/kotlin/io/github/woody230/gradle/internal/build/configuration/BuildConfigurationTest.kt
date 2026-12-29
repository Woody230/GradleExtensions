package io.github.woody230.gradle.internal.build.configuration

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BuildConfigurationTest {
    /** Verifies that dependency coordinates are formatted as group:name:version. */
    @Test
    fun dependencyCoordinates_areFormattedAsGroupNameVersion() {
        // Arrange
        val coordinates = listOf(
            BuildConfiguration.libs_aboutlibraries_core,
            BuildConfiguration.libs_android_desugar,
            BuildConfiguration.libs_androidx_test_compose_ui,
            BuildConfiguration.libs_androidx_test_compose_ui_junit,
            BuildConfiguration.libs_androidx_test_compose_ui_manifest,
            BuildConfiguration.libs_androidx_test_core,
            BuildConfiguration.libs_androidx_test_junit,
            BuildConfiguration.libs_androidx_test_runner,
            BuildConfiguration.libs_kotlin_reflect,
            BuildConfiguration.libs_kotlin_test,
            BuildConfiguration.libs_kotlin_test_annotations,
            BuildConfiguration.libs_kotlin_test_junit,
            BuildConfiguration.libs_robolectric,
            BuildConfiguration.libs_woody230_gradle_internal_libs
        )

        // Act and Assert
        for (coordinate in coordinates) {
            val parts = coordinate.split(":")
            assertEquals(3, parts.size, "Expected group:name:version in $coordinate")
            assertTrue(parts.all { it.isNotBlank() }, "Blank segment in $coordinate")
        }
        assertEquals("com.mikepenz:aboutlibraries-core:15.0.2", BuildConfiguration.libs_aboutlibraries_core)
        assertEquals("com.android.tools:desugar_jdk_libs:2.1.5", BuildConfiguration.libs_android_desugar)
    }

    /** Verifies that the desugar module coordinate omits the version suffix. */
    @Test
    fun desugarModule_omitsVersionSuffix() {
        // Act
        val module = BuildConfiguration.libs_android_desugar_module
        val coordinate = BuildConfiguration.libs_android_desugar

        // Assert
        assertEquals("com.android.tools:desugar_jdk_libs", module)
        assertTrue(coordinate.startsWith("$module:"))
    }

    /** Verifies that the configured plugin ids match the expected identifiers. */
    @Test
    fun pluginIds_matchExpectedIdentifiers() {
        // Arrange
        val expected = mapOf(
            "aboutlibraries" to ("com.mikepenz.aboutlibraries.plugin" to BuildConfiguration.plugins_aboutlibraries),
            "android-application" to ("com.android.application" to BuildConfiguration.plugins_android_application),
            "android-library" to ("com.android.library" to BuildConfiguration.plugins_android_library),
            "multiplatform-android-library" to ("com.android.kotlin.multiplatform.library" to BuildConfiguration.plugins_android_kotlin_multiplatform_library),
            "buildkonfig" to ("com.codingfeline.buildkonfig" to BuildConfiguration.plugins_buildkonfig),
            "compose" to ("org.jetbrains.compose" to BuildConfiguration.plugins_compose),
            "compose-compiler" to ("org.jetbrains.kotlin.plugin.compose" to BuildConfiguration.plugins_compose_compiler),
            "dokka" to ("org.jetbrains.dokka" to BuildConfiguration.plugins_dokka),
            "gradle-publish" to ("com.gradle.plugin-publish" to BuildConfiguration.plugins_gradle_publish),
            "java" to ("org.gradle.java-gradle-plugin" to BuildConfiguration.plugins_java),
            "moko-resources" to ("dev.icerock.mobile.multiplatform-resources" to BuildConfiguration.plugins_moko_resources),
            "multiplatform" to ("org.jetbrains.kotlin.multiplatform" to BuildConfiguration.plugins_multiplatform),
            "vanniktech-publish" to ("com.vanniktech.maven.publish.base" to BuildConfiguration.plugins_vanniktech_publish),
            "version-catalog-publish" to ("version-catalog" to BuildConfiguration.plugins_version_catalog_publish)
        )

        // Act and Assert
        for ((name, pair) in expected) {
            val (expectedId, actualId) = pair
            assertEquals(expectedId, actualId, "Unexpected plugin id for $name")
        }
    }

    /** Verifies that version constants are populated from the version catalog. */
    @Test
    fun versionConstants_arePopulatedFromVersionCatalog() {
        // Act and Assert
        assertEquals(37, BuildConfiguration.versions_android_compile_sdk)
        assertEquals(23, BuildConfiguration.versions_android_min_sdk)
        assertEquals(37, BuildConfiguration.versions_android_target_sdk)
        assertEquals(36, BuildConfiguration.versions_android_robolectric_sdk)
        assertEquals("21", BuildConfiguration.versions_java_jdk)
        assertEquals("21", BuildConfiguration.versions_java_source_compatibility)
        assertEquals("21", BuildConfiguration.versions_java_target_compatibility)
    }
}
