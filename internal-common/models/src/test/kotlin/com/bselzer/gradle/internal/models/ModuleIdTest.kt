package com.bselzer.gradle.internal.models

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.gradle.testfixtures.ProjectBuilder

class ModuleIdTest {
    /** Verifies that ModuleId exposes mutable group, category, and module properties. */
    @Test
    fun moduleId_exposesMutableGroupCategoryAndModuleProperties() {
        // Arrange
        val project = ProjectBuilder.builder().build()
        val moduleId = project.objects.newInstance(ModuleId::class.java)

        // Assert
        assertFalse(moduleId.group.isPresent)
        assertFalse(moduleId.category.isPresent)
        assertFalse(moduleId.module.isPresent)

        // Act
        moduleId.group.set("io.github.woody230")
        moduleId.category.set("gradle.internal")
        moduleId.module.set("my-module")

        // Assert
        assertTrue(moduleId.group.isPresent)
        assertEquals("io.github.woody230", moduleId.group.get())
        assertEquals("gradle.internal", moduleId.category.get())
        assertEquals("my-module", moduleId.module.get())

        // Act
        moduleId.module.set("renamed")

        // Assert
        assertEquals("renamed", moduleId.module.get())
    }

    /** Verifies that ModuleId properties support conventions and providers. */
    @Test
    fun moduleIdProperties_supportConventionsAndProviders() {
        // Arrange
        val project = ProjectBuilder.builder().build()
        val moduleId = project.objects.newInstance(ModuleId::class.java)
        moduleId.group.convention("default.group")
        moduleId.category.convention(project.provider { "computed.category" })

        // Act and Assert
        assertEquals("default.group", moduleId.group.get())
        assertEquals("computed.category", moduleId.category.get())

        // Act
        moduleId.group.set("explicit.group")

        // Assert
        assertEquals("explicit.group", moduleId.group.get())
    }
}
