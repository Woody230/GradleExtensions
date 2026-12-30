package io.github.woody230.gradle.convention

import com.bselzer.gradle.testing.ConfigurationCache
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import org.gradle.testkit.runner.GradleRunner
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class ConventionScriptPluginsTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    /** Verifies that the jvm convention applies Kotlin JVM, Dokka, and publishing with configured properties. */
    @Test
    fun jvmConvention_appliesKotlinJvmDokkaAndPublish_withConfiguredProperties() {
        // Arrange
        val expectedVersion = expectedProjectVersion()
        val verifyScript = """
            import org.gradle.api.publish.PublishingExtension
            import org.gradle.api.publish.maven.MavenPublication
            import org.gradle.api.publish.maven.internal.publication.MavenPomInternal

            tasks.register("verifyJvmConvention") {
                doLast {
                    check(project.findProperty("RELEASE_JAVADOC_ENABLED") == "false") { "RELEASE_JAVADOC_ENABLED=${'$'}{project.findProperty("RELEASE_JAVADOC_ENABLED")}" }
                    check(project.findProperty("RELEASE_SOURCES_ENABLED") == "true") { "RELEASE_SOURCES_ENABLED=${'$'}{project.findProperty("RELEASE_SOURCES_ENABLED")}" }
                    check(project.findProperty("RELEASE_SIGNING_ENABLED") == "false") { "RELEASE_SIGNING_ENABLED=${'$'}{project.findProperty("RELEASE_SIGNING_ENABLED")}" }
                    check(project.plugins.hasPlugin("org.jetbrains.dokka")) { "dokka not applied" }
                    check(project.plugins.hasPlugin("org.jetbrains.kotlin.jvm")) { "kotlin jvm not applied" }

                    val pubs = project.extensions.getByType(PublishingExtension::class.java).publications.withType(MavenPublication::class.java)
                    check(pubs.isNotEmpty()) { "Expected MavenPublication from KotlinJvm platform" }
                    val pub = pubs.first()
                    check(pub.groupId == "io.github.woody230.gradle") { "groupId=${'$'}{pub.groupId}" }
                    check(pub.artifactId == "my-jvm-library") { "artifactId=${'$'}{pub.artifactId}" }
                    check(pub.version == "$expectedVersion") { "version=${'$'}{pub.version}" }

                    val pom = pub.pom as MavenPomInternal
                    check(pom.name.get() == "Gradle My Jvm Library") { "pom.name=${'$'}{pom.name.get()}" }
                    check(pom.url.get() == "https://github.com/Woody230/GradleExtensions") { "pom.url=${'$'}{pom.url.get()}" }
                    check(pom.developers.any { it.id.get() == "Woody230" }) { "Woody230 developer missing" }
                    check(pom.licenses.any { it.name.get().contains("Apache") }) { "Apache license missing" }
                }
            }
        """.trimIndent()
        val dir = createConsumerProject("my-jvm-library", "io.github.woody230.gradle.convention.jvm", extraBuildScript = verifyScript)

        // Act
        val result = GradleRunner.create()
            .withProjectDir(dir)
            .withArguments("verifyJvmConvention", "--stacktrace")
            .build()

        // Assert
        assertTrue(result.output.contains("BUILD SUCCESSFUL"), result.output)
    }

    /** Verifies that a build applying the jvm convention reuses the configuration cache. */
    @Test
    fun jvmConvention_buildReusesConfigurationCache() {
        // Arrange
        val dir = createConsumerProject("cache-lib", "io.github.woody230.gradle.convention.jvm")

        // Act and Assert
        ConfigurationCache.assertReuses(
            { GradleRunner.create().withProjectDir(dir) },
            "help",
            "--stacktrace"
        )
    }

    /** Verifies that the jvm convention configures the Dokka javadoc jar when the javadoc property is true. */
    @Test
    fun jvmConvention_configuresDokkaJavadoc_whenJavadocPropertyTrue() {
        // Arrange
        val verifyScript = """
            import org.gradle.api.publish.PublishingExtension
            import org.gradle.api.publish.maven.MavenPublication

            tasks.register("verifyJavadocJvmConvention") {
                doLast {
                    check(project.findProperty("RELEASE_JAVADOC_ENABLED") == "true")
                    check(project.findProperty("RELEASE_SOURCES_ENABLED") == "false")
                    val pubs = project.extensions.getByType(PublishingExtension::class.java).publications.withType(MavenPublication::class.java)
                    check(pubs.isNotEmpty()) { "Expected MavenPublication from KotlinJvm platform" }
                    val javadocArtifacts = pubs.first().artifacts.filter { it.classifier == "javadoc" }
                    check(javadocArtifacts.isNotEmpty()) { "Expected javadoc jar artifact from Dokka JavadocJar" }
                }
            }
        """.trimIndent()
        val dir = createConsumerProject(
            dirName = "javadoc-lib",
            scriptPluginId = "io.github.woody230.gradle.convention.jvm",
            extraBuildScript = verifyScript,
            localProperties = "signing.enabled=false\npublish.javadoc=true\npublish.sources=false\n"
        )

        // Act
        val result = GradleRunner.create()
            .withProjectDir(dir)
            .withArguments("verifyJavadocJvmConvention", "--stacktrace")
            .build()

        // Assert
        assertTrue(result.output.contains("BUILD SUCCESSFUL"), result.output)
    }

    /** Verifies that the publish convention uses the internal category when the root directory name contains internal. */
    @Test
    fun publishConvention_usesInternalCategory_whenRootDirectoryNameContainsInternal() {
        // Arrange
        val verifyScript = """
            import com.vanniktech.maven.publish.KotlinJvm
            import org.gradle.api.publish.PublishingExtension
            import org.gradle.api.publish.maven.MavenPublication

            mavenPublishing {
                configure(KotlinJvm())
            }

            tasks.register("verifyPublishConvention") {
                doLast {
                    check(project.plugins.hasPlugin("com.vanniktech.maven.publish.base")) { "vanniktech base not applied" }
                    check(project.findProperty("RELEASE_SIGNING_ENABLED") == "false") { "RELEASE_SIGNING_ENABLED not false" }
                    check(project.findProperty("mavenCentralUsername") == null) { "mavenCentralUsername should not be set when absent from local.properties" }

                    val pubs = project.extensions.getByType(PublishingExtension::class.java).publications.withType(MavenPublication::class.java)
                    check(pubs.isNotEmpty()) { "Expected MavenPublication" }
                    check(pubs.first().groupId == "io.github.woody230.gradle.internal") { "groupId=${'$'}{pubs.first().groupId}" }
                    check(pubs.first().artifactId == "sample-internal-module") { "artifactId=${'$'}{pubs.first().artifactId}" }
                    val pomName = pubs.first().pom.name.get()
                    check(pomName == "Gradle Internal Sample Internal Module") { "pom.name=${'$'}pomName" }
                }
            }
        """.trimIndent()
        val dir = createConsumerProject(
            dirName = "sample-internal-module",
            scriptPluginId = "io.github.woody230.gradle.convention.publish",
            extraBuildScript = verifyScript,
            extraPlugins = "id(\"org.jetbrains.kotlin.jvm\") version \"${catalogVersion("kotlin")}\""
        )

        // Act
        val result = GradleRunner.create()
            .withProjectDir(dir)
            .withArguments("verifyPublishConvention", "--stacktrace")
            .build()

        // Assert
        assertTrue(result.output.contains("BUILD SUCCESSFUL"), result.output)
    }

    /** Verifies that the publish convention injects Sonatype credentials and the signing flag from local properties. */
    @Test
    fun publishConvention_injectsSonatypeCredentialsAndSigningFlag_fromLocalProperties() {
        // Arrange
        val localProperties = "signing.enabled=true\nsonatype.username=central-user\nsonatype.password=central-pass\npublish.javadoc=false\npublish.sources=false"
        val verifyScript = """
            tasks.register("verifyProps") {
                doLast {
                    check(project.findProperty("RELEASE_SIGNING_ENABLED") == "true") { "RELEASE_SIGNING_ENABLED=${'$'}{project.findProperty("RELEASE_SIGNING_ENABLED")}" }
                    check(project.findProperty("mavenCentralUsername") == "central-user") { "mavenCentralUsername=${'$'}{project.findProperty("mavenCentralUsername")}" }
                    check(project.findProperty("mavenCentralPassword") == "central-pass") { "mavenCentralPassword missing" }
                    check(project.plugins.hasPlugin("signing")) { "signing plugin should be applied by vanniktech" }
                }
            }
        """.trimIndent()
        val dir = createConsumerProject(
            dirName = "signed-module",
            scriptPluginId = "io.github.woody230.gradle.convention.publish",
            extraBuildScript = verifyScript,
            localProperties = localProperties
        )

        // Act
        val result = GradleRunner.create()
            .withProjectDir(dir)
            .withArguments("verifyProps", "--stacktrace")
            .build()

        // Assert
        assertTrue(result.output.contains("BUILD SUCCESSFUL"), result.output)
    }

    /** Verifies that the plugin convention applies plugin publishing and sets the website and VCS URL. */
    @Test
    fun pluginConvention_appliesPluginPublish_setsWebsiteAndVcsUrl() {
        // Arrange
        val verifyScript = """
            import org.gradle.plugin.devel.GradlePluginDevelopmentExtension

            extensions.getByType(GradlePluginDevelopmentExtension::class.java).plugins.apply {
                create("samplePlugin") {
                    id = "com.example.convention.sample"
                    implementationClass = "com.example.SamplePlugin"
                }
            }

            tasks.register("verifyPluginConvention") {
                doLast {
                    check(project.plugins.hasPlugin("org.gradle.java-gradle-plugin") || project.plugins.hasPlugin("java-gradle-plugin")) { "java-gradle-plugin not applied" }
                    check(project.plugins.hasPlugin("com.gradle.plugin-publish")) { "plugin-publish not applied" }
                    check(project.plugins.hasPlugin("io.github.woody230.gradle.convention.publish")) { "publish convention not applied" }

                    val dev = project.extensions.getByType(GradlePluginDevelopmentExtension::class.java)
                    check(dev.website.orNull == "https://github.com/Woody230/GradleExtensions") { "website=${'$'}{dev.website.orNull}" }
                    check(dev.vcsUrl.orNull == "https://github.com/Woody230/GradleExtensions.git") { "vcsUrl=${'$'}{dev.vcsUrl.orNull}" }
                }
            }
        """.trimIndent()
        val dir = createConsumerProject(
            dirName = "my-convention-plugin",
            scriptPluginId = "io.github.woody230.gradle.convention.plugin",
            extraBuildScript = verifyScript
        )

        // Act
        val result = GradleRunner.create()
            .withProjectDir(dir)
            .withArguments("verifyPluginConvention", "--stacktrace")
            .build()

        // Assert
        assertTrue(result.output.contains("BUILD SUCCESSFUL"), result.output)
    }

    private fun createConsumerProject(
        dirName: String,
        scriptPluginId: String,
        extraBuildScript: String = "",
        extraPlugins: String = "",
        localProperties: String = "signing.enabled=false\npublish.javadoc=false\npublish.sources=true\n"
    ): File {
        val dir = tempFolder.newFolder(dirName)
        File(dir, "gradle").mkdirs()
        repoCatalogFile().copyTo(File(dir, "gradle/libs.versions.toml"), overwrite = true)
        File(dir, "local.properties").writeText(localProperties)
        val conventionPluginsDir = conventionPluginsDir()
        File(dir, "settings.gradle.kts").writeText(
            """
            pluginManagement {
                repositories {
                    google()
                    mavenCentral()
                    gradlePluginPortal()
                }
                includeBuild("$conventionPluginsDir")
            }
            dependencyResolutionManagement {
                repositories {
                    google()
                    mavenCentral()
                    gradlePluginPortal()
                }
            }
            rootProject.name = "$dirName"
            """.trimIndent()
        )
        File(dir, "build.gradle.kts").writeText(
            """
            plugins {
                id("$scriptPluginId")
                $extraPlugins
            }

            $extraBuildScript
            """.trimIndent()
        )
        return dir
    }

    private fun conventionPluginsDir(): String {
        var cursor: File? = File(System.getProperty("user.dir")).canonicalFile
        while (cursor != null) {
            val candidate = File(cursor, "convention-plugins/settings.gradle.kts")
            if (candidate.isFile) {
                return candidate.parentFile.canonicalPath.replace("\\", "/")
            }
            cursor = cursor.parentFile
        }

        error("Could not locate convention-plugins directory")
    }

    private fun repoCatalogFile(): File {
        var cursor: File? = File(System.getProperty("user.dir")).canonicalFile
        while (cursor != null) {
            val candidate = File(cursor, "gradle/libs.versions.toml")
            val settings = File(cursor, "settings.gradle.kts")
            if (candidate.isFile && settings.isFile && settings.readText().contains("includeBuild(\"convention-plugins\")")) {
                return candidate
            }
            cursor = cursor.parentFile
        }

        error("Could not locate repository gradle/libs.versions.toml")
    }

    private fun expectedProjectVersion(): String = catalogVersion("woody230-gradle")

    private fun catalogVersion(key: String): String {
        val catalog = repoCatalogFile()
        return Regex("^\\s*${Regex.escape(key)}\\s*=\\s*\"([^\"]+)\"\\s*(?:#.*)?$", RegexOption.MULTILINE)
            .find(catalog.readText())
            ?.groupValues
            ?.get(1)
            ?: error("Could not find $key version in $catalog")
    }
}
