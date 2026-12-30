package com.bselzer.gradle.internal.version.catalog.libs;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.GradleRunner;
import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class LibsVersionCatalogTest {
    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void repositoryVersionCatalogTomlResolvesAsGradleVersionCatalog() throws IOException {
        File catalogFile = null;
        for (File cursor = new File(System.getProperty("user.dir")).getCanonicalFile(); cursor != null; cursor = cursor.getParentFile()) {
            File candidate = new File(cursor, "gradle/libs.versions.toml");
            if (candidate.isFile()) {
                catalogFile = candidate;
                break;
            }
        }
        File canonicalCatalog = catalogFile != null ? catalogFile.getCanonicalFile() : new File("missing/libs.versions.toml");
        Assert.assertTrue("Expected repository libs.versions.toml at " + canonicalCatalog, canonicalCatalog.isFile());

        String expectedProjectVersion = null;
        for (String line : Files.readAllLines(canonicalCatalog.toPath(), StandardCharsets.UTF_8)) {
            java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("^\\s*woody230-gradle\\s*=\\s*\"([^\"]+)\"\\s*(?:#.*)?$")
                .matcher(line);
            if (matcher.find()) {
                expectedProjectVersion = matcher.group(1);
                break;
            }
        }
        Assert.assertNotNull("Expected woody230-gradle version in " + canonicalCatalog, expectedProjectVersion);

        File dir = tempFolder.newFolder("catalog-consumer");
        String escapedPath = canonicalCatalog.getAbsolutePath().replace("\\", "\\\\");
        String settings = """
            dependencyResolutionManagement {
                versionCatalogs {
                    create("repoLibs") {
                        from(files("%s"))
                    }
                }
                repositories { mavenCentral() }
            }
            rootProject.name = "catalog-consumer"
            """.formatted(escapedPath);
        Files.write(new File(dir, "settings.gradle.kts").toPath(), settings.getBytes(StandardCharsets.UTF_8));

        String build = """
            plugins { java }
            tasks.register("verifyCatalog") {
                doLast {
                    val libs = project.extensions.getByType(org.gradle.api.artifacts.VersionCatalogsExtension::class.java).named("repoLibs")
                    val woodyVer = libs.findVersion("woody230-gradle").orElse(null)
                    check(woodyVer != null && woodyVer.requiredVersion == "%s") { "Unexpected woody230-gradle version: $woodyVer" }
                    check(libs.findLibrary("kotlin-plugin").isPresent) { "kotlin-plugin alias missing" }
                    check(libs.findLibrary("kotlin-test-junit").isPresent) { "kotlin-test-junit alias missing" }
                    check(libs.findLibrary("android-plugin").isPresent) { "android-plugin alias missing" }
                    check(libs.findPlugin("multiplatform").orElse(null)?.get()?.pluginId == "org.jetbrains.kotlin.multiplatform") { "multiplatform plugin alias mismatch" }
                    check(libs.findPlugin("woody230-gradle-convention-jvm").isPresent) { "convention jvm plugin alias missing" }
                    val allLibs = libs.libraryAliases.size
                    check(allLibs >= 20) { "Expected many libraries in repo catalog, found $allLibs" }
                    println("CATALOG_VERIFIED=true")
                }
            }
            """.formatted(expectedProjectVersion);
        Files.write(new File(dir, "build.gradle.kts").toPath(), build.getBytes(StandardCharsets.UTF_8));

        BuildResult result = GradleRunner.create()
            .withProjectDir(dir)
            .withArguments("verifyCatalog", "--stacktrace")
            .build();
        Assert.assertTrue(result.getOutput(), result.getOutput().contains("CATALOG_VERIFIED=true"));
        Assert.assertTrue(result.getOutput(), result.getOutput().contains("BUILD SUCCESSFUL"));
    }
}
