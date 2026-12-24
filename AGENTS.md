# AGENTS.md

Project-level conventions for Codex and similar agents.

## Kotlin/Compose style
- Avoid star imports from `Dimens`; import only the items in use (e.g., `import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingMd`).
- Do not use `Dimens.*` directly in code; reference imported names.
- Prefer explicit imports for `MaterialTheme` properties:
  - `import androidx.compose.material3.MaterialTheme.colorScheme`
  - `import androidx.compose.material3.MaterialTheme.typography`
  - `import androidx.compose.material3.MaterialTheme.shapes`
  Then reference `colorScheme`, `typography`, and `shapes` directly (no `MaterialTheme.`).
- Avoid hardcoded `dp` values in UI; add new sizes to `Dimens` and use named constants.
- Avoid hardcoded string tokens (including `""`, `"\n"`, and magic `testTag` strings). Use `AppConstants` or file-level constants.
- Avoid hardcoded category IDs or color IDs; rely on `CategoryDefaults` constants.
- Avoid hardcoded theme thresholds/blend values; use constants from `core/ui/theme/ThemeConstants.kt`.

## Architecture & data flow
- Follow UI → ViewModel → Repository boundaries; UI should not access Room or DataStore directly.
- ViewModels expose `StateFlow` via `stateIn` and `SharingStarted.WhileSubscribed`.

## Dependency injection
- Use Hilt for wiring; ViewModels use `@HiltViewModel` + `@Inject` constructor.
- Keep bindings in `core/di` or feature `di` packages.

## Persistence
- Use one Room version bump and one migration from the last released schema for all unreleased changes. Update that migration, its target schema and migration tests in place. Preserve released schemas and migration paths. Back up affected development databases before consolidating intermediate versions and verify the data afterward.
- Room is the source of truth for entities and DAOs; map `*Entity` ↔ domain models in the data layer.
- DataStore (Preferences) is only for settings (theme/language).
- Backup JSON compatibility is schema-driven: use `schemaVersion` as the import gate, keep versioned decoders (`BackupV1Decoder`, `BackupV2Decoder`, ...), and do not use `appVersion` to decide compatibility.
- For any backup export/import contract change (schema, decode, migration, validation), you must follow `docs/backup-compatibility-policy.md` and keep it updated in the same task.

## UI & resources
- Default new free-text fields (titles, descriptions and notes) to sentence capitalization. Use `DefaultTextFieldKeyboardOptions` and `capitalizedFirstCharacter()` on edits so pasted text also starts uppercase. Preserve the remaining casing and leave search queries and case-sensitive input unchanged.
- Compose + Material 3 only; no XML layouts.
- No hardcoded strings; use `StringProvider` for non-UI formatting/strings.
- When adding a string to `app/src/main/res/values/strings.xml`, add equivalent entries to all localized `values-*/strings.xml` files.
- Do not add English placeholder text in localized `values-*/strings.xml` files; provide proper translations for each locale.

## User actions
- Log user actions via `UserActionLogger` when state changes, using existing metadata keys.
- For any new user-facing state-changing feature, default to full Activity support in the same task:
  add/update `UserActionType`, emit logs in the ViewModel/use case, map titles/subtitles in Activity formatter, and add localized `activity_action_*` strings.
- If a new feature intentionally should not appear in Activity, state that explicitly in the PR/task notes instead of leaving it implicit.

## Testing
- Prefer fakes over mocks in unit tests.

## General
- Never use the `codex/` branch prefix. Use descriptive branch names such as `feat/session-notes-knowledge-base`.
- Keep changes minimal and consistent with existing patterns in the touched files.
- For new screens and feature shells, follow the established Hermes base for navigation, spacing, layout, surfaces, cards, dialogs, icons, and back behavior. Reuse the patterns already used by nearby screens instead of creating a new visual system or custom shell unless the task explicitly requires one.
- Avoid mass formatting changes unless explicitly requested.
- Do not define new data classes/enums/sealed classes inside ViewModels; place them in dedicated files in the feature package.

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

## Change safety
- If a change affects public APIs, navigation, or persisted data schemas, stop and ask before proceeding.
- If unsure about an architectural decision, present options instead of choosing.

## Assumptions
- Do not assume missing requirements; ask or state assumptions explicitly.
- Prefer TODO comments over speculative implementations.

## Testing
- Do not introduce new mocking frameworks.
- Follow existing test patterns in the module.

## Learning & existing codebase
- Maintain `LEARNING.md` as a living document.
  Update it incrementally as part of completing tasks, not as a separate or optional step.

- When working on existing code or architecture, append short learning notes to `LEARNING.md`
  explaining relevant decisions, trade-offs, or lessons uncovered during the task.

- Treat entries as post-hoc learning notes:
    - explain intent, trade-offs, and consequences
    - capture what was learned while changing or reading the code
    - avoid restating what the code does line by line

- If intent is not explicit in code, state assumptions clearly.
- Prefer teaching-oriented explanations over reference-style documentation.

- Do not wait for explicit requests to update `LEARNING.md` when meaningful learning occurs.

## Skills
Hermes-specific skills live in this repo under `docs/skills` so they stay versioned with the project conventions they enforce.

Open `docs/skills/README.md` for a short reminder of what each skill is for before using or updating one.

### Available skills
- `hermes-activity-logging-check`: Verify Hermes user-action and Activity timeline coverage for new state-changing features. Use when a feature changes persisted or user-visible state and must be represented end to end in action logging, formatter mappings, and localized Activity strings. (file: `docs/skills/hermes-activity-logging-check/SKILL.md`)
- `hermes-compose-guardrails`: Audit Hermes Compose and UI-layer changes for design-system and code-style guardrails. Use when editing composables, previews, UI tests, theme files, or any Kotlin UI code where spacing, theming, strings, or tags might drift from Hermes conventions. (file: `docs/skills/hermes-compose-guardrails/SKILL.md`)
- `hermes-localization-check`: Validate Hermes string resource changes across all locales and enforce translation consistency. Use when any `values*/strings.xml` file changes, when adding new UI copy, or when reviewing features that introduce new user-facing text. (file: `docs/skills/hermes-localization-check/SKILL.md`)
- `hermes-pr-review`: Review Hermes pull requests for behavioral regressions, architecture violations, and policy misses. Use for broad change review when you want severity-ordered findings covering architecture, persistence, localization, DI, and logging rules. (file: `docs/skills/hermes-pr-review/SKILL.md`)
- `hermes-test-gap-check`: Identify missing or weak automated test coverage for Hermes code changes and propose concrete fake-based tests. Use when reviewing a feature/refactor and you want a behavior-to-coverage map instead of a general review. (file: `docs/skills/hermes-test-gap-check/SKILL.md`)

### How to use skills
- Discovery: The skills above are the Hermes-owned skills for this repo. Their metadata and bodies live under `docs/skills/<skill-name>`.
- Trigger rules: If the user names a skill (with `$SkillName` or plain text) OR the task clearly matches a skill description above, use that skill for the turn.
- Context hygiene: Read `SKILL.md` first and only open extra files in the skill directory if the task needs them.
- Maintenance: When updating a Hermes skill, keep `SKILL.md` and `agents/openai.yaml` aligned and update `docs/skills/README.md` if the practical explanation changes.
