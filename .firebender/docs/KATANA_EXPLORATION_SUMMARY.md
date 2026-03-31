# Katana Subcomponent Generation - Exploration Summary

## Overview

This exploration focused on understanding how Katana's KSP-based processor collects modules and dependencies, and identifying the exact code paths and architectural constraints that prevent loading modules from dependent modules.

## Key Deliverables

Three detailed analysis documents have been created:

1. **KATANA_SUBCOMPONENT_ANALYSIS.md** - Main analysis
   - Architecture overview
   - Module collection process (lines 51-77)
   - Provider key extraction (lines 213-235)
   - Dependency validation phase (lines 237-273, 357-405)
   - Metadata system (generation and aggregation)
   - Root component generation
   - The core constraint and why library-to-library dependencies fail
   - Metadata structure and capabilities
   - @InstallIn annotation (defined but unused)
   - Android entry point support (incomplete)
   - Detailed code paths and test coverage

2. **KATANA_IMPLEMENTATION_GAPS.md** - Issues and solutions
   - Missing `BindingKey` class definition
   - Missing `findQualifier()` extension functions
   - Missing `AndroidEntryPointInfo` class
   - Type inconsistency in `validateGraph()` (Set<String> vs Set<BindingKey>)
   - Missing module discovery from dependencies
   - @InstallIn not implemented
   - Duplicate code in file (5642 vs ~1000 lines)
   - Specific code fixes and workarounds
   - Implementation checklist

3. **KATANA_VISUAL_GUIDE.md** - Architecture diagrams
   - Module collection scope visualization
   - Dependency resolution timeline
   - Why library-to-library dependencies fail (with scenarios)
   - Binding key creation data flow
   - Metadata JSON structure and discovery paths
   - Validation vs. aggregation timing
   - Error message flow
   - Complete module assembly diagram
   - Key takeaway diagram

## Critical Findings

### The Fundamental Constraint

**Location**: `KatanaProcessor.kt` lines 52-57 and 381-403

The processor uses KSP's `resolver.getSymbolsWithAnnotation()` to find modules, which only returns symbols from the **current compilation unit**. This is a KSP limitation by design.

```kotlin
val modules = resolver
  .getSymbolsWithAnnotation("katana.Module")
  .filterIsInstance<KSClassDeclaration>()
  .filter { it.validate() }
  .toList()  // ← ONLY finds local modules
```

Then during validation:

```kotlin
if (
  !providedTypes.contains(bindingKey) &&        // ← Only checks local
  !localInjectables.contains(bindingKey) &&     // ← Only checks local
  ...
) {
  throw KatanaProcessorException(message)      // ← "not provided by local bindings"
}
```

**Why This Happens**:
1. Each module's processor runs independently during KSP processing
2. Dependencies have already been compiled (classpath available but not source symbols)
3. KSP doesn't expose source symbols from dependencies to the processor
4. This is by design for incremental compilation

### The Metadata Workaround

The system DOES support cross-module dependencies, but only in the root app layer:

1. **Library modules** generate `katana/metadata.json` during compilation
2. **Root app module** (with `@KatanaApp`) can aggregate metadata from all dependencies
3. Metadata discovery has 3 mechanisms:
   - Manual paths: `-Xksp-plugin-option=katana.metadata.paths=path1;path2`
   - Classpath resources: `META-INF/katana/metadata.json` from JARs
   - File system walk: Up to 4 levels deep, looking for `build/generated/ksp/**/metadata.json`

**But**: Metadata aggregation only happens when `@KatanaApp` is present, which means:
- Pure library modules cannot use cross-module dependencies
- Library-to-library dependencies require explicit metadata paths
- Validation happens before aggregation, so early failures can't access aggregated data

### Type System Issues

There are multiple critical bugs in the current code:

1. **BindingKey undefined** (used on lines 217, 230, 244, etc.)
2. **findQualifier() undefined** (used on lines 230, 376, 447, 520, 524)
3. **AndroidEntryPointInfo undefined** (used on line 413, 549-576)
4. **Type mismatch**: `getProvidedTypes()` returns `Set<BindingKey>` but `validateGraph()` expects `Set<String>` (line 240)

These suggest incomplete refactoring.

### File Structure Issues

The `KatanaProcessor.kt` file is 5642 lines but contains massive duplication:
- The main class definition appears once (correct)
- Multiple helper classes and enums are duplicated 10-15 times
- File should be ~1000 lines

This indicates a file merge conflict or accidental duplication that was never cleaned up.

### Unimplemented Features

1. **@InstallIn annotation**:
   - Defined in `Annotations.kt`
   - Has test coverage in `ModuleAggregationTest.kt`
   - Never implemented in the processor
   - Intended to filter modules by component type
   - Current code includes all modules regardless

2. **Android entry point injection**:
   - Partially implemented (code generation exists)
   - `AndroidEntryPointInfo` class not defined
   - Unclear how `@KatanaAndroidEntryPoint` is discovered and processed

## Exact Code Paths

