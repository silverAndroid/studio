# Katana KSP Generation - Complete Documentation Index

This documentation set provides a comprehensive analysis of how the Katana dependency injection framework generates the `KatanaComponent.kt` file, why routes might be absent, and how to debug and fix issues.

---

## 📄 Document Guide

### **1. KATANA_QUICK_DEBUG_GUIDE.md** ⭐ START HERE
**Best for**: Quick troubleshooting and verification

- ✅ 2-minute checklist to verify annotations and configuration
- 🛠️ 5-minute fix if dependencies are missing
- 🔍 Build diagnostics and log output interpretation
- 📊 Most common issues with quick fixes
- 🎯 One-command diagnostic check

**Use when**: You need to fix the empty entry provider issue quickly

---

### **2. KATANA_EXPLORATION_SUMMARY_FINAL.md** ⭐ BEST OVERVIEW
**Best for**: Understanding the complete system

- 📋 Complete architecture overview
- 🎯 Quick answers to core questions
- ✅ Detailed requirements checklist for route inclusion
- 📊 Comprehensive comparison table
- 🔧 Implementation checklist for adding new routes

**Use when**: You want to understand the whole system and how routes are registered

---

### **3. KATANA_GENERATION_FLOW.md**
**Best for**: Visual understanding of the generation process

- 📊 Multi-stage flow diagram (Build → KSP → Processing → Generation)
- 🔄 Visual annotation discovery pipeline
- 📈 Route inclusion decision tree with examples
- 🚫 Failure scenarios and debugging paths
- 📝 Detailed explanation of each generation phase

**Use when**: You want to understand HOW the generation works step-by-step

---

### **4. KATANA_KSP_GENERATION_ANALYSIS.md**
**Best for**: Deep technical reference

- 🏗️ Architecture of Katana system with all components
- 📋 Detailed annotation table with all annotations explained
- 🔍 How routes are discovered and registered mechanism
- 🔧 Module aggregation system (metadata-based inclusion)
- 📚 File references and build configuration details
- ✨ Current state analysis of this specific project

**Use when**: You need to understand technical details or troubleshoot complex issues

---

### **5. KATANA_AUTHROUTE_ANALYSIS.md**
**Best for**: Project-specific analysis

- ✅ Detailed checklist for `AuthRoute` specifically
- 📍 Exact file locations and line numbers in this project
- 🔗 Complete integration trace showing how everything connects
- ❓ Root cause analysis of why `AuthRoute` might be missing
- 🎯 Specific diagnostic summary table for this project

**Use when**: You want to understand why `AuthRoute` specifically isn't in the generated component

---

### **6. KATANA_EXPECTED_VS_ACTUAL.md**
**Best for**: Seeing what should vs. shouldn't be generated

- 📊 Side-by-side comparison of current (empty) vs. expected (full) component
- 🔍 Line-by-line examples of what's missing
- ✨ Example of fully generated component with routes
- 🎯 Success criteria and step-by-step fix instructions
- 📈 Comparison tables showing differences

**Use when**: You want to see exactly what SHOULD be generated and what's missing

---

## 🎯 Quick Navigation by Use Case

### **I need to fix the empty route problem NOW**
1. Read: `KATANA_QUICK_DEBUG_GUIDE.md` (5 min)
2. Follow: Quick Fix section (5 min)
3. Rebuild: `./gradlew clean build`

### **I want to understand what's happening**
1. Read: `KATANA_EXPLORATION_SUMMARY_FINAL.md` (10 min)
2. Visual: `KATANA_GENERATION_FLOW.md` (10 min)
3. Deep dive: `KATANA_KSP_GENERATION_ANALYSIS.md` (15 min)

### **I want to add new routes to the app**
1. Read: `KATANA_EXPLORATION_SUMMARY_FINAL.md` → "Implementation Checklist"
2. Reference: `KATANA_AUTHROUTE_ANALYSIS.md` → "Resolution Steps" for module creation
3. Verify: `KATANA_EXPECTED_VS_ACTUAL.md` → "Success Criteria"

