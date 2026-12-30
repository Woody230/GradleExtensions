package com.bselzer.gradle.internal.multiplatform.plugin

import com.bselzer.gradle.function.toJavaVersion
import com.bselzer.gradle.function.toNumericString
import com.bselzer.gradle.multiplatform.kotlinMultiplatformExtension
import io.github.woody230.gradle.internal.build.configuration.BuildConfiguration
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

class MultiplatformPlugin : Plugin<Project> {
    override fun apply(project: Project): Unit = with(project) {
        val extension = multiplatformExtension {
            jdkVersion.convention(BuildConfiguration.versions_java_jdk.toJavaVersion())
        }

        pluginManager.apply(BuildConfiguration.plugins_multiplatform)

        kotlinMultiplatformExtension {
            jvmToolchain {
                languageVersion.set(extension.jdkVersion.map { JavaLanguageVersion.of(it.majorVersion) })
            }
        }

        tasks.withType(KotlinCompile::class.java).configureEach {
            compilerOptions {
                jvmTarget.set(extension.jdkVersion.map { JvmTarget.fromTarget(it.toNumericString()) })
            }
        }
    }
}
