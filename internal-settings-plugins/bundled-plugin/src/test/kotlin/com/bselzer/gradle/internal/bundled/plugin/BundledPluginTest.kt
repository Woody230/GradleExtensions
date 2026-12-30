package com.bselzer.gradle.internal.bundled.plugin

import io.github.woody230.gradle.internal.build.configuration.BuildConfiguration
import java.io.File
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertTrue
import org.gradle.testkit.runner.GradleRunner
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class BundledPluginTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    /** Verifies that the bundled plugin configures repositories, root name, toolchain plugin, and all internal plugins. */
    @Test
    fun bundledPlugin_configuresRepositoriesRootNameToolchainPlugin_andAllInternalPlugins() {
        // Arrange
        val localRepository = tempFolder.newFolder("m2")
        publishInternalCatalogArtifact(localRepository)
        val parent = tempFolder.newFolder("parent")
        File(parent, "gradle").mkdirs()
        File(parent, "gradle/libs.versions.toml").writeText("[versions]\nsample = \"3.2.1\"")
        val rootDir = File(parent, "my-bundled-root").apply { mkdirs() }
        File(rootDir, "settings.gradle").writeText(
            """
            plugins {
                id 'io.github.woody230.gradle.internal.bundled'
            }
            println 'FOOJAY_APPLIED=' + (plugins.findPlugin('org.gradle.toolchains.foojay-resolver-convention') != null)
            println 'PLUGIN_MGMT_REPOS_COUNT=' + pluginManagement.repositories.size()
            println 'SETTINGS_BUILDSORIPT_REPOS=' + buildscript.repositories.collect { it.name }.sort().join(',')
            """.trimIndent()
        )
        File(rootDir, "build.gradle").writeText(
            """
            tasks.register('inspectBundle') {
                doLast {
                    println 'ROOT_NAME=' + rootProject.name
                    println 'PROJECT_REPOS=' + repositories.collect { it.name }.sort().join(',')
                    println 'BUILDSCRIPT_REPOS_COUNT=' + buildscript.repositories.size()
                    def expectedTasks = [
                        'assembleIncludedBuilds', 'buildIncludedBuilds', 'cleanIncludedBuilds',
                        'testIncludedBuilds',
                        'publishIncludedBuildsToMavenLocal', 'publishIncludedBuildsToMavenCentral'
                    ]
                    expectedTasks.each { name ->
                        def t = tasks.findByName(name)
                        println 'BUNDLED_TASK=' + name + ':' + (t != null && t.group == 'composite')
                    }
                    def catalogs = project.extensions.getByType(org.gradle.api.artifacts.VersionCatalogsExtension)
                    println 'LIBS_SAMPLE_VERSION=' + catalogs.named('libs').findVersion('sample').orElse(null)?.requiredVersion
                }
            }
            """.trimIndent()
        )

        // Act
        val result = GradleRunner.create()
            .withProjectDir(rootDir)
            .withPluginClasspath()
            .withArguments("-Dmaven.repo.local=${localRepository.absolutePath}", "inspectBundle", "--stacktrace")
            .build()

        // Assert
        assertTrue(result.output.contains("ROOT_NAME=my-bundled-root"), result.output)
        assertTrue(result.output.contains("BUILDSCRIPT_REPOS_COUNT=4"), result.output)
        assertTrue(
            result.output.contains("MavenRepo") || result.output.contains("Maven Central"),
            result.output
        )
        assertTrue(result.output.contains("Google"), result.output)
        assertTrue(result.output.contains("MavenLocal"), result.output)
        for (task in listOf(
            "assembleIncludedBuilds",
            "buildIncludedBuilds",
            "cleanIncludedBuilds",
            "testIncludedBuilds",
            "publishIncludedBuildsToMavenLocal",
            "publishIncludedBuildsToMavenCentral"
        )) {
            assertTrue(result.output.contains("BUNDLED_TASK=$task:true"), result.output)
        }
        assertTrue(result.output.contains("LIBS_SAMPLE_VERSION=3.2.1"), result.output)
        assertTrue(result.output.contains("FOOJAY_APPLIED=true"), result.output)
        assertTrue(result.output.contains("PLUGIN_MGMT_REPOS_COUNT=4"), result.output)
        val settingsRepositories = result.output.lineSequence()
            .firstOrNull { line -> line.startsWith("SETTINGS_BUILDSORIPT_REPOS=") }
            ?.removePrefix("SETTINGS_BUILDSORIPT_REPOS=")
            ?.split(",")
            .orEmpty()
        assertTrue(settingsRepositories.contains("Google"), settingsRepositories.toString())
        assertTrue(settingsRepositories.contains("Gradle Central Plugin Repository"), settingsRepositories.toString())
        assertTrue(settingsRepositories.contains("MavenLocal"), settingsRepositories.toString())
        assertTrue(settingsRepositories.any { name -> name == "MavenRepo" || name == "Maven Central" }, settingsRepositories.toString())
    }

    /** Verifies that a root project name configured before the plugin is applied is preserved. */
    @Test
    fun bundledPlugin_preservesRootProjectNameConfiguredBeforePluginApplication() {
        // Arrange
        val localRepository = tempFolder.newFolder("m2")
        publishInternalCatalogArtifact(localRepository)
        val parent = tempFolder.newFolder("parent")
        File(parent, "gradle").mkdirs()
        File(parent, "gradle/libs.versions.toml").writeText("[versions]\nsample = \"3.2.1\"")
        val initScript = File(parent, "init.gradle").apply {
            writeText(
                """
                gradle.beforeSettings { settings ->
                    settings.rootProject.name = 'custom-root-name'
                }
                """.trimIndent()
            )
        }
        val rootDir = File(parent, "my-bundled-root").apply { mkdirs() }
        File(rootDir, "settings.gradle").writeText(
            """
            plugins {
                id 'io.github.woody230.gradle.internal.bundled'
            }
            """.trimIndent()
        )
        File(rootDir, "build.gradle").writeText(
            """
            tasks.register('printRootName') {
                doLast {
                    println 'ROOT_NAME=' + rootProject.name
                }
            }
            """.trimIndent()
        )

        // Act
        val result = GradleRunner.create()
            .withProjectDir(rootDir)
            .withPluginClasspath()
            .withArguments(
                "-Dmaven.repo.local=${localRepository.absolutePath}",
                "-I",
                initScript.absolutePath,
                "printRootName",
                "--stacktrace"
            )
            .build()

        // Assert
        assertTrue(result.output.contains("ROOT_NAME=custom-root-name"), result.output)
    }

    /** Verifies that a build using the bundled plugin stores and reuses the configuration cache. */
    @Test
    fun bundledPlugin_buildReusesConfigurationCache() {
        // Arrange
        val localRepository = tempFolder.newFolder("m2")
        publishInternalCatalogArtifact(localRepository)
        val parent = tempFolder.newFolder("parent")
        File(parent, "gradle").mkdirs()
        File(parent, "gradle/libs.versions.toml").writeText("[versions]\nsample = \"3.2.1\"")
        val rootDir = File(parent, "my-bundled-root").apply { mkdirs() }
        File(rootDir, "settings.gradle").writeText(
            """
            plugins {
                id 'io.github.woody230.gradle.internal.bundled'
            }
            """.trimIndent()
        )
        File(rootDir, "build.gradle").writeText(
            """
            def rootName = rootProject.name
            tasks.register('printRootName') {
                doLast {
                    println 'ROOT_NAME=' + rootName
                }
            }
            """.trimIndent()
        )
        val arguments = arrayOf(
            "-Dmaven.repo.local=${localRepository.absolutePath}",
            "printRootName",
            "--configuration-cache",
            "--stacktrace"
        )

        // Act
        val first = GradleRunner.create()
            .withProjectDir(rootDir)
            .withPluginClasspath()
            .withArguments(*arguments)
            .build()
        val second = GradleRunner.create()
            .withProjectDir(rootDir)
            .withPluginClasspath()
            .withArguments(*arguments)
            .build()

        // Assert
        assertTrue(first.output.contains("Configuration cache entry stored."), first.output)
        assertTrue(second.output.contains("Reusing configuration cache."), second.output)
        assertTrue(second.output.contains("ROOT_NAME=my-bundled-root"), second.output)
    }

    /**
     * Publishes a minimal version catalog artifact at the coordinates the internal version catalog plugin resolves,
     * so the test does not depend on the catalog being published to a real repository.
     */
    private fun publishInternalCatalogArtifact(repositoryDir: File) {
        val (group, artifact, version) = BuildConfiguration.libs_woody230_gradle_internal_libs.split(":")
        val artifactDir = File(repositoryDir, "${group.replace('.', '/')}/$artifact/$version")
        artifactDir.mkdirs()

        File(artifactDir, "$artifact-$version.pom").writeText(
            """
            <project xmlns="http://maven.apache.org/POM/4.0.0">
                <!-- This module was also published with a richer model, Gradle metadata,  -->
                <!-- which should be used instead. Do not delete the following line which  -->
                <!-- is to indicate to Gradle or any Gradle module metadata file consumer  -->
                <!-- that they should prefer consuming it instead. -->
                <!-- do_not_remove: published-with-gradle-metadata -->
                <modelVersion>4.0.0</modelVersion>
                <groupId>$group</groupId>
                <artifactId>$artifact</artifactId>
                <version>$version</version>
                <packaging>toml</packaging>
            </project>
            """.trimIndent()
        )

        val tomlContent = "[versions]\ninternal = \"1.0.0\"\n"
        File(artifactDir, "$artifact-$version.toml").writeText(tomlContent)

        val tomlBytes = tomlContent.toByteArray()
        fun checksum(algorithm: String) = MessageDigest.getInstance(algorithm).digest(tomlBytes).joinToString("") { "%02x".format(it) }

        File(artifactDir, "$artifact-$version.module").writeText(
            """
            {
                "formatVersion": "1.1",
                "component": {
                    "group": "$group",
                    "module": "$artifact",
                    "version": "$version",
                    "attributes": {
                        "org.gradle.status": "release"
                    }
                },
                "variants": [
                    {
                        "name": "versionCatalogElements",
                        "attributes": {
                            "org.gradle.category": "platform",
                            "org.gradle.usage": "version-catalog"
                        },
                        "files": [
                            {
                                "name": "$artifact-$version.toml",
                                "url": "$artifact-$version.toml",
                                "size": ${tomlBytes.size},
                                "sha512": "${checksum("SHA-512")}",
                                "sha256": "${checksum("SHA-256")}",
                                "sha1": "${checksum("SHA-1")}",
                                "md5": "${checksum("MD5")}"
                            }
                        ]
                    }
                ]
            }
            """.trimIndent()
        )
    }
}
