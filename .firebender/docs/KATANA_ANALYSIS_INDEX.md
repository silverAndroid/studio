# Katana Subcomponent Generation - Complete Analysis Index

## Documentation Overview

This exploration has produced a comprehensive analysis of Katana's KSP-based subcomponent generation system, focusing on module/dependency collection and the constraints preventing cross-module loading.

Four detailed documents have been created, each serving a different purpose:

---

## Document 1: KATANA_SUBCOMPONENT_ANALYSIS.md
**Purpose**: Complete technical analysis with architecture overview
**Length**: ~2500 lines
**Best For**: Understanding the full system, reviewing all components

### Contents:
- Executive summary
- Architecture overview (annotations, subcomponent contract)
- Module collection process (lines 51-77)
- Provider keys extraction (lines 213-235)
- Dependency validation phase (lines 237-405)
- Metadata aggregation system
- Root component generation
- The core constraint explained
- @InstallIn annotation status (defined but not used)
- AndroidEntry support status (incomplete)
- Code paths and detailed flow
- Type system inconsistencies
- Summary tables and conclusions

### Key Sections:
- Section 3: "Module Collection Process" - How modules are found
- Section 6: "The Core Constraint" - Why it fails
- Section 10: "Code Paths - Detailed Flow" - Exact execution paths
- Section 11: "Type System Inconsistencies" - Bugs in current code

---

## Document 2: KATANA_IMPLEMENTATION_GAPS.md
**Purpose**: Identify and fix code issues
**Length**: ~800 lines
**Best For**: Understanding bugs, planning fixes, implementation roadmap

### Contents:
- Critical Issues #1-6:
  - Missing BindingKey class
  - Missing findQualifier() functions
  - Missing AndroidEntryPointInfo class
  - Type inconsistency in validateGraph
  - Missing module discovery from dependencies
  - @InstallIn not implemented
- Code organization issues
- Dependency resolution flow chart
- Checklist for fixing implementation
- Architecture decision summary

### Key Sections:
- Issue #1-3: Missing classes (lines 217, 230, 413)
- Issue #4: Type mismatch (lines 217 vs 240)
- Issue #5: Metadata not loaded in library modules
- Issue #6: @InstallIn defined but never used
- "Checklist for Fixing Implementation" - Action items

---

## Document 3: KATANA_VISUAL_GUIDE.md
**Purpose**: Visual and diagram-based understanding
**Length**: ~1200 lines of diagrams
**Best For**: Visualizing architecture, understanding constraints, presentations

### Contents:
1. Module collection scope diagram
2. Dependency resolution timeline
3. Constraint visualization: Why library-to-library fails
4. Data flow for binding key creation
5. Metadata JSON structure and discovery
6. Validation vs. aggregation timing
7. Error message flow
8. Complete module assembly diagram
9. Key takeaway diagram

### Key Diagrams:
- Diagram 3: "Why Library-to-Library Dependencies Fail" - The core issue
- Diagram 6: "Validation vs. Aggregation Timing" - When things happen
- Diagram 9: "Why Cross-Module Dependencies Are Hard" - The fundamental problem

---

## Document 4: KATANA_QUICK_REFERENCE.md
**Purpose**: Quick lookup and reference
**Length**: ~400 lines
**Best For**: Finding line numbers, configuration, debugging

### Contents:
- File location and line numbers
- Core classes by line
- Key functions by line number
- Critical code paths (the 3 key paths)
- Annotations processed (with @InstallIn status)
- Type mismatches (bugs)
- Undefined classes and functions
- Feature implementation status table
- Execution flow diagram
- Configuration options
- Error messages
- Test file locations
- Common issues and solutions
- Debugging tips

### Key Tables:
- "Key Functions by Line Number" - Quick navigation
- "Feature Implementation Status" - What's done, what's not
- "Type Mismatches" - Current bugs
- "Common Issues" - Troubleshooting

---

## Document 5: KATANA_EXPLORATION_SUMMARY.md
**Purpose**: This summary document
**Length**: ~700 lines

---

## Quick Navigation by Topic

### "How does module discovery work?"
→ KATANA_SUBCOMPONENT_ANALYSIS.md, Section 2.1
→ KATANA_VISUAL_GUIDE.md, Diagram 1

