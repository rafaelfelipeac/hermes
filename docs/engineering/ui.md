# Hermes UI and resources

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

## UI & resources
- Default new free-text fields (titles, descriptions and notes) to sentence capitalization. Use `DefaultTextFieldKeyboardOptions` and `capitalizedFirstCharacter()` on edits so pasted text also starts uppercase. Preserve the remaining casing and leave search queries and case-sensitive input unchanged.
- Compose + Material 3 only; no XML layouts.
- No hardcoded strings; use `StringProvider` for non-UI formatting/strings.
- When adding a string to `app/src/main/res/values/strings.xml`, add equivalent entries to all localized `values-*/strings.xml` files.
- Do not add English placeholder text in localized `values-*/strings.xml` files; provide proper translations for each locale.

- For new screens and feature shells, follow the established Hermes base for navigation, spacing, layout, surfaces, cards, dialogs, icons, and back behavior. Reuse the patterns already used by nearby screens instead of creating a new visual system or custom shell unless the task explicitly requires one.
- Before adding UI, search nearby and shared components. Review affected callers, generated file ownership, visibility and DI scopes.

## Harness checks

`./hermes check` validates the default and localized `strings.xml` catalogs before Gradle. It checks keys, types, array length, plural forms and format arguments by index, type and count. Translations may reorder indexed arguments. Arabic has four existing quantity forms that spell out the count. Japanese requires only the other form. Inspect `localization.log` for changed translatable text matching the default. Shared names and terms need human judgment.

The architecture task parses Kotlin under `app/src` for dimension and theme access, literal dp and test tags. Production UI and presentation sources also get checks for literal copy, empty and newline tokens, named category IDs, color IDs and theme values. Test fixture content is exempt from the production copy and ID rules. See `architecture.log` for locations.

The parser recognizes explicit import aliases but does not resolve arbitrary wrappers or follow values across files. Review those cases and translation meaning manually. The parser uses compiler APIs pinned to the project Kotlin version. Recheck its fixtures during Kotlin upgrades.
