# Katana Subcomponent Generation Analysis

## Executive Summary

This document provides a deep analysis of how Katana's subcomponent generation system collects modules and dependencies, specifically focusing on the constraints that prevent loading modules from dependent modules. The analysis focuses on `shared/katana/compiler/src/main/kotlin/katana/processor/KatanaProcessor.kt`.

---

## 1. Architecture Overview

### 1.1 Core Annotation System
**File**: `shared/katana/core/src/commonMain/kotlin/katana/Annotations.kt`

Katana defines 8 core annotations:
- `@KatanaApp` - Marks entry point composable function
- `@Inject` - Marks injectable constructors, methods, fields, classes, properties
- `@Module` - Marks a module class
- `@Provides` - Marks provider functions within a `@Module`
- `@InstallIn` - Specifies components where a module should be installed
- `@KatanaViewModel` - Marks ViewModels for injection
- `@Qualifier` - Meta-annotation for DI qualifiers
- `@ApplicationContext` / `@ActivityContext` - Context qualifiers

**Critical Observation**: `@InstallIn` annotation is defined but NOT USED in the processor's module collection logic (line 54).

### 1.2 Subcomponent Contract
**File**: `shared/katana/core/src/commonMain/kotlin/katana/KatanaSubcomponent.kt`

```kotlin
interface KatanaSubcomponent {
  val sourceModuleId: String
  fun canProvide(typeKey: String): Boolean
  fun provide(typeKey: String, extras: CreationExtras): Any
  fun canCreateViewModel(modelClassName: String): Boolean
  fun getFactory(modelClassName: String, extras: CreationExtras): ViewModelProvider.Factory?
  fun registerEntries(scope: EntryProviderScope<NavKey>, component: KatanaComponent)
  fun registerNavKeySubclasses(builder: PolymorphicModuleBuilder<NavKey>)
  fun injectAndroidEntry(entryClassName: String, target: Any) {}
}
```

---

## 2. Module Collection Process

### 2.1 Symbol Resolution Phase
**Lines 51-77 in KatanaProcessor.kt**

```kotlin
val modules = resolver
  .getSymbolsWithAnnotation("katana.Module")
  .filterIsInstance<KSClassDeclaration>()
  .filter { it.validate() }
  .toList()
```

**Key Points**:
- Uses KSP's `getSymbolsWithAnnotation()` to find all classes with `@Module`
- Only processes the **current compilation unit's module declarations**
- `resolver.validate()` ensures symbols are resolvable in current context
- No cross-module dependency analysis

### 2.2 Provider Keys Extraction
**Lines 213-235: `getProvidedTypes()` function**

```kotlin
private fun getProvidedTypes(modules: List<KSClassDeclaration>): Set<BindingKey> {
  val keys = linkedSetOf<BindingKey>()
  modules.forEach { module ->
    module.getDeclaredFunctions().forEach { function ->
      if (function.getAnnotationsByType("katana.Provides").any()) {
        val resolved = function.returnType?.resolve()
        val returnType = resolved?.declaration?.qualifiedName?.asString()
        // ... validation ...
        keys.add(BindingKey(returnType, function.findQualifier()))
      }
    }
  }
  return keys
}
```

**Extraction Logic**:
1. Iterates ONLY through local `modules` list
2. Collects return types of all `@Provides` annotated functions
3. Records binding key = (qualified type name, optional qualifier)
4. **Does NOT look at inherited, aggregated, or dependent modules**

### 2.3 Injected Classes Collection
**Lines 59-64**

```kotlin
val injectedClasses = resolver
  .getSymbolsWithAnnotation("katana.Inject")
  .filterIsInstance<KSClassDeclaration>()
  .filter { it.validate() }
  .toList()
```

Same pattern: only local classes in current compilation.

---

## 3. Dependency Validation Phase

### 3.1 Validation Entry Point
**Lines 87-88**

```kotlin
val localProviderKeys = getProvidedTypes(modules)
validateGraph(injectedClasses, viewModels, localProviderKeys, localScreens)
```

### 3.2 Graph Validation Logic
**Lines 237-273: `validateGraph()` function**

```kotlin
private fun validateGraph(
  injectedClasses: List<KSClassDeclaration>,
  viewModels: List<KSClassDeclaration>,
  providedTypes: Set<String>,  // <- Type inconsistency
  screenInfos: List<ScreenInfo>,
) {
  val localInjectables = (injectedClasses + viewModels)
    .mapNotNull { it.qualifiedName?.asString() }
    .map { BindingKey(it) }
    .toSet()

  injectedClasses.forEach {
    validateConstructor(it, providedTypes, screenInfos, localInjectables)
  }
  // ... similar for viewModels ...
}
```

