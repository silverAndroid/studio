# Katana Processor: Implementation Gaps & Code Issues

## Critical Issues Identified

### Issue #1: Missing BindingKey Class Definition

**Location**: Referenced on lines 217, 230, 244, 363, 373, 377, 378, 441, 445, 447, 451, 525, 561, 580, 584, 601

**Current Usage**:
```kotlin
private fun getProvidedTypes(modules: List<KSClassDeclaration>): Set<BindingKey> {
  val keys = linkedSetOf<BindingKey>()
  // ...
  keys.add(BindingKey(returnType, function.findQualifier()))
  // ...
}
```

**Problem**: `BindingKey` is instantiated and used extensively, but the class is NEVER DEFINED in the file.

**Expected Definition** (based on usage patterns):
```kotlin
data class BindingKey(
  val typeName: String,
  val qualifier: String? = null
) {
  fun serialized(): String =
    if (qualifier != null) "$typeName@$qualifier" else typeName

  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is BindingKey) return false
    return typeName == other.typeName && qualifier == other.qualifier
  }

  override fun hashCode(): Int = typeName.hashCode() * 31 + (qualifier?.hashCode() ?: 0)
}
```

**Impact**:
- Code will not compile
- Should be defined at top level or as nested class
- Used for deduplication and lookup in sets

---

### Issue #2: Missing findQualifier() Extension Functions

**Location**: Lines 230, 376, 447, 520, 524

**Current Usage**:
```kotlin
val qualifier = param.findQualifier()  // KSValueParameter
val qualifier = fn.findQualifier()     // KSFunctionDeclaration
```

**Problem**: These extension functions are called but never defined.

**Expected Implementation**:
```kotlin
private fun KSValueParameter.findQualifier(): String? {
  return annotations
    .filter { annotation ->
      val annotationName = annotation.annotationType.resolve()
        .declaration.qualifiedName?.asString()
      annotationName?.endsWith("Qualifier") == true ||
      annotationName == "katana.ApplicationContext" ||
      annotationName == "katana.ActivityContext"
    }
    .firstOrNull()
    ?.annotationType?.resolve()
    ?.declaration?.qualifiedName?.asString()
}

private fun KSFunctionDeclaration.findQualifier(): String? {
  return annotations
    .filter { annotation ->
      val annotationName = annotation.annotationType.resolve()
        .declaration.qualifiedName?.asString()
      annotationName?.endsWith("Qualifier") == true
    }
    .firstOrNull()
    ?.annotationType?.resolve()
    ?.declaration?.qualifiedName?.asString()
}
```

**Impact**:
- Compilation failure
- Required for qualifier matching in dependency resolution

---

### Issue #3: Missing AndroidEntryPointInfo Class

**Location**: Line 413 parameter, used in lines 549-576 for code generation

**Current Usage**:
```kotlin
private fun generateFeatureSubcomponent(
  sourceModuleId: String,
  modules: List<KSClassDeclaration>,
  injectedClasses: List<KSClassDeclaration>,
  viewModels: List<KSClassDeclaration>,
  screens: List<ScreenInfo>,
  androidEntries: List<AndroidEntryPointInfo>,  // <- Undefined parameter type
): String {
  // ...
  androidEntries.forEach { entry ->
    val entrySimple = entry.simpleName
    writer.write("\n")
    writer.write("    private fun injectInto(target: $entrySimple) {\n")
    // ...
    entry.targets.forEach { target ->
      val key = BindingKey(target.propertyTypeQualifiedName, target.qualifierQualifiedName).serialized()
      writer.write("        target.${target.propertyName} = provide(\"$key\", extras) as ${target.propertyTypeSimpleName}\n")
    }
  }
}
```

**Expected Definition**:
```kotlin
data class AndroidEntryPointInfo(
  val qualifiedName: String,
  val simpleName: String,
  val targets: List<AndroidInjectionTarget>
)

data class AndroidInjectionTarget(
  val propertyName: String,
  val propertyTypeQualifiedName: String,
  val propertyTypeSimpleName: String,
  val qualifierQualifiedName: String?
)
```

**Impact**:
- Compilation failure
- Android entry point injection won't work
- Affects `@KatanaAndroidEntryPoint` support

---

### Issue #4: Type Inconsistency in validateGraph

**Location**: Lines 217, 240, 363

