package com.bselzer.gradle.internal.multiplatform.publish.plugin

import com.bselzer.gradle.function.properties.getBooleanPropertyOrFalse
import com.bselzer.gradle.function.properties.injectLocalProperty
import com.bselzer.gradle.internal.maven.publish.plugin.MavenPublishPlugin
import com.bselzer.gradle.internal.properties.GradleProperty
import com.bselzer.gradle.internal.properties.LocalProperty
import io.github.woody230.gradle.internal.build.configuration.BuildConfiguration
import com.vanniktech.maven.publish.JavadocJar
import com.vanniktech.maven.publish.KotlinMultiplatform
import com.vanniktech.maven.publish.Platform
import com.vanniktech.maven.publish.SourcesJar
import org.gradle.api.Project

class MultiplatformPublishPlugin : MavenPublishPlugin() {
    override val Project.mavenPublishExtension: MultiplatformPublishExtension
        get() = multiplatformPublishExtension

    override val Project.mavenPublishPlatform: Platform
        get() {
            val jar: JavadocJar
            if (getBooleanPropertyOrFalse(GradleProperty.JAVADOC_ENABLED)) {
                logger.lifecycle("Publishing with javadoc using dokka.")
                jar = JavadocJar.Dokka("dokkaGenerateHtml")
            }
            else {
                logger.lifecycle("Publishing without javadoc.")
                jar = JavadocJar.None()
            }

            val sourcesEnabled = getBooleanPropertyOrFalse(GradleProperty.SOURCES_ENABLED)
            logger.lifecycle("Publishing with sources ${if (sourcesEnabled) "enabled" else "disabled"}.")

            return KotlinMultiplatform(
                javadocJar = jar,
                sourcesJar = if (sourcesEnabled) SourcesJar.Sources() else SourcesJar.Empty()
            )
        }

    override fun apply(project: Project) = with(project) {
        setupGradleProperties()

        pluginManager.apply(BuildConfiguration.plugins_dokka)

        super.apply(project)
    }

    private fun Project.setupGradleProperties() {
        injectLocalProperty(LocalProperty.JAVADOC_ENABLED, GradleProperty.JAVADOC_ENABLED)
        injectLocalProperty(LocalProperty.SOURCES_ENABLED, GradleProperty.SOURCES_ENABLED)
    }
}