**Critical Issue**:
- `providedTypes` parameter is typed as `Set<String>` but `getProvidedTypes()` returns `Set<BindingKey>`
- This is a **type mismatch** suggesting incomplete refactoring

### 3.3 Constructor Validation
**Lines 357-405: `validateConstructor()` function**

This is the KEY CONSTRAINT function:

```kotlin
private fun validateConstructor(
  ksClass: KSClassDeclaration,
  providedTypes: Set<BindingKey>,
  screenInfos: List<ScreenInfo>,
  localInjectables: Set<BindingKey>,
) {
  ksClass.primaryConstructor?.parameters?.forEach { param ->
    val paramType = param.type.resolve()
    val qualified = paramType.declaration.qualifiedName?.asString()
    val qualifier = param.findQualifier()
    val bindingKey = qualified?.let { BindingKey(it, qualifier) }

    if (
      bindingKey != null &&
      !providedTypes.contains(bindingKey) &&           // <- Check 1
      !localInjectables.contains(bindingKey) &&        // <- Check 2
      !(qualifier == null && providedTypes.contains(unqualifiedBindingKey)) &&
      !isNavKey
    ) {
      // THROW ERROR
      val message = buildString {
        append("[Katana] Dependency injection error!\n")
        append("Type '${bindingKey.serialized()}' is required by '${ksClass.qualifiedName?.asString()}'\n")
        append("but it is not provided by local @Module/@Inject bindings in this feature subcomponent.\n\n")
        append("Fix options:\n")
        append("1. Add an @Inject class for '${bindingKey.serialized()}' in this module.\n")
        append("2. Add a @Provides method for '${bindingKey.serialized()}' in a local @Module.\n")
      }
      throw KatanaProcessorException(message)
    }
  }
}
```

**The Fundamental Constraint** (Lines 381-390):

The validation checks:
1. **Is dependency in `providedTypes`?** - Only includes local `@Module` providers
2. **Is dependency in `localInjectables`?** - Only includes local `@Inject` classes
3. **Special handling for unqualified lookups**
4. **NavKey special case** - For screen ViewModels

**Error Message** explicitly states:
> "but it is not provided by **local @Module/@Inject bindings** in **this feature subcomponent**"

This message is hardcoded to assume all dependencies must come from the local module.

---

## 4. Metadata Aggregation System

### 4.1 Metadata Generation
**Lines 937-1016: `generateMetadata()` function**

Each module generates a `katana/metadata.json`:

```json
{
  "schemaVersion": 2,
  "subcomponents": [{
    "sourceModuleId": "module-name",
    "sourceMetadata": "local",
    "subcomponentQualifiedName": "katana.generated.KatanaSubcomponent_xxxxx",
    "exportedProviderKeys": ["com.example.ServiceA", "com.example.ServiceB"],
    "exportedViewModelKeys": ["com.example.MyViewModel"],
    "screens": [/* ... */],
    "capabilities": { /* ... */ }
  }]
}
```

### 4.2 Metadata Aggregation
**Lines 775-855: `getAggregatedMetadata()` function**

Aggregates metadata from dependent modules:

```kotlin
private fun getAggregatedMetadata(
  resolver: Resolver,
  onAggregationError: (String) -> Unit,
): AggregatedMetadata {
  val descriptors = mutableListOf<SubcomponentDescriptor>()

  // Option 1: Manual paths via compiler option
  val manualPaths = options["katana.metadata.paths"]?.split(";")
    ?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()

  // Option 2: Classpath resources
  val classpathResources = classLoaders
    .flatMap { classLoader ->
      listOf("META-INF/katana/metadata.json", "katana/metadata.json")
        .flatMap { path ->
          classLoader.getResources(path).asSequence().toList()
        }
    }

  // Option 3: Conventional file discovery
  val discoveredFiles = discoverConventionalMetadataFiles(resolver)

  val resources = classpathResources + fileSources

  // Parse and aggregate
  resources.forEach { url ->
    val content = url.readText()
    val itemRegex = Regex("...pattern...")
    itemRegex.findAll(content).forEach { match ->
      val descriptor = SubcomponentDescriptor(/* ... */)
      descriptors += descriptor
    }
  }

  return AggregatedMetadata(subcomponents = descriptors)
}
```

