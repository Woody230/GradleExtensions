package com.bselzer.gradle.internal.multiplatform.compose.plugin

import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryExtension
import com.android.build.api.dsl.LibraryExtension
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.gradle.api.Project
import org.gradle.api.internal.project.ProjectInternal
import org.gradle.testfixtures.ProjectBuilder
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class MultiplatformComposePluginTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    /** Verifies that the plugin applies the Compose and Compose compiler plugins. */
    @Test
    fun plugin_appliesComposeAndComposeCompilerPlugins() {
        // Arrange
        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply("org.jetbrains.kotlin.multiplatform")
        project.extensions.getByType(KotlinMultiplatformExtension::class.java).jvm()

        // Act
        project.pluginManager.apply(MultiplatformComposePlugin::class.java)

        // Assert
        assertTrue(project.pluginManager.hasPlugin("org.jetbrains.compose"))
        assertTrue(project.pluginManager.hasPlugin("org.jetbrains.kotlin.plugin.compose"))
    }

    /** Verifies that the plugin configures packaging pickFirsts for a multiplatform Android library. */
    @Test
    fun plugin_configuresPackagingPickFirsts_forMultiplatformAndroidLibrary() {
        // Arrange
        val dir = tempFolder.newFolder("composeKmp")
        writeSdkProperties(dir)
        val project = ProjectBuilder.builder().withProjectDir(dir).build()
        project.pluginManager.apply("org.jetbrains.kotlin.multiplatform")
        project.pluginManager.apply("com.android.kotlin.multiplatform.library")
        val kmpAndroid = project.extensions.getByType(KotlinMultiplatformExtension::class.java)
            .extensions.getByType(KotlinMultiplatformAndroidLibraryExtension::class.java)
        kmpAndroid.namespace = "com.example.composekmp"
        kmpAndroid.compileSdk = 36
        kmpAndroid.minSdk = 24

        // Act
        project.pluginManager.apply(MultiplatformComposePlugin::class.java)
        project.evaluate()

        // Assert
        val pickFirsts = kmpAndroid.packaging.resources.pickFirsts
        assertTrue(pickFirsts.contains("META-INF/AL2.0"), pickFirsts.toString())
        assertTrue(pickFirsts.contains("META-INF/LGPL2.1"), pickFirsts.toString())
    }

    /** Verifies that the plugin enables the Compose build feature and pickFirsts on an Android library. */
    @Test
    fun plugin_enablesComposeBuildFeatureAndPickFirsts_onAndroidLibrary() {
        // Arrange
        val dir = tempFolder.newFolder("composeAndroidLib")
        writeSdkProperties(dir)
        File(dir, "gradle.properties").writeText("android.builtInKotlin=false\nandroid.newDsl=false\n")
        val project = ProjectBuilder.builder().withProjectDir(dir).build()
        project.pluginManager.apply("org.jetbrains.kotlin.multiplatform")
        project.extensions.getByType(KotlinMultiplatformExtension::class.java).jvm()
        project.pluginManager.apply("com.android.library")
        val android = project.extensions.getByType(LibraryExtension::class.java)
        android.namespace = "com.example.androidlib"
        android.compileSdk = 36

        // Act
        project.pluginManager.apply(MultiplatformComposePlugin::class.java)
        project.evaluate()

        // Assert
        assertEquals(true, android.buildFeatures.compose)
        val pickFirsts = android.packaging.resources.pickFirsts
        assertTrue(pickFirsts.contains("META-INF/AL2.0"), pickFirsts.toString())
        assertTrue(pickFirsts.contains("META-INF/LGPL2.1"), pickFirsts.toString())
    }

    private fun writeSdkProperties(dir: File) {
        val sdkDir = androidSdkDir()
        val escapedSdk = sdkDir.absolutePath.replace("\\", "\\\\").replace(":", "\\:")
        File(dir, "local.properties").writeText("sdk.dir=$escapedSdk\n")
    }

    private fun androidSdkDir(): File = listOfNotNull(
        System.getenv("ANDROID_HOME"),
        System.getenv("ANDROID_SDK_ROOT"),
        File(System.getProperty("user.home"), "AppData/Local/Android/Sdk").absolutePath
    ).map(::File).firstOrNull { it.isDirectory }
        ?: error("Android SDK not found. Set ANDROID_HOME or ANDROID_SDK_ROOT.")

    private fun Project.evaluate() {
        (this as ProjectInternal).evaluate()
    }
}
