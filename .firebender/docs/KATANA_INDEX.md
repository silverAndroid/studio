# Katana DI Integration – Complete Documentation Index

This document is the entry point for all Katana DI integration information. Start here, then follow the appropriate path for your needs.

---

## 📋 Documentation Inventory

All guides are located in the root directory (`/Users/ruru/Documents/dev/cops/`):

| File | Purpose | Read Time | Best For |
|------|---------|-----------|----------|
| **KATANA_SUMMARY.md** | Executive overview + integration checklist | 10 min | First-time orientation |
| **KATANA_QUICK_REFERENCE.md** | TL;DR cheat sheet + common errors | 5 min | Quick lookups |
| **KATANA_HOST_EXAMPLE.md** | Step-by-step integration walkthrough | 20 min | **Hands-on setup** |
| **KATANA_INTEGRATION_GUIDE.md** | Comprehensive reference with all details | 30 min | Deep understanding |
| **KATANA_FILE_REFERENCES.md** | Where to find what in the codebase | 10 min | Navigation + code copying |
| **KATANA_INDEX.md** | This file – navigation guide | 5 min | Finding your path |

---

## 🎯 Pick Your Path

### Path 1: I'm New to Katana
**Time: 25 minutes**

1. Read **KATANA_SUMMARY.md** (10 min) – Get oriented
2. Read **KATANA_QUICK_REFERENCE.md** (5 min) – Understand basics
3. Skim **KATANA_HOST_EXAMPLE.md** (10 min) – See the pattern
4. Build: `./gradlew build`

**Outcome**: You understand what Katana is and can set it up.

---

### Path 2: I'm Integrating Katana Into My Project
**Time: 45 minutes**

1. Read **KATANA_SUMMARY.md** (10 min) – Overview
2. Follow **KATANA_HOST_EXAMPLE.md** step-by-step (30 min) – Hands-on integration
3. Reference **KATANA_FILE_REFERENCES.md** (5 min) – For file locations
4. Build & debug: `./gradlew build`

**Outcome**: Katana is integrated and working in your project.

---

### Path 3: I Need Deep Technical Understanding
**Time: 60 minutes**

1. Read **KATANA_SUMMARY.md** (10 min) – Overview
2. Read **KATANA_INTEGRATION_GUIDE.md** (30 min) – Comprehensive details
3. Review **shared/katana/docs/architecture.md** (10 min) – Code generation flow
4. Reference **KATANA_FILE_REFERENCES.md** (10 min) – Find source code
5. Study **shared/katana/compiler/src/main/kotlin/katana/processor/KatanaProcessor.kt** – Implementation details

**Outcome**: You understand the internals and can modify Katana.

---

### Path 4: I Need to Fix a Build Error
**Time: 10 minutes**

1. Check error message against **KATANA_QUICK_REFERENCE.md** (2 min) – Common errors table
2. If not found, check **KATANA_INTEGRATION_GUIDE.md** → "Dependency Validation" section (5 min)
3. Reference **KATANA_FILE_REFERENCES.md** to find relevant source code (3 min)

**Outcome**: Error is resolved with targeted fix.

---

### Path 5: I'm Setting Up a Multi-Module Project
**Time: 35 minutes**

1. Read **KATANA_SUMMARY.md** (10 min) – Focus on "Multi-Module Setup" section
2. Follow **KATANA_HOST_EXAMPLE.md** (20 min) – Set up first module
3. Repeat for additional modules (same pattern)
4. Read **KATANA_INTEGRATION_GUIDE.md** → "Multi-Module Best Practices" (5 min)

**Outcome**: Multiple modules are properly wired with Katana.

---

### Path 6: I'm Maintaining/Extending Katana
**Time: 90 minutes**

1. Read **shared/katana/AGENTS.md** (5 min) – Project map + guardrails
2. Read **KATANA_INTEGRATION_GUIDE.md** (30 min) – Comprehensive reference
3. Read **shared/katana/docs/architecture.md** (15 min) – Code generation flow
4. Study **shared/katana/compiler/src/main/kotlin/katana/processor/KatanaProcessor.kt** (20 min) – Processor implementation
5. Review **shared/katana/core/src/commonMain/kotlin/katana/Annotations.kt** (10 min) – Annotation definitions
6. Reference **KATANA_FILE_REFERENCES.md** (10 min) – Organize findings

**Outcome**: You're ready to modify Katana or add features.

---

## 📁 Katana Framework Structure