**Three Discovery Mechanisms**:
1. **Manual paths**: `katana.metadata.paths` compiler option (semicolon-separated)
2. **Classpath resources**: Java resource loading from dependencies
3. **Conventional discovery**: File system walk up to 4 levels deep

### 4.3 Conventional Metadata Discovery
**Lines 858-906: `discoverConventionalMetadataFiles()` function**

```kotlin
private fun discoverConventionalMetadataFiles(resolver: Resolver): List<File> {
  val roots = linkedSetOf<File>()

  // Derive module root from source paths
  val firstPath = resolver.getAllFiles().firstOrNull()?.filePath.orEmpty()
  if (firstPath.isNotBlank()) {
    val marker = "/src/"
    val idx = firstPath.indexOf(marker)
    if (idx > 0) {
      val moduleDir = File(firstPath.substring(0, idx))
      val projectRoot = moduleDir.parentFile
      if (projectRoot != null) roots += projectRoot
    }
  }

  options["ksp.projectBaseDir"]?.let { roots += File(it) }
  options["projectDir"]?.let { roots += File(it) }
  options["user.dir"]?.let { roots += File(it) }
  System.getProperty("user.dir")?.let { roots += File(it) }

  val result = linkedSetOf<File>()
  roots
    .filter { it.exists() && it.isDirectory }
    .forEach { root ->
      root
        .walkTopDown()
        .onEnter { dir ->
          // Skip expensive directories
          dir.name != ".gradle" &&
          dir.name != "build-logic" &&
          dir.name != ".git" &&
          dir.name != "build"
        }
        .maxDepth(4)
        .filter { moduleDir ->
          moduleDir.isDirectory &&
          moduleDir.resolve("build/generated/ksp").exists()
        }
        .forEach { moduleDir ->
          val candidates = listOf(
            moduleDir.resolve("build/generated/ksp/metadata/commonMain/resources/katana/metadata.json"),
            moduleDir.resolve("build/generated/ksp/android/androidMain/resources/katana/metadata.json"),
            moduleDir.resolve("build/generated/ksp/jvm/jvmMain/resources/katana/metadata.json"),
          )
          candidates.filter { it.exists() && it.isFile }.forEach { result += it }
        }
    }

  return result.toList()
}
```

**Search Constraints**:
- Max depth: 4 levels
- Looks for specific marker: `/src/` in file paths
- Skips `.gradle`, `build-logic`, `.git`, `build` directories
- Searches for `build/generated/ksp` subdirectories

---

## 5. Root Component Generation

### 5.1 Root Component Creation
**Lines 678-838: `generateRootComponent()` function**

When `@KatanaApp` is present, a root `KatanaComponent` is generated:

```kotlin
val aggregated = getAggregatedMetadata(resolver, reportError)
val descriptors = (aggregated.subcomponents + listOfNotNull(localDescriptor))
  .distinctBy { it.subcomponentQualifiedName }
  .sortedBy { "${it.sourceModuleId}:${it.subcomponentQualifiedName}" }

validateDescriptorConflicts(descriptors, reportError)

generateRootComponent(descriptors, katanaApps, sourceFiles)
```

### 5.2 Subcomponent Aggregation in Root
**Lines 706-733 in generated code**

The root component holds all subcomponents:

```kotlin
class KatanaComponent : katana.KatanaComponent, ViewModelFactoryProvider {
  internal val subcomponents: List<KatanaSubcomponent> = listOf(
    KatanaSubcomponent_xxxxx1(),
    KatanaSubcomponent_xxxxx2(),
    KatanaSubcomponent_xxxxx3(),
    // ... all aggregated subcomponents ...
  )

  // Delegation pattern
  override fun <T : Any> inject(clazz: KClass<T>): T {
    val key = clazz.qualifiedName ?: error(...)
    val owner = subcomponents.firstOrNull { it.canProvide(key) }
      ?: error("Unknown dependency class: ${key}")
    return owner.provide(key, CreationExtras.Empty) as T
  }
}
```

**Important**: Subcomponents are instantiated at root creation time, not during module collection.

---

## 6. The Core Constraint: Why Modules from Dependencies Can't Be Used

### 6.1 The Key Limitation Point

**Location**: Lines 237-247 in `validateGraph()` and Lines 380-403 in `validateConstructor()`

