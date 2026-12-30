package com.bselzer.gradle.internal.android.plugin

import com.android.build.api.dsl.CommonExtension
import com.bselzer.gradle.function.toJavaVersion
import com.bselzer.gradle.function.toNumericString
import io.github.woody230.gradle.internal.build.configuration.BuildConfiguration
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.assign
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

abstract class AndroidPlugin : Plugin<Project> {
    protected abstract val Project.androidExtension: AndroidExtension

    override fun apply(project: Project): Unit = with(project) {
        val extension = androidExtension.apply {
            namespace.group.convention("com.bselzer")
            namespace.module.convention(name)

            compileSdk.convention(BuildConfiguration.versions_android_compile_sdk)
            minSdk.convention(BuildConfiguration.versions_android_min_sdk)

            testInstrumentationRunner.convention("androidx.test.runner.AndroidJUnitRunner")

            sourceCompatibility.convention(BuildConfiguration.versions_java_source_compatibility.toJavaVersion())
            targetCompatibility.convention(BuildConfiguration.versions_java_target_compatibility.toJavaVersion())

            buildConfig.convention(false)
        }

        tasks.withType(KotlinCompile::class.java).configureEach {
            compilerOptions {
                jvmTarget.set(extension.targetCompatibility.map { JvmTarget.fromTarget(it.toNumericString()) })
            }
        }
    }

    protected fun CommonExtension.finalizeConfigureAndroid(extension: AndroidExtension) {
        namespace = "${extension.namespace.group.get()}.${extension.namespace.category.get()}.${extension.namespace.module.get()}".replace("-", ".")
        compileSdk = extension.compileSdk.get()

        with (defaultConfig) {
            minSdk = extension.minSdk.get()
            testInstrumentationRunner = extension.testInstrumentationRunner.get()
        }

        buildFeatures.buildConfig = extension.buildConfig.get()

        with (compileOptions) {
            sourceCompatibility = extension.sourceCompatibility.get()
            targetCompatibility = extension.targetCompatibility.get()
        }

        testOptions.unitTests.isIncludeAndroidResources = true
    }
}