**Problem**:
```kotlin
// Line 217: Function returns Set<BindingKey>
private fun getProvidedTypes(modules: List<KSClassDeclaration>): Set<BindingKey> {
  // ...
}

// Line 240: Function parameter typed as Set<String>
private fun validateGraph(
  injectedClasses: List<KSClassDeclaration>,
  viewModels: List<KSClassDeclaration>,
  providedTypes: Set<String>,  // ← Type mismatch!
  screenInfos: List<ScreenInfo>,
) {
  // ...
}

// Line 363: Parameter expects Set<BindingKey>
private fun validateConstructor(
  ksClass: KSClassDeclaration,
  providedTypes: Set<BindingKey>,  // ← Different type!
  screenInfos: List<ScreenInfo>,
  localInjectables: Set<BindingKey>,
)
```

**Fix**:
```kotlin
// Option A: Change getProvidedTypes return type to Set<String>
private fun getProvidedTypes(modules: List<KSClassDeclaration>): Set<String> {
  val keys = linkedSetOf<String>()
  modules.forEach { module ->
    module.getDeclaredFunctions().forEach { function ->
      if (function.getAnnotationsByType("katana.Provides").any()) {
        val returnType = function.returnType?.resolve()?.declaration?.qualifiedName?.asString()
        if (returnType != null) {
          keys.add(returnType)  // Just the type name, not a BindingKey
        }
      }
    }
  }
  return keys
}

// Then validateGraph uses Set<String> consistently
private fun validateGraph(
  injectedClasses: List<KSClassDeclaration>,
  viewModels: List<KSClassDeclaration>,
  providedTypes: Set<String>,
  screenInfos: List<ScreenInfo>,
) {
  // ...
  validateConstructor(it, providedTypes, screenInfos, localInjectables)
}

// And validateConstructor converts on the fly
private fun validateConstructor(
  ksClass: KSClassDeclaration,
  providedTypes: Set<String>,
  screenInfos: List<ScreenInfo>,
  localInjectables: Set<BindingKey>,
) {
  ksClass.primaryConstructor?.parameters?.forEach { param ->
    val qualified = param.type.resolve().declaration.qualifiedName?.asString()
    if (qualified != null && !providedTypes.contains(qualified) && ...) {
      // Error
    }
  }
}
```

**OR Option B: Use BindingKey throughout**
```kotlin
// Everywhere use BindingKey with qualifier support
private fun validateGraph(
  injectedClasses: List<KSClassDeclaration>,
  viewModels: List<KSClassDeclaration>,
  providedTypes: Set<BindingKey>,
  screenInfos: List<ScreenInfo>,
) {
  // ... consistent type
}
```

**Impact**:
- Type checking failure
- Affects lookup logic in validateConstructor
- Needs consistent choice throughout

---

### Issue #5: Missing Module Discovery from Dependencies

**Location**: Lines 52-57 module collection

**Current Code**:
```kotlin
val modules = resolver
  .getSymbolsWithAnnotation("katana.Module")
  .filterIsInstance<KSClassDeclaration>()
  .filter { it.validate() }
  .toList()
```

**Problem**:
- KSP's `getSymbolsWithAnnotation()` only finds symbols in the **current compilation unit**
- Dependencies' modules are not included
- This is the fundamental architectural constraint

**Why It Exists**:
- KSP processes each module independently
- Symbols from dependencies are not available in the resolver during processing
- This is by design to allow incremental compilation

**Workaround Limitations**:
- Metadata aggregation happens only at app level (when `@KatanaApp` is present)
- Library-to-library dependencies don't automatically chain
- User must explicitly provide metadata paths

**Potential Solution Path**:
```kotlin
// Load metadata from dependencies during library compilation
private fun getAggregatedMetadata(resolver: Resolver): AggregatedMetadata {
  val descriptors = mutableListOf<SubcomponentDescriptor>()

  // Discover dependency metadata (new addition)
  val dependencyMetadata = discoverConventionalMetadataFiles(resolver)

  // Use during validation for library modules
  // (Current code only uses this for root component generation)

  // This would enable library-to-library dependency resolution
}

// Then in validateConstructor():
val providedTypes = localProviderKeys + aggregatedMetadata.exportedProviderKeys
```

---

### Issue #6: @InstallIn Annotation Not Implemented

**Location**: Defined in `Annotations.kt` line 39, but not used in processor

**Definition**:
```kotlin
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
@MustBeDocumented
annotation class InstallIn(val value: KClass<*>)
```

**Test Coverage** (but no implementation):
```kotlin
@Test
fun `test @InstallIn filtering across modules`() {
  // Test expects modules to be filtered by @InstallIn target component
  // But processor doesn't implement this
}
```

**Expected Behavior** (never implemented):
```kotlin
@Module
@InstallIn(SingletonComponent::class)
class GlobalModule { /* ... */ }

@Module
@InstallIn(AuthComponent::class)
class AuthModule { /* ... */ }

// Processor should filter modules based on target component
// But currently includes all modules regardless
```