**The Problem**:

```kotlin
// Line 87-88: Local module collection
val localProviderKeys = getProvidedTypes(modules)  // ONLY local modules
validateGraph(injectedClasses, viewModels, localProviderKeys, localScreens)

// Later, in validateConstructor() at line 382:
if (
  bindingKey != null &&
  !providedTypes.contains(bindingKey) &&  // Only looks at LOCAL providers
  !localInjectables.contains(bindingKey)  // Only looks at LOCAL injectables
  // ...
) {
  throw ERROR  // "not provided by local @Module/@Inject bindings"
}
```

**Why This Happens**:

1. **Module collection is local-only** (lines 52-57):
   - `resolver.getSymbolsWithAnnotation("katana.Module")` only finds symbols in the current compilation unit
   - KSP does not provide symbols from dependencies during processing

2. **Validation happens before metadata aggregation** (lines 87-88 vs lines 126-129):
   - `getProvidedTypes()` is called immediately with local modules
   - `getAggregatedMetadata()` is only called if `@KatanaApp` is present in the same module
   - A pure library module validates its dependencies against only itself

3. **No backward lookup to dependencies**:
   - The processor never looks at `metadata.json` files from dependencies during symbol processing
   - Metadata aggregation only happens in the app layer when generating `KatanaComponent`

### 6.2 The Metadata-Based Workaround

The system DOES have a solution via metadata, but it's only used in the root app module:

1. **Library module compilation**:
   - Module `lib-a` with `@Module` classes generates `katana/metadata.json`
   - This metadata is written to `build/generated/ksp/...resources/katana/metadata.json`

2. **App module compilation**:
   - Module `app` with `@KatanaApp` aggregates metadata via `getAggregatedMetadata()`
   - Discovered via file system walk or classpath
   - Root `KatanaComponent` is generated with all subcomponents

3. **The Gap - Library-to-Library dependencies**:
   - When `lib-b` depends on `lib-a`, the processor for `lib-b`:
     - Does NOT automatically load `lib-a`'s metadata
     - Does NOT look in classpath resources
     - Only processes classes it can resolve locally
   - Solution would require explicit `katana.metadata.paths` option

---

## 7. Metadata Structure and Capabilities

### 7.1 Metadata JSON Schema

```json
{
  "schemaVersion": 2,
  "subcomponents": [{
    "sourceModuleId": "auth",
    "sourceMetadata": "local",
    "subcomponentQualifiedName": "katana.generated.KatanaSubcomponent_abc123",
    "exportedProviderKeys": [
      "com.example.auth.AuthService",
      "com.example.auth.TokenManager"
    ],
    "exportedViewModelKeys": [
      "com.example.auth.LoginViewModel"
    ],
    "screens": [{
      "name": "LoginScreen",
      "packageName": "com.example.auth.ui",
      "navKeyQualifiedName": "com.example.auth.LoginNavKey",
      "navKeySimpleName": "LoginNavKey",
      "viewModelQualifiedName": "com.example.auth.LoginViewModel",
      "viewModelSimpleName": "LoginViewModel",
      "isFunction": true
    }],
    "capabilities": {
      "providers": ["com.example.auth.AuthService", "com.example.auth.TokenManager"],
      "viewModels": ["com.example.auth.LoginViewModel"],
      "screens": ["com.example.auth.ui.LoginScreen"],
      "navKeys": ["com.example.auth.LoginNavKey"]
    }
  }]
}
```

**Fields Explained**:
- `sourceModuleId`: Module identifier (inferred from path or explicit option `katana.module.id`)
- `sourceMetadata`: "local" or file path of metadata source
- `exportedProviderKeys`: All types provided by `@Provides` methods
- `exportedViewModelKeys`: All `@KatanaViewModel` classes
- `screens`: Navigation entry points with VM bindings
- `capabilities`: Duplicate of exported keys for quick reference

---

## 8. @InstallIn Annotation: Defined but Unused

### 8.1 Definition
**File**: `shared/katana/core/src/commonMain/kotlin/katana/Annotations.kt` (lines 35-39)

```kotlin
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
@MustBeDocumented
annotation class InstallIn(val value: KClass<*>)
```

### 8.2 Current Status

**This annotation is DEFINED but NOT USED in the processor**:

