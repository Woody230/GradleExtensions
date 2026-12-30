package com.bselzer.gradle.multiplatform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.gradle.api.Project
import org.gradle.api.UnknownDomainObjectException
import org.gradle.testfixtures.ProjectBuilder
import org.jetbrains.kotlin.gradle.dsl.KotlinProjectExtension
import org.jetbrains.kotlin.gradle.dsl.kotlinExtension

class SourceSetExtensionsTest {
    /** Verifies that the named source set getters and nullable variants resolve existing source sets. */
    @Test
    fun namedSourceSetGettersAndNullableVariants() {
        // Arrange
        val project: Project = ProjectBuilder.builder().build()
        project.pluginManager.apply("org.jetbrains.kotlin.multiplatform")
        val sourceSets = project.kotlinExtension.sourceSets

        // Act and Assert
        assertEquals(sourceSets.getByName("commonMain"), sourceSets.commonMain)
        assertEquals(sourceSets.commonMain, sourceSets.commonMainOrNull)
        assertEquals(sourceSets.getByName("commonTest"), sourceSets.commonTest)
        assertEquals(sourceSets.commonTest, sourceSets.commonTestOrNull)
        assertNull(sourceSets.jvmMainOrNull)
        assertNull(sourceSets.jvmTestOrNull)
        assertNull(sourceSets.androidMainOrNull)
        assertNull(sourceSets.androidHostTestOrNull)
        assertNull(sourceSets.androidDeviceTestOrNull)
        assertFailsWith<UnknownDomainObjectException> { sourceSets.jvmMain }
        assertFailsWith<UnknownDomainObjectException> { sourceSets.jvmTest }
        assertFailsWith<UnknownDomainObjectException> { sourceSets.androidMain }
        assertFailsWith<UnknownDomainObjectException> { sourceSets.androidHostTest }
        assertFailsWith<UnknownDomainObjectException> { sourceSets.androidDeviceTest }

        // Act
        listOf("jvmMain", "jvmTest", "androidMain", "androidHostTest", "androidDeviceTest").forEach { name ->
            sourceSets.create(name)
        }

        // Assert
        assertEquals("jvmMain", sourceSets.jvmMain.name)
        assertEquals("jvmMain", sourceSets.jvmMainOrNull?.name)
        assertEquals("jvmTest", sourceSets.jvmTest.name)
        assertEquals("jvmTest", sourceSets.jvmTestOrNull?.name)
        assertEquals("androidMain", sourceSets.androidMain.name)
        assertEquals("androidMain", sourceSets.androidMainOrNull?.name)
        assertEquals("androidHostTest", sourceSets.androidHostTest.name)
        assertEquals("androidHostTest", sourceSets.androidHostTestOrNull?.name)
        assertEquals("androidDeviceTest", sourceSets.androidDeviceTest.name)
        assertEquals("androidDeviceTest", sourceSets.androidDeviceTestOrNull?.name)
    }

    /** Verifies that mainSourceSets and testSourceSets filter source sets by naming convention. */
    @Test
    fun mainSourceSetsAndTestSourceSets_filterByNamingConvention() {
        // Arrange
        val project: Project = ProjectBuilder.builder().build()
        project.pluginManager.apply("org.jetbrains.kotlin.multiplatform")
        val extension: KotlinProjectExtension = project.kotlinExtension
        extension.sourceSets.create("main")
        extension.sourceSets.create("test")
        extension.sourceSets.create("iosMain")
        extension.sourceSets.create("iosTest")
        extension.sourceSets.create("custom")

        // Act
        val mainNames = extension.mainSourceSets.map { it.name }.toSet()
        val testNames = extension.testSourceSets.map { it.name }.toSet()

        // Assert
        assertEquals(setOf("commonMain", "main", "iosMain"), mainNames)
        assertEquals(setOf("commonTest", "test", "iosTest"), testNames)
        assertTrue(extension.mainSourceSets.none { it.name == "custom" })
    }

    /** Verifies that the Kotlin extension is absent before the Multiplatform plugin is applied. */
    @Test
    fun kotlinExtension_isAbsent_beforeMultiplatformPluginApplied() {
        // Arrange
        val project = ProjectBuilder.builder().build()

        // Act
        val sourceSets = project.extensions.findByType(KotlinProjectExtension::class.java)?.sourceSets

        // Assert
        assertNull(sourceSets)
    }
}
