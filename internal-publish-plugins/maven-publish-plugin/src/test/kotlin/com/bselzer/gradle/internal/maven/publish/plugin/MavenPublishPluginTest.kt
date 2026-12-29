package com.bselzer.gradle.internal.maven.publish.plugin

import com.vanniktech.maven.publish.MavenPublishBaseExtension
import com.vanniktech.maven.publish.Platform
import com.vanniktech.maven.publish.VersionCatalog
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import org.gradle.api.Project
import org.gradle.api.internal.project.ProjectInternal
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.api.publish.maven.internal.publication.MavenPomInternal
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class MavenPublishPluginTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    /** Verifies that conventions and local property injection apply on apply and evaluation. */
    @Test
    fun conventionsAndLocalPropertyInjection_applyOnApplyAndEvaluate() {
        // Arrange
        val keyFile = tempFolder.newFile("signing-key.asc")
        keyFile.writeText("-----BEGIN PGP PRIVATE KEY-----\nfake\n")
        val projectDir = tempFolder.newFolder("withKey")
        val project = ProjectBuilder.builder().withProjectDir(projectDir).build()
        val escapedKeyPath = keyFile.absolutePath.replace("\\", "\\\\")
        File(projectDir, "local.properties").writeText(
            """
            signing.enabled=false
            sonatype.username=central-user
            sonatype.password=central-pass
            signing.keyId=key-id
            signing.password=key-pass
            signing.key=$escapedKeyPath
            """.trimIndent()
        )

        // Act
        project.pluginManager.apply(TestMavenPublishPlugin::class.java)

        // Assert
        val extension = project.extensions.getByName("testMavenPublishExtension") as MavenPublishExtension
        assertEquals("io.github.woody230", extension.coordinates.group.get())
        assertEquals(project.name, extension.coordinates.module.get())
        assertEquals(Licensing.NONE, extension.licensing.get())
        assertEquals("central-user", project.findProperty("mavenCentralUsername"))
        assertEquals("central-pass", project.findProperty("mavenCentralPassword"))
        assertEquals("key-id", project.findProperty("signingInMemoryKeyId"))
        assertEquals("key-pass", project.findProperty("signingInMemoryKeyPassword"))
        assertEquals(keyFile.readText(), project.findProperty("signingInMemoryKey"))
        assertEquals("false", project.findProperty("RELEASE_SIGNING_ENABLED"))

        // Act
        project.extensions.extraProperties.set("mavenCentralUsername", "preexisting")
        extension.coordinates.category.set("gradle")
        extension.version.set("1.0.0")
        extension.description.set("Description")
        extension.repository.set("https://repo.example.com")
        project.evaluate()

        // Assert
        val publications = mavenPublications(project)
        assertTrue(publications.isNotEmpty(), "Expected at least one MavenPublication")
        val pom = publications.first().pom as MavenPomInternal
        val components = "gradle".split(".") + project.name.split("-")
        val expectedName = components.joinToString(" ") { component -> component.replaceFirstChar { it.uppercase() } }
        assertEquals(expectedName, pom.name.get())
        assertEquals("Description", pom.description.get())
        assertTrue(pom.licenses.isEmpty())
        assertEquals(1, pom.developers.size)
        val developer = pom.developers.single()
        assertEquals("Woody230", developer.id.get())
        assertEquals("Brandon Selzer", developer.name.get())
        assertEquals("bselzer1@outlook.com", developer.email.get())
        assertEquals("https://repo.example.com", pom.url.get())
        assertEquals("https://repo.example.com", pom.scm?.url?.get())
    }

    /** Verifies that custom coordinates, licensing, and developers are applied to the POM. */
    @Test
    fun customCoordinatesLicensingAndDevelopers_areAppliedToPom() {
        // Arrange
        val (project, extension) = newProject()
        extension.coordinates.group.set("com.custom")
        extension.coordinates.category.set("dev.tools")
        extension.coordinates.module.set("super-kit")
        extension.version.set("9.8.7")
        extension.description.set("Super kit library")
        extension.repository.set("https://example.org/super-kit")
        extension.licensing.set(Licensing.APACHE_2_0)
        extension.developer {
            id.set("first-dev")
            name.set("First Dev")
            email.set("first@example.org")
        }
        extension.developer {
            id.set("second-dev")
        }

        // Act
        project.evaluate()

        // Assert
        val publication = mavenPublications(project).first()
        val pom = publication.pom as MavenPomInternal
        assertEquals("Dev Tools Super Kit", pom.name.get())
        assertEquals("Super kit library", pom.description.get())
        assertEquals("https://example.org/super-kit", pom.url.get())
        assertEquals("https://example.org/super-kit", pom.scm?.url?.get())
        assertEquals(1, pom.licenses.size)
        val license = pom.licenses.single()
        assertEquals("The Apache Software License, Version 2.0", license.name.get())
        assertEquals("http://www.apache.org/licenses/LICENSE-2.0.txt", license.url.get())
        assertEquals("repo", license.distribution.get())
        assertEquals(3, pom.developers.size)
        assertEquals(
            listOf("first-dev", "second-dev", "Woody230"),
            pom.developers.map { developer -> developer.id.get() }
        )
        assertEquals("com.custom.dev.tools", publication.groupId)
        assertEquals("super-kit", publication.artifactId)
        assertEquals("9.8.7", publication.version)
    }

    /** Verifies that evaluation fails when required extension values are missing. */
    @Test
    fun missingRequiredExtensionValues_failOnEvaluation() {
        // Arrange
        val dir = tempFolder.newFolder("missingCategory")
        File(dir, "local.properties").writeText("signing.enabled=false\n")
        val project = ProjectBuilder.builder().withProjectDir(dir).build()
        project.pluginManager.apply(TestMavenPublishPlugin::class.java)

        // Act and Assert
        assertFailsWith<Exception> { project.evaluate() }
    }

    /** Verifies that local properties overwrite pre-existing project extra properties when applied. */
    @Test
    fun localProperties_overwritePreExistingProjectExtraProperties_whenApplied() {
        // Arrange
        val dir = tempFolder.newFolder("overrideExtra")
        File(dir, "local.properties").writeText("signing.enabled=true\nsonatype.username=fromLocal\n")
        val project = ProjectBuilder.builder().withProjectDir(dir).build()
        project.extensions.extraProperties.set("mavenCentralUsername", "fromExtra")

        // Act
        project.pluginManager.apply(TestMavenPublishPlugin::class.java)

        // Assert
        assertEquals("true", project.findProperty("RELEASE_SIGNING_ENABLED"))
        assertEquals("fromLocal", project.findProperty("mavenCentralUsername"))
    }

    /** Verifies that the Maven publish base extension is configured and the vanniktech plugin is applied. */
    @Test
    fun mavenPublishBaseExtension_isConfigured_andVanniktechPluginApplied() {
        // Arrange
        val (project, _) = newProject()

        // Act
        val mavenPublishing = project.extensions.findByName("mavenPublishing")

        // Assert
        assertNotNull(mavenPublishing)
        assertTrue(project.pluginManager.hasPlugin("com.vanniktech.maven.publish.base"))
        assertNotNull(project.extensions.getByType(MavenPublishBaseExtension::class.java))
    }

    /** Verifies that the Maven publish extension instance is reused across lookups. */
    @Test
    fun mavenPublishExtensionInstance_isReusedAcrossLookups() {
        // Arrange
        val dir = tempFolder.newFolder("extensionReuse")
        val project = ProjectBuilder.builder().withProjectDir(dir).build()
        val plugin = TestMavenPublishPlugin()

        // Act
        plugin.apply(project)
        val first = project.extensions.getByName("testMavenPublishExtension")
        val second = project.extensions.getByName("testMavenPublishExtension")

        // Assert
        assertSame(first, second)
    }

    private fun newProject(localProperties: String? = "signing.enabled=false\n"): Pair<Project, MavenPublishExtension> {
        val dir = tempFolder.newFolder()
        if (localProperties != null) {
            File(dir, "local.properties").writeText(localProperties)
        }
        val project = ProjectBuilder.builder().withProjectDir(dir).build()
        project.pluginManager.apply(TestMavenPublishPlugin::class.java)
        val extension = project.extensions.getByName("testMavenPublishExtension") as MavenPublishExtension
        extension.coordinates.category.set("gradle")
        extension.version.set("1.2.3")
        extension.description.set("A test artifact")
        extension.repository.set("https://github.com/Example/repo")
        return project to extension
    }

    private fun mavenPublications(project: Project): List<MavenPublication> = project.extensions
        .getByType(PublishingExtension::class.java)
        .publications
        .withType(MavenPublication::class.java)
        .toList()

    private fun Project.evaluate() {
        (this as ProjectInternal).evaluate()
    }

    private class TestMavenPublishPlugin : MavenPublishPlugin() {
        override val Project.mavenPublishExtension: MavenPublishExtension
            get() = extensions.findByName("testMavenPublishExtension") as? MavenPublishExtension
                ?: extensions.create("testMavenPublishExtension", MavenPublishExtension::class.java)

        override val Project.mavenPublishPlatform: Platform
            get() = VersionCatalog()

        override fun apply(project: Project) {
            project.pluginManager.apply("version-catalog")
            super.apply(project)
        }
    }
}