### **I want to know why AuthRoute specifically is missing**
1. Read: `KATANA_AUTHROUTE_ANALYSIS.md` (15 min)
2. Check: "Diagnostic Summary" and "Quick Reference" tables
3. Verify: Using the provided diagnostic commands

### **I want to understand the code generation details**
1. Read: `KATANA_KSP_GENERATION_ANALYSIS.md` → "Katana Component Generation Process"
2. Reference: `KATANA_GENERATION_FLOW.md` → Generation section
3. Compare: `KATANA_EXPECTED_VS_ACTUAL.md` for before/after

---

## 📊 Key Concepts Explained

### **Annotation-Based Discovery**
Routes are discovered via the `@Screen` annotation:
```kotlin
@Screen(navKey = AuthRoute::class)
@Composable
fun AuthScreen(viewModel: AuthViewModel = katanaViewModel()) { }
```
**Document**: `KATANA_KSP_GENERATION_ANALYSIS.md` → "How Routes Are Discovered"

### **Dependency Resolution**
The processor validates that all ViewModel constructor dependencies are provided:
```kotlin
class AuthViewModel @Inject constructor(
    private val supabaseClient: SupabaseClient  // ← Must be provided!
) : ViewModel()
```
**Document**: `KATANA_AUTHROUTE_ANALYSIS.md` → "CHECK 5: ViewModel Dependency Resolution"

### **Module Aggregation**
Modules from imported libraries are discovered via metadata:
```json
// META-INF/katana/metadata.json
{
  "modules": [
    { "name": "...", "installIn": "katana.SingletonComponent" }
  ]
}
```
**Document**: `KATANA_KSP_GENERATION_ANALYSIS.md` → "Module Aggregation System"

### **Code Generation Process**
The KSP processor generates four main artifacts:
1. **KatanaComponent** class (DI container)
2. **Navigation entry provider** function
3. **SavedState configuration** (serialization)
4. **Metadata file** (for aggregation)

**Document**: `KATANA_KSP_GENERATION_ANALYSIS.md` → "Katana Component Generation Process"

---

## 🔍 Troubleshooting Guide

### **Problem: Empty Entry Provider**
```kotlin
fun EntryProviderScope<NavKey>.getKatanaEntryProvider(...) {
    val katanaComponent = component as KatanaComponent
    // ← No routes!
}
```
**Most likely cause**: `SupabaseClient` dependency not provided by @Module

**Solution**:
1. Read: `KATANA_QUICK_DEBUG_GUIDE.md` → "Quick Fix"
2. Create: `feature/auth/impl/AuthModule.kt` with `@Provides fun provideSupabaseClient()`
3. Rebuild: `./gradlew clean build`

**Deep dive**: `KATANA_AUTHROUTE_ANALYSIS.md` → "Root Cause Diagnosis"

---

### **Problem: Annotation Not Found**
```bash
# Build output shows:
# [Katana] screens=0  ← Expected screens not found!
```
**Most likely causes**:
1. `@Screen` annotation missing on composable
2. `@KatanaViewModel` annotation missing on ViewModel class
3. `@Inject` annotation missing on ViewModel constructor

**Solution**:
1. Verify: `KATANA_QUICK_DEBUG_GUIDE.md` → "Annotation Presence" checklist
2. Reference: `KATANA_AUTHROUTE_ANALYSIS.md` → "Component Checklist for AuthRoute"

---

### **Problem: Module Not Configured**
```bash
# KSP processor never runs
```
**Most likely cause**: Missing KSP configuration in `build.gradle.kts`

**Solution**:
1. Check: `KATANA_QUICK_DEBUG_GUIDE.md` → "Gradle Configuration" section
2. Add: KSP dependencies to `build.gradle.kts`:
   ```kotlin
   dependencies {
       add("kspAndroid", projects.shared.katana.compiler)
       // ... for each platform
   }
   ```

---

## 📚 Reference Materials

### **Files Modified by Katana**
- `composeApp/build/generated/ksp/android/androidMain/kotlin/katana/generated/KatanaComponent.kt` - Generated DI component
- `composeApp/build/generated/ksp/.../META-INF/katana/metadata.json` - Metadata for aggregation

