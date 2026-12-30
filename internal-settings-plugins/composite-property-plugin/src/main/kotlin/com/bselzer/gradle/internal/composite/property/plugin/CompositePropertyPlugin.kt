package com.bselzer.gradle.internal.composite.property.plugin

import com.bselzer.gradle.function.properties.addOrSkipProperties
import com.bselzer.gradle.function.properties.compositeCompositeProperties
import com.bselzer.gradle.function.properties.compositeLocalPropertiesFileOrNull
import org.gradle.api.Plugin
import org.gradle.api.initialization.Settings
import org.gradle.api.invocation.Gradle
import java.nio.file.Files

class CompositePropertyPlugin : Plugin<Settings> {
    override fun apply(settings: Settings) = with(settings) {
        gradle.projectsLoaded {
            addGradleProperties()
            copyLocalProperties()
        }
    }

    private fun Gradle.addGradleProperties() {
        val properties = rootProject.compositeCompositeProperties

        allprojects {
            // Since these are common properties of the entire composite, do not overwrite if the properties exist already.
            addOrSkipProperties(properties)
        }
    }

    private fun Gradle.copyLocalProperties() {
        val sourceFile = rootProject.compositeLocalPropertiesFileOrNull ?: return
        val content = Files.readAllBytes(sourceFile.toPath())

        includedBuilds.forEach { includedBuild ->
            val target = includedBuild.projectDir.resolve("local.properties").toPath()
            if (Files.isRegularFile(target) && Files.readAllBytes(target).contentEquals(content)) {
                return@forEach
            }
            Files.write(target, content)
        }
    }
}