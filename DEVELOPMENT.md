# Development

Guide for working on this repository. For consumer-facing usage of the published modules, see [README.md](README.md).

## Requirements

- JDK 21 (Gradle toolchains resolve it via the Foojay resolver plugin)
- Gradle wrapper 9.6.0 (`gradlew` / `gradlew.bat`)
- Android SDK for Android-related tests (`ANDROID_HOME` or `ANDROID_SDK_ROOT`, or the standard Windows SDK location)

## Repository layout

This is a Gradle composite build. The root project has no code of its own; the modules live in included builds:

| Included build | Purpose |
|---|---|
| `convention-plugins` | Precompiled Gradle convention plugins (JVM, plugin publishing, Maven publishing) |
| `common` | Public consumer-facing extensions (`android`, `function`, `multiplatform`) |
| `internal-common` | Shared internal modules: `build-configuration`, `composite-task`, `models`, `properties` |
| `internal-project-plugins` | Internal project plugins (Android, KMP, Compose, AboutLibraries, BuildKonfig) |
| `internal-publish-plugins` | Internal publishing plugins (JVM, Maven Central, Gradle Plugin Portal, version catalog) |
| `internal-settings-plugins` | Internal settings plugins (bundled plugin, composite build/property/publish/test, version catalogs) |
| `internal-version-catalog` | Publishes the repository's own `libs.versions.toml` as an internal catalog |

Build logic shared across the root and included builds lives in:

- `gradle/composite-tasks.gradle.kts` — registers the recursive and `*IncludedBuilds` aggregate tasks.
- `gradle/test-tasks.gradle.kts` — configures test JVM arguments, TestKit cache locations, and adds `gradle/test-utils/src` to test source sets.
- `gradle/test-utils/src` — shared Kotlin test helpers (`ConfigurationCache`, `AndroidSdk`, `InternalCatalogArtifact`).

## Common commands

On Windows use `.\gradlew.bat`; on Unix use `./gradlew`.

```sh
# List all tasks
.\gradlew.bat tasks

# Assemble and test every included build (includes tests)
.\gradlew.bat buildIncludedBuilds

# Run only tests across all included builds
.\gradlew.bat testIncludedBuilds

# Aggregate assemble / clean tasks
.\gradlew.bat assembleIncludedBuilds
.\gradlew.bat cleanIncludedBuilds

# Work against a single included build
.\gradlew.bat -p common build
.\gradlew.bat -p internal-settings-plugins test

# Publish locally (for testing consumers against local artifacts)
.\gradlew.bat publishIncludedBuildsToMavenLocal

# Publish to Maven Central (requires signing/Sonatype credentials in local.properties/composite.properties)
.\gradlew.bat publishIncludedBuildsToMavenCentral
```

`buildIncludedBuilds` is the standard verification command locally. Individual modules also have regular Gradle `test`, `build`, and `validatePlugins` tasks.

## Configuration cache

`org.gradle.configuration-cache=true` is enabled in `gradle.properties`.

- Keep build logic configuration-cache safe: prefer lazy `Provider`/`Property` wiring and `tasks.withType(...).configureEach` over eager reads and `afterEvaluate`.
- `afterEvaluate` is still used in the publishing plugins where the third-party Vanniktech/Gradle publishing DSL requires finalized concrete values; keep such usage documented and verify it under configuration cache.
- After a change, run `buildIncludedBuilds` twice and confirm the second run reports `Reusing configuration cache`.
- On a clean checkout the first build may compile plugin jars that are part of the cache key, so the next invocation can legitimately store a refreshed entry before a further invocation reuses it. The Validation workflow accounts for this by allowing up to 3 attempts.

## Tests and TestKit

Most modules have `kotlin.test` / JUnit unit tests, and many use Gradle TestKit (`GradleRunner`) to exercise real builds.

- All test modules, including `internal-version-catalog/libs`, compile Kotlin tests.
- Shared test helpers in `gradle/test-utils/src` are available automatically to modules that have a `src/test` directory.
- TestKit Gradle user homes are kept outside the workspace under `~/.gradle/testkit/gradle-extensions/<module>` to avoid IDE indexing of multi-gigabyte caches. Override the base directory with `-Ptestkit.dir=<path>`.
- Use `ConfigurationCache.assertReuses(...)` for configuration-cache coverage in a TestKit test.
- Android tests locate the SDK via `ANDROID_HOME`, `ANDROID_SDK_ROOT`, or the default Windows location, and write `sdk.dir` into the temporary project's `local.properties`.

## Versioning and releasing

- The project's published version is the `woody230-gradle` entry in `gradle/libs.versions.toml`.
- Internal and public self-references in the catalog use `version.ref = "woody230-gradle"`; publication versions, plugin versions, and the published `libs` catalog are derived from it.
- To bump the project version, update that single catalog entry. Also check entries marked `# NOTE need to manually update settings.gradle.kts` (`toolchain`, `panuszewski-typesafe-conventions`) and update their matching versions in the corresponding `settings.gradle.kts` files.
- Some `BuildConfiguration` constants are generated from the catalog by the `build-configuration` module; keep them derived rather than hardcoding matching values in tests.
- Local secrets for publishing (`local.properties`) and composite publishing overrides (`composite.properties`) are not tracked in git — never commit them.

## Adding or changing modules

- Add new modules to the relevant included build's `settings.gradle.kts`.
- If the module is consumed by other builds, add its catalog entry to `gradle/libs.versions.toml` and its project substitution to the root `settings.gradle.kts`.
- Internal plugin modules publish through `pluginPublishExtension { ... }` (and `mavenPublishing { pom { description } }` where applicable); keep plugin id, name, class name, TOML entry, and (for consumer-facing modules) `README.md` in sync.
- Shared property keys belong in `internal-common/properties`; shared Gradle property/composite helper extensions belong in `common/function`. `convention-plugins` compiles those source files directly to avoid a build cycle.

## Validation workflow

`.github/workflows/validation.yml` runs on pushes to `main`, pull requests, and manual dispatch on Ubuntu and Windows:

1. `buildIncludedBuilds`
2. A configuration-cache reuse check (up to 3 attempts)
3. Uploads test and configuration-cache reports if the job fails