### **Source Files Triggering Generation**
- `composeApp/src/commonMain/kotlin/dev/rururu/cops/App.kt` - `@KatanaApp` entry point
- `feature/auth/ui/src/commonMain/kotlin/.../AuthScreen.kt` - `@Screen` definition
- `feature/auth/ui/src/commonMain/kotlin/.../AuthViewModel.kt` - `@KatanaViewModel`
- `shared/navigation/api/src/commonMain/kotlin/.../NavigationContract.kt` - NavKey definitions

### **Processor Implementation**
- `shared/katana/compiler/src/main/kotlin/katana/processor/KatanaProcessor.kt` - Main processor (661 lines)
- `shared/katana/core/src/commonMain/kotlin/katana/Annotations.kt` - Annotation definitions (68 lines)
- `shared/katana/core/src/commonMain/kotlin/katana/HiltContext.kt` - DI runtime API (51 lines)
- `shared/katana/core/src/commonMain/kotlin/katana/HiltViewModel.kt` - ViewModel support (68 lines)

### **Build Configuration**
- `gradle/libs.versions.toml` - KSP version (2.3.6)
- `composeApp/build.gradle.kts` - Main app KSP setup
- `feature/auth/ui/build.gradle.kts` - Feature module KSP setup
- `settings.gradle.kts` - Module inclusion

---

## 📈 Checklist for Complete Understanding

After reading all documentation, you should be able to answer:

- [ ] Where is `KatanaComponent.kt` generated? (Answer: By KSP processor during build)
- [ ] What triggers generation? (Answer: `@KatanaApp` annotation on entry point)
- [ ] How are routes registered? (Answer: Via `@Screen` annotations)
- [ ] Why might `AuthRoute` be missing? (Answer: Unresolved dependencies)
- [ ] What is the 4-artifact generation? (Answer: Component, entry provider, config, metadata)
- [ ] How does module aggregation work? (Answer: Via metadata.json files)
- [ ] What validation happens? (Answer: Dependency graph, ViewModel, Screen matching)
- [ ] How do I fix an empty entry provider? (Answer: Create `@Module` with `@Provides`)
- [ ] Where are annotations defined? (Answer: `shared/katana/core/Annotations.kt`)
- [ ] How do I add a new route? (Answer: Follow the 10-step checklist)

---

## 🚀 Next Steps

### **To Get Started Immediately**
```bash
1. Read KATANA_QUICK_DEBUG_GUIDE.md (5 min)
2. Run the verification checklist
3. If needed, follow the Quick Fix section
4. Rebuild: ./gradlew clean build
```

### **To Understand Deeply**
```bash
1. Read KATANA_EXPLORATION_SUMMARY_FINAL.md (15 min)
2. View diagrams in KATANA_GENERATION_FLOW.md (10 min)
3. Reference KATANA_KSP_GENERATION_ANALYSIS.md as needed (20 min)
```

### **To Add New Routes**
```bash
1. Open KATANA_EXPLORATION_SUMMARY_FINAL.md
2. Find "Implementation Checklist" section
3. Follow all 10 steps
4. Verify using KATANA_EXPECTED_VS_ACTUAL.md → "Success Criteria"
```

---

## 📞 Document Statistics

| Document | Size | Read Time | Best For |
|----------|------|-----------|----------|
| KATANA_QUICK_DEBUG_GUIDE.md | ~3 KB | 5-10 min | Quick fixes |
| KATANA_EXPLORATION_SUMMARY_FINAL.md | ~8 KB | 10-15 min | Overview |
| KATANA_GENERATION_FLOW.md | ~12 KB | 15-20 min | Understanding flow |
| KATANA_KSP_GENERATION_ANALYSIS.md | ~15 KB | 20-30 min | Deep reference |
| KATANA_AUTHROUTE_ANALYSIS.md | ~10 KB | 15-20 min | Project-specific |
| KATANA_EXPECTED_VS_ACTUAL.md | ~12 KB | 15-20 min | Comparison |
| **TOTAL** | **~60 KB** | **60-90 min** | Complete mastery |

---

## 🎓 Learning Path

