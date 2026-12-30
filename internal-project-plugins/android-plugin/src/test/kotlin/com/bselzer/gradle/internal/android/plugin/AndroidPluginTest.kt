package com.bselzer.gradle.internal.android.plugin

import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryExtension
import com.android.build.api.dsl.LibraryExtension
import com.bselzer.gradle.internal.android.application.plugin.AndroidApplicationPlugin
import com.bselzer.gradle.internal.android.application.plugin.DefaultProguardFile
import com.bselzer.gradle.internal.android.application.plugin.androidApplicationExtension
import com.bselzer.gradle.internal.android.kotlin.multiplatform.library.plugin.MultiplatformAndroidLibraryPlugin
import com.bselzer.gradle.internal.android.kotlin.multiplatform.library.plugin.multiplatformAndroidLibraryExtension
import com.bselzer.gradle.internal.android.library.plugin.AndroidLibraryPlugin
import com.bselzer.gradle.internal.android.library.plugin.androidLibraryExtension
import com.bselzer.gradle.multiplatform.kotlinMultiplatformExtension
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.internal.project.ProjectInternal
import org.gradle.testfixtures.ProjectBuilder
import org.gradle.testkit.runner.GradleRunner
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class AndroidPluginTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    /** Verifies that the Android library plugin sets conventions and finalizes the DSL with namespace and SDK settings. */
    @Test
    fun androidLibraryPlugin_setsConventions_andFinalizesDslWithNamespaceAndSdkSettings() {
        // Arrange
        val project = newAndroidProject("my-lib")

        // Act
        project.pluginManager.apply(AndroidLibraryPlugin::class.java)

        // Assert
        assertTrue(project.pluginManager.hasPlugin("com.android.library"))
        val extension = project.androidLibraryExtension
        assertSame(extension, project.androidLibraryExtension)
        assertEquals("com.bselzer", extension.namespace.group.get())
        assertEquals("my-lib", extension.namespace.module.get())
        assertEquals(37, extension.compileSdk.get())
        assertEquals(23, extension.minSdk.get())
        assertEquals("androidx.test.runner.AndroidJUnitRunner", extension.testInstrumentationRunner.get())
        assertEquals(JavaVersion.VERSION_21, extension.sourceCompatibility.get())
        assertEquals(JavaVersion.VERSION_21, extension.targetCompatibility.get())
        assertEquals(false, extension.buildConfig.get())

        // Act
        project.androidLibraryExtension {
            namespace.category.set("sample")
            compileSdk.set(36)
            minSdk.set(26)
            buildConfig.set(true)
        }
        project.evaluate()

        // Assert
        val android = project.extensions.getByType(LibraryExtension::class.java)
        assertEquals("com.bselzer.sample.my.lib", android.namespace)
        assertEquals(36, android.compileSdk)
        assertEquals(26, android.defaultConfig.minSdk)
        assertEquals("androidx.test.runner.AndroidJUnitRunner", android.defaultConfig.testInstrumentationRunner)
        assertEquals(true, android.buildFeatures.buildConfig)
        assertEquals(JavaVersion.VERSION_21, android.compileOptions.sourceCompatibility)
        assertEquals(JavaVersion.VERSION_21, android.compileOptions.targetCompatibility)
        assertTrue(android.testOptions.unitTests.isIncludeAndroidResources)
    }

    /** Verifies that the Android application plugin sets application conventions, proguard settings, and version configuration. */
    @Test
    fun androidApplicationPlugin_setsApplicationConventions_proguardAndVersionConfig() {
        // Arrange
        val project = newAndroidProject("sample-app")

        // Act
        project.pluginManager.apply(AndroidApplicationPlugin::class.java)

        // Assert
        assertTrue(project.pluginManager.hasPlugin("com.android.application"))
        val extension = project.androidApplicationExtension
        assertEquals(37, extension.targetSdk.get())
        assertEquals(DefaultProguardFile.OPTIMIZED, extension.defaultProguardFile.get())
        assertEquals(true, extension.buildConfig.get())

        // Act
        project.androidApplicationExtension {
            namespace.category.set("mobile")
            compileSdk.set(36)
            versionName.set("1.2.3")
            versionCode.set(42)
            targetSdk.set(35)
        }
        project.evaluate()

        // Assert
        val android = project.extensions.getByType(ApplicationExtension::class.java)
        assertEquals("com.bselzer.mobile.sample.app", android.namespace)
        assertEquals("com.bselzer.mobile.sample.app", android.defaultConfig.applicationId)
        assertEquals(35, android.defaultConfig.targetSdk)
        assertEquals("1.2.3", android.defaultConfig.versionName)
        assertEquals(42, android.defaultConfig.versionCode)
        val release = android.buildTypes.getByName("release")
        assertTrue(release.isMinifyEnabled)
        assertTrue(release.isShrinkResources)
        assertTrue(
            release.proguardFiles.any { file -> file.name.startsWith("proguard-android-optimize.txt") },
            release.proguardFiles.toString()
        )
    }

    /** Verifies that the Android application plugin configures release signing from local properties. */
    @Test
    fun androidApplicationPlugin_configuresReleaseSigning_fromLocalProperties() {
        // Arrange
        val properties = "storeFile=my-release.keystore\nstorePassword=store-pass\nkeyPassword=key-pass\nkeyAlias=release-alias"
        val project = newAndroidProject("signing-app", properties)
        File(project.projectDir, "my-release.keystore").writeBytes(byteArrayOf(1, 2, 3))
        project.pluginManager.apply(AndroidApplicationPlugin::class.java)

        // Assert
        assertEquals("my-release.keystore", project.findProperty("storeFile"))
        assertEquals("store-pass", project.findProperty("storePassword"))
        assertEquals("key-pass", project.findProperty("keyPassword"))
        assertEquals("release-alias", project.findProperty("keyAlias"))

        // Act
        project.androidApplicationExtension {
            namespace.category.set("mobile")
            compileSdk.set(36)
            applicationId.set("com.example.explicit.app")
            versionName.set("2.0.0")
            versionCode.set(7)
        }
        project.evaluate()

        // Assert
        val android = project.extensions.getByType(ApplicationExtension::class.java)
        assertEquals("com.example.explicit.app", android.defaultConfig.applicationId)
        val release = android.buildTypes.getByName("release")
        assertTrue(
            release.proguardFiles.any { file -> file.name.startsWith("proguard-android-optimize.txt") },
            release.proguardFiles.toString()
        )
        val signing = release.signingConfig
        assertNotNull(signing)
        assertEquals("my-release.keystore", signing.storeFile?.name)
        assertEquals("store-pass", signing.storePassword)
        assertEquals("key-pass", signing.keyPassword)
        assertEquals("release-alias", signing.keyAlias)
    }

    /** Verifies that the multiplatform Android library plugin configures the KMP Android extension and finalizes the DSL. */
    @Test
    fun multiplatformAndroidLibraryPlugin_configuresKmpAndroidExtension_andFinalizesDsl() {
        // Arrange
        val project = newAndroidProject("kmp-android-lib")

        // Act
        project.pluginManager.apply(MultiplatformAndroidLibraryPlugin::class.java)

        // Assert
        assertTrue(project.pluginManager.hasPlugin("org.jetbrains.kotlin.multiplatform"))
        assertTrue(project.pluginManager.hasPlugin("com.android.kotlin.multiplatform.library"))

        // Act
        project.multiplatformAndroidLibraryExtension {
            namespace.category.set("kmp")
            compileSdk.set(36)
            minSdk.set(24)
        }
        project.evaluate()

        // Assert
        val android = project.kotlinMultiplatformExtension.extensions
            .getByType(KotlinMultiplatformAndroidLibraryExtension::class.java)
        assertEquals("com.bselzer.kmp.kmp.android.lib", android.namespace)
        assertEquals(36, android.compileSdk)
        assertEquals(24, android.minSdk)
        assertEquals(true, android.androidResources.enable)
    }

    private fun newAndroidProject(name: String, localPropsExtra: String = ""): Project {
        val dir = tempFolder.newFolder(name)
        val sdkDir = androidSdkDir()
        val escapedSdk = sdkDir.absolutePath.replace("\\", "\\\\").replace(":", "\\:")
        File(dir, "local.properties").writeText("sdk.dir=$escapedSdk\n$localPropsExtra")
        return ProjectBuilder.builder().withName(name).withProjectDir(dir).build()
    }

    /** Verifies that a build applying the plugin stores and reuses the configuration cache. */
    @Test
    fun pluginBuild_reusesConfigurationCache() {
        // Arrange
        val dir = tempFolder.newFolder("configurationCache")
        val escapedSdk = androidSdkDir().absolutePath.replace("\\", "\\\\").replace(":", "\\:")
        File(dir, "local.properties").writeText("sdk.dir=$escapedSdk\n")
        File(dir, "settings.gradle").writeText(
            """
            pluginManagement {
                repositories {
                    google()
                    mavenCentral()
                    gradlePluginPortal()
                }
            }
            dependencyResolutionManagement {
                repositories {
                    google()
                    mavenCentral()
                    gradlePluginPortal()
                }
            }
            rootProject.name = 'configuration-cache'
            """.trimIndent()
        )
        File(dir, "build.gradle").writeText(
            """
            plugins {
                id 'io.github.woody230.gradle.internal.android-library'
            }

            androidLibraryExtension {
                namespace.category.set('mobile')
            }
            """.trimIndent()
        )
        val arguments = arrayOf("help", "--configuration-cache", "--stacktrace")

        // Act
        val first = GradleRunner.create()
            .withProjectDir(dir)
            .withPluginClasspath()
            .withArguments(*arguments)
            .build()
        val second = GradleRunner.create()
            .withProjectDir(dir)
            .withPluginClasspath()
            .withArguments(*arguments)
            .build()

        // Assert
        assertTrue(first.output.contains("Configuration cache entry stored."), first.output)
        assertTrue(second.output.contains("Reusing configuration cache."), second.output)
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