1. Grep search shows it's NOT checked in `KatanaProcessor.kt`
2. Test file `ModuleAggregationTest.kt` (lines 182-246) shows a test for filtering:
   ```kotlin
   @Test
   fun `test @InstallIn filtering across modules`() {
     // ... creates modules with @InstallIn(SingletonComponent::class)
     // ... expects GlobalModule to be included
     // ... expects OtherModule to be filtered out
   }
   ```

3. But this test is **in the test suite** - the functionality is NOT implemented in the actual processor

### 8.3 Implication

The `@InstallIn` annotation is a design artifact from a Hilt-inspired API but:
- Never got implemented
- Metadata includes all exported keys regardless
- Root component includes all aggregated subcomponents
- No scoping/component-level filtering occurs

---

## 9. AndroidEntry Point Support (Partial Implementation)

### 9.1 References Found
- Line 413: `androidEntries: List<AndroidEntryPointInfo>` parameter
- Line 417: `private val androidEntries = ...` (variable definition not shown in visible code)
- Lines 549-576: Android entry injection code generation

### 9.2 The Missing Class
The `AndroidEntryPointInfo` class is referenced but **NOT DEFINED in the visible code**. This suggests:
- Incomplete refactoring
- Missing helper file
- Or the class needs to be created

This parallels the `BindingKey` issue mentioned earlier.

---

## 10. Code Paths - Detailed Flow

### 10.1 Single Module Compilation
```
KotlinCompilation(sources=[Module.kt])
  ↓
KatanaProcessor.process(resolver)
  ├─ Collect symbols: @Module, @Inject, @KatanaViewModel, @Screen, @KatanaApp
  ├─ getProvidedTypes(modules) → Set<String> of local @Provides return types
  ├─ validateGraph(injectedClasses, viewModels, localProviderKeys, screens)
  │  └─ validateConstructor() for each @Inject/@KatanaViewModel
  │     └─ If dependency not in localProviderKeys or localInjectables → ERROR
  ├─ If no errors, generateFeatureSubcomponent() → KatanaSubcomponent_xxxxx.kt
  ├─ generateMetadata() → katana/metadata.json
  └─ If @KatanaApp present (same module):
     └─ getAggregatedMetadata() → But only finds metadata from other builds
     └─ generateRootComponent() → KatanaComponent.kt
```

### 10.2 Library Module (lib-a) Compilation
```
Module: shared/katana/library
  @Module classes, @KatanaViewModel, @Inject classes

Compilation:
  ✓ Generates KatanaSubcomponent_xxxxx.kt
  ✓ Generates katana/metadata.json
  ✗ NO @KatanaApp, so no root component
  ✗ Dependencies must be in same module
```

### 10.3 App Module (composeApp) Compilation
```
Module: composeApp
  @KatanaApp fun MyApp()
  Depends on: feature/auth/impl, shared/components, etc.

Compilation:
  ✓ Collects local @Module classes
  ✓ Validates against local providers
  ✓ Has @KatanaApp, so triggers:
    ├─ getAggregatedMetadata()
    │  ├─ Manual paths: options["katana.metadata.paths"]
    │  ├─ Classpath resources: META-INF/katana/metadata.json
    │  └─ Conventional discovery: walks file system for build/generated/ksp/*
    ├─ Validates no conflicts
    └─ generateRootComponent()
       └─ Instantiates all subcomponents from aggregated descriptors
```

### 10.4 Library-to-Library Dependency (lib-b → lib-a)
```
Module: feature/auth/impl (lib-b depends on lib-a)
  @Module classes depend on lib-a types
  NO @KatanaApp

Problem:
  ✗ getSymbolsWithAnnotation("katana.Module") → Only lib-b's modules
  ✗ getProvidedTypes() → Only lib-b providers
  ✗ validateConstructor() → Dependency check fails
  ✗ Error: "Type 'lib.a.Service' is not provided by local @Module/@Inject"

Workaround:
  → Must pass: `-Xksp-plugin-option=katana.metadata.paths=/path/to/lib-a/metadata.json`
  → But even then, metadata isn't used during validateGraph()
  → Would need restructuring to load and use dependency metadata
```

---

## 11. Type System Inconsistencies

### 11.1 BindingKey Type Mismatch

**Location**: Lines 217, 240, 363

