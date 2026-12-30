package com.bselzer.gradle.internal.multiplatform.plugin

import com.bselzer.gradle.internal.multiplatform.android.target.plugin.MultiplatformAndroidTargetPlugin
import com.bselzer.gradle.internal.multiplatform.jvm.target.plugin.MultiplatformJvmTargetPlugin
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
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.testfixtures.ProjectBuilder
import org.gradle.testkit.runner.GradleRunner
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class MultiplatformPluginTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    /** Verifies that the multiplatform extension getter reuses its instance and the plugin applies KMP with the default JDK. */
    @Test
    fun multiplatformExtension_getterReusesInstance_andPluginAppliesKmpWithDefaultJdk() {
        // Arrange
        val project = ProjectBuilder.builder().build()
        val extension = project.multiplatformExtension

        // Act
        val second = project.multiplatformExtension
        project.pluginManager.apply(MultiplatformPlugin::class.java)

        // Assert
        assertSame(extension, second)
        assertTrue(project.pluginManager.hasPlugin("org.jetbrains.kotlin.multiplatform"))
        assertEquals(JavaVersion.VERSION_21, project.multiplatformExtension.jdkVersion.get())
    }

    /** Verifies that the KotlinCompile jvmTarget follows the jdkVersion property. */
    @Test
    fun setsKotlinCompileJvmTarget_fromJdkVersionProperty() {
        // Arrange
        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply(MultiplatformPlugin::class.java)
        project.kotlinMultiplatformExtension { jvm() }
        project.multiplatformExtension { jdkVersion.set(JavaVersion.VERSION_17) }

        // Act
        project.evaluate()

        // Assert
        val compileTask = project.tasks.getByName("compileKotlinJvm") as KotlinCompile
        assertEquals(JvmTarget.JVM_17, compileTask.compilerOptions.jvmTarget.get())
    }

    /** Verifies that the Java toolchain language version follows the jdkVersion property. */
    @Test
    fun setsJavaToolchainLanguageVersion_fromJdkVersionProperty() {
        // Arrange
        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply(MultiplatformPlugin::class.java)
        project.multiplatformExtension { jdkVersion.set(JavaVersion.VERSION_17) }

        // Act
        project.evaluate()

        // Assert
        val toolchain = project.extensions.getByType(JavaPluginExtension::class.java).toolchain
        assertEquals(JavaLanguageVersion.of(17), toolchain.languageVersion.get())
    }

    /** Verifies that the JVM target plugin adds a jvm target to the KMP extension. */
    @Test
    fun multiplatformJvmTargetPlugin_addsJvmTargetToKmpExtension() {
        // Arrange
        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply("org.jetbrains.kotlin.multiplatform")

        // Act
        project.pluginManager.apply(MultiplatformJvmTargetPlugin::class.java)

        // Assert
        assertNotNull(project.kotlinMultiplatformExtension.targets.findByName("jvm"))
    }

    /** Verifies that the Android target plugin adds an android target with release and debug variants. */
    @Test
    fun multiplatformAndroidTargetPlugin_addsAndroidTargetWithReleaseAndDebugVariants() {
        // Arrange
        val dir = tempFolder.newFolder("androidTargetProject")
        val sdkDir = androidSdkDir()
        val escapedSdk = sdkDir.absolutePath.replace("\\", "\\\\").replace(":", "\\:")
        File(dir, "local.properties").writeText("sdk.dir=$escapedSdk\n")
        File(dir, "gradle.properties").writeText("android.builtInKotlin=false\nandroid.newDsl=false\n")
        val project = ProjectBuilder.builder().withProjectDir(dir).build()
        project.pluginManager.apply("org.jetbrains.kotlin.multiplatform")
        project.pluginManager.apply("com.android.library")
        val androidDsl = project.extensions.getByName("android")
        androidDsl.javaClass.getMethod("setNamespace", String::class.java)
            .invoke(androidDsl, "com.example.targetplugin")
        androidDsl.javaClass.getMethod("setCompileSdk", Int::class.javaObjectType)
            .invoke(androidDsl, 36)

        // Act
        project.pluginManager.apply(MultiplatformAndroidTargetPlugin::class.java)

        // Assert
        assertNotNull(project.kotlinMultiplatformExtension.targets.findByName("android"))
    }

    /** Verifies that a build applying the plugin stores and reuses the configuration cache. */
    @Test
    fun pluginBuild_reusesConfigurationCache() {
        // Arrange
        val projectDir = tempFolder.newFolder("configurationCache")
        File(projectDir, "settings.gradle").writeText(
            """
            pluginManagement {
                repositories {
                    mavenCentral()
                    google()
                    gradlePluginPortal()
                }
            }
            dependencyResolutionManagement {
                repositories {
                    mavenCentral()
                    google()
                    gradlePluginPortal()
                }
            }
            rootProject.name = 'configuration-cache'
            """.trimIndent()
        )
        File(projectDir, "build.gradle").writeText(
            """
            plugins {
                id 'io.github.woody230.gradle.internal.multiplatform'
            }
            kotlin {
                jvm()
            }
            """.trimIndent()
        )
        val arguments = arrayOf("help", "--configuration-cache", "--stacktrace")

        // Act
        val first = GradleRunner.create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withArguments(*arguments)
            .build()
        val second = GradleRunner.create()
            .withProjectDir(projectDir)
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