```
shared/katana/
├── README.md                    ← Start here for framework overview
├── AGENTS.md                    ← AI agent rules & project map
├── docs/
│   ├── getting-started.md       ← Setup guide
│   ├── developer-guide.md       ← Usage patterns & validation
│   ├── architecture.md          ← Code generation & internals
│   └── agents.md                ← Practical workflows
├── core/                        ← @Inject, @Module, etc. + runtime APIs
│   ├── src/commonMain/kotlin/katana/
│   │   ├── Annotations.kt       ← All annotations
│   │   ├── HiltContext.kt       ← katanaInject<T>(), component
│   │   └── HiltViewModel.kt     ← katanaViewModel<T>()
│   └── build.gradle.kts         ← Core module config
├── compiler/                    ← KSP processor (code generation)
│   ├── src/main/kotlin/katana/processor/
│   │   └── KatanaProcessor.kt   ← Scanning, validation, generation
│   └── build.gradle.kts         ← Compiler config
├── library/                     ← Example KMP library (integration template!)
│   ├── src/commonMain/kotlin/katana/library/
│   │   └── LibraryModule.kt     ← Module + @Provides example
│   └── build.gradle.kts         ← **COPY THIS PATTERN**
└── sample/                      ← Full Compose Multiplatform sample app
    ├── src/commonMain/kotlin/katana/sample/
    │   ├── App.kt               ← @KatanaApp entry point
    │   ├── ValidViewModel.kt    ← @KatanaViewModel, @Screen examples
    │   ├── SampleData.kt        ← @Module, @Provides, @Inject examples
    │   └── SampleNavKey.kt      ← Navigation keys
    └── build.gradle.kts         ← Full app config
```

---

## 🔑 Quick Symbol Reference

### Annotations

```kotlin
@Module                          // Container for providers
@Provides                        // Provider method (in @Module)
@Inject                          // Mark injectable class/constructor
@InstallIn(SingletonComponent::class)  // Module scope
@KatanaViewModel                 // ViewModel for DI
@Screen(navKey = ..., viewModel = ?)   // Register screen
@KatanaApp                       // App entry point
```

### Runtime Functions

```kotlin
katanaInject<T>()               // Resolve dependency in @Composable
katanaViewModel<T>(navKey?)     // Resolve ViewModel in @Composable
```

### Component Interfaces

```kotlin
KatanaComponent                  // Base DI component
SingletonComponent               // Singleton scope
ViewModelFactoryProvider         // ViewModel factory provider
```

---

## 🏗️ Integration Overview (30-second version)

1. **Add dependencies**: Add `katana-core` + KSP processor to your `build.gradle.kts`
2. **Define DI**: Create `@Module` with `@Provides` for your dependencies
3. **Mark classes**: Use `@Inject` on classes that need injection
4. **Create ViewModels**: Use `@KatanaViewModel` + `@Inject` constructor
5. **Register screens**: Use `@Screen(navKey = ...)` on composables
6. **Mark app entry**: Add `@KatanaApp` to top-level composable
7. **Use APIs**: Call `katanaInject<T>()` and `katanaViewModel<T>()` in composables
8. **Build**: `./gradlew build` ✅

---

## 📚 Reading by Topic

### Setup & Integration
- → **KATANA_HOST_EXAMPLE.md** (step-by-step)
- → `shared/katana/docs/getting-started.md` (official)

### Usage Patterns
- → **KATANA_QUICK_REFERENCE.md** (quick)
- → **KATANA_INTEGRATION_GUIDE.md** (comprehensive)
- → `shared/katana/docs/developer-guide.md` (official)

### Annotations & APIs
- → `shared/katana/core/src/commonMain/kotlin/katana/Annotations.kt` (source)
- → `shared/katana/core/src/commonMain/kotlin/katana/HiltContext.kt` (source)
- → `shared/katana/core/src/commonMain/kotlin/katana/HiltViewModel.kt` (source)

### Code Generation
- → `shared/katana/docs/architecture.md` (flow diagram)
- → `shared/katana/compiler/src/main/kotlin/katana/processor/KatanaProcessor.kt` (implementation)

### Multi-Module
- → **KATANA_INTEGRATION_GUIDE.md** → "Multi-Module Best Practices"
- → `shared/katana/docs/developer-guide.md` → "Multi-module notes"

### Troubleshooting
- → **KATANA_QUICK_REFERENCE.md** → "Common Errors & Fixes"
- → **KATANA_INTEGRATION_GUIDE.md** → "Dependency Validation" & "Common Integration Patterns"
- → **KATANA_HOST_EXAMPLE.md** → "Troubleshooting"

### Examples
- → `shared/katana/sample/src/commonMain/kotlin/katana/sample/` (full app)
- → `shared/katana/library/src/commonMain/kotlin/katana/library/` (library module)

---

## ⚡ Common Tasks

### "I need to set up Katana in my project now"
→ Follow **KATANA_HOST_EXAMPLE.md** step-by-step (20 min + build time)

### "I need to understand what Katana is"
→ Read **KATANA_SUMMARY.md** (10 min)

### "I need to look up an annotation"
→ Reference **KATANA_QUICK_REFERENCE.md** (1 min) or `Annotations.kt` (2 min)

