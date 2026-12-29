package com.bselzer.gradle.multiplatform.configure.sourceset

import com.bselzer.gradle.multiplatform.mainSourceSets
import com.bselzer.gradle.multiplatform.testSourceSets
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import org.gradle.api.NamedDomainObjectContainer
import org.gradle.api.Project
import org.gradle.api.UnknownDomainObjectException
import org.gradle.api.artifacts.Dependency
import org.gradle.testfixtures.ProjectBuilder
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinProjectExtension
import org.jetbrains.kotlin.gradle.plugin.KotlinSourceSet

class MultiplatformConfigurerTest {
    /** Verifies that multiplatformSourceSets configures targeted and grouped source sets. */
    @Test
    fun multiplatformSourceSets_configuresTargetedAndGroupedSourceSets() {
        // Arrange
        val project = kotlinMppProject(withJvm = true)

        // Act
        project.multiplatformSourceSets {
            commonMain { kotlin.srcDir("src/customCommonMain") }
            maybeJvmMain { kotlin.srcDir("src/customJvmMain") }
            maybeJvmTest { kotlin.srcDir("src/customJvmTest") }
            maybeAndroidMain { error("androidMain should not exist") }
            mainSourceSets { kotlin.srcDir("src/allMainMarker") }
            allSourceSets { kotlin.srcDir("src/allMarker") }
        }

        // Assert
        val sourceSets = project.sourceSets()
        val commonMainDirs = sourceSets.getByName("commonMain").kotlin.srcDirs.map { it.name }
        assertTrue(commonMainDirs.contains("customCommonMain"))
        assertTrue(commonMainDirs.contains("allMainMarker"))
        assertTrue(commonMainDirs.contains("allMarker"))
        assertFalse(commonMainDirs.contains("customJvmMain"))
        val jvmMainDirs = sourceSets.getByName("jvmMain").kotlin.srcDirs.map { it.name }
        assertTrue(jvmMainDirs.contains("customJvmMain"))
        assertFalse(jvmMainDirs.contains("customCommonMain"))
        val jvmTestDirs = sourceSets.getByName("jvmTest").kotlin.srcDirs.map { it.name }
        assertTrue(jvmTestDirs.contains("customJvmTest"))
        assertTrue(jvmTestDirs.contains("allMarker"))
        assertFalse(jvmTestDirs.contains("allMainMarker"))
    }

    /** Verifies that multiplatformSourceSets groups main, test, and all source sets. */
    @Test
    fun multiplatformSourceSets_groupsMainTestAndAllSourceSets() {
        // Arrange
        val project = kotlinMppProject(withJvm = true)
        val sourceSets = project.sourceSets()
        sourceSets.create("androidMain")
        sourceSets.create("androidDeviceTest")
        val visitedMain = linkedSetOf<String>()
        val visitedTest = linkedSetOf<String>()
        val visitedAll = linkedSetOf<String>()

        // Act
        project.multiplatformSourceSets {
            mainSourceSets { visitedMain.add(name) }
            testSourceSets { visitedTest.add(name) }
            allSourceSets { visitedAll.add(name) }
        }

        // Assert
        assertEquals(setOf("commonMain", "jvmMain", "androidMain"), visitedMain)
        assertEquals(setOf("commonTest", "jvmTest", "androidDeviceTest"), visitedTest)
        assertEquals(visitedMain + visitedTest, visitedAll)
    }

    /** Verifies that non-maybe methods fail for missing source sets while maybe methods skip them. */
    @Test
    fun nonMaybeMethods_failForMissingSourceSets_whileMaybeMethodsSkipThem() {
        // Arrange
        val project = kotlinMppProject(withJvm = false)

        // Act and Assert
        assertFailsWith<UnknownDomainObjectException> {
            project.multiplatformSourceSets { jvmMain { } }
        }
        assertFailsWith<UnknownDomainObjectException> {
            project.multiplatformSourceSets { androidHostTest { } }
        }
        assertFailsWith<UnknownDomainObjectException> {
            project.multiplatformSourceSets { androidDeviceTest { } }
        }

        // Act
        project.multiplatformSourceSets {
            maybeJvmMain { }
            maybeJvmTest { }
            maybeAndroidMain { }
            maybeAndroidHostTest { }
            maybeAndroidDeviceTest { }
            commonTest { kotlin.srcDir("src/commonTestExtra") }
            maybeCommonTest { }
            maybeCommonMain { }
        }

        // Assert
        val commonTestDirs = project.sourceSets().getByName("commonTest").kotlin.srcDirs.map { it.name }
        assertTrue(commonTestDirs.any { it == "commonTestExtra" })
    }

    /** Verifies that multiplatformDependencies adds dependencies to the targeted source set configurations. */
    @Test
    fun multiplatformDependencies_addsDependenciesToTargetConfigurations() {
        // Arrange
        val project = kotlinMppProject(withJvm = true)

        // Act
        project.multiplatformDependencies {
            commonMain { implementation("com.example:common-lib:1.0") }
            commonTest { implementation("com.example:test-lib:1.0") }
            maybeJvmMain { implementation("com.example:jvm-lib:1.0") }
            maybeAndroidMain { implementation("com.example:should-not-exist:1.0") }
        }
        val propertyBased = project.multiplatformDependencies
        propertyBased.jvmTest { implementation("com.example:jvm-test-lib:1.0") }

        // Assert
        val sourceSets = project.sourceSets()
        assertTrue(depsFor(project, sourceSets, "commonMain").any { it.group == "com.example" && it.name == "common-lib" })
        assertTrue(depsFor(project, sourceSets, "commonTest").any { it.group == "com.example" && it.name == "test-lib" })
        assertTrue(depsFor(project, sourceSets, "jvmMain").any { it.group == "com.example" && it.name == "jvm-lib" })
        assertTrue(depsFor(project, sourceSets, "commonMain").none { it.name == "should-not-exist" })
        assertTrue(depsFor(project, sourceSets, "jvmTest").any { it.name == "jvm-test-lib" })
    }

    private fun kotlinMppProject(withJvm: Boolean = false): Project = ProjectBuilder.builder().build().also { project ->
        project.pluginManager.apply("org.jetbrains.kotlin.multiplatform")
        if (withJvm) {
            project.extensions.getByType(KotlinMultiplatformExtension::class.java).jvm()
        }
    }

    private fun Project.sourceSets(): NamedDomainObjectContainer<KotlinSourceSet> =
        extensions.getByType(KotlinProjectExtension::class.java).sourceSets

    private fun depsFor(
        project: Project,
        sourceSets: NamedDomainObjectContainer<KotlinSourceSet>,
        name: String
    ): Set<Dependency> = project.configurations
        .getByName(sourceSets.getByName(name).implementationConfigurationName)
        .dependencies
        .toSet()
}