```
START
  ↓
[5 min] KATANA_QUICK_DEBUG_GUIDE.md
  ├─ Need quick fix? → Follow "Quick Fix" section
  ├─ Want overview? → Continue to next
  └─ Need details? → Jump to KATANA_KSP_GENERATION_ANALYSIS.md
  ↓
[15 min] KATANA_EXPLORATION_SUMMARY_FINAL.md
  ├─ Understand architecture? → Read Architecture Overview
  ├─ Want implementation checklist? → Follow "To Add New Routes"
  └─ Still confused about routes? → Go to KATANA_GENERATION_FLOW.md
  ↓
[20 min] KATANA_GENERATION_FLOW.md
  ├─ Need visual understanding? → Study flow diagrams
  ├─ Want decision tree? → Find "Decision Points for Route Inclusion"
  └─ Still missing something? → Go to KATANA_KSP_GENERATION_ANALYSIS.md
  ↓
[30 min] KATANA_KSP_GENERATION_ANALYSIS.md
  ├─ Technical deep dive? → Read all sections
  ├─ Need specific file? → Use "Files to Modify If Adding Routes"
  └─ Module aggregation? → Read "Module Aggregation System"
  ↓
[15 min] KATANA_AUTHROUTE_ANALYSIS.md
  ├─ Why AuthRoute missing? → Read "Diagnostic Summary"
  ├─ Need exact file locations? → Check with grep commands
  └─ Want complete trace? → Follow "Integration Trace"
  ↓
[20 min] KATANA_EXPECTED_VS_ACTUAL.md
  ├─ See generated example? → Read "Expected State"
  ├─ Know what's missing? → Read "What's Missing"
  └─ Ready to fix? → Follow "Step-by-Step to Fix"
  ↓
READY TO CODE! 🚀
```

---

## ✅ Verification Checklist

After reading the documentation, run:

```bash
# 1. Quick check of annotations
grep -r "@KatanaApp\|@Screen\|@KatanaViewModel" composeApp/src feature/auth/ui/src

# 2. Check Gradle configuration
grep "add.*ksp" feature/auth/ui/build.gradle.kts composeApp/build.gradle.kts

# 3. Verify module provider
grep -r "@Module\|@Provides" feature/auth/

# 4. Inspect generated component
cat composeApp/build/generated/ksp/android/androidMain/kotlin/katana/generated/KatanaComponent.kt | head -50

# 5. All should show appropriate results
```

---

## 💡 Key Takeaways

1. **Katana uses KSP** (Kotlin Symbol Processing) to generate code at compile-time
2. **Annotations drive everything**: `@KatanaApp`, `@Screen`, `@KatanaViewModel`, `@Inject`, `@Module`, `@Provides`
3. **Routes are discovered** via `@Screen` annotation on composable functions
4. **Dependency resolution** must succeed for generation to complete
5. **Missing @Module** with `@Provides` is the most common issue
6. **Fix is simple**: Create `@Module` with all required `@Provides` methods
7. **Rebuild after changes**: `./gradlew clean build`

---

## 🔗 Quick Links to Specific Sections

- [Annotation Table](KATANA_KSP_GENERATION_ANALYSIS.md#annotations-controlling-generation)
- [Route Discovery Flow](KATANA_GENERATION_FLOW.md#decision-points-for-route-inclusion)
- [AuthRoute Checklist](KATANA_AUTHROUTE_ANALYSIS.md#component-checklist-for-authroute)
- [Expected Generated Code](KATANA_EXPECTED_VS_ACTUAL.md#expected-state-what-should-be-generated)
- [Quick Fix Instructions](KATANA_QUICK_DEBUG_GUIDE.md#️-quick-fix-if-dependencies-missing)
- [Implementation Checklist](KATANA_EXPLORATION_SUMMARY_FINAL.md#implementation-checklist)
- [Build Diagnostics](KATANA_QUICK_DEBUG_GUIDE.md#-build-output-diagnostics)

---

**Created**: March 30, 2026
**Status**: Complete exploration and documentation
**Confidence Level**: Very High (backed by source code analysis)

For the most up-to-date understanding, refer directly to:
- `shared/katana/compiler/src/main/kotlin/katana/processor/KatanaProcessor.kt` (source of truth)
- `shared/katana/core/src/commonMain/kotlin/katana/Annotations.kt` (annotation definitions)