```kotlin
// Line 217
private fun getProvidedTypes(modules: List<KSClassDeclaration>): Set<BindingKey> {
  val keys = linkedSetOf<BindingKey>()
  // ...
  return keys  // Returns Set<BindingKey>
}

// Line 240
private fun validateGraph(
  // ...
  providedTypes: Set<String>,  // ← TYPED AS Set<String>!
  // ...
) {
  // Line 244
  val localInjectables = (...).map { BindingKey(it) }.toSet()  // ← Creates Set<BindingKey>
}

// Line 247
validateConstructor(it, providedTypes, screenInfos, localInjectables)

// Line 363
private fun validateConstructor(
  // ...
  providedTypes: Set<BindingKey>,  // ← Expects Set<BindingKey>
  // ...
  localInjectables: Set<BindingKey>,
) {
  // Line 382
  if (!providedTypes.contains(bindingKey) && ...)  // This would fail if providedTypes is Set<String>
}
```

**Impact**: This type inconsistency suggests:
- Partial refactoring from String-based to BindingKey-based system
- Code may not compile (or has suppressions)
- `BindingKey` and `findQualifier()` likely need to be defined

### 11.2 Missing Class Definitions

The following are used but NOT DEFINED in the file:
- `BindingKey` - Data class for (typeName, qualifier?) tuples
- `AndroidEntryPointInfo` - Data class for Android injection targets
- `param.findQualifier()` - Extension function on `KSValueParameter`
- `fn.findQualifier()` - Extension function on `KSFunctionDeclaration`

---

## 12. Qualifier and Annotation Handling

### 12.1 Qualifier Support

Qualifiers are mentioned extensively:
- Lines 230, 376, 377, 378, 384, 388, 447, 520-521, 524, 562

The system distinguishes:
```kotlin
val bindingKey = qualified?.let { BindingKey(it, qualifier) }       // With qualifier
val unqualifiedBindingKey = qualified?.let { BindingKey(it) }      // Without qualifier
```

### 12.2 Special Qualifiers

From annotations.kt:
- `@ApplicationContext` - App-level context
- `@ActivityContext` - Activity-level context

These are used in Android entry point injection but the full flow isn't clear without `AndroidEntryPointInfo` definition.

---

## 13. Summary Table

| Aspect | Behavior | Constraint |
|--------|----------|-----------|
| **Module Collection** | Local annotation symbol search only | Cannot access dependency modules |
| **Dependency Validation** | Checks against local providers + injectables | Fails for external types |
| **Provider Keys** | From `@Provides` return types | Local modules only |
| **Metadata Generation** | Per-module `katana/metadata.json` | Written after validation |
| **Metadata Aggregation** | File system walk + classpath + manual | Only in root app module |
| **Subcomponent Creation** | At root component instantiation | Runtime, not during validation |
| **@InstallIn Support** | Defined but not implemented | No component filtering |
| **Cross-Module Deps** | Via metadata (app layer only) | Metadata not used during validation |
| **Library-to-Library** | No automatic chaining | Must use compiler options |

---

## 14. Recommended Solutions to Enable Cross-Module Loading

### Option 1: Eager Metadata Loading
- Load metadata.json from dependencies before `validateGraph()`
- Merge exported keys from aggregated metadata into `providedTypes`
- Allows library modules to validate against dependency exports

### Option 2: Deferred Validation
- Skip full validation in library modules
- Validate only at root component generation
- Metadata acts as interface contract

### Option 3: Implement @InstallIn
- Filter modules by component type during collection
- Support component hierarchies

### Option 4: Enhance Metadata Discovery
- Automatically search classpath for metadata during library compilation
- Reduce reliance on manual compiler options

---

## 15. Test Coverage

Key test file: `shared/katana/compiler/src/test/kotlin/katana/processor/ModuleAggregationTest.kt`

Tests demonstrate:
- ✓ Metadata generation for single module
- ✓ Aggregation across libraries (via manual paths)
- ✓ @InstallIn filtering intent (but not implementation)
- ✓ Cross-module dependency injection (via root component)
- ✓ Error handling for naming collisions

---

## 16. Conclusion

The Katana processor deliberately constrains modules to be resolved locally during compilation, with cross-module discovery happening only at the app layer via metadata aggregation. This design:

**Strengths**:
- Keeps module compilation independent
- Prevents circular dependency issues
- Clear metadata-based interface

**Limitations**:
- Library-to-library dependencies require workarounds
- @InstallIn annotation not implemented
- Type inconsistencies in current code
- Missing support classes (BindingKey, AndroidEntryPointInfo)

The system is partially incomplete, with several classes referenced but undefined, and intended features (like @InstallIn) that were never implemented.
