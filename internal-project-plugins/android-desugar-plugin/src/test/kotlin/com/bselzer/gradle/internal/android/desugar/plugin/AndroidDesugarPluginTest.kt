package com.bselzer.gradle.internal.android.desugar.plugin

import com.android.build.api.dsl.LibraryExtension
import io.github.woody230.gradle.internal.build.configuration.BuildConfiguration
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue
import org.gradle.api.Project
import org.gradle.api.internal.project.ProjectInternal
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class AndroidDesugarPluginTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    /** Verifies that the desugar extension getter reuses the same instance and the lambda updates its version. */
    @Test
    fun androidDesugarExtension_getterReusesInstance_andLambdaUpdatesVersion() {
        // Arrange
        val project = ProjectBuilder.builder().build()

        // Act
        val extension = project.androidDesugarExtension
        val second = project.androidDesugarExtension
        assertFalse(extension.version.isPresent)
        project.androidDesugarExtension { version.set("2.0.4") }

        // Assert
        assertSame(extension, second)
        assertEquals("2.0.4", project.androidDesugarExtension.version.get())
    }

    /** Verifies that addDesugaringDependency adds the default desugar coordinate when no version is configured. */
    @Test
    fun addDesugaringDependency_addsDefaultCoordinate_whenVersionAbsent() {
        // Arrange
        val project = ProjectBuilder.builder().build()
        project.configurations.maybeCreate("coreLibraryDesugaring")
        val extension = project.androidDesugarExtension
        val plugin = AndroidDesugarPlugin()

        // Act
        with(plugin) {
            project.addDesugaringDependency(extension)
        }

        // Assert
        val dependencies = project.configurations.getByName("coreLibraryDesugaring").dependencies
        assertEquals(1, dependencies.size)
        val dependency = dependencies.first()
        assertEquals("com.android.tools", dependency.group)
        assertEquals("desugar_jdk_libs", dependency.name)
        assertEquals(BuildConfiguration.libs_android_desugar.substringAfterLast(":"), dependency.version)
    }

    /** Verifies that addDesugaringDependency adds the configured version when present. */
    @Test
    fun addDesugaringDependency_addsCustomVersion_whenPresent() {
        // Arrange
        val project = ProjectBuilder.builder().build()
        project.configurations.maybeCreate("coreLibraryDesugaring")
        val extension = project.androidDesugarExtension
        extension.version.set("9.9.9")
        val plugin = AndroidDesugarPlugin()

        // Act
        with(plugin) {
            project.addDesugaringDependency(extension)
        }

        // Assert
        val dependencies = project.configurations.getByName("coreLibraryDesugaring").dependencies
        assertEquals(1, dependencies.size)
        val dependency = dependencies.first()
        assertEquals("com.android.tools:desugar_jdk_libs", "${dependency.group}:${dependency.name}")
        assertEquals("9.9.9", dependency.version)
    }

    /** Verifies that the plugin enables core library desugaring on an Android library through finalizeDsl. */
    @Test
    fun plugin_enablesCoreLibraryDesugaring_onAndroidLibraryViaFinalizeDsl() {
        // Arrange
        val project = newAndroidProject("desugar-lib")
        project.pluginManager.apply("com.android.library")
        val libraryExtension = project.extensions.getByType(LibraryExtension::class.java)
        libraryExtension.namespace = "com.example.desugar"
        libraryExtension.compileSdk = 36
        libraryExtension.defaultConfig.multiDexEnabled = true
        project.pluginManager.apply(AndroidDesugarPlugin::class.java)
        project.androidDesugarExtension { version.set("2.1.5") }

        // Act
        project.evaluate()

        // Assert
        assertTrue(libraryExtension.compileOptions.isCoreLibraryDesugaringEnabled)
        val dependencies = project.configurations.getByName("coreLibraryDesugaring").dependencies
        assertTrue(
            dependencies.any { dependency ->
                dependency.name == "desugar_jdk_libs" && dependency.version == "2.1.5"
            },
            dependencies.toString()
        )
    }

    private fun newAndroidProject(name: String): Project {
        val dir = tempFolder.newFolder(name)
        val sdkDir = androidSdkDir()
        val escapedSdk = sdkDir.absolutePath.replace("\\", "\\\\").replace(":", "\\:")
        File(dir, "local.properties").writeText("sdk.dir=$escapedSdk\n")
        return ProjectBuilder.builder().withName(name).withProjectDir(dir).build()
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