**Status**:
- ✗ Annotation defined
- ✗ Test written for intended behavior
- ✗ Never implemented in actual processor
- ✓ Code works without it (includes all modules)

---

## Code Organization Issues

### Issue #7: Duplicate Code in File

**Observation**: The `KatanaProcessor.kt` file is 5642 lines with multiple duplicate sections:
- `KatanaProcessor` class definition appears once (correct)
- `KatanaAppSignature` enum appears multiple times (lines 841, 1235, 1580, etc.)
- `KatanaProcessorProvider` class appears 15+ times
- Entire function implementations are duplicated

**Likely Cause**: File merge conflict or accidental duplication during refactoring

**Impact**:
- File is much larger than necessary
- Confusing to maintain
- Should contain ~1000 lines, not 5642

**Recommendation**:
- Clean up and deduplicate the file
- Keep only the first clean implementation
- Run formatter

---

### Issue #8: Missing Helper Signatures Elsewhere

The code references but doesn't define:
- Line 413: `androidEntries: List<AndroidEntryPointInfo>` - parameter type not defined
- Line 417: Android entry collection logic (how are these gathered?)
- Unclear where `@KatanaAndroidEntryPoint` is processed

---

## Dependency Resolution Flow Chart

```
┌─────────────────────────────────────────────────────────┐
│ Library Module Compilation (e.g., feature/auth/impl)   │
└─────────────────────────────────────────────────────────┘
                         │
                         ↓
           ┌─────────────────────────────┐
           │ Collect Symbols             │
           │ - @Module (local only)      │
           │ - @Inject (local only)      │
           │ - @KatanaViewModel (local)  │
           └─────────────────────────────┘
                         │
                         ↓
           ┌─────────────────────────────┐
           │ Validate Against Local      │
           │ - getProvidedTypes()        │
           │ - validateGraph()           │
           │ - validateConstructor()     │
           │                             │
           │ ✗ FAILS if dependency      │
           │   from other lib            │
           └─────────────────────────────┘
                    │         │
        ✓ PASS      │         │ ✗ FAIL
                    │         │
                    ↓         ↓
              Generate    Compile
              Metadata    Error
                │
                ↓
          metadata.json
          (written to build/)


┌─────────────────────────────────────────────────────────┐
│ App Module Compilation (e.g., composeApp)              │
│ @KatanaApp present                                      │
└─────────────────────────────────────────────────────────┘
                         │
                         ↓
           ┌─────────────────────────────┐
           │ Collect Symbols             │
           │ - @Module (local only)      │
           │ - @KatanaApp (finds it!)    │
           └─────────────────────────────┘
                         │
                         ↓
           ┌─────────────────────────────┐
           │ getAggregatedMetadata()     │
           │ - Manual paths option       │
           │ - Classpath resources       │
           │ - File system discovery     │
           │                             │
           │ Loads all dependency        │
           │ metadata.json files         │
           └─────────────────────────────┘
                         │
                         ↓
           ┌─────────────────────────────┐
           │ generateRootComponent()     │
           │ - Creates KatanaComponent   │
           │ - Instantiates all          │
           │   subcomponents from        │
           │   aggregated descriptors    │
           └─────────────────────────────┘
                         │
                         ↓
              KatanaComponent.kt
              (with all dependencies)
```

---

## Checklist for Fixing Implementation

- [ ] Define `BindingKey` data class
- [ ] Define `findQualifier()` extensions for KSValueParameter and KSFunctionDeclaration
- [ ] Define `AndroidEntryPointInfo` and `AndroidInjectionTarget` data classes
- [ ] Fix type inconsistency: Use `Set<BindingKey>` OR `Set<String>` consistently
- [ ] Implement `@InstallIn` filtering (optional but promised)
- [ ] Remove duplicate code sections from file (deduplication)
- [ ] Add metadata aggregation to library module validation (optional enhancement)
- [ ] Document why module discovery is local-only (architectural decision)
- [ ] Add proper error messages mentioning metadata path option

---

## References in Tests

See `ModuleAggregationTest.kt` for examples of:
- Line 115: How modules should be discovered
- Line 154: How metadata paths should be passed
- Line 192-193: @InstallIn usage (intended)
- Line 240-245: Filtering expectations

---

## Architecture Decision Summary

The design deliberately keeps module processing local and defers cross-module discovery to:
1. **Root component generation** (when @KatanaApp is present)
2. **Metadata-based aggregation** (via JSON files)
3. **Runtime subcomponent instantiation** (in KatanaComponent)

This architecture trades library-to-library convenience for:
- Independent module compilation
- Clearer dependency contracts
- No circular dependency issues

The cost is that **library-to-library dependencies require workarounds** or metadata must be explicitly provided via compiler options.
