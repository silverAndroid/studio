---
name: component-module-generation
description: Standardizes shared module generation with the Gradle generateModule task across apps, core, and icons. Use when scaffolding new modules or submodules in this monorepo.
version: 1.1.0
projectTypes: [android, kotlin]
autoTrigger: true
---

# Monorepo Module Generation

## Purpose

Use this workflow to generate modules via the repository generator instead of manual scaffolding. It supports app modules, `core`, and `icons`.

## Required command pattern

Run from repository root:

`./gradlew generateModule -PmoduleType=<module_type> -PmoduleName=<module_path> -Psubmodules=<submodule_csv> [-PappName=<app_name>]`

## Parameters

- `moduleType`: Use the module type expected by the generator (for example `common` for shared KMP modules).
- `moduleName`: Path fragment under the selected scope (for example `components/selectable`, `data/store`, `icons/weather`).
- `submodules`: Comma-separated submodules (for example `ui`, `api,impl,ui`).
- `appName`: Required for app-scoped generation under `apps/<appName>/...`; omit for non-app scopes when not required by the generator.

## Examples

- App-specific shared component module (Cops):
  `./gradlew generateModule -PmoduleType=common -PappName=cops -PmoduleName=components/selectable -Psubmodules=ui`
- App feature slice (Jellyfin):
  `./gradlew generateModule -PmoduleType=common -PappName=jellyfin -PmoduleName=feature/library -Psubmodules=api,impl,ui`
- Core module:
  `./gradlew generateModule -PmoduleType=common -PmoduleName=networking -Psubmodules=api,impl`
- Icons module:
  `./gradlew generateModule -PmoduleType=icons -PmoduleName=weather`

## After generation checklist

1. Confirm new includes in the correct settings file (for example `settings.cops.gradle.kts`, `settings.jellyfin.gradle.kts`, or root settings where applicable).
2. Align generated `build.gradle.kts` dependencies/plugins with neighboring modules in the same scope (`apps`, `core`, or `icons`).
3. Add composables and `@Preview` states for UI modules under `src/commonMain/kotlin`.
4. Ensure screenshot tasks are configured for preview modules where this project expects them.
5. Build target module(s) with scoped tasks (for example `:<module-path>:ui:build`).