### "Why can't I use dependencies from other modules?"
→ KATANA_SUBCOMPONENT_ANALYSIS.md, Section 6
→ KATANA_VISUAL_GUIDE.md, Diagram 3
→ KATANA_IMPLEMENTATION_GAPS.md, Issue #5

### "What are the missing classes?"
→ KATANA_IMPLEMENTATION_GAPS.md, Issues #1-3
→ KATANA_QUICK_REFERENCE.md, "Undefined Classes & Functions"

### "How is metadata aggregated?"
→ KATANA_SUBCOMPONENT_ANALYSIS.md, Section 4
→ KATANA_VISUAL_GUIDE.md, Diagrams 5-6

### "What's the exact code path?"
→ KATANA_SUBCOMPONENT_ANALYSIS.md, Section 10
→ KATANA_QUICK_REFERENCE.md, "Execution Flow"

### "What are the bugs?"
→ KATANA_IMPLEMENTATION_GAPS.md, Issues #1-6
→ KATANA_QUICK_REFERENCE.md, "Type Mismatches"

### "How do I fix it?"
→ KATANA_IMPLEMENTATION_GAPS.md, "Checklist for Fixing Implementation"
→ KATANA_SUBCOMPONENT_ANALYSIS.md, Section 14

### "How do I work around the constraint?"
→ KATANA_SUBCOMPONENT_ANALYSIS.md, Section 4.2
→ KATANA_EXPLORATION_SUMMARY.md, "The Metadata Workaround"

### "What about @InstallIn?"
→ KATANA_SUBCOMPONENT_ANALYSIS.md, Section 8
→ KATANA_IMPLEMENTATION_GAPS.md, Issue #6

### "What about Android entry points?"
→ KATANA_SUBCOMPONENT_ANALYSIS.md, Section 9
→ KATANA_IMPLEMENTATION_GAPS.md, Issue #3

---

## File Analysis Summary

### Main File
- **Path**: `shared/katana/compiler/src/main/kotlin/katana/processor/KatanaProcessor.kt`
- **Lines**: 5642 (should be ~1000 - contains heavy duplication)
- **Classes**:
  - `KatanaProcessor` (main, 1 instance)
  - `KatanaProcessorProvider` (multiple duplicates)
  - Several nested data classes
- **Key Line Ranges**:
  - 51-77: Module collection
  - 213-235: Provider key extraction
  - 237-273: Validation entry
  - 357-405: Constructor validation (THE CONSTRAINT)
  - 407-672: Subcomponent generation
  - 678-838: Root component generation
  - 775-855: Metadata aggregation
  - 937-1016: Metadata writing

### Support Files
- `shared/katana/core/src/commonMain/kotlin/katana/Annotations.kt` - Annotation definitions
- `shared/katana/core/src/commonMain/kotlin/katana/KatanaSubcomponent.kt` - Interface contract
- Test files: `ModuleAggregationTest.kt`, `KatanaProcessorTest.kt`, `NavigationBoilerplateTest.kt`

---

## Core Insights

### The Fundamental Constraint (Lines 381-390)
The processor validates dependencies ONLY against locally declared modules:
```kotlin
if (
  !providedTypes.contains(bindingKey) &&        // ← Local only
  !localInjectables.contains(bindingKey) &&     // ← Local only
  ...
) {
  throw ERROR("not provided by LOCAL @Module/@Inject bindings")
}
```

### Why This Exists
- KSP's `resolver.getSymbolsWithAnnotation()` only finds current compilation's symbols
- Dependency modules are already compiled (classpath available but not source symbols)
- This is by design for incremental compilation

### The Workaround
Metadata-based aggregation at app layer:
1. Each module writes `katana/metadata.json`
2. App module loads metadata via 3 mechanisms:
   - Manual paths: `-Xksp-plugin-option=katana.metadata.paths=...`
   - Classpath resources: `META-INF/katana/metadata.json` from JARs
   - File system walk: Looks for `build/generated/ksp/**/metadata.json`
3. Root component created with all subcomponents
4. At runtime, dependencies resolved from aggregated subcomponents

### The Limitation
Metadata aggregation ONLY happens in root app module (when `@KatanaApp` is present).
Library-to-library dependencies don't automatically work.