### "My build is failing"
→ Check **KATANA_QUICK_REFERENCE.md** "Common Errors & Fixes" (2 min)

### "I need to understand multi-module setup"
→ Read **KATANA_SUMMARY.md** → "Multi-Module Setup" + **KATANA_INTEGRATION_GUIDE.md** (20 min)

### "I need the full technical reference"
→ Read **KATANA_INTEGRATION_GUIDE.md** (30 min)

### "I need to find a specific file"
→ Use **KATANA_FILE_REFERENCES.md** (quick lookup)

### "I'm modifying Katana itself"
→ Read `shared/katana/AGENTS.md` + **KATANA_INTEGRATION_GUIDE.md** + `architecture.md` (1 hour)

---

## ✅ Verification Checklist

After setting up Katana, verify:

- [ ] Gradle build succeeds: `./gradlew build`
- [ ] No "missing provider" errors from processor
- [ ] KSP generates code to `build/generated/ksp/*/kotlin/`
- [ ] `@KatanaApp` composable wraps your app
- [ ] `katanaInject<T>()` works in composables
- [ ] `katanaViewModel<T>()` resolves ViewModels
- [ ] Multi-module aggregation (if applicable) works
- [ ] All annotations are recognized (no IDE red squiggles)

---

## 📞 Support & References

**For questions about:**
- **How to use Katana** → Read `shared/katana/docs/developer-guide.md`
- **How to set up Katana** → Follow `KATANA_HOST_EXAMPLE.md` or `shared/katana/docs/getting-started.md`
- **How Katana works internally** → Read `shared/katana/docs/architecture.md`
- **Where files are** → Use `KATANA_FILE_REFERENCES.md`
- **Build errors** → Check `KATANA_QUICK_REFERENCE.md` Common Errors section
- **Multi-module setup** → Read `KATANA_INTEGRATION_GUIDE.md` Multi-Module section
- **AI agent work** → Read `shared/katana/AGENTS.md` + `shared/katana/docs/agents.md`

---

## 🔄 Recommended Reading Order by Role

### **Project Manager / Tech Lead**
1. **KATANA_SUMMARY.md** (10 min) – Understand what we're using
2. → You're done! (Know that it's a DI framework, compile-time safe, multi-platform)

### **Backend/Android Developer (New to Katana)**
1. **KATANA_SUMMARY.md** (10 min)
2. **KATANA_QUICK_REFERENCE.md** (5 min)
3. **KATANA_HOST_EXAMPLE.md** (20 min) – Follow along with code
4. → Ready to integrate

### **iOS/Multiplatform Developer**
1. **KATANA_SUMMARY.md** (10 min)
2. **KATANA_HOST_EXAMPLE.md** (20 min) – Note iOS-specific KSP wiring
3. **KATANA_INTEGRATION_GUIDE.md** → Gradle setup section (15 min)
4. → Ready to integrate

### **Katana Maintainer / Framework Developer**
1. `shared/katana/AGENTS.md` (5 min)
2. **KATANA_INTEGRATION_GUIDE.md** (30 min)
3. `shared/katana/docs/architecture.md` (15 min)
4. `shared/katana/compiler/src/main/kotlin/katana/processor/KatanaProcessor.kt` (30 min)
5. **KATANA_FILE_REFERENCES.md** (10 min) – Organize findings
6. → Ready to modify Katana

---

## 📋 Document Versions

| Document | Version | Updated |
|----------|---------|---------|
| KATANA_SUMMARY.md | 1.0 | Mar 30, 2026 |
| KATANA_QUICK_REFERENCE.md | 1.0 | Mar 30, 2026 |
| KATANA_HOST_EXAMPLE.md | 1.0 | Mar 30, 2026 |
| KATANA_INTEGRATION_GUIDE.md | 1.0 | Mar 30, 2026 |
| KATANA_FILE_REFERENCES.md | 1.0 | Mar 30, 2026 |
| KATANA_INDEX.md | 1.0 | Mar 30, 2026 |

---

## 🚀 Get Started Now

**First time?**
→ Read **KATANA_SUMMARY.md** (10 min), then follow **KATANA_HOST_EXAMPLE.md** (20 min)

**Need quick lookup?**
→ Use **KATANA_QUICK_REFERENCE.md** (find in 1 min)

**Integrating now?**
→ Follow **KATANA_HOST_EXAMPLE.md** step-by-step with your code

**Want everything?**
→ Read **KATANA_INTEGRATION_GUIDE.md** for comprehensive reference

---

**Framework Status**: Experimental (Kotlin 2.3.20, KSP 2.3.6)
**Location**: `/Users/ruru/Documents/dev/cops/shared/katana/`
**Last Updated**: March 30, 2026
**Platforms**: Android, iOS, JVM, JS, WASM