### Path 1: Symbol Collection (Lines 51-77)
- `KatanaProcessor.process(resolver)` entry point
- Calls `resolver.getSymbolsWithAnnotation("katana.Module")`
- Returns local modules only (KSP limitation)

### Path 2: Provider Extraction (Lines 213-235)
- `getProvidedTypes(modules)` function
- Iterates through local modules
- Extracts `@Provides` method return types
- Creates `BindingKey` objects (undefined class)
- Returns `Set<BindingKey>` (but expected as `Set<String>` in caller)

### Path 3: Dependency Validation (Lines 237-405)
- `validateGraph()` called at line 88
- Calls `validateConstructor()` for each injectable class
- **Constraint point**: Lines 381-390 check against local providers only
- Error message explicitly says "not provided by **local** @Module/@Inject bindings"

### Path 4: Metadata Aggregation (Lines 775-855, only if @KatanaApp present)
- `getAggregatedMetadata()` function
- Three discovery mechanisms:
  1. Manual paths via compiler option (lines 877-890)
  2. Classpath resources (lines 893-905)
  3. File system walk (lines 858-906)
- Returns `AggregatedMetadata` with all discovered subcomponents
- Only called when `@KatanaApp` is present in same module (line 126)

### Path 5: Root Component Generation (Lines 678-838)
- Only triggered if `@KatanaApp` found (line 125)
- Generates `KatanaComponent` with all subcomponents
- Subcomponents instantiated at runtime

## Assumptions Preventing Cross-Module Loading

1. **Module scope assumption** (Line 54): "Only process symbols from current compilation"
   - Enforced by KSP's API limitation
   - Not a design choice, but necessary for incremental compilation

2. **Validation scope assumption** (Line 382): "Only check local providers"
   - Could be changed to include aggregated metadata
   - Would require loading metadata before validation
   - Currently deferred to app layer

3. **Dependency interface assumption** (Line 392): "Error message assumes all deps are local"
   - Suggests metadata loading was never fully integrated
   - Even mentions fix options but doesn't mention metadata

4. **Component instantiation assumption** (Line 728): "Subcomponents created at root generation"
   - Not during validation
   - Prevents early detection of missing subcomponents

## Recommendations

### To Support Library-to-Library Dependencies

**Option 1: Early Metadata Loading** (Minimal Changes)
- Load metadata files before `validateGraph()` in library modules
- Merge exported keys from metadata into `providedTypes`
- Would require detecting dependency metadata automatically

**Option 2: Implement @InstallIn** (Medium Effort)
- Code structure already supports it
- Test case exists showing expected behavior
- Would allow component-level scoping

**Option 3: Deferred Validation** (Larger Changes)
- Skip strict validation in library modules
- Only validate at root component generation
- Rely on metadata as interface contract

**Option 4: Metadata Path Automation** (Easy)
- Make `katana.metadata.paths` discoverable automatically
- Walk classpath for dependency metadata
- Document requirement in error messages

### To Fix Code Issues

1. Define `BindingKey` data class (5-10 lines)
2. Implement `findQualifier()` extensions (10-15 lines)
3. Define `AndroidEntryPointInfo` data class (5 lines)
4. Fix type consistency: choose `Set<String>` OR `Set<BindingKey>`
5. Deduplicate file (remove 4600 lines of duplication)
6. Implement `@InstallIn` filtering (20-30 lines)

## Test Coverage Analysis

**Existing Tests** (`ModuleAggregationTest.kt`):
- ✓ Metadata generation for modules
- ✓ Aggregation across libraries
- ✓ @InstallIn filtering (test exists but feature not implemented)
- ✓ Cross-module dependency injection (via root component)
- ✓ Error handling for duplicates

**Missing Tests**:
- ✗ Library-to-library direct dependency validation
- ✗ BindingKey equality and hashing
- ✗ findQualifier() with various qualifier types
- ✗ Android entry point injection
- ✗ Metadata discovery from classpath

## Impact Assessment

**Current Users**:
- ✓ Can build single modules with local dependencies
- ✓ Can aggregate at app level with @KatanaApp
- ✗ Cannot use cross-module dependencies in libraries
- ~ Can work around with metadata paths, but tedious

**After Recommended Fixes**:
- ✓ Everything above, plus
- ✓ Library-to-library dependencies work
- ✓ @InstallIn provides component-level scoping
- ✓ Android injection fully supported

## Conclusion

Katana's subcomponent system has a well-designed architecture for managing cross-module dependencies via metadata, but the implementation is incomplete:

1. **Architectural design is sound** - metadata-based aggregation is the right approach
2. **Implementation is incomplete** - missing classes, undefined functions, unimplemented features
3. **Constraints are by design** - local symbol resolution is KSP limitation, not Katana choice
4. **Workarounds exist** but are cumbersome - require explicit compiler options

The system works well for app-level component generation but needs enhancement for library-level module composition. The three analysis documents provide detailed code paths, exact line numbers, and visual diagrams to understand the current implementation and plan improvements.
