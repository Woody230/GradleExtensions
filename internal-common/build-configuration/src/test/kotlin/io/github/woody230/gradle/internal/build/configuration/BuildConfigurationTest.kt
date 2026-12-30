package io.github.woody230.gradle.internal.build.configuration

import java.io.File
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
        val aboutLibrariesVersion = catalogVersion("aboutlibraries")
        assertEquals("com.mikepenz:aboutlibraries-core:$aboutLibrariesVersion", BuildConfiguration.libs_aboutlibraries_core)
        val desugarVersion = catalogLibraryVersion("android-desugar")
        assertEquals("com.android.tools:desugar_jdk_libs:$desugarVersion", BuildConfiguration.libs_android_desugar)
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
        assertEquals(catalogVersion("android-compileSdk").toInt(), BuildConfiguration.versions_android_compile_sdk)
        assertEquals(catalogVersion("android-minSdk").toInt(), BuildConfiguration.versions_android_min_sdk)
        assertEquals(catalogVersion("android-targetSdk").toInt(), BuildConfiguration.versions_android_target_sdk)
        assertEquals(catalogVersion("android-robolectricSdk").toInt(), BuildConfiguration.versions_android_robolectric_sdk)
        assertEquals(catalogVersion("java-jdk"), BuildConfiguration.versions_java_jdk)
        assertEquals(catalogVersion("java-sourceCompatibility"), BuildConfiguration.versions_java_source_compatibility)
        assertEquals(catalogVersion("java-targetCompatability"), BuildConfiguration.versions_java_target_compatibility)
    }

    private fun catalogFile(): File {
        var cursor: File? = File(System.getProperty("user.dir")).canonicalFile
        while (cursor != null) {
            val candidate = File(cursor, "gradle/libs.versions.toml")
            val settings = File(cursor, "settings.gradle.kts")
            if (candidate.isFile && settings.isFile && settings.readText().contains("includeBuild(\"internal-common\")")) {
                return candidate
            }
            cursor = cursor.parentFile
        }
        error("Could not locate repository gradle/libs.versions.toml")
    }

    private fun catalogVersion(key: String): String {
        var section = ""
        for (line in catalogFile().readLines()) {
            val trimmed = line.trim()
            when {
                trimmed.startsWith("[") && trimmed.endsWith("]") -> section = trimmed.substring(1, trimmed.length - 1).trim()
                section == "versions" -> {
                    val match = Regex("^${Regex.escape(key)}\\s*=\\s*\"([^\"]+)\"").find(trimmed)
                    if (match != null) {
                        return match.groupValues[1]
                    }
                }
            }
        }
        error("Could not find version '$key' in ${catalogFile()}")
    }

    private fun catalogLibraryVersion(alias: String): String {
        var section = ""
        for (line in catalogFile().readLines()) {
            val trimmed = line.trim()
            when {
                trimmed.startsWith("[") && trimmed.endsWith("]") -> section = trimmed.substring(1, trimmed.length - 1).trim()
                section == "libraries" && trimmed.startsWith("$alias ") -> {
                    val match = Regex("\\bversion\\s*=\\s*\"([^\"]+)\"").find(trimmed)
                    if (match != null) {
                        return match.groupValues[1]
                    }
                }
            }
        }
        error("Could not find library version for '$alias' in ${catalogFile()}")
    }
}
