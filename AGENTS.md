# AGENTS.md

## Overview
- Gradle (Kotlin DSL) composite build for Gradle/Kotlin/Android convention plugins and shared extensions.
- Root `settings.gradle.kts` includes multiple builds: `convention-plugins`, `common`, `internal-common`, `internal-project-plugins`, `internal-publish-plugins`, `internal-settings-plugins`, `internal-version-catalog`.
- Use `gradlew.bat` on Windows (repo uses Gradle wrapper 9.6.0).

## Commands
- List tasks: `.\gradlew.bat tasks`
- Root publish helpers (defined in root `build.gradle.kts`): `.\gradlew.bat publishIncludedBuildsToMavenLocal` / `.\gradlew.bat publishIncludedBuildsToMavenCentral`
- Run a task in a specific included build: `.\gradlew.bat -p <included-build> <task>` (example: `.\gradlew.bat -p common build`)
- Common recursive tasks used by included builds: `publishRecursivelyToMavenLocal`, `publishRecursivelyToMavenCentral` (and composite build/test/clean tasks provided by internal settings plugins where applied).
- There are currently no `src/test`/`*Test` source sets in tracked source; verify changes with the narrowest relevant build task.

## Code & Structure Conventions
- Follow existing package/naming patterns: public/common extensions use `com.bselzer.gradle.*`; convention plugin scripts use `io.github.woody230.gradle.convention`.
- Keep plugin IDs, module names, and docs aligned with `README.md` when adding/changing plugins or extensions.
- Shared versions are centralized in `gradle/libs.versions.toml`; `woody230-gradle` is this project's published version (update deliberately and consistently).
- Convention plugins live in `convention-plugins/src/main/kotlin/io/github/woody230/gradle/convention/` (`*.gradle.kts` script plugins + helper Kotlin files).
- Internal plugin implementations are mostly under `*/src/main/kotlin/com/bselzer/gradle/internal/...` with matching `build.gradle.kts` metadata.

## Repo-Specific Notes
- `local.properties` and `composite.properties` are used for local/CI publishing/signing properties (see convention plugin helpers and `README.md`); do not hardcode secrets.
- Many `build/` directories exist in this workspace; prefer searching source paths (`src/`, `*.gradle.kts`, `*.kt`, `libs.versions.toml`) and avoid editing generated artifacts.
- `convention-plugins/build.gradle.kts` intentionally has no-op publish tasks; publishing is handled by included builds/root composite tasks.
