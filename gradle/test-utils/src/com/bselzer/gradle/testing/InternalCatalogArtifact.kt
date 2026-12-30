package com.bselzer.gradle.testing

import java.io.File
import java.nio.file.Files
import java.security.MessageDigest

object InternalCatalogArtifact {
    private const val TOML_CONTENT =
        "[versions]\n" +
            "internal = \"1.0.0\"\n" +
            "[libraries]\n" +
            "sample = { module = \"com.example:sample\", version.ref = \"internal\" }\n"

    /**
     * Publishes a minimal version catalog artifact at the given group:artifact:version coordinates
     * into a local Maven repository directory so TestKit builds do not depend on a published catalog.
     */
    fun publish(repositoryDir: File, coordinates: String) {
        val (group, artifact, version) = coordinates.split(":").also {
            require(it.size == 3) { "Expected group:artifact:version coordinates: $coordinates" }
        }

        val artifactDir = File(repositoryDir, "${group.replace('.', '/')}/$artifact/$version")
        Files.createDirectories(artifactDir.toPath())

        val pom = """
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
        File(artifactDir, "$artifact-$version.pom").writeText(pom)

        val tomlBytes = TOML_CONTENT.toByteArray()
        File(artifactDir, "$artifact-$version.toml").writeBytes(tomlBytes)

        val module = """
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
                                "sha512": "${checksum("SHA-512", tomlBytes)}",
                                "sha256": "${checksum("SHA-256", tomlBytes)}",
                                "sha1": "${checksum("SHA-1", tomlBytes)}",
                                "md5": "${checksum("MD5", tomlBytes)}"
                            }
                        ]
                    }
                ]
            }
        """.trimIndent()
        File(artifactDir, "$artifact-$version.module").writeText(module)
    }

    private fun checksum(algorithm: String, bytes: ByteArray): String =
        MessageDigest.getInstance(algorithm).digest(bytes).joinToString("") { "%02x".format(it) }
}
