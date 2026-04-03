# Module Generator (`ModuleGeneratorTask`)

`ModuleGeneratorTask` powers the root Gradle task:

```bash
./gradlew generateModule ...
```

It scaffolds modules for this monorepo layout:

- app-scoped modules under `apps/<app>/...`
- shared modules under `core/...`
- icon modules under `icons/...`

## Parameters

All parameters are passed as Gradle properties (`-P...`).

- **Required**
  - `moduleType`: one of `feature`, `common`, `standalone`, `icon`
  - `moduleName`: module name (supports `_` and `-`; normalized internally)
- **Conditionally required**
  - `appName`: required for `feature` module type
- **Optional**
  - `submodules`: comma-separated from `api,impl,ui`
  - `dryRun`: `true|false` (default `false`)
  - `iconUrl`: source icon Kotlin file URL (for `icon`)
  - `autoMirror`: `true|false` (for `icon`)

## Module Type Behavior

- `feature`
  - path: `apps/<appName>/feature/<moduleName>`
  - default submodules: `api,impl,ui`
- `common`
  - path: `core/<moduleName>`
  - default submodules: `api,impl`
- `standalone`
  - path: `<moduleName>`
  - no default submodules
- `icon`
  - path: `icons/<module-name>`
  - no default submodules

## Examples

### Create a feature for `cops`

```bash
./gradlew generateModule \
  -PmoduleType=feature \
  -PmoduleName=payments \
  -PappName=cops
```

### Create a feature for `grimoire` with selected submodules

```bash
./gradlew generateModule \
  -PmoduleType=feature \
  -PmoduleName=chat \
  -PappName=grimoire \
  -Psubmodules=api,impl
```

### Create a core module

```bash
./gradlew generateModule \
  -PmoduleType=common \
  -PmoduleName=analytics
```

### Dry-run generation (no repo changes)

```bash
./gradlew generateModule \
  -PmoduleType=feature \
  -PmoduleName=billing \
  -PappName=cops \
  -PdryRun=true
```

### Create an icon module

```bash
./gradlew generateModule \
  -PmoduleType=icon \
  -PmoduleName=chat_bubble \
  -PautoMirror=true
```

## Notes

- If `appName` is missing for `feature`, task fails fast with:
  - `Missing required -PappName=<app>. Feature modules must specify an app name.`
- Generated includes are written to:
  - `gradle/settings.modules.gradle.kts`
- For `ui` submodules, the task also updates root screenshot aggregate tasks in `build.gradle.kts`.

---

# App Generator (`AppGeneratorTask`)

`AppGeneratorTask` powers the root Gradle task:

```bash
./gradlew generateApp ...
```

It scaffolds app shell/modules under `apps/<app>/...`, aligned to the Kotlin `kmp-wizard` template families, with desktop generation intentionally skipped.

Reference: [Kotlin `kmp-wizard`](https://github.com/Kotlin/kmp-wizard)

## Parameters

All parameters are passed as Gradle properties (`-P...`).

- **Required**
  - `appName`: app name (supports `_` and `-`; normalized internally)
  - `template`: one of
    - `mobile-shared`
    - `mobile-native`
    - `all-frontends-shared`
    - `all-frontends-native`
    - `all-targets`
- **Optional**
  - `dryRun`: `true|false` (default `false`)

## Template Behavior

- `mobile-shared`
  - generates: `androidApp`, `shared`, `iosApp`
  - shared business + UI logic in `shared`
- `mobile-native`
  - generates: `androidApp`, `shared`, `iosApp`
  - shared business logic only in `shared`
- `all-frontends-shared`
  - generates: `androidApp`, `shared`, `iosApp`, `webApp`
  - shared business + UI logic in `shared`
  - desktop is skipped
- `all-frontends-native`
  - generates: `androidApp`, `shared`, `iosApp`, `webApp`
  - shared business logic only in `shared`
  - desktop is skipped
- `all-targets`
  - generates: `androidApp`, `shared`, `iosApp`, `webApp`, `server`
  - shared business + UI logic in `shared`
  - desktop is skipped

All CMP-oriented templates include an `iosApp/` shell folder.

## Examples

### Create mobile-shared (CMP)

```bash
./gradlew generateApp \
  -PappName=grimoire \
  -Ptemplate=mobile-shared
```

### Create mobile-native (KMP native)

```bash
./gradlew generateApp \
  -PappName=grimoire \
  -Ptemplate=mobile-native
```

### Create all-frontends-shared (desktop skipped)

```bash
./gradlew generateApp \
  -PappName=grimoire \
  -Ptemplate=all-frontends-shared
```

### Create all-frontends-native (desktop skipped)

```bash
./gradlew generateApp \
  -PappName=grimoire \
  -Ptemplate=all-frontends-native
```

### Create all-targets (includes server)

```bash
./gradlew generateApp \
  -PappName=grimoire \
  -Ptemplate=all-targets
```

### Dry-run app generation (no repo changes)

```bash
./gradlew generateApp \
  -PappName=grimoire \
  -Ptemplate=all-targets \
  -PdryRun=true
```
