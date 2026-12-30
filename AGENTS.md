# AGENTS.md

## Overview
- Gradle (Kotlin DSL) composite build for Gradle/Kotlin/Android convention plugins and shared extensions.
- Root `settings.gradle.kts` includes multiple builds: `convention-plugins`, `common`, `internal-common`, `internal-project-plugins`, `internal-publish-plugins`, `internal-settings-plugins`, `internal-version-catalog`.
- Each included build is itself a composite containing one subproject per module/plugin (e.g. `common/{android,function,multiplatform}`, `internal-*/<name>-plugin`, `internal-common/{build-configuration,composite-task,models}`, `internal-version-catalog/libs`).
- Use `gradlew.bat` on Windows (repo uses Gradle wrapper 9.6.0; modules target a JDK 21 toolchain).

## Commands
- List tasks: `.\gradlew.bat tasks`
- Root publish helpers (defined in root `build.gradle.kts`): `.\gradlew.bat publishIncludedBuildsToMavenLocal` / `.\gradlew.bat publishIncludedBuildsToMavenCentral`
- Run a task in a specific included build: `.\gradlew.bat -p <included-build> <task>` (example: `.\gradlew.bat -p common build`)
- Common recursive tasks used by included builds: `publishRecursivelyToMavenLocal`, `publishRecursivelyToMavenCentral` (the internal settings plugins can add `assembleIncludedBuilds`/`assembleRecursively`, `buildIncludedBuilds`/`buildRecursively`, `cleanIncludedBuilds`/`cleanRecursively`, `testIncludedBuilds`/`testRecursively` to consumer projects that apply `io.github.woody230.gradle.internal.bundled` or individual composite-* plugins; this repo's own builds don't apply them at the root; instead, root and included build scripts share `gradle/composite-tasks.gradle.kts`). Test tasks are shared via `gradle/test-tasks.gradle.kts`, which points TestKit at per-module Gradle user homes under `~/.gradle/testkit/gradle-extensions` rather than `build/tmp/test/work/.gradle-test-kit` caches inside the workspace.
- Most modules have `src/test` unit/TestKit tests; verify changes with the narrowest relevant build task (e.g. `.\gradlew.bat -p <included-build> test`).
- `org.gradle.configuration-cache=true` is enabled in `gradle.properties`; keep build logic and plugin configuration cache-safe. Validation runs `buildIncludedBuilds` twice and fails if the second run does not report `Reusing configuration cache`.
- Shared Kotlin TestKit helpers/utilities live in `gradle/test-utils/src` (added to Kotlin test source sets by `gradle/test-tasks.gradle.kts` for modules that have `src/test`): `ConfigurationCache.assertReuses`, `AndroidSdk.escapedPath`, and `InternalCatalogArtifact.publish`. All test modules, including `internal-version-catalog/libs`, compile Kotlin tests.

## Code & Structure Conventions
- Follow existing package/naming patterns: public/common extensions use `com.bselzer.gradle.*`; convention plugin scripts use `io.github.woody230.gradle.convention`.
- Keep plugin IDs, module names, and docs aligned with `README.md` when adding/changing plugins or extensions.
- Shared versions are centralized in `gradle/libs.versions.toml`; `woody230-gradle` is this project's published version (update deliberately and consistently).
- Convention plugins live in `convention-plugins/src/main/kotlin/io/github/woody230/gradle/convention/` (`*.gradle.kts` script plugins + helper Kotlin files).
- Internal plugin implementations are mostly under `*/src/main/kotlin/com/bselzer/gradle/internal/...` with matching `build.gradle.kts` metadata.
- Module build scripts apply the convention plugins via the TOML plugin-id accessors, e.g. `id(libs.plugins.woody230.gradle.convention.jvm.get().pluginId)` / `...plugin...`.
- Internal plugin modules publish through `pluginPublishExtension { description ...; plugin { ... } }` (and `mavenPublishing { pom { description } }`) in their `build.gradle.kts` rather than raw `gradlePlugin`; `convention-plugins/` uses `gradlePlugin`/`mavenPublishing` directly. Keep the plugin name/class/id in sync with `gradle/libs.versions.toml` and `README.md`.
- Included builds do not get the bundled settings plugin by default; each has boilerplate `pluginManagement`/`dependencyResolutionManagement` wiring the root `gradle/libs.versions.toml` into `libs` and `ioGithubWoody230GradleInternalLibs`. `convention-plugins` additionally uses `dev.panuszewski.typesafe-conventions` (`convention-plugins/settings.gradle.kts`) for type-safe `libs` accessors in `*.gradle.kts` script plugins.
- TOML entries annotated `# NOTE need to manually update settings.gradle.kts` (`panuszewski-typesafe-conventions`, `toolchain`) must be bumped in the corresponding `settings.gradle.kts` files too.
- Adding a module requires: `include(...)` in that included build's `settings.gradle.kts`; a `substituteModulesUsingProjects(...)` entry in root `settings.gradle.kts` for builds that map modules (`common`, `internal-common`, `internal-publish-plugins`, `internal-version-catalog`); and `gradle/libs.versions.toml` entries if referenced as a dependency/plugin id.
- Helper extensions in `convention-plugins/src/main/kotlin/io/github/woody230/gradle/convention/` (property/local/composite property/composite build helpers) mirror equivalents in `common/function` (`com.bselzer.gradle.function.*`) under a different package; when changing one, check whether the other needs the same change.
- `internal-version-catalog/libs` publishes the root `gradle/libs.versions.toml` itself as `io.github.woody230.gradle.internal:libs`; edits to that TOML affect the published catalog version too.

## Repo-Specific Notes
- `local.properties` and `composite.properties` are used for local/CI publishing/signing properties (see convention plugin helpers and `README.md`); do not hardcode secrets.
- Many `build/` directories exist in this workspace; prefer searching source paths (`src/`, `*.gradle.kts`, `*.kt`, `libs.versions.toml`) and avoid editing generated artifacts.
- `convention-plugins/build.gradle.kts` intentionally has no-op publish tasks; publishing is handled by included builds/root composite tasks.