---

## Current Implementation Status

| Category | Status | Details |
|----------|--------|---------|
| Module collection | ✓ Working | Local modules found correctly |
| Provider extraction | ✓ Working | @Provides methods extracted |
| Dependency validation | ✓ Working | But LOCAL only |
| Metadata generation | ✓ Working | JSON written correctly |
| Metadata aggregation | ✓ Working | At app layer only |
| Root component | ✓ Working | All subcomponents integrated |
| @InstallIn | ✗ Missing | Defined, tested intent, never implemented |
| Android injection | ⚠ Partial | Code gen exists, classes missing |
| Cross-module in libs | ✗ Not supported | Workaround via metadata paths |
| Type safety | ✗ Broken | BindingKey and findQualifier() undefined |

---

## Recommendations for Enhancement

### Priority 1: Fix Type Safety
1. Define `BindingKey` class (5 lines)
2. Implement `findQualifier()` extensions (15 lines)
3. Fix `Set<String>` vs `Set<BindingKey>` inconsistency

### Priority 2: Enable Library-to-Library
1. Load metadata before validation in library modules
2. Merge aggregated providers into local validation
3. Document in error messages

### Priority 3: Implement Missing Features
1. `@InstallIn` filtering (20 lines, test exists)
2. `AndroidEntryPointInfo` class (5 lines)
3. Auto-discovery of metadata from classpath

### Priority 4: Code Cleanup
1. Deduplicate file (remove 4600 lines)
2. Fix formatting and structure
3. Add missing JavaDoc

---

## Testing Strategy

**Existing Test Coverage**:
- Single module compilation
- Metadata generation
- Metadata aggregation (via manual paths)
- Multi-module integration (app layer)
- Error handling

**Missing Tests**:
- Library-to-library direct dependencies
- BindingKey equality and serialization
- findQualifier() with various annotations
- Android entry point injection
- Classpath metadata discovery
- @InstallIn filtering

---

## How to Use This Documentation

### For Understanding
1. Start with: KATANA_QUICK_REFERENCE.md (overview)
2. Then: KATANA_VISUAL_GUIDE.md (diagrams)
3. Deep dive: KATANA_SUBCOMPONENT_ANALYSIS.md (details)
4. Reference: KATANA_IMPLEMENTATION_GAPS.md (issues)

### For Implementation
1. Read: KATANA_IMPLEMENTATION_GAPS.md
2. Check: KATANA_QUICK_REFERENCE.md for line numbers
3. Reference: KATANA_SUBCOMPONENT_ANALYSIS.md for context
4. Verify: Code paths in KATANA_VISUAL_GUIDE.md

### For Presentation
1. Use: KATANA_VISUAL_GUIDE.md diagrams
2. Cite: KATANA_QUICK_REFERENCE.md tables
3. Detail: KATANA_SUBCOMPONENT_ANALYSIS.md sections

---

## Key Takeaways

1. **Architecture is sound**: Metadata-based aggregation is the right approach
2. **Implementation is incomplete**: Missing classes, undefined functions, unimplemented features
3. **Constraints are by design**: Local-only symbol resolution is KSP limitation
4. **Workarounds exist**: Metadata paths work but are cumbersome
5. **Fixes are straightforward**: Most issues can be resolved in < 100 lines of code

---

## References

- Main File: `shared/katana/compiler/src/main/kotlin/katana/processor/KatanaProcessor.kt`
- Annotations: `shared/katana/core/src/commonMain/kotlin/katana/Annotations.kt`
- Interface: `shared/katana/core/src/commonMain/kotlin/katana/KatanaSubcomponent.kt`
- Tests: `shared/katana/compiler/src/test/kotlin/katana/processor/`

---

## Document Maintenance

These documents were created through:
1. Full file reading and analysis
2. Code path tracing and visualization
3. Line-by-line constraint identification
4. Architecture documentation
5. Issue cataloging
6. Visual diagram creation
7. Quick reference compilation

They represent a complete snapshot of the Katana processor architecture as of the analysis date.

To keep them current:
- Update line numbers if code changes significantly
- Add new sections for new features
- Move resolved issues to separate "RESOLVED" section
- Track which recommendations have been implemented
