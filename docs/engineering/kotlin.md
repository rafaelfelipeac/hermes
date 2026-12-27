# Hermes Kotlin changes

## Architecture & data flow
- Follow UI → ViewModel → Repository boundaries; UI should not access Room or DataStore directly.
- ViewModels expose `StateFlow` via `stateIn` and `SharingStarted.WhileSubscribed`.
- Do not define new data classes/enums/sealed classes inside ViewModels; place them in dedicated files in the feature package.
- Keep pure rules independent of Android and Compose.

## Dependency injection
- Use Hilt for wiring; ViewModels use `@HiltViewModel` + `@Inject` constructor.
- Keep bindings in `core/di` or feature `di` packages.

## Architecture verification

`./hermes check` compiles debug Kotlin and runs `:app:checkHermesArchitecture`. The JVM scanner and its fixtures live in `scripts/harness/architecture`. Review the archived `architecture.log` and fixture XML when a check fails.

- The scanner follows class references through the app's compiled Kotlin output. It treats `ui` and `presentation` packages as UI, resolves ViewModel subclasses by ancestry, and recognizes Hermes repository, DAO and database names by their `Repository`, `RepositoryImpl`, `Dao` and `Database` suffixes. It also checks Room and DataStore symbols.
- Concrete ViewModels need the Hilt annotation and an injected constructor. Keep nested data, enum and sealed models outside ViewModels. Dagger modules belong in core or feature DI packages.
- Domain classes must stay independent of Android and Compose, including through helpers. For other `*Rules.kt` files the scanner also follows helpers. Static calls into compiled `*Kt` files follow the selected overload and class initializer so unrelated composables in that file do not count as dependencies. Unresolved calls retain the class-level check.
- The existing Settings ViewModel can delegate demo operations to `DemoDataSeeder`. The drag controller and its related classes retain only their listed Compose dependencies. The compiler-generated `StabilityInferred` annotation does not count as a platform dependency.
- Class references describe possible dependencies. Review reflection, external implementation details, other build variants and unconventional names separately.

## Refactoring guardrails
- Treat files above 500 lines as an architecture review trigger, not an automatic refactor requirement.
- Treat files above 800 lines as requiring an explicit cohesion or generated/fixture-data rationale in the PR.
- Treat files above 1,000 lines as refactor candidates unless they are cohesive domain engines, generated code, or fixture catalogs.
- Split classes that combine more than three unrelated responsibilities even when they are below the size thresholds.
- Keep ViewModels focused on flow combination, state exposure, and intent dispatch; extract pure rules, mappings, formatting, and validation into dedicated feature files.
- Keep composable route files focused on navigation, active UI state, and callbacks; extract sections, cards, dialogs, and pure presentation rules.
- Keep repositories focused on persistence and entity/domain mapping; keep multi-step writes in one explicit transaction coordinator.
- Do not suppress Detekt size or complexity rules without documenting why the file remains cohesive and what boundary would justify extraction.
- Add deterministic tests for every extracted pure rule, using fakes instead of mocks.
- Preserve Activity logging metadata and add assertions for state-changing behavior when refactoring mutation paths.
- Prefer small commits ordered as pure rules, components or coordinators, then cleanup and tests.
- Before merging a refactor, verify public APIs, navigation, schemas, logging metadata, localization, focused tests, quality checks, and `git diff --check`.

## Reviewing changes

`./hermes check` compares the candidate with the merge base, including untracked files. The `changes` step rejects added Kotlin or Java suppression annotations, suppression directives, XML tools ignores and new issue entries in analysis baseline XML. It counts occurrences per path, so moving suppressed code to a new file can require removing the exception. An unchanged exception does not establish that its scope is still appropriate.

Inspect `changes.log` in the run directory for all findings. `./hermes review` recomputes them and shows up to five. Added comments, analysis configuration edits, baseline edits, size thresholds and removed or changed test assertions need human review. Assertion locations marked `(base)` refer to the old revision. Compare the actual behavior and coverage, including any replacement assertions. The detector recognizes common Kotlin, Java and Python test patterns and cannot prove that an assertion is equivalent. Check custom helpers manually.

The size reminders use the final file length. Include the applicable rationale above in the PR description. The local check cannot verify that description.
