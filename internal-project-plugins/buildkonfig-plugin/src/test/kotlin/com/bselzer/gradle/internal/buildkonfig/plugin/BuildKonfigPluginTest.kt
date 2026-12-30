package com.bselzer.gradle.internal.buildkonfig.plugin

import com.bselzer.gradle.buildkonfig.boolean
import com.bselzer.gradle.buildkonfig.float
import com.bselzer.gradle.buildkonfig.int
import com.bselzer.gradle.buildkonfig.long
import com.bselzer.gradle.buildkonfig.string
import com.codingfeline.buildkonfig.compiler.FieldSpec
import com.codingfeline.buildkonfig.gradle.TargetConfigDsl
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.gradle.api.Project
import org.gradle.api.internal.project.ProjectInternal
import org.gradle.testfixtures.ProjectBuilder

class BuildKonfigPluginTest {
    /** Verifies that a build task added after plugin application depends on generateBuildKonfig. */
    @Test
    fun buildTaskAddedAfterPluginApplication_dependsOnGenerateBuildKonfig() {
        // Arrange
        val project = ProjectBuilder.builder().build()

        // Act
        project.pluginManager.apply(BuildKonfigPlugin::class.java)

        // Assert
        assertTrue(project.pluginManager.hasPlugin("com.codingfeline.buildkonfig"))
        assertNotNull(project.extensions.findByName("buildkonfig"))

        // Act
        project.pluginManager.apply("org.jetbrains.kotlin.jvm")
        project.evaluate()

        // Assert
        assertNotNull(project.tasks.findByName("generateBuildKonfig"))
        val buildTask = project.tasks.getByName("build")
        assertTrue(
            buildTask.dependsOn.any { dependency -> dependency.toString() == "generateBuildKonfig" },
            buildTask.dependsOn.toString()
        )
    }

    /** Verifies that a build task created before plugin application is not retroactively wired by whenTaskAdded. */
    @Test
    fun buildTaskCreatedBeforePluginApplication_isNotRetroactivelyWired() {
        // Arrange
        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply("org.jetbrains.kotlin.jvm")
        val existingBuild = project.tasks.getByName("build")
        assertFalse(existingBuild.dependsOn.any { dependency -> dependency.toString() == "generateBuildKonfig" })

        // Act
        project.pluginManager.apply(BuildKonfigPlugin::class.java)
        project.evaluate()

        // Assert
        assertNotNull(project.tasks.findByName("generateBuildKonfig"))
        assertFalse(existingBuild.dependsOn.any { dependency -> dependency.toString() == "generateBuildKonfig" })
    }

    /** Verifies that the TargetConfigDsl typed field extensions produce const non-nullable specs. */
    @Test
    fun targetConfigDslTypedFieldExtensions_produceConstNonNullableSpecs() {
        // Arrange
        val project = ProjectBuilder.builder().build()
        val dsl = TargetConfigDsl("testTarget", project.logger)

        // Act
        dsl.boolean("BOOL_FIELD", true)
        dsl.int("INT_FIELD", 123)
        dsl.string("STRING_FIELD", "hello")
        dsl.float("FLOAT_FIELD", 1.25f)
        dsl.long("LONG_FIELD", 987654321L)
        val specs = dsl.fieldSpecs

        // Assert
        assertEquals(
            setOf("BOOL_FIELD", "INT_FIELD", "STRING_FIELD", "FLOAT_FIELD", "LONG_FIELD"),
            specs.keys
        )
        for (spec in specs.values) {
            assertTrue(spec.const, "Expected const for ${spec.name}")
            assertFalse(spec.nullable, "Expected non-nullable for ${spec.name}")
        }
        assertEquals("kotlin.Boolean", typeNameOf(specs, "BOOL_FIELD"))
        assertEquals("kotlin.Int", typeNameOf(specs, "INT_FIELD"))
        assertEquals("kotlin.String", typeNameOf(specs, "STRING_FIELD"))
        assertEquals("kotlin.Float", typeNameOf(specs, "FLOAT_FIELD"))
        assertEquals("kotlin.Long", typeNameOf(specs, "LONG_FIELD"))
    }

    private fun typeNameOf(specs: Map<String, FieldSpec>, name: String): String {
        val spec = specs.getValue(name)
        return spec.javaClass.getMethod("getTypeName").invoke(spec).toString()
    }

    private fun Project.evaluate() {
        (this as ProjectInternal).evaluate()
    }
}
