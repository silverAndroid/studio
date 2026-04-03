# Specification: Core DI Library

## Objective
Implement the fundamental building blocks of the Katana dependency injection system, including core annotations and the basic KSP-based DI graph generation.

## Scope
- Define core annotations: `@KatanaApp`, `@Inject`, `@Module`, `@Provides`, and `@InstallIn`.
- Implement a basic KSP processor that can discover these annotations.
- Generate a simple dependency graph and verify its correctness at compile-time.
- Support basic `@Provides` methods and `@Inject` constructor injection.

## Acceptance Criteria
- [ ] Core annotations are defined in a `commonMain` module.
- [ ] KSP processor successfully identifies `@Module` and `@Inject` annotated classes/methods.
- [ ] KSP processor generates a simple DI component for a single module.
- [ ] Build fails with a clear error if a dependency cannot be satisfied.
- [ ] All tests pass across Android, iOS, and Web.
