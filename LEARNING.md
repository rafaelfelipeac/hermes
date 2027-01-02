# LEARNING — Technical Notes & Decisions

This document exists to capture the reasoning behind the project as it evolves.
It focuses on intent, trade-offs, and lessons learned rather than code details.

---

Hermes is a weekly training planner for people who want a simple way to sketch a week, move things around, and keep going without feeling judged by an app. The core problem it solves is the gap between "I need a plan" and "life keeps changing." It gives you a light, editable week view so the plan can bend without breaking.

Core ideas:
- Weekly-first: the week is the main unit of thinking, like a whiteboard that shows the whole week at once. Days are slots, and there is an "unassigned" bucket for workouts that are not placed yet. This makes planning feel like arranging sticky notes rather than committing to rigid appointments.
- Offline-first: everything lives on the device. There is no account, no server, and no dependency on a network connection. The plan is always available, even if you are offline.
- Calm UX: the UI keeps states simple (planned, completed, rest) and treats rest days as first-class items. It avoids the "pushy coach" vibe; the tone is supportive and flexible.

Architectural choices and why they fit:
- The app keeps a clear flow from UI to view models to repositories, which helps keep UI concerns separate from persistence. This matters because the app is mostly about state changes (moving, editing, completing), and a clean flow keeps those transitions predictable.
- Local persistence uses a database for workouts and a lightweight preferences store for settings like theme and language. That split keeps the domain data durable while keeping small settings fast and simple.
- Reactive flows and state holders are used so the UI can react to changes without manual refresh logic. That matches the "drag it, see it" interaction style.
- User actions are logged locally and shown in an activity feed. This provides gentle feedback without turning into analytics or performance tracking.

What this project deliberately avoids:
- No accounts, no cloud sync, no server-side dependency. If that changes, it should be a deliberate decision, not a default.
- No heavy or competitive gamification. The tone is "supportive planner," not "performance tracker."
- No pressure-driven charts or streak mechanics that punish missed days. The focus is on weekly planning and easy rescheduling, not on scoring the user.

Assumptions made from the current code and README:
- The week starts on Monday, so "weekly-first" is anchored to that calendar view.
- A day can hold a rest day or workouts, but a rest day is treated as mutually exclusive with workouts for that day. This keeps the mental model simple and avoids mixed signals.

If future work adds light recognition (soft streaks, small trophies, gentle celebrations), it should stay opt-in and non-judgmental so it reinforces the calm, offline-first intent instead of undermining it.

Recent learnings:
- Weekly workout rows are a deliberate exception to the newer category-card rail pattern. On the Home planner, workouts behave more like calendar blocks than summary cards, so full category-color surfaces preserve fast board scanning while Events, Trophies, Records, and Challenges keep the calmer rail + neutral frame treatment.
- Challenge cards read calmer when category color is limited to identity surfaces (left rail and category chip) while progress uses the theme primary color. Target type still works best as a neutral chip beside category, while status color should be supplementary text instead of another saturated chip/bar system competing with the category.
- When a progress bar uses nested fill layers, the outer planned workload can be correct while the inner completion layer still renders from the top by default; explicitly bottom-aligning the inner layer preserves the intended "completion rises from the base" reading.
- Weekly completion charts are easier to read when the bar height encodes planned workload and the fill encodes completion; percent-only bars hide the fact that a 1/1 week and a 9/10 week are not the same kind of load.
- Weekly progress percentages are easy to misread when the planned workload changes week to week; showing the completed/planned count on every bar makes the percentage honest instead of implying equal effort across all weeks.
- Progress charts read much better when the debug seed spans more weeks and varies completion density across them; a long run of identical weeks makes the chart look decorative instead of informative.
- Debug seeding gets more useful when the week template itself varies, not just the completion profile; otherwise the chart can show different completion rates against nearly identical planned loads, which hides the kind of weekly shape changes that help validate the progress view.
- The weekly completion chart needs explicit vertical padding above, between, and below the count/bar/label rows; without that extra breathing room, the axis and labels collapse into the bars and the chart looks cramped even when the horizontal spacing is correct.
- For recent activity, the spacing before the timeline should live between the caption and the first item, not as top padding on the caption itself; keeping the text tight to the card while spacing the list preserves the expected reading order.
- Progress summary cards are a better handoff point when they deep-link into the existing app destinations: upcoming events should reopen the event editor, trophies should reopen the trophy detail, and recent activity should jump into the Activity screen instead of duplicating a new summary interaction.
- When a Compose screen starts rendering from a derived section list, give each section a stable key and make the older parallel state explicit as legacy. Anonymous lazy items can reuse the wrong slot when sections appear or disappear, and keeping both contracts alive without deprecation makes the migration look accidental instead of intentional.
- For list-based destinations opened from Progress, the useful handoff is "open the right screen + request focus for one item" rather than inventing a separate detail state. `bringIntoViewRequester` is enough for card/list surfaces, while the destination keeps its own selection logic and scroll state.
- When a requested workout needs a week jump first, split the request lifecycle into "date consumed" and "item consumed". Clearing the item ID too early can cancel the later auto-open even if the target week still needs to render first.
- For auto-opening workout and event details from Progress, consume the request only after the destination has already entered its edit state. Clearing the request inside the same focus effect that is trying to scroll can cancel the coroutine before the modal opens.
- Workout auto-open is more reliable when the screen owns the open step and the row only owns centering. A monotonic request token avoids Compose treating a repeated request as the same event, which matters when the user opens the same workout twice in a row.
- Single-step undo fits best as a ViewModel-scoped command snapshot, with a timeout job to clear stale actions so Snackbars do not linger across navigation.
- Restoring deleted workouts needs a repository-level insert that can accept full workout data (including completion/rest-day flags), keeping the UI layer free of Room-specific concerns.
- For undo snackbars, using an indefinite duration lets the ViewModel own dismissal timing so the UI does not cancel the prompt before the undo timeout expires.
- Undo snackbar copy needs rest-day-specific strings; adding new snackbar resources requires updating every localized `strings.xml`.
- Rest days are not completable; the ViewModel ignores completion toggles for rest-day items so undo and activity messaging stays consistent with the model.
- Undoing moves should normalize orders in the affected buckets to prevent duplicate sort indexes when new items are created during the undo window.
- Undoing deletes should also reindex affected buckets because new items can be added before undo, which otherwise leaves duplicate order values.
- When detekt flags ViewModel size, move pure helper routines (ordering normalization and action logging) to package-level functions so the ViewModel keeps orchestration responsibilities without losing behavior.
- Week-level replace flows are safer when implemented as `delete target -> copy source placements`, while undo stores a full pre-replace snapshot and restores it with explicit week deletion first; this guarantees exact rollback without residual copied items.
- One-off informational snackbars (like “nothing to copy”) work better as a dedicated `SharedFlow` event channel, while undo continues as stateful data with timeout semantics.
- Week-level features need dedicated `UserActionType` entries (including undo variants) if they should appear in Activity; relying only on week subtitles without explicit action titles makes the feed fall back to generic messaging.
- Compose UI tests that only render composables should use `createComposeRule()` so the test activity provided by `ui-test-manifest` is used; relying on `createAndroidComposeRule<ComponentActivity>()` can leave tests without a launched activity and no compose root.
- Keeping `WeeklyTrainingViewModel` under detekt’s function count is easiest by moving pure helper logic (like post-restore list assembly) to file-level functions that depend only on repositories and mappers.
- For long undo flows, extracting restore/normalization steps into shared helper functions keeps ViewModel methods short without hiding behavior behind mocks.
- Copying a week should be a single Room transaction (delete + insert) to avoid leaving a week empty if a copy fails mid-flight.
- When undo restores also adjust other rows, re-fetch the week before normalization so ordering uses the post-mutation state.
- Copy-replace confirmation should rely on a “week loaded” signal, not an empty UI list, to avoid skipping warnings during initial load or week transitions.
- Category seeding is easier to keep localized when it runs in a domain-level seeder (using `StringProvider`) after Room migrations add the schema; the seeder can also ensure `Uncategorized` exists and backfill null category IDs without hardcoding names in SQL.
- When a new settings sub-screen is needed but there is no nav graph, a lightweight route flag passed through the app shell keeps navigation simple while allowing deep links like “Manage categories” to jump directly into the settings subsection.
- We kept the workout data model field as `type`, but updated UI copy to call it “Title” so UX wording can evolve without forcing a data migration or API rename.
- Reordering the workout row to show category chip first, then title as bold body text, keeps category scanning consistent while making the title feel more like primary content.
- Day indicators now carry both the last workout (for color) and an aggregate completion flag, so the header can show a completion mark without losing the existing color logic.
- When the day indicator wraps the weekday letter, the indicator color should be nudged darker in light theme and lighter in dark theme to keep the letter + check readable without changing the category palette itself.
- Rest day visuals should reuse the same elevated surface color and `onSurfaceVariant` content color as activity/settings cards, keeping rest days muted while matching the app’s card language.
- To return users from a settings sub-screen back into an in-progress dialog, capture the dialog draft before navigation and replay it on return instead of relying on composable-local state.
- Restoring starter categories should only insert missing defaults (by their seeded IDs) so custom categories and user edits remain intact; logging a dedicated user action keeps Activity consistent.
- Moving Settings options into reusable detail screens reduces the main screen to navigable rows while keeping option cards consistent across Theme, Language, and Categories.
- Settings now uses a shared info-row pattern for feedback/rating actions, keeping card visuals consistent while routing to external intents.
- XML string resources must escape `<`, `>`, and `&` (e.g., week navigation chevrons and “A & B” labels), otherwise resource merging fails at build time.
- Email intents are more reliable when subject/body are placed in the `mailto:` URI query parameters and mirrored in extras; some mail clients ignore extras for `ACTION_SENDTO`.
- To keep system categories localized without overwriting user edits, only rename a system category on language change when its current name still matches the previous locale’s default; use `StringProvider.getForLanguage` to fetch the target locale string without switching the app language.
- Restoring default categories should also resync system category colors and localized names after inserts, so seeded defaults stay consistent while user categories remain untouched.
- Activity feed subtitles read clearer when changed values and day labels are consistently quoted, and category-name edits can rely on the subtitle rather than repeating the category label in the action title.
- Category help dialogs should live in the screen that owns the feature, with localized strings added alongside other category copy to keep UX guidance consistent across locales.
- Reselecting a bottom-nav destination can be used to reset nested UI state; for Settings, routing the tab click to `SettingsRoute.MAIN` provides a simple “return to root” behavior without adding a separate nav stack.
- The app window background should match the Compose theme background (including night overrides) to avoid a light/dark flash between the splash and first composable render.
- Skipping the initial language-apply pass avoids an extra Activity recreation on cold start; apply only after the first language value change to reduce launch flicker.
- Gating the main content behind a loading indicator avoids showing an empty state briefly before the first data load.
- Reusing `TitleChip` for Add Workout dropdown options keeps category label+color semantics aligned with Categories and weekly list surfaces, reducing visual drift between “manage” and “select” flows.
- In Add Workout, preserving `null` category selection lets the field clearly show “Uncategorized” as the default state until the user explicitly picks a category.
- For this category picker, keeping `TitleChip` in the `prefix` slot and binding a non-empty field value makes the selected/default category visible consistently; the text value itself can stay visually hidden while the chip carries the UI.
- In dropdown affordances that jump to a management flow, matching the action text color to existing primary-text actions (like “Restore defaults”) improves visual consistency across category-related entry points.
- Activity subtitles should fall back to a single category label when only one category name is available, so create and category-change actions still surface category info even with partial metadata.
- Text-entry capitalization is safest when it is centralized at the shared UI boundary. Hermes now keeps one default keyboard option for editable text fields and applies the same first-character normalization to typed, pasted, and initial dialog text instead of relying only on the soft keyboard.
- Progress weekly summaries work best when workouts and race events share the same planned-item unit across the summary, next focus and category mix. Rest, busy and sick entries still belong outside the totals, and the surrounding copy needs to say planned items so the metric matches what it measures.
- Progress card copy should be utilitarian instead of conversational. Short labels like "On track" and "Heaviest week in the last 8 weeks" read cleaner than motivational sentences, especially when the same text needs to survive across every localized string file.
- Progress section titles should describe the data being shown, not the source of the data. Once the mix card started including race events too, "Category mix" read more honestly than "Training mix" because the chart is about category share, not training-only share.
- When activity rows show week + category info, put the category subtitle on its own line so the week label stays visually distinct.
- Centralizing category IDs/color IDs and shared theme thresholds in constants reduces hardcoded strings/numbers and keeps UI contrast logic consistent across screens.
- Keeping entity/domain mappers in a dedicated data-layer file keeps repositories focused on orchestration while still making mapping helpers easy to reuse.
- Pulling ad-hoc dp values into `Dimens` keeps sizing consistent and makes future layout tweaks centralized.
- When a dialog can navigate to a management flow that mutates its backing list, revalidate the selected ID on return and defensively normalize IDs again in the ViewModel to avoid persisting stale references.
- If a “restore defaults” action can mutate existing rows (names/colors), log the action whenever any of those updates happen, not only when new rows are added, to keep Activity history complete.
- Keeping locale files in sync with `values/strings.xml` includes adding non-translatable URL/intent templates so the key set matches across locales.
- Typed `menuAnchor` APIs in Material3 require a newer Compose BOM; pinning the BOM to a release that includes Material3 ≥ 1.4.0 avoids unresolved reference errors.
- For async settings actions like seeding demo data, emit a one-shot event from the ViewModel and show UI feedback only after completion so the toast reflects actual state.
- Feature specs must be anchored to the current migration chain and data model (for example, categories added in DB v2) before proposing new schema changes; otherwise implementation plans drift from real integration points and underestimate compatibility work.
- For large cross-cutting features (DB + domain + DnD + UI + settings + activity), defining explicit work-package dependencies up front reduces churn and avoids implementing UI policies before the persistence and ordering contracts stabilize.
- Introducing a new cross-cutting event model is safer when added in an additive first step (`eventType`/`timeSlot` + migration) while keeping legacy behavior (`isRestDay`) temporarily intact; this keeps the app compiling and allows UI/business-rule refactors to happen in smaller, verifiable increments.
- During a gradual migration from boolean-type flags to enums, importing enum entries with names that also exist in other enums (for example `WORKOUT`) causes subtle comparisons against the wrong type; using explicit aliases keeps behavior clear and compile-safe.
- Wiring a new settings policy is most stable when it follows the same flow as existing theme/language settings (DataStore key -> repository flow/default -> viewmodel state -> dedicated detail route); this avoids one-off state holders and keeps navigation consistent.
- [Superseded fallback] Enabling slot-aware drag-and-drop incrementally can be done without a full section-key rewrite by deriving slot from drop position within each day section (top/middle/bottom thirds) and reusing existing day-level hit testing; treat this as temporary only when per-slot bounds are unavailable.
- Reusing existing non-workout action types in Activity while adding explicit `UserActionEntityType` values (`BUSY`, `SICK`) keeps analytics/action history backward-compatible and still allows user-facing copy to be specific per event kind.
- For conversion actions, logging `entityType` from the source event when converting to workout preserves semantic context in Activity titles (for example, "busy to workout" vs generic rest-day wording).
- WeeklyTraining tests that assert update/complete behavior must seed matching workouts in `state` first; current ViewModel guards intentionally no-op when the target item is missing from the loaded week.
- Slot headers in weekly planning read better as elevated `Surface` blocks (same shape/tonal elevation used by Activity and Settings cards), because they introduce a clear visual layer for morning/afternoon/night without changing row behavior.
- For slot-mode readability, wrapping each turno as a single surface block (header + rows together) communicates grouping better than styling only the header, especially when multiple events exist in one day.
- Non-workout weekly rows can reuse the weekly divider visual language by applying a `1.dp` `outlineVariant` border; this adds separation for rest/busy/sick items without introducing a new color token.
- If non-workout rows need stronger separation, setting both border and background to `outlineVariant` creates a high-contrast “status block” style while still reusing existing theme tokens.
- Drag/ghost handling in a parent `awaitPointerEventScope` should track a stable `PointerId` for the active drag; using `event.changes.firstOrNull()` can bind ghost movement/drop to a different finger or pointer change.
- A live drop-preview badge (computed with the same helper used by final drop) reduces perceived slot mismatch because users see the exact interpreted destination before release.
- To avoid “preview says #N but drop lands at #N+1”, commit drop using the last live preview snapshot instead of recomputing on pointer-up; this keeps final placement aligned with what the user just saw.
- Drop preview affordances can reuse workout category accent as border color, giving immediate visual continuity between dragged item and landing hint.
- In slot mode, highlighting the currently targeted slot card from live drop preview state (instead of pointer math duplicated in UI) keeps drag feedback accurate and avoids desync between visual hint and drop behavior.
- Running lint’s `UnusedResources` check before cleanup is a safe way to prune legacy starter assets (old Material color swatches, unused launcher drawables, and stale strings) without guessing references.
- Grouping related planner settings under the Workouts section (Categories + Slot mode) reduces top-level fragmentation and makes weekly-planning controls easier to discover.
- Reusing a shared detail-header pattern with an optional top-right help action keeps Settings sub-screens aligned with Categories-style discoverability while avoiding per-screen header duplication.
- For help dialogs, storing paragraph breaks directly in localized `strings.xml` (`\n\n`) keeps copy layout controlled by translators and avoids hardcoded line-break logic in composables.
- Reusing identical header spacing (`start/end` padding + right-aligned help action) across Settings and Categories improves scan consistency and keeps navigation affordances in predictable positions.
- Main settings navigation labels should stay stable (feature name) rather than reflecting current selected value when the row navigates to a detail screen; it reads clearer for discovery.
- When UI tests need to assert on composable test tags, keeping tag constants `internal` (instead of private) avoids hardcoded strings while staying scoped to the module.
- Moving undo workflow helpers (reorder/delete/replace) into shared helper files keeps `WeeklyTrainingViewModel` under detekt size thresholds without changing behavior.
- Reorder vs move logging for weekly events should treat time-slot changes as moves (even on the same day), otherwise Activity history can misleadingly show a reorder while the item actually changed turno.
- For multi-locale feature rollouts, audit newly added keys by diffing localized values against base (`values/`) to catch accidental English fallbacks (for example, newly added action labels).
- For planner action labels, concise verb+noun copy (for example, "Add rest" / "Adicionar descanso") localizes better than literal event-day phrasing and remains clear in both full-day and slot contexts.
- Keeping related localized action keys grouped together in each `values-*/strings.xml` makes cross-locale review simpler and reduces misses when copy changes for the same feature.
- Event-type icon mapping should be centralized and reused across list rows and day indicators; otherwise new event types stay visually inconsistent even when action menus are already updated.
- In Compose drag rows, avoid `pointerInput(Unit)` when row identity can change; keying pointer input by stable item ID prevents stale drag callbacks from selecting a previous item after recomposition/reordering.
- Day-header indicator selection cannot rely on raw `order` when slot mode exists, because order is scoped per slot; use visual ordering `(slot rank, order)` to reflect the actual last item shown in the day.
- Calendar non-workout indicators should receive the same non-workout background token used in rows (`outlineVariant`) to avoid color drift between header and list.
- Day indicator ownership should prioritize workouts over non-workout events on mixed days, even if a non-workout is later in slot/order; users read the top indicator primarily as training status when training exists.
- Read-only date fields in dialogs should be made clickable directly instead of layering a full-size overlay; that keeps AlertDialog content compact and avoids accidental height explosions.
- Events screen feedback can reuse the app’s existing activity copy, but the snackbar itself works best as a local screen-scoped flow emitted by the ViewModel after persistence succeeds.
- Weekly planner section headers read clearer when the weekday and day-of-month are shown together, which removes the ambiguity that led to date-only questions from users without cluttering the top calendar.
- For same-slot/same-order ties, day indicator ownership must include source-list index as final tiebreaker to match the last visually rendered workout, otherwise the header can pick the wrong color owner.
- Header indicator icon alignment should share the same bottom offset across completed and non-workout states; mixing bottom-only and vertical padding creates visible jitter between days.
- Even when resource keys remain legacy (`*_rest_day`), user-facing copy can and should evolve to new product terminology (for example, "rest event") across dialogs and activity logs in all locales to keep language consistent.
- For destructive confirm actions in event-specific dialogs, a generic confirm label (for example, "Delete") improves button clarity while keeping event context in title/body copy.
- Undo toast copy should derive from concrete `eventType` (not legacy booleans like `isRestDay`) to avoid collapsing busy/sick into rest messaging for move/delete actions.
- Option labels and help copy should use the same localized term for policies (for example, "Automático") to avoid mixed-language UI in settings detail screens.
- In pt-BR, slot settings copy reads more naturally as the feature concept ("Divisão do dia") than a literal technical label ("modo por turnos"); updating title, help text, option label, and activity action together keeps terminology consistent across Settings and Activity history.
- For Detekt compliance in formatter-heavy files, a targeted suppression for size (`LargeClass`) plus small refactors for rule-specific findings (`ReturnCount`, import ordering, max line length) is a low-risk cleanup path that keeps behavior unchanged while restoring CI signal.
- For activity/log enums with persisted string values, introducing a new canonical enum entry (e.g., `REST`) while keeping the legacy one (`REST_DAY`) as a compatibility fallback allows terminology cleanup without breaking old history records.
- Demo/debug seed data should mirror current feature semantics (eventType + timeSlot + slot-mode activity metadata), otherwise manual QA can pass on stale fixtures while real Activity/weekly UI paths remain underexercised.
- Slot-aware drag/drop should use measured per-slot card bounds for hit-testing; splitting the full-day section into equal thirds drifts when slot card heights differ and can place drops into the wrong turno.
- Migration note: if any path still uses thirds-based slot inference, migrate it to measured per-slot card bounds and keep thirds only as a defensive fallback.
- UI status/preview labels in Compose should be built from localized format strings (not inline separators like `|` and `#`) so punctuation/order can vary per locale without code changes.
- For icon-only affordances in Compose, prefer `Surface(onClick=...)` over nested `Box.clickable`: it provides button semantics and contained ripple, while keeping accessibility touch target (48dp) independent from glyph size (22dp).
- Distinguishing non-workout actions by event type at the `UserActionType` level (busy/sick/rest) improves analytics fidelity while preserving backward-compatible formatter behavior via shared resource mapping by entity type.
- When logging contracts add `entityId` for undo actions, unit tests that verify logger calls must assert the concrete ID (for example, `weekStartDate.toEpochDay()`) instead of `null`.
- For debug-only seeders, keep thrown exception message templates in shared constants (instead of inline literals) so static checks and wording updates remain centralized.
- For localized BUSY terminology, keep the same noun across add-label, status label, delete copy, and activity strings per locale to avoid mixed concepts in the same UI flow.
- Slot label translations should preserve the exact day-part semantics (`morning`/`afternoon`/`night`), otherwise drag/drop grouping language and settings help can become ambiguous.
- When a locale changes the slot day-part noun (e.g., `night`), update both the slot label key and help-body copy that enumerates slot names to keep terminology aligned.
- Demo activity seed builders should keep metadata parity across workout actions (create/move/complete), including optional slot keys, so Activity replay and formatter paths are exercised consistently.
- After slot-label translation updates in a locale, re-check help-body copy in the same locale (`settings_slot_mode_help_body`) to avoid stale day-part wording.
- For localized activity strings with `%1$s` workout placeholders, keep placeholder ordering consistent within each locale file; mixed `%1$s` position creates uneven grammar in logs.
- In locale files, conversion action keys for the same pattern (workout -> rest/busy/sick) should share the same sentence structure so Activity entries feel coherent when compared side by side.
- For compact icon-only help actions, keep a shared glyph-size token and apply it consistently across screens; otherwise the same `?` action appears visually inconsistent between Settings/Categories/Weekly.
- If the help affordance feels oversized, prefer tuning the container token (`HelpIconSize`) while keeping glyph token stable; that preserves icon legibility and only changes visual prominence.
- For offline JSON backup/restore, workouts alone are insufficient in this app model; categories and user action rows are part of the minimal consistent snapshot because workouts reference category IDs and Activity depends on persisted action records.
- A replace-style import is safest when executed in a single Room transaction across all tables involved in reconstruction (workouts, categories, user_actions), with settings applied only after DB replacement succeeds.
- User-visible data portability actions (backup export/import) should be logged as explicit `UserActionType` entries so Activity history captures maintenance operations, not only planner edits.
- In Settings, grouping data portability under a single `Backup` detail screen (with contextual help and last export/import timestamps) keeps the main page cleaner while preserving discoverability.
- Keeping backup domain types one top-level type per file (`Snapshot`, records, decode error/result, import error/result) reduced cross-file churn during review and makes future model/schema changes easier to isolate.
- Backup validation should avoid magic weekday ranges; deriving valid bounds from `DayOfWeek.MONDAY.value..DayOfWeek.SUNDAY.value` keeps ISO weekday assumptions explicit and prevents hidden drift if related code evolves.
- Backup file naming is easier to maintain when prefix/separator tokens are centralized constants (`hermes-backup-`, `:`, `-`) instead of inline string literals in UI helpers.
- For feature-local logging text (for example, Settings intent-launch failures), file-level constants are preferable to global `AppConstants`; this keeps global constants focused on shared cross-feature tokens while still avoiding inline literals.
- If a file contains a top-level enum with the same name as a composable (`DayIndicator`), verify real call sites; in this case only the composable was used, so removing the unused enum reduced naming ambiguity.
- For replace-import confirmation in Settings, using `state.value` can under-read settings when the `StateFlow` is `WhileSubscribed`; querying repository flows with `first()` avoids false negatives when no collector is active.
- Backup action logging is more useful when emitted for both success and failure paths with explicit metadata keys (`result`, `failure_reason`, schema and counts), instead of logging only successful actions.
- For SAF-based backup destinations, persist a user-selected tree URI and write exports directly into that selected folder; do not auto-create app-owned nested subfolders because that hides the real save location from users.
- Export action logging should happen after the final destination write outcome (folder or Save As), not when JSON serialization succeeds, otherwise Activity can report false-positive export success.
- When combining more than five Flows in Settings state, prefer composing two `combine` calls (base state + extra flow) to avoid vararg-array combine type inference regressions.
- In formatter-heavy classes, moving cross-cutting fallback mappings into focused helpers is an easy way to stay under Detekt complexity thresholds without changing output behavior.
- For user-selected SAF backup destinations, avoid silently creating app-owned nested folders; writing directly to the selected tree keeps behavior predictable and reduces confusion about where files are saved.
- When backup-folder behavior changes, update `settings_backup_folder_selected` copy across all locales in the same task so UI text stays truthful (for example, removing stale `(Hermes/Backup)` hints).
- For long-lived backup support, keep decode logic versioned by schema (`BackupV1Decoder`, `BackupV2Decoder`, ...) and route by `schemaVersion`; this avoids coupling compatibility decisions to app release versions.
- Feature-specific docs are only effective if linked from `AGENTS.md`; adding a mandatory reference there turns docs from passive notes into active implementation constraints.
- In backup decoders, avoid `jsonArray/jsonObject/jsonPrimitive` direct access for optional or user-provided nodes; safe casts (`as?`) let malformed payloads map to `INVALID_FIELD_VALUE`/`MISSING_REQUIRED_SECTION` instead of throwing.
- Under a stable backup schema, `userActions` enum strings should be treated as forward-compatible payload data (stored as raw text), not hard-validated against the current app enums; otherwise newer-app backups can be rejected unnecessarily.
- In replace-import flows where core DB data commits inside a Room transaction but settings are applied separately, settings restore failures should be non-fatal and explicitly logged; failing the whole import after commit creates misleading error semantics.
- In ViewModel operation logging, post-success side effects (stats/timestamps) should be isolated with `runCatching`; they can enrich metadata but must not flip a successful export/import into failure or block the action log write.
- For cleanup flows that can be triggered by system state (for example, inaccessible persisted URI), expose an explicit `logUserAction` flag in ViewModel commands so only user-initiated actions appear in Activity history.
- Release prep in Hermes stays consistent when the changelog section and app module version fields are updated together (`CHANGELOG.md` + `appVersionCode`/`appVersionName` in `app/build.gradle.kts`), using git tags (e.g., `v1.3.0`) as the boundary for summarizing changes.
- For public-facing release surfaces (Play Store/README), backup notes read better with user-task wording ("export/import data", "choose default backup folder") instead of internal terms like schema compatibility.
- Release notes in Settings are version-gated by `appVersionName`, so a new app release needs the changelog, version fields, and `ReleaseNotes.kt` mapping updated together or the shipped build will quietly lose its in-app release note entry.
- Supporting non-Monday starts in Hermes requires distinguishing display-week boundaries from storage-week keys; with `weekStartDate + dayOfWeek` persistence, display weeks can span multiple storage buckets.
- For cross-boundary drag/reorder correctness, write operations must persist both `weekStartDate` and `dayOfWeek` together; updating only `dayOfWeek` is insufficient once display ordering is configurable.
- When settings state grows beyond five flows, split composition into staged `combine` calls to avoid Kotlin vararg-flow inference issues.
- New state-changing settings should ship end-to-end with Activity coverage (`UserActionType`, logger emission, formatter label mapping, and localized `activity_action_*` strings) in the same task.
- For oversized Compose screens, keep the route/state orchestration in one file and move feature-specific UI blocks (for example, backup/detail-route screens and reusable rows/cards) into package-local files; this reduces cognitive load without changing navigation behavior.
- A pragmatic split for Settings-like screens is: orchestration + launchers in `*Screen.kt`, reusable primitives in `*CommonComponents.kt`, and route-specific content in focused files; this keeps previews/tests stable while shrinking review surface.
- For display weeks that can span two storage buckets, copy/undo operations should target only workouts inside the 7-day display window (not whole canonical weeks), otherwise non-window data can be unintentionally replaced.
- For cross-boundary display weeks, unassigned/TBD items should be anchored to one canonical storage week (for example, the selected-date bucket); otherwise the UI can merge unrelated unassigned items from two storage weeks.
- Challenge screens read cleaner when empty states are centered against the full screen, the category picker normalizes `Uncategorized` to a single shared option, progress hierarchy is collapsed into one Today section, and long history lists reserve bottom padding for the FAB so the last row stays reachable.
- Drag/drop moves into TBD must also rewrite `weekStartDate` into the active unassigned bucket; keeping the old storage week can make the item disappear immediately under cross-bucket filtering.
- In Compose screens with app-level language overrides, user-visible date/time formatting should use `LocalConfiguration`/resources locale instead of `Locale.getDefault()` so formatting matches the selected app language.
- Material3 `DatePicker` on this Android runtime did not honor the locale-based week-start override in the rendered grid, even though the `Locale` itself carried the correct `fw` keyword. The working fix was to patch the internal `DatePickerState` calendar model and then force the displayed month to recompute so the cached month offset matched the new first day.
- Release builds can still make reflection tricky because R8 can rename private fields, but the decisive issue here was the cached month offset: changing `firstDayOfWeek` alone was not enough until `displayedMonthMillis` was reassigned.
- In fallback export flows (folder -> Save As), avoid logging folder success before Save As completion; keep fallback correlation state and log folder attempt as not configured or defer final success to picker callback outcome.
- In `stateIn` initial values for settings-dependent ViewModels, avoid hardcoded defaults when repository exposes `initial*` helpers; mismatched initial values can cause one-frame UI inconsistency before reactive flows emit.
- For settings units that live in DataStore flows, keeping `SettingsState` defaults aligned with repository defaults (`km`, `min/km`, `kg`) gives tests and first-frame state a stable pristine baseline while the reactive flows attach.
- In `SettingsViewModelTest`, a shared `createSettingsRepository()` fixture is worth keeping once settings state expands; centralizing the repository contract avoids repetitive mock wiring and makes new settings fields much less likely to break unrelated assertions.
- For copy/replace flows that touch multiple rows, keep orchestration in repository/DAO and execute delete+insert in one Room transaction; ViewModels should call a single repository operation to avoid partial-state writes.
- Treat an unset theme preference as `SYSTEM`, not as a resolved light/dark snapshot; otherwise first-run behavior stops following OS theme changes and clean-state detection becomes inconsistent.
- Backup schema changes need explicit versioning even for additive settings fields like `weekStartDay`; keeping v1 decode behavior intact avoids breaking older exports while letting overwrite prompts match what backup actually restores.
- Keeping feature-specific query/DTO models in dedicated files (instead of inside ViewModels) helps enforce Hermes architecture rules and keeps ViewModel files focused on orchestration/state transitions.
- When `LargeClass` hits a long test suite, splitting by behavior-focused test classes and moving shared fixtures/builders into a dedicated `*TestSupport.kt` file clears detekt without reducing test coverage.
- For `LongMethod` in tests, extracting verbose fixture lists into focused helper builders keeps assertions readable and resolves detekt limits with minimal behavior risk.
- For detekt `ReturnCount` on small decision helpers, collapsing guard clauses into a named boolean (`allCompletedAfterToggle`) preserves intent while meeting the return limit cleanly.
- Import-order checks in this project expect regular imports first and `java/javax` grouped at the end; moving alias usages out of import lists (use explicit `EventType.WORKOUT`) avoids fragile ordering violations.
- For ongoing large ViewModel migrations, targeted detekt suppressions (`LargeClass`, `LongMethod`) can be used as a tactical bridge while extracting logic incrementally; pair this with helper refactors that collapse guard returns into a single boolean expression to satisfy `ReturnCount`.
- In weekly copy/replace repository paths, avoid `Workout::toEntity` for bulk replacement inserts because it can preserve source row identity/state; rebuild normalized `WorkoutEntity` rows (fresh PK, `isCompleted=false`, rest-day field normalization) while preserving the computed target storage week per item.
- For weekly-header progress features, keeping summary metrics as pure derived state from `WeeklyTrainingState.workouts` avoids unnecessary repository/schema changes and keeps week-switch behavior naturally consistent with existing state flows.
- Read-only UI insights (summary/progress) do not require new Activity actions; explicitly documenting that exclusion prevents accidental logging-scope creep in implementation.
- Challenge categories needed coordinated changes across persistence, backup schema, and activity formatting: once the model gained nullable `categoryId`, the backup contract had to move in lockstep so old exports still import uncategorized and new exports can validate references safely.
- HorizontalPager is the right fit for the active/archived challenge tabs because it keeps click selection and swipe gestures on the same source of truth; without that synchronization, the selected tab state and the visible page drift apart quickly.
- Making challenge history rows open the existing progress dialog directly is cleaner than keeping a separate inline edit control. The row itself becomes the affordance, which removes duplicate actions and matches the editing pattern used elsewhere in the app.
- Challenge data works best when the quantity scale, calculator, and backup codec all agree on the same integer representation. Once the domain stores scaled `Long` values, the ViewModel can validate and format without ever reintroducing floating-point drift.
- A nested Browse destination can own its own route stack without changing the app shell: the outer shell only needs to know whether Browse is at root, while the feature screen manages detail/editor/archive back behavior internally.
- For new feature entry points that are hidden behind Browse, the simplest contract is a Browse card plus a feature-local screen. That keeps the top-level navigation count stable and avoids creating another persistent app tab for a feature that already belongs in Browse.
- Pure timing flows matter for date-sensitive state. Recomputing challenge summaries from a `Clock`-backed midnight ticker keeps "today" logic honest without forcing manual refresh hooks through the screen tree.
- For weekly summary readability, expanding metrics (rest + busy + sick) still works when enforced as a single-line summary and paired with a zero-workout guard that hides the entire summary/progress block to avoid low-signal empty-state noise.
- Weekly status summaries become easier to scan when split by intent across two lines (plan/completion first, non-workout context second) instead of forcing all counters into one dense line.
- Personal Records needed its own recency selector instead of reusing the history orderer. Best-first sorting is useful for the current PR display, but prefill should come from the latest entry by date/creation time so a new result starts from the user's last logged value instead of the mathematically best one.
- When a result can switch between compatible units, the safest UX is to keep the stored value/unit intact until the user explicitly changes the unit picker and convert only the in-progress draft. That preserves edit behavior, keeps historical entries stable, and makes settings-driven defaults predictable.
- New stateful feature surfaces should stay end-to-end complete: the new PR "set current" action now has its own user-action type, activity formatting, and trophy family coverage instead of collapsing into a generic family update. That keeps the activity feed honest and gives the feature a clear reward track.
- Browse works better when a persisted tracking area and a utility tool are separate destinations. Personal Records can stay category-first with the shelf and current-best state derived from stored families + entries, while Pace Calculator stays stateless and lightweight.
- When a screen needs both a shelf and a detail view, keeping the detail selection local to the composable and deriving the summary from repository state keeps the UI predictable without adding extra persistence just for navigation.
- Unit preferences work best when they stay separate from feature-specific defaults: the user chooses app-wide distance, pace, and weight conventions, but record families still own their own unit so the UI can stay flexible without losing comparison semantics.
- Personal Records read more naturally as a family-with-history model than as a single mutable value. Keeping the family as the shelf item and the entries as the timeline makes "current best" a derived view instead of a destructive overwrite.
- For multi-metric weekly summaries, composing secondary labels from per-metric localized tokens (and omitting zero-value tokens) keeps the line concise and avoids low-signal text like "0 sick".
- Weekly completion celebrations should trigger only on state transition (not-all-complete -> all-complete) using current in-memory week state, otherwise repeated completion toggles can spam celebratory messages.
- Release versioning stays easy to reason about when the app version, changelog header, and in-app release-notes lookup move together; if any of those drift, the tag workflow still works but users lose either release notes or the correct shipped version label.
- Demo data seeding stays easier to reason about when the orchestrator owns transaction order and the feature seeders own only the fixtures for their domain; that keeps cross-feature dependencies visible without forcing UI code to know about debug data shape.
- Completed trophy activity entries are a useful reminder that not every log reference must point to a persisted entity table. Some seeds intentionally model coherent activity history first, so the test contract should validate internal log consistency and importability instead of assuming every synthetic activity ID exists in the data snapshot.
- When completion and celebration feedback share one SnackbarHost, route celebration through the same undo message state (for example, `CompletedWeek`) instead of a parallel snackbar event; this preserves app snackbar patterns and avoids message replacement races.
- Week-level milestones that are derived from multiple item completions (for example, "all workouts completed") should be logged as their own `UserActionType` on `WEEK` entities so Activity timeline distinguishes milestone completion from single-workout completion events.
- For rapid back-to-back completion toggles, deriving week-complete milestones from an optimistic snapshot (state + pending local completion intents) avoids stale-flow races where the second toggle still reads old `isCompleted` values.
- For localized count-bearing UI copy in Compose, migrate `"%d ..."` strings to `<plurals>` and call `pluralStringResource`; this prevents incorrect grammar in non-English locales and keeps androidTest assertions aligned via `getQuantityString`.
- In completion toggles with optimistic pending overrides, compute "previous" state from the pending-adjusted snapshot and short-circuit no-op transitions; this avoids duplicate logs/snackbars when UI taps race with flow refresh.
- For summary lines that display two independent counts in one sentence, avoid pluralizing the whole sentence by a single quantity key; use a neutral `string` template (or separate per-count fragments) instead.
- Release prep after feature merges is safer when commit-scope changes are reflected in three places together: `appVersionName/appVersionCode`, changelog release section, and README feature bullets, so store-facing docs stay aligned with shipped behavior.
- For Hermes release notes, using the last git tag as the changelog boundary keeps the public `CHANGELOG.md` focused on shipped user-facing work, while README updates should only reflect capabilities that are actually in that release.
- Repo-local skills are easier to trust and maintain in Hermes than machine-local installs because the trigger descriptions, review checklists, and UI metadata evolve in the same commit history as the conventions they enforce.
- Hermes review skills drift most easily around backup compatibility because that rule is split between `AGENTS.md` and `docs/backup-compatibility-policy.md`; the broad review skill should mention both, not just generic persistence checks.
- Fixed-header Compose screens stay easier to reason about when the header owns navigation and the body owns scrolling. That split makes IME clearance and bottom reachability explicit instead of relying on one large scroll container to do both jobs.
- Compact calculator forms are more robust when compound inputs switch from inline rows to stacked fields under a named breakpoint. That preserves localized labels and prevents a narrow viewport from turning the layout into compressed, unreadable controls.
- Resource parity checks in Hermes should include non-translatable keys too; settings URL/mailto helpers may not need translation, but missing them in localized files still breaks the project rule that every `values/strings.xml` addition propagates across locales.
- If a helper parameter bundle grows into a named data class for a ViewModel workflow, move it into its own feature file rather than leaving it in `*ViewModel*.kt` helpers; that keeps the policy boundary clear without changing call sites.
- The localization skill should treat any `values*/strings.xml` edit as a review trigger, not just base-file edits; otherwise locale-only fixes can bypass placeholder and regression checks that still matter.
- A whole-project audit showed that Hermes is past the point where package names can be treated as informal: `core` should stay foundational, while feature-specific weekly UI, preview data, debug scenarios, and cross-feature workflows need clearer homes. The most valuable next refactors are boundary cleanup and workflow extraction, not a broad module split.
- Research-only mapping is useful while feature work is in flight: it separates architectural understanding from implementation pressure. For Hermes, the next useful docs are dependency direction, weekly workflow decomposition, Activity formatter coverage, fake-test migration, and UI split maps; those can be written before any refactor branch starts.
- Personal Records fit Hermes best as a Browse-era feature rather than a top-level tab: they are useful reflection tools, but less frequent than Week, Progress, and Events. A Running Pace Calculator can live inside the same destination at first, and only deserves its own Browse card if it proves frequent enough.
- Race prep checklists and training context tags should stay separate concepts: checklist items are concrete tasks tied to an event, while notes/tags explain constraints around training. Combining them would make race preparation feel like advice; keeping them separate lets Hermes show context without medical or readiness claims.
- The broad future direction for Hermes is "planning memory": help the user understand what the plan was, what changed, why it changed, and what was learned. Features like training blocks, week archetypes, race retrospectives, gear logs, coach packs, and yearly reviews should stay user-authored and reflective rather than becoming automated coaching.
- As Hermes accumulates more personal history, the next product gap shifts from capture to retrieval and control: onboarding, search, archive, privacy controls, app lock, calendar import, unit preferences, and user-facing exports help users find, trust, and share the right parts without exposing everything.
- Placeholder checks in localization reviews should distinguish format tokens from surrounding copy: `%1$s` and `%d` are expected syntax, while the real regression is untranslated English text left around those tokens in localized resources.
- When the shell grows from flat tabs into a tab-plus-subroute model, keep the tab selection state separate from the inner browse route. That lets the bottom nav stay stable on `Home / Progress / Event / Browse` while nested screens like Categories, Trophies, Activities, Backup, and Settings still get their own back behavior without reintroducing a global nav graph.
- Detekt import-order failures in Hermes follow ktlint ordering: regular imports first, then `java/javax/kotlin`, and aliased imports strictly last; moving aliased `Dimens.Zero as ZeroDp` to the very end resolves recurring false starts.
- Activity filtering is easiest to add first at the ViewModel layer because `UserActionDao` currently exposes only a global descending stream; category filtering should wait for broader `category_name` metadata coverage across workout lifecycle logs, otherwise results feel arbitrarily incomplete.
- The strongest Hermes trophy ideas come from week-complete and adaptation logs, not raw performance scoring: `COMPLETE_WEEK_WORKOUTS`, `MOVE_WORKOUT_BETWEEN_DAYS`, `REORDER_WORKOUT`, and `COPY_LAST_WEEK` together support calm "adapted and still finished" recognition that matches the product better than competitive gamification.
- If Activity category filtering is a release requirement, the logging enrichment has to ship in the same release: relying only on current history makes category-filtered results feel inconsistent because completion, deletion, and move/reorder records do not always carry category metadata today.
- Hermes trophy tier names feel more coherent when they reflect routine-building instead of gamer metals; `Seed -> Path -> Rhythm -> Summit -> Legacy` matches the product tone and also works well for category-driven trophy families.
- For Hermes trophy levels, light sports language lands better than abstract progression words as long as it stays calm; a ladder like `Warm-Up -> Session -> Streak -> Peak -> Legend` feels closer to training culture without pushing the app into aggressive gamification.
- Trophy names themselves work better when they suggest training moments or sports rituals instead of generic achievement nouns; names like `Comeback Week`, `Game Plan`, and `Category Podium` keep the feature collectible while staying tied to how Hermes is actually used.
- Race events fit Hermes best as another value in the existing weekly planner table instead of a separate entity. That keeps creation, drag/drop, and weekly visibility aligned with the rest of planning, but it also means the backup contract needs a new schema version once a new `eventType` value is exported.
- Requiring the event date up front changes the creation flow more than it changes storage: once the dialog captures a concrete `LocalDate`, the repository can still store the item as Monday-based week start plus day-of-week and the weekly screen will pick it up naturally when that week becomes visible.
- The temporary nav shell swap is easier to keep honest when the hidden route still exists and only the visible destination list changes. That lets Trophies own the Activity escape hatch without having to restructure the whole navigation graph yet.
- Debug seed actions should report whether they actually mutated state so Settings can keep completion toasts and Activity logs aligned with real changes, especially when the seeder is compiled into non-debug builds as a no-op.
- For repeated Hermes trophies, stronger silhouettes communicate progression better than extra borders: keeping the real icon visible and moving from `Patch -> Medal -> Crest` reads faster than stacking rings around a lock-only badge.
- For Hermes trophy ranks, a single circular badge with larger size and stronger tint reads faster than multiple frame shapes; users parse icon + color + circle scale more reliably than decorative shell differences.
- Trophy lock overlays read better when they sit at the bottom-right and stay smaller than the main icon; top-corner locks compete with the badge center, while a quieter bottom lock preserves recognition and keeps repeated-rank differences visible.
- For trophy debugging, a second developer seeder that appends synthetic history on top of the normal demo state is more practical than replacing the whole demo dataset: the app keeps a believable weekly view while the trophies page can still be forced into an “everything unlocked” state for visual review.
- Developer-mode tools read better in grouped subsections than as a flat stack of centered buttons; separating generic demo seeding from trophy-specific locked/unlocked states makes the intent of each debug action obvious and reduces accidental taps.
- Even in debug-only settings, destructive seeders benefit from a simple confirmation dialog and explicit “replace local data” wording; that keeps the tools fast for developers without making it easy to wipe the current state by mistake.
- A tighter trophy vocabulary reads better than mixing too many sports metaphors; names like `Full-Time`, `In Form`, `Comeback Week`, `Game Plan`, `Back In Formation`, and `Podium Place` feel more cohesive because they all imply progress within a training rhythm rather than unrelated badge themes.
- For Hermes trophies, the UX should separate raw history from interpreted meaning: Activity remains the timeline of events, while the trophy page should behave like a curated shelf of milestones with calm progress indicators and restrained unlock emphasis.
- For Weekly Planner category filtering, visual focus works better than hard-hiding rows: dimming non-matching workouts preserves the full-week mental model and avoids introducing drag/drop bugs from operating on a partial list.
- If Activity category filters are sourced from active categories, rename-safe matching needs stable category ids in workout logs; keeping a fallback alias map from category rename history lets existing logs remain filterable without a data migration.
- Hermes' "no new data classes inside ViewModel files" rule is easy to violate during feature work; even small state carriers like filter selections should live in dedicated files so ViewModel files stay behavioral, not declarative.
- For trophies, a safe first slice is the derivation engine rather than immediate nav/UI wiring: the repo asks for a stop-and-ask on navigation changes, while the real dependency for the feature is a declarative history-to-progress layer that the future page can consume.
- Trophy progress derived from `user_actions` is more trustworthy when undo actions cancel the corresponding copy/move/complete events instead of acting like negative score changes; that keeps accidental reversions from inflating milestones without introducing streak-loss behavior.
- For Hermes trophies, static milestones and category-driven milestones can share the same derivation engine if category trophies are modeled as repeated `TrophyProgress` entries with category context instead of inventing a separate UI/data path.
- A trophies page can stay aligned with the product tone by treating the hero card as a calm prioritization rule ("most recent unlock, otherwise nearest next milestone") rather than as a reward pop-up system; that keeps the page reflective while still giving it a focal point.
- Demo seeding for derived features like trophies is more reliable when it inserts realistic `user_actions` history with stable workout ids, category metadata, week completions, copies, and backup/category events; seeding fake end-state rows would make the trophy shelf look populated without actually exercising the derivation path the app ships.
- For the trophies shelf, family tabs plus milestone-first cards are easier to parse than one long mixed list with tier-heavy labels; users scan better when the main card answers only "what is this?" and "what is the next unlock?" while tier naming stays in secondary detail content.
- Trophy levels become much easier to understand when the threshold number is the primary token and the tier name is secondary flavor; phrasing like `Current: 1 Warm-Up` and `Next: 5 Session` avoids making users decode whether names and numbers are two different progression systems.
- For Hermes trophies, a Reddit-like single-unlock model fits the product better than internal level ladders: one badge, one threshold, and one unlock date are easier to trust and explain than showing users a collectible shelf that still behaves like a hidden progression tree.
- Once trophies are simplified to single-unlock badges, the next clarity win is spatial, not verbal: a shelf/grid of compact badge tiles reads much closer to a collectible cabinet than stacked list cards, and it naturally encourages locked/unlocked grayscale treatment with minimal copy on the shelf itself.
- Reddit-like trophy navigation works better in Hermes as two views inside one destination, not as tabs: an overview list of families with horizontal previews and `View all`, followed by a family-specific 2-column shelf, preserves discoverability without mixing every badge into one screen.
- In a badge-shelf overview, preview cards need less metadata than detail cards; keeping overview tiles to badge, name, and state prevents clipped text and makes the artwork feel centered, while unlock dates and progress belong in the family shelf or detail dialog.
- For single-unlock trophies, progress should be shown as an actual fill bar only on locked items; once a badge is unlocked, accent color and unlock date communicate state more cleanly than keeping a visible "Unlocked" label or a completed progress bar on the shelf.
- If progress text is already part of the locked-state component, do not repeat it as a separate metadata line; a single combined progress track with the label centered inside reads cleaner and avoids the default Material progress-end cap/dot styling that feels out of place in badge cards.
- Trophy cards become much easier to keep visually stable when they are structured as three zones: top artwork area, middle identity text, and bottom state area, with a spacer absorbing leftover height; trying to stack every element in one evenly spaced column causes drifting margins and misaligned progress states between locked and unlocked cards.
- For Hermes trophy cards, overview tiles and family-grid cards should not share the same vertical distribution logic: when the content is only badge + title, or badge + title + one state line, centering the whole stack as one block reads correctly; distributing the content between top and bottom edges makes the cards look vertically off even when the spacing values are technically consistent.
- A separate lock badge adds noise faster than it adds clarity on compact trophy cards; using the artwork slot itself for the locked state keeps the silhouette stable and avoids creating a second competing focal point in the card corner.
- In trophy detail dialogs, bordered meta pills read like disabled input fields; plain centered metadata blocks communicate achievement details more cleanly, while card footers still benefit from a fixed-height slot so locked progress and unlocked dates occupy comparable visual weight.
- For unlocked trophies, repeating both a completed progress line and an unlocked label is redundant once the unlock threshold is stated in the description and the unlock date is shown separately; keep the live progress bar only for still-locked trophies and let unlocked dialogs read as description + requirement + date.
- Trophy copy reads more naturally when the requirement number lives inside the main sentence and the tense matches the state: locked trophies can say “unlock by…”, while unlocked trophies should read in the past tense (“you completed…”, “you built…”), which removes the need for a separate cold requirement line.
- Hermes trophies scale better as separate single-unlock achievements per threshold than as one trophy with hidden internal levels: the engine stays simple, the shelf remains Reddit-like, and recalibration becomes a definition change instead of a UI model rewrite.
- Once localized trophy copy starts sharing metric templates across many ids, keeping the old one-off description keys in the default `values/strings.xml` avoids noisy resource-merging churn while the localized files are still carrying their historical entries.
- Trophy artwork is safer to scale in Hermes when it is defined as a rule-based badge system instead of a pile of ad hoc assets: one family frame language, one icon per concept, and richer shell treatment for repeated variants keeps repeated achievements recognizable without forcing custom illustration work for every threshold.
- A reusable trophy badge renderer works better than styling the artwork plate directly inside the screen: family-specific shapes, repeated-series richness, locked-state treatment, and category tinting all stay aligned when the screen only passes `trophy + icon + size` into one component.
- For repeated Hermes trophies, rank feels easier to read when color stays constant and only structure changes; keeping the same base tint across ranks avoids muddy “stronger color means stronger tier” ambiguity, while size and border count remain clear visual signals.
- For higher-rank Hermes badges, extra layers should stay as true border rings instead of tinted filled halos; filled outer circles make rank 3 look blurry and heavier than intended, while transparent ring layers preserve the clean medal-like hierarchy from rank 2.
- If Hermes rank 3 badges still feel cramped after switching to border-only rings, increase the badge footprint before adding more decoration; three borders need more radius and cleaner spacing to read as intentional steps instead of a tight cluster of almost-overlapping strokes.
- When rank 3 still reads like rank 2, the usual culprit is the inner ring sitting too close to the base border; shrinking that inner ring further inward is more effective than thickening strokes, because it preserves the light badge feel while restoring three clearly countable borders.
- If the intended rank-3 pattern is “keep the two visible borders and add one more between them,” model that middle ring explicitly as its own outer layer; trying to derive it from the rank-2 inner-ring logic drifts the visual count and makes the result feel arbitrary.
- In Hermes trophy shelves, rank-3 rings are safer when all three borders stay inside the badge footprint; outer decorative rings can look like they disappeared when the horizontal list clips near the card edge, even if the renderer is technically drawing them.
- Once rank 3 is rendered as three internal borders, the spacing should be normalized against rank 2’s base-to-inner gap; otherwise the middle ring looks accidental because one interval reads wider than the other even when the border count is correct.
- Trophy UI tuning values should be named even when they are "just alphas": preview text emphasis, unlocked card tint, progress fill, and badge ring/lock states drift quickly during iteration, and keeping them as explicit constants makes the next visual pass much safer than chasing raw `0.xx` literals through composables.
- Bottom navigation labels in Hermes should be shorter than the corresponding screen titles; `NavigationSuiteScaffold` has limited width on phones, so a concise nav concept like “Week” stays legible across locales where “Weekly Training” style phrases would wrap or collapse the bar rhythm.
- New planner entity types should update Activity and trophy coverage as one PR gate: formatter/filter tests, same-date updates, drag/drop move vs reorder, undo variants, and trophy undo cancellation all need explicit checks before opening review.
- Screens that can create category-backed items should seed default categories themselves, not rely on the Manage Categories route as a side effect; debug clear flows should preserve or restore defaults so first-run creation stays usable.
- For chronological card collections like Events, a staggered/masonry grid makes correct sort order look wrong when card heights differ; use a row-major grid with fixed-height cards when visual order matters more than masonry density.
- Fixed-height event cards need to budget for the longest normal content shape, including title, two-line description, date, and footer; completed cards should also derive frame/stripe colors from the completed state so stale category accents do not read as unfinished.
- Trophy detail works better when the share CTA appears only for unlocked items and lives in the dialog footer as the primary action; that keeps locked states informational, while earned states gain a natural “what now?” action without making the detail body busier.
- Trophy sharing copy should be composed from distinct localized parts (headline, achievement sentence, unlock date, CTA link) instead of reusing the dialog body verbatim; dialog text reads well on-screen, but shared text needs a clearer social caption structure and usually benefits from an external store link.
- Hermes trophy dialog copy and trophy share copy should not necessarily share the same grammatical voice: second person works well on-screen (“You completed…”), while first person reads more naturally once the user is sharing the achievement as their own statement.
- Category trophy share text needs an explicit category line instead of relying on phrases like “this category”; once the message leaves the app context, that placeholder language stops being interpretable even if the trophy name itself is visible.
- Repeated trophy series need a visible linguistic link, not just visual styling: names like `Full-Time: Season Builder` or `Game Plan: Tactical Board` make the progression feel like one family of achievements, while the descriptions should explain the concrete Hermes action (`mark workouts completed`, `use Copy last week`, `move or reorder workouts`) instead of only exposing the underlying metric.
- Trophy threshold calibration works better when the top tier is anchored to a believable long-term habit first, then the lower tiers are spaced beneath it; using a yearly target like `52` completed weeks for the top follow-through trophy produces more credible `4 / 12 / 52` style ladders than incrementing from the old easier values upward.
- Trophy unlock celebrations should reuse the app’s existing snackbar/notifier treatment and carry a direct `View` action into the unlocked trophy; otherwise the notification feels disconnected from the rest of Hermes and forces the user to manually hunt for the reward they just earned.
- After raising trophy top tiers, the debug "all trophies unlocked" seeder also needed to move with them. Keeping the synthetic history shorter than the highest threshold silently breaks confidence in preview tools because the UI looks wrong even when derivation is correct.
- A `SnackbarHost` placed as a plain child inside a `Box` does not inherit Scaffold-like bottom placement. When reusing a shared app-shell snackbar outside a Scaffold slot, it needs explicit `Alignment.BottomCenter` or it will render from the top-start of the overlay container.
- Category trophy share copy needs its own formatting path instead of reusing the generic one-argument description templates. Once the category name is part of the sentence, those strings become a different contract and should be treated as category-aware share variants rather than minor text tweaks.
- Share copy benefits from separate emphasis rules for trophy names and category names. Quoting both makes the shared text scan more like a headline plus metadata, especially once series titles get longer and category trophies introduce a second proper noun.
- When share text needs formatting emphasis like quotes, applying that in code can be safer than encoding it in every locale string template. It reduces the chance of stale or inconsistent resource variants leaving the runtime output half-updated.
- Category trophy shares read more cleanly when the category appears only once inside the achievement sentence. Repeating it again as a separate `Category:` line adds noise without improving clarity once the sentence already names the category explicitly.
- If an overlay badge should feel stable across multiple artwork ranks, anchor it to a fixed coordinate inside the artwork container rather than to the changing edge of the badge itself. Edge anchoring is mathematically consistent but visually inconsistent once the primary badge scales by level.
- A single fixed overlay anchor can still feel wrong across very different artwork sizes. Hermes trophy badges read better with separate shelf and detail anchor coordinates, because the small shelf badge has much less vertical breathing room before the title block starts.
- Once the shelf and detail badges use separate overlay anchors, the shelf version still needs a slightly lower Y anchor than the first-pass estimate. In the smaller cards, a badge that is mathematically centered on the right edge still reads visually high because the surrounding ring mass pulls the eye upward.
- On trophy shelf cards, stable badge alignment requires more than a fixed overlay anchor. If the whole column is vertically centered, wrapped titles still move the badge up and down. The durable fix is a fixed top artwork slot plus fixed-height title/category blocks.
- The trophies overview shelf and the family detail grid should not share the exact same card density target. Overview cards benefit from a bit more breathing room for gallery readability, while the family detail grid needs tighter heights to avoid feeling oversized once many trophies are visible at once.
- In the family detail grid, a single text state line works better than a richer footer. It fills the lower part of the card just enough to make the layout feel intentional without reintroducing the bulk of a full progress/date footer inside a dense two-column grid.
- In the `Categories` family detail screen, the section header already provides the category context. Repeating the category name inside every card wastes vertical space and can collide with the state line in the tighter grid, so category-family cards should omit that redundant label.
- When a compact grid card has a fixed artwork/title stack plus a bottom state line, the first thing to shrink should be the artwork in that specific grid context, not the overview shelf. That preserves the gallery feel on the main screen while freeing enough vertical room for the detail-grid metadata to actually render.
- The shelf/grid lock overlay needs a visibly lower Y anchor than the detail badge. On small trophy cards, tiny anchor adjustments are easy to miss; moving the overlay farther down is often necessary before the change becomes perceptible against the ring-heavy badge artwork.
- In the compact trophy grids, the lock overlay can sit much lower than intuition suggests. Because the icon and ring mass dominate the upper half of the badge, the overlay only starts to feel detached from the main glyph once its Y anchor is pushed close to the lower-right quadrant.
- When a trophy badge changes size by rank, the lock overlay should be anchored to the actual badge diameter, not to the full artwork container. Container-based anchors drift visually between patch/medal/crest ranks, while badge-relative anchors keep the lock consistently attached to the lower-right edge of the circle.
- Rank-3 trophy rings read more cleanly when they reuse the same spacing step as rank 2 and simply add one more inner border. Uneven ring spacing makes the crest look accidental instead of like a deliberate third tier.
- For Hermes trophy badges, the most reliable rank-3 rule is geometric, not subjective: define the outer badge diameter once and subtract the same fixed step for the second and third borders. That keeps locked and unlocked states consistent because both reuse the same concentric structure.
- The cleanest trophy-rank implementation in Hermes is to keep every border inside the same filled badge circle. Rank 1 is the badge border, rank 2 adds one inner ring, and rank 3 adds two inner rings with the same step. Trying to mix outside rings with inside rings makes the border count ambiguous in small cards.
- The family-detail trophy grid is too narrow for a full `Unlocked on ...` sentence in the footer. A compact date-only label works better there, while the full localized `Unlocked on ...` phrasing should stay in the detail dialog and shared text where width is less constrained.
- Switching between the trophies overview and a family `View all` screen removes one `LazyColumn` from composition and creates another. If the scroll state lives only inside those child composables, returning always snaps back to the top; the fix is to hoist index/offset to the parent screen and restore them when each list re-enters composition.
- Bottom-navigation labels need their own localization strategy, separate from screen titles. Terms like `Configurações` or `Einstellungen` can be perfectly fine as page headers and still be too long for a 4-item nav bar, so Hermes should use shorter, UI-specific nav labels such as `Ajustes`, `Réglages`, or `Optionen`.
- For Brazilian Portuguese specifically, `Config.` works better than `Ajustes` in Hermes bottom navigation. It stays closer to the app’s existing terminology while still fitting inside the constrained 4-item nav bar.
- Full-width developer buttons in Settings need centered multiline labels. In languages like pt-BR, long preview actions wrap naturally, and start-aligned text makes the button look lopsided even when the button width itself is correct.
- Trophy card titles in localized shelves should explicitly use ellipsis once they hit the 2-line cap. Without `TextOverflow.Ellipsis`, long translated series names look broken or abruptly clipped instead of intentionally truncated.
- Trophy naming works best when the strongest series link stays visible but the weakest labels are clarified. In Hermes, renaming vague or indirect trophies like `Team Sheet`, `Kit Bag`, `Mainstay`, `Local Favorite`, and `Territory` improved readability without disturbing the stronger family naming that was already working.
- Trophy threshold tuning works better when the low and mid tiers inherit the meaning of the top tier instead of just filling numeric gaps. For follow-through, `4 / 16 / 52` keeps the “month / four months / year” story coherent; for workout volume, `25 / 100 / 500` preserves the first two approachable steps while making the capstone meaningfully long-term.
- Consistency streak trophies follow the same calibration rule: `4 / 8 / 16` reads more cleanly than `3 / 8 / 16` because the first step feels like a full-month habit, while the latter two still preserve the escalating “solid streak / elite streak” shape.
- `Comeback Week` should be tuned as a stricter subset of planning behavior, not as a tiny standalone event counter. Because it requires both changing the week and still finishing it, a value like `4` feels meaningfully rarer than simple planning actions without becoming impossible.
- Momentum trophies work best when `Copy last week` and `copied week carried through to completion` are calibrated together. Setting both to `4` keeps `Hold The Line` intrinsically harder because of the completion requirement, without introducing an arbitrary numeric gap between two closely related behaviors.
- Builder trophies do not need to move together numerically. `Training Roster` at `10` still works as a lightweight organizational habit, while backups feel healthier at `5` because exporting/saving a backup is infrequent enough that `3` unlocks too early.
- Category completion trophies benefit from a stronger top cap than `75`. Keeping the first two levels at `10 / 25` preserves early encouragement, while moving the top to `100` makes the final tier feel like a real category pillar instead of only a slightly longer extension of the mid tier.
- Category presence trophies read more coherently as `4 / 12 / 24` than `4 / 10 / 20`. The first level still means “this category is showing up regularly,” while the upper two feel less cramped and more like deliberate medium- and long-term attachment to that category.
- `Training Block` benefits from a higher threshold than `15` because category planning actions accumulate quickly in synthetic and real usage. Pushing it to `50` makes it feel like a category-shaping habit instead of a trophy that unlocks after only a short burst of reordering.
- The cleanest missing trophy pillar in Hermes was manual plan construction. A `Kickoff` creation series should count only `CREATE_WORKOUT`, not `COPY_LAST_WEEK`, because copying already has its own momentum trophies and would dilute the meaning of “built from scratch.”
- `Protected Time` works best as a planning-quality trophy based on intentional rest or busy blocks. Counting only `CREATE_REST_DAY` and `CREATE_BUSY`, while excluding `SICK`, keeps the signal about deliberate protection of time instead of rewarding circumstances outside the user’s control.
- New trophy families need distinct icons before visual review. Temporary fallback reuse (`Build` for both planning and creation, `Home` for both category presence and protected time) made the new trophies read like duplicates, so Hermes should prefer already-proven local icons over semantically perfect but unverified imports.
- English trophy copy reads better without the serial comma in short action trios like `created, edited or organized` and `added, moved or organized`. In compact dialogs and share text, the extra comma makes the sentence feel heavier than the UI needs.
- Once Hermes drops the serial comma in one part of the English UI, it should do so consistently in adjacent instructional and support copy too. Leaving `suggestions, or` or `hide/show, or delete` behind makes the tone feel mechanically inconsistent even when the grammar is still valid.
- Trophy progress has to follow the effective state-changing history, not just explicit `UNDO_*` actions. In Hermes, marking a workout incomplete after completing it is a real state reversal too, so trophy derivation must cancel `COMPLETE_WORKOUT` on both `INCOMPLETE_WORKOUT` and `UNDO_COMPLETE_WORKOUT`, and restore it on `UNDO_INCOMPLETE_WORKOUT`.
- Share formatting should apply quotes in exactly one layer. For Hermes category trophies, the string resources already own the quotes around the category placeholder, so pre-wrapping the category name in code produces doubled quotes in the final share sheet.
- Trophy Compose tests should only hardcode text when that text comes from the fake state created inside the test itself. Any assertion against family titles or trophy names rendered from `strings.xml` must resolve the localized resource first, otherwise the test becomes locale-dependent and fails as soon as instrumentation runs under a non-English configuration.
- Touch-target fixes should not blindly reuse visual-size dimensions. In the trophies header, increasing `TrophyBackButtonSize` would have made the back affordance look larger and shifted the title layout, so Hermes now separates the `36.dp` visual size from a `48.dp` invisible touch target.
- Trophy share logging should record the user's intent, not claim external success. In Hermes, tapping `Share trophy` now logs a dedicated `SHARE_TROPHY` action when the chooser is opened, because Android does not provide a reliable confirmation that the share actually finished.
- Trophy activity events need their own entity type instead of reusing `APP`. If share actions were logged as `APP`, Hermes would surface them under the Settings filter, so the timeline now uses `UserActionEntityType.TROPHY` and keeps category-specific trophy shares discoverable through existing category metadata.
- Week-level trophy milestones are derived state, so completion reversals must invalidate the week milestone when no completed workout remains in that week; otherwise comeback/copy-and-complete streaks can survive after the underlying workout completion was undone.
- One-shot ViewModel events emitted from init need a retained handoff such as a buffered `Channel`; a `MutableSharedFlow` with only extra buffer capacity can drop the unlock event before the UI starts collecting.
- Comparators backed by explicit UI ordering should treat missing entries as last, not rely on `indexOf` directly; `-1` silently promotes unknown values ahead of the intended order.
- Detekt cleanup should distinguish accidental style fallout from intentional registry-style code. Exhaustive trophy mappings and debug seed fixtures are clearer with narrow suppressions, while dead composables, long test calls, and import ordering should be fixed directly.
- Demo seeders that wipe the trophy source-of-truth data also need to wipe trophy presentation state. Otherwise a developer can reseed locked or fresh trophy data while the last-seen celebration token still suppresses the next unlock banner.
- Demo trophy history should keep action metadata internally consistent with the seeded workout it describes. Slot-change actions are synthetic, but their old slot still needs to match the `WorkoutSeed` slot so Activity details and trophy derivation do not disagree about the workout state.
- Some compose instrumentation failures only show up on the physical Samsung device, not the emulator. For those cases, an explicit `waitForIdle()` after `setContent` can be the difference between a stable semantics tree and a test that sees no hierarchy at all.
- Small UI event payloads in Hermes still belong in their own files even when they are only used by one ViewModel. Keeping `TrophyCelebrationUi` separate avoids turning the ViewModel into a mixed orchestration/data-definition file and matches the existing presentation package layout.
- When a feature graduates from "future idea" to shipped behavior, the README needs a small tone shift as well as a bullet update. For Hermes trophies, the release notes now describe the shipped recognition flow instead of leaving trophies in the future-ideas list.
- Release notes work best as a version-keyed registry in `SettingsScreen`, with the current app version normalized before lookup so dev builds can reuse the shipped `1.7.0` notes instead of parsing `CHANGELOG.md` at runtime.
- Release bumps need to move the app version, changelog and in-app release-notes registry together. If `versionName` advances without updating `releaseNotesForVersion`, the Settings affordance disappears for the new build even though the localized release-note arrays still exist.
- In-app release notes should only register sections that the current changelog actually uses. Leaving empty or stale `Changed`/`Fixed` resource arrays around makes the Settings sheet disagree with the release notes even when the version bump itself is correct.
- A read-only date field still needs to look interactive if it opens a picker. Hiding the value with transparent text makes the control feel broken even when the click handler works, so the chosen date should stay visible.
- Tab screens that add their own scaffold should re-check `contentWindowInsets` and top padding. The race-events tab was sitting lower because it accepted scaffold padding directly instead of normalizing the top inset the way the weekly tab does.
- If a tab is expected to reopen at the top, preserving `LazyListState` across tab switches is a hidden behavior change. Trophies felt inconsistent until the overview and family lists stopped restoring the last scroll offset on re-entry.
- A read-only text field can still act as a picker trigger, but it needs the click gesture on the field itself. Wrapping it in a disabled control makes the interaction look dead even when the date value is formatted correctly.
- Race-event dates should not silently fall back to today. Leaving the draft date nullable forces an explicit choice and keeps the saved workout from inheriting a default day.
- When a temporary entry point proves shaky, remove it first and revisit the UX later. Trophies is cleaner for now without the Activities shortcut, which avoids shipping a half-baked branch off the overview screen.
- Material date picker millis are calendar values, not local timestamps. Converting them through the device zone shifts the selected day backward in some time zones, so Hermes needs UTC-based round-tripping for date-only inputs.
- Race events feel more coherent when they reuse the workout card semantics but swap the visible label for the category name and a race-specific icon. That keeps the screen consistent with the weekly planner while still making race entries read as their own item type in a grid.
- A grid-based events screen needs its own edit state instead of trying to infer edit mode from the dialog alone. Opening the shared add/edit dialog from the card keeps the interaction predictable, while the viewmodel owns the persisted completion, delete, and move/update actions.
- When a dialog can jump into Categories from a non-weekly screen, the parent app shell still needs to own the draft state. Otherwise the category navigation works only locally and the add/edit dialog cannot be restored when the user comes back.
- Feature-specific planner tabs should not observe the full workout stream just because the backing table is shared. A repository filter for `EventType.RACE_EVENT` keeps the Events ViewModel aligned with the spec, avoids unnecessary category mapping work, and gives tests a clearer contract to fake.
- When a read-only field in a dialog stops opening its picker, the safest fix is to move the tap target outside the field itself. An overlay click target is more reliable than depending on the `OutlinedTextField` gesture handling inside `AlertDialog`, which can swallow taps depending on the Compose version and dialog layout.
- Mixed-height cards that should visually "flow" together need a staggered grid, not a regular row grid. `LazyVerticalGrid` preserves row gaps when one item is taller than its neighbor, while `LazyVerticalStaggeredGrid` lets the next card climb under the shorter card and removes the blank space.
- If a screen's intended phone layout is explicitly two cards per row, a fixed two-column staggered grid is clearer than tuning an adaptive minimum width until it happens to fit the narrowest target device.
- Dialogs that add extra fields to a shared editor should cap and scroll their content area. Without that bound, `AlertDialog` can grow to the screen limit and push lower inputs below the visible body while the action buttons remain anchored at the bottom.
- Invisible click overlays inside scrollable dialog content should use `matchParentSize()`, not `fillMaxSize()`. In a vertically scrollable parent, max-size constraints can stop matching the visible field and make picker triggers unreliable.
- Event cards scan better when status and category are treated as a compact header row, while title, description, and date restart at the card's normal content inset. Nesting the details under the status icon creates an unnecessary hanging indent in narrow two-column cards.
- Mixed event timelines need an explicit visual break between upcoming and past content. A full-width divider plus localized past heading makes the change in time direction clear before the grid continues with older cards.
- Screen headers with both title and explanatory copy need a little vertical breathing room before the body starts. Keeping the title's top position fixed while increasing title-to-subtitle spacing avoids making the page feel lower, but improves scanability.
- The Events screen label can stay generic while the subtitle explains its boundary: it manages upcoming races and other non-workout events separately from workouts. That avoids repeating "race/event" across controls while preserving the feature's intent.
- Debug-only database clearing should live with the existing debug seed tooling and avoid Activity logging when it intentionally deletes the Activity table itself. A toast/event handoff is enough feedback for a developer reset path.
- Destructive controls on Events cards should follow the weekly planner's delete-confirmation path. Even when the card is compact and has an inline close icon, deleting an event is still a persisted data change and needs the same confirmation affordance as workouts.
- If a screen uses Material snackbar placement and has a FAB, the FAB should go through Scaffold's `floatingActionButton` slot. Manually anchoring the FAB inside content prevents Scaffold from offsetting snackbars consistently across screens.
- Events need their own undo state even though they share the workout table. Delete and complete/incomplete are initiated from a separate screen, so the Events ViewModel should own the pending undo action and Activity logging instead of relying on the weekly planner's undo flow.
- Snackbar copy for shared workout/event actions should come from one formatter. Duplicating message selection in Week and Events made event deletes read differently depending on entry point, even though the underlying action was the same.
- Race-event trophies need the same undo-aware history model as workout trophies. Counting only the raw create/complete actions makes delete and undo-delete look correct in the UI but leaves trophy progress wrong unless the engine keeps a per-event stack for both creation and completion timestamps.
- The shared race-event dialog can normalize capitalization at the text-field boundary without making the rest of the app opinionated about casing. That keeps pasted content and typed content consistent while leaving unrelated forms untouched.
- Roadmap specs need to be reconciled against the implemented product before prioritization. Race Events started as a future spec but now exists in code and backup schema v3, so the next planning wave should treat Progress, Browse navigation, reports, notes/effort, reminders, accessibility, build tooling and telemetry as the real forward-looking surface instead of re-planning shipped behavior.
- A release-scope spec is useful when a feature is already built but adjacent roadmap ideas are tempting. For the Events release, explicitly saying "Events only" keeps Progress, reports, notes, reminders, analytics and navigation redesign from leaking into the QA/release surface.
- Drafting post-release specs before choosing an implementation order helps separate product review from release commitment. Hermes can now evaluate reports, notes/effort, reminders, accessibility, build tooling, telemetry and micro-interactions calmly while still keeping Progress as the likely first product bet after Events.
- Race-event date validation belongs at the transition boundary, not every save. Existing past events still need editable details, while creating or moving an event into the past should remain blocked.
- Race-event ordering shares the same day/slot bucket as workouts and non-workout events. Counting only race events makes duplicate orders possible, so event-specific entry points must still use the shared bucket rules and normalize the source bucket after moves.
- One-shot Compose effects should still receive resource-derived text from composition. Precomputing localized templates with `stringResource` keeps snackbar collectors lint-clean while preserving dynamic event titles.
- Cross-screen drafts that survive a categories hop need saveable state at the app shell, not just local dialog state. `rememberSaveable` with a custom saver is the simplest way to keep the pending workout/event payload intact across rotation.
- Shared bucket order should append from the current maximum order, not from a count. `count()` silently reuses holes, while `max(order) + 1` keeps race-event inserts and undo restores from colliding with existing rows.
- Starting the next release from `main` after the prior release tag keeps release notes honest: summarize only commits after the latest tag, then update app version, changelog, in-app release notes and README feature copy together before QA.
- Roadmap cleanup works best when shipped work is archived instead of deleted. Keeping Events as a release-boundary reference while moving the active plan to Progress prevents stale specs from pulling completed scope back into future planning.
- Progress is small enough to plan as a read-only aggregation feature before the larger Browse navigation redesign. Treating Activity as a supporting detail route lets the app ship a real summary destination now without coupling the first Progress release to a broader shell restructure.
- Progress ViewModels that are built with `stateIn` will always emit the bootstrap value before the first combined snapshot. Tests that need the real aggregated state should skip that initial emission instead of forcing the production code to fake an already-loaded state.
- A Progress screen becomes easier to understand when it leads with one coaching readout and lets charts act as evidence. Percent-only weekly bars need completed/planned counts because `100%` can mean very different workloads, such as `3/3` or `6/6`.
- Centering chart labels needs the container, not just the text. A weighted `Text` can still look biased on the first cell when the label wraps, so wrapping it in a centered `Box` keeps the first week label visually aligned with the rest of the chart.
- Relative date wording should live in one shared helper instead of being reimplemented per screen. Hermes now uses the same formatter for Activity section headers and Progress support cards, which keeps `today`, `tomorrow`, and `yesterday` consistent while still falling back to the normal date or offset text outside that window.
- Empty screens are easier to reuse when the shared component owns the icon, title, body and surface treatment, while each feature only supplies copy and its own icon. That keeps Progress and Events visually aligned without forcing them into the same message or action model.
- Activity still benefits from the shared empty-state card even though it has a filter bar above it. The screen works better when the header, filter controls and centered card stay separate concerns, instead of letting the empty copy compete with the filter UI.
- In Progress, the weekly readout should carry only the main coaching summary and a lightweight next-focus detail. The stronger card treatment belongs in Supporting progress, where the top row and trophy block can use the full available width without leaving intentional gaps behind.
- Recent activity on Progress works better as a true preview than a mini history feed. Capping it at two items and reducing the internal spacing keeps the bottom of the screen from becoming the dominant visual block.
- When the bottom of Progress feels visually empty, the better fix can be to show a little more history rather than invent a new section. A five-item recent-activity preview gives the screen enough mass while still keeping the section clearly subordinate to the coaching and support cards.
- Roadmap convergence should rank ideas by product identity and dependency cost, not by how naturally one spec sounds after another. In Hermes, existing-data reflection and navigation foundations have higher leverage than schema-heavy context capture, reminder scheduling, performance calculators, or coaching-like race prep until the app explicitly chooses to move beyond a calm offline weekly planner.
- AI-native strategy fits Hermes only when intelligence is treated as a boundary and reasoning layer over user-owned context, not as a new product persona. Future AI-assisted behavior should start from deterministic facts, explicit memory/export/delete rules, and user-controlled suggestions so the app stays calm, local-first, and predictable.
- A living architecture diagram is most useful when it is tied to release-boundary changes instead of every code change. For Hermes, the durable system-design signals are navigation ownership, persisted data, backup schema, user-action pipelines and platform integrations; class-level detail would make the diagram expensive to maintain without improving release decisions.
- Progress chart labels should prefer a short week-start date over relative words like `Now` or `Last`. On narrow multilingual axes, the relative labels were the first thing to wrap awkwardly, while an abbreviated month/day date stayed readable and matched the chart's real meaning better.
- Training mix insights should only say a category is dominating when it has a real majority. A `50/50` split is a tie, so the copy needs to stay neutral there instead of describing either side as leading the window.
- The weekly Progress chart reads better when the whole plot is centered as a unit instead of stretching edge-to-edge. Fixed bar widths plus a centered chart block keep the axis, bars and labels visually balanced without changing the underlying values.
- In the recent activity list, the time stamp already anchors each row visually. A blue status dot next to it added noise without clarifying the event, so the cleaner layout is time + text only.
- After removing the activity dot, the remaining text block should be centered inside the leftover space. That keeps the timestamp as the left anchor while preventing the activity titles from hugging the edge too hard.
- Centering a chart inside a card only works if the chart container itself fills the available width. A centered inner column inside `wrapContent` still looks left-biased, so the parent needs to claim the width first.
- Recent activity rows read better with the timestamp first, then a fixed 24.dp gap before the text block. That keeps the list left-aligned without making the titles feel glued to the time column.
- The progress completion chart needs an optical nudge, not just mathematical symmetry. Because the left axis carries visual weight, giving the right side a little more breathing room keeps the bars from feeling pushed off center.
- When a centered chart still feels off, the fix is usually to shrink both outer gutters rather than shifting the whole block. The bars stay aligned, but the visual footprint gets tighter and reads more balanced.
- On wide screens, the weekly chart should use equal weights for each week slot. Fixed-width bars look cramped in landscape, while weighted slots fill the available width and keep the spacing proportional.
- Progress reads better when the weekly chart uses its own vertical rhythm instead of inheriting the generic section spacing. A small dedicated gap above the readout lines and a small top padding before recent activity make the screen feel less compressed.
- Workout creation can share the same date-first scheduling model as race events without removing the older unplanned path. Passing an optional creation date lets the FAB dialog create a concrete day item, while tests and debug paths can still exercise the unassigned bucket deliberately.
- For weekly workout creation, the blank-date flow should stay the default so the planner lands in `TBD` unless the user intentionally picks a date. That keeps the unplanned bucket as the normal entry point while still letting the same dialog create dated workouts when needed.
- Moved the feature-spec corpus out of the Hermes app repo and into the separate `hermes-docs` repository. Keep future spec work there so the app branch stays focused on implementation and test coverage instead of accumulating long-lived planning artifacts.
- `rememberSaveable` should not hold `LocalDate` directly for a cross-screen request handoff; storing ISO strings keeps the state saveable with less ceremony than a custom saver when the date only bridges navigation.
- Material3 `DatePicker` on this runtime still needs the internal `DatePickerState` calendar model patch for weekday order; the supported locale keyword path was not enough to move the visible grid in practice.
- After mutating the private `CalendarModel.firstDayOfWeek`, you also have to reassign `displayedMonthMillis` so the cached `CalendarMonth` recomputes its `daysFromStartOfWeekToFirstOfMonth` offset. Without that second step, the field value changes but the rendered grid stays on the old weekday alignment.
- Progress trend labels are clearer when the axis uses percent values and the bar labels keep the raw completed/planned count. That separates "how full" from "how much was scheduled" instead of mixing the units.
- Debug seed variation is more useful when the week template changes, not just the completion profile. Varying the planned workout shape across history weeks gives the progress chart a better max scale and catches layout assumptions that a uniform seed hides.
- Debug-only actions are easier to maintain when they move out of the main settings page and into their own screen. That keeps the user-facing settings surface focused, preserves the same seed/confirm logic, and makes it simpler to gate the entry point from Browse without threading debug branches through the whole settings UI.
- When two navigation surfaces reuse the same glyph, the quickest fix is to make the Browse hub and its children visually distinct at the card level rather than changing the global tab icon. That keeps the shell stable while avoiding a duplicate icon between a top-level destination and a Browse shortcut.
- Weekly summary logic should count race events alongside workouts when deciding whether the week is complete and when rendering the summary card. That keeps the celebration, the visible totals, and the accessibility description aligned instead of letting a week look finished while event entries are still open.
- A compact weekly summary feels better as a single surface with a total row plus a small workout/event breakdown than as a single line of text. The extra metric block gives the card more visual weight without turning it into a second dashboard section.
- Browse detail screens only need the bottom inset on the pages that feel too tight. Categories, Trophies, and Developer Mode benefit from the extra 8.dp, while the rest of the shell should keep its existing spacing.
- When a screen needs a fixed toolbar, keep the header outside the scrollable container. Categories looked wrong when the toolbar lived inside the `LazyColumn`; moving it to the root `Column` keeps it pinned without affecting the content list.
- Browse review feedback is easiest to apply cleanly when back handlers are enabled only if they can actually handle the event. `BackHandler` should stay inactive on the root route when no explicit callback is available; otherwise it swallows system back and makes the screen feel stuck even though the handler body itself is correct.
- Localized string reviews need to distinguish English fallback text from genuine translation fixes. In this PR, the Italian navigation label was already localized, but the week-completion copy still needed a grammatical cleanup, so the right fix was to update the actual phrase rather than the resource key or surrounding code.
- A multi-field Settings detail screen works cleanly in Hermes when the route owns the navigation and `SettingsDetailScreen` renders `contentInsideCard = false`; each field group can stay as its own `SettingsSection`, which avoids card nesting while matching the existing Settings rhythm.
- For Personal Records, keep normalization and selection separate: one pure normalizer converts each measurement to a canonical comparison unit, and the selector only decides which entry wins. That split makes future Room/backup work easier because persistence can stay dumb while comparison rules stay testable.
- Browse works better as a launcher when each feature gets its own card, subtitle and route instead of being buried behind one generic entry. That kept Personal Records and Pace Calculator visually separate without forcing them into the same screen model.
- In this Compose setup, numeric fields in the Pace Calculator needed `androidx.compose.foundation.text.KeyboardOptions`, not the `ui.text.input` variant. The import mismatch looked small, but it was enough to block the whole screen until the right package was used.
- Personal Records works better when the shelf behaves like a launcher: back goes to the parent Browse screen, the shelf actions collapse into one FAB menu, and distance units should come from app settings instead of being asked again in the family editor.
- Time-based Personal Records need a wheel-style entry flow rather than a raw numeric field plus unit selector. Keeping hours, minutes, and seconds as independent picker columns avoids the brittle "5.5 minutes" experience and still stores the result as canonical seconds for comparison and history.
- Input parsing is separate from storage. Accepting comma or dot decimals at the edge is enough for PR values as long as the domain still stores a `Double`; that avoids inventing a new unit model just to make the keyboard feel more usable.
- New Hermes screens should borrow the existing shell first: header row, content padding, and action placement should mirror Activity, Categories, Settings, or WeeklyTraining before introducing a custom composition. That keeps new features from feeling like they belong to a different app.
- Personal Records edit/delete actions are safer when the ViewModel fetches the current family or entry inside the launched coroutine instead of reading `state.value` up front. That removes a race with `stateIn(WhileSubscribed)` and keeps the mutation path aligned with the repository as the source of truth.
- Read-only date fields inside dialogs can still fail to feel tappable if the click target is too indirect. Making the text field itself clickable, instead of relying only on an overlaid box, gives a more reliable calendar-picker trigger in Compose alert dialogs.
- When a dialog click target still proves flaky in tests or on-device, the safest fallback is the same overlay pattern used elsewhere in the app, but with an explicit test tag on the wrapper. That keeps the picker interaction reliable without coupling the test to the inner text field semantics.
- Detail screens that add pill-style metadata can grow vertically fast enough to push important content below the fold. Putting the category pill and the metric/comparison chips on one compact row keeps the detail readable without hiding the current-best section on smaller phones.
- Personal Records defaults must consume both distance and weight preferences from Settings. Deriving only the distance unit makes a new weight series silently ignore a pounds preference even though no explicit unit picker is shown.
- A manual comparison rule is incomplete until the user can persist which entry is current and deletion clears that pointer. Keeping the selection inside the family makes best-value calculation, history ordering, backup validation, and restoration share one source of truth.
- Activity metadata should describe Personal Records with stable IDs, enums, dates, units, and numeric values rather than user-entered titles. This keeps the timeline useful without copying free-form personal text into the action log.
- Room migration tests need exported schema JSON in the instrumentation assets and a serialization runtime compatible with Room's schema bundle. Room 2.8.4 expects kotlinx.serialization 1.8.1; forcing 1.7.3 compiles but fails on-device while deserializing the schema.
- Pace Calculator input parsing belongs outside the composable. A pure input/result boundary makes comma and dot decimals, invalid values, finish-time rounding, and pace rounding testable without duplicating calculator behavior in UI tests.
- Browse screens that add a nested `Scaffold` only for a FAB must discard that scaffold's top inset because the app shell already owns system-bar padding. Their header should remain the same padded `Row` used by Categories, Trophies, and Activity; otherwise system padding is doubled and the screen hierarchy visually splits apart.
- Nested Browse scaffolds should opt out of all system-bar insets and give scrollable content explicit clearance for their FAB. Retaining the scaffold’s bottom inset inside the already-inset app shell creates a false footer, while ordinary bottom padding lets the final PR card scroll fully above the action.
- Weighted empty-state containers collapse when placed inside an unbounded vertical scroll. A content-sized placeholder with explicit vertical padding remains visible for an empty PR series and avoids relying on unavailable remaining-height constraints.
- Browse launcher icons should align with the title row rather than the full card when subtitles are present. Top-aligning the row keeps every icon on the first line and gives short and descriptive destinations the same scan pattern.
- FAB clearance belongs inside scrollable content, which means `verticalScroll` must appear before the bottom-padding modifier. Reversing that order shrinks the viewport into a fixed empty band and prevents list cards from visibly passing behind the FAB.
- Icon alignment is most reliable when the icon and title share their own center-aligned row. Aligning an icon to the top of a title-plus-subtitle or title-plus-chip block still leaves it optically high or vertically centered against the wrong content.
- Display formatting should round before visual precision becomes noise. Keeping localized grouping while allowing zero to two fraction digits removes floating-point residue such as `.0` from large PR values without changing stored measurements.
- Editable measurement text needs its own decimal policy because unit conversion exposes `Double` precision noise before display formatting runs. Rounding to two decimals, stripping trailing zeros, and avoiding grouping keeps the field readable and parseable across unit switches.
- Material's date-picker dialog hard-requires a 360.dp surface, so padding its outer modifier does not shrink the visible calendar on compact phones. A Hermes wrapper must constrain the surface itself inside full-screen dialog bounds to create real side margins.
- PR result Value and Unit fields read more clearly as separate full-width rows. The stacked layout also gives converted numbers and localized unit labels enough room without competing for horizontal space.
- Destructive dialog actions read more clearly when they are spatially separated from dismissal and confirmation. A full-width action row can anchor delete at the left margin while keeping Cancel and Save grouped on the right.
- Scrollable dialog forms still need a keyboard-specific height budget. Reducing only the form body while the IME is visible keeps the fixed action row on-screen and leaves the fields reachable through scrolling.
- Keyboard-safe form behavior belongs in one shared container. Category, workout, event, PR-series, and PR-result dialogs now share the same scrollable body and fixed-action contract, preventing future forms from solving IME overlap differently.
- A new Personal Records result should inherit the selected current PR, not whichever result was entered most recently. Comparison rules and manual selection already define the user’s source of truth, so editor defaults should reuse the best selector instead of maintaining a second recency rule.
- Distance presets are meaningful only when distance is an input. Hiding them while Distance is the calculated output avoids controls that appear interactive but cannot affect the result, and generating the preset list from the configured unit prevents mixed kilometer/mile choices.
- Reactive calculators need a deliberate analytics boundary. Logging once when a screen session first produces a valid result gives Activities and trophies a useful milestone without recording every keystroke as a separate calculation.
- Material’s calendar grid needs nearly the full compact-phone width. A small outer gutter plus an explicit maximum width preserves the dialog shape on wider screens without compressing weekday columns and selected-day indicators on 360.dp devices.
- Calculator inputs are easier to scan when each time group stays on one row with equal-width fields, even on compact phones. Explicit preset units (`5 km`, not `5K`) and one shared elapsed-time formatter (`m:ss` or `h:mm:ss`) also keep Personal Records and Pace Calculator aligned with familiar sports-watch notation.
- A visible numeric default should not become an obstacle to replacement. Clearing the default zero on focus, preserving intentional leading zeros, and restoring zero only when a field loses focus empty makes watch-style values such as `3:09:04` straightforward to enter while retaining stable defaults.
- Browse detail headers should share one shell contract: small outer padding around the standard back-button touch target, a vertically centered title, and a weighted single-line title area. Omitting the row padding makes an otherwise identical icon and title look misaligned against sibling screens.
- Trophy icons can repeat across the levels of one block, but not between blocks—even inside the same family. Treating a block as family + metric and capping it at three levels gives the trophy shelf a clear visual grammar that can be enforced directly from domain definitions.
- App-wide snackbars cannot rely on nested screen Scaffolds for placement. A global trophy host must apply safe-bottom/IME insets itself and know which destinations expose a FAB; otherwise it can overlap either system navigation or a screen-owned action even when each local Scaffold is correct.
- Browse management screens should expose their primary create action through the same Scaffold-owned FAB pattern as other app destinations. Scrollable content then stays focused on management actions, while global snackbar placement must include the new FAB-owning destination.
- Navigation labels that represent destination collections should use the same localized plural terminology as their screen titles. Keeping the Events tab aligned with `race_events_title` avoids a singular tab pointing to a plural collection and provides a built-in cross-locale consistency check.
- A feature identity icon should remain stable between its Browse entry point, empty state, creation action, and content cards. Personal Records can still communicate category context through accent colors without replacing its Leaderboard identity with generic workout or storage icons.
- English product copy should avoid the Oxford-comma pattern `, and` across navigation descriptions, empty states, and confirmations. Legal text, generated build tooling, engineering rules, and historical documents retain their canonical wording because they are not app copy.
- Startup seeding and user-requested restoration are different category operations. `ensureSeeded` should initialize only a truly empty database; filling individual gaps there silently reverses intentional deletion, while the explicit Restore defaults action is the correct place to recreate missing built-ins.
- Activity subtitle separators should normalize their own surrounding whitespace because Android string resources trim edge spaces. Personal Record value formatting must also own the unit exactly once; appending a unit after calling the shared PR formatter produces duplicated labels such as `km km`.
- Personal Record Activity titles are more useful when entry actions carry the user-visible series name. Store that title as explicit metadata for new actions and keep the metric label as the formatter fallback so older Activity records remain readable.
- Manual personal-record selection is clearest as a compact radio control centered against the full history entry; keep its explanatory copy in accessibility semantics even when the visible label is removed. Selected and unselected radios must also share the same clickable footprint, because a null click action changes Material's minimum touch-target width and shifts the visual control away from the common trailing edge.
- Developer demo data should evolve with persisted features instead of clearing unsupported tables and leaving their screens empty. A useful preview spans every Personal Record metric and comparison path, emits representative Activity actions, and advances newly added trophy families in both mixed and completed trophy presets.
- Compose text-field assertions should target `EditableText` when a field has a label, because merged `Text` semantics include both the label and entered value. Release-notes UI fixtures should likewise use a version that exists in the production notes registry so they test click behavior rather than stale release data.
- Trophy thresholds mark when a badge unlocks, but they are not a ceiling on the underlying achievement count. Unlocked trophy details should keep showing the live count so earlier tiers still communicate continued progress beyond their target.
- Empty-state headings follow sentence punctuation, while compact action labels do not. When the same wording serves both roles, separate resources preserve that visual grammar instead of forcing button copy to inherit placeholder punctuation.
- Trophy descriptions are a cross-surface contract, not dialog-only copy. Locked, unlocked, and share variants must each include the tier target because share messages leave the in-app progress component behind.
- Trophy icon tests need to enforce the visual grammar in both directions: every level inside one family-and-metric block shares one icon, and that icon must remain exclusive to the block.
- Category deletion must repair every feature-owned category reference before removing the category. Workouts can move to the persisted Uncategorized category, while Personal Record families use their existing null category representation; leaving either reference orphaned breaks grouping and backup validation.
- A Personal Record result's family is part of its measurement contract. Editing may change the value, unit, date, and note, but moving the entry to another family can make its unit incompatible and invalidate a manual-current pointer, so the family stays fixed in both the dialog and ViewModel boundary.
- Time editors must normalize persisted units before splitting a value into hours, minutes, and seconds. Imported backups may legitimately retain minute or hour units even though newly entered time results are stored as seconds.
- Feature-heavy release notes stay clearer when they group implementation breadth into user outcomes. For Personal Records, the record workflow, calculator, unit preferences and cross-feature integrations are easier to scan than a list of internal migrations and UI refinements.
- Challenge trophy replay needs a full snapshot restore path for deleted challenges, because the undo flow rehydrates the parent challenge and its entries without replaying each entry as its own action.
- Completion-state metadata belongs on the mutation log itself. Logging `wasCompleted` and `isCompleted` at the change boundary keeps Activity and trophy replay aligned when a challenge crosses the threshold, reverses, or gets restored.
- Validation-driven Compose flows need a synchronous accept/reject boundary before dismissal so validation errors stay visible.
- Challenge lifecycle and `archivedAt` should stay outside the general editor to preserve the persistence invariant used by backup validation.
- Activity metadata is replay input. Progress updates need the challenge-specific quantity and date keys in addition to the display fields.
- Daily-first challenges work best when the UI exposes the per-day obligation directly and leaves total-goal math to the calculator. That keeps the quick-add chips, debt summary, and required pace consistent with the user’s mental model without reintroducing unit-specific screens.
- The backup schema for Challenges should stay integer-only at the boundary even when the calculator carries more nuance internally. Keeping `targetType`, integer quantities, and ISO dates in the payload makes older decoders easier to reason about and keeps replay checks deterministic.
- Nested challenge dialogs should follow the same Hermes back behavior as other feature shells: system back closes the modal first, then the nested route. Tests that rely on toolbar back alone can miss that behavior and become brittle around dialog overlays.
- Challenge details read better when history stays inline and the action menu moves into the toolbar. That removes a second navigation surface, keeps the FAB as the single custom progress-entry action, and frees the detail screen to spend its height on the actual history list.
- Challenge delay is compared with the expected total through the end of today, so the displayed shortfall includes today’s planned work. The Today card owns the recovery target and subtracts today’s entries once; this separates the date-anchored comparison from the work still needed during the current day.
- Challenge detail screens stay easier to read when metric values and action buttons are split into separate cards. A 2x2 metric grid gives the “Today” numbers enough structure, and a dedicated quick-add block makes the primary actions look like actions instead of more status chips.
- Challenge list rows should share the same summary composition as the detail header when they display the same facts. Keeping title, tags, description, date, progress, and totals in one helper avoids subtle ordering drift while still letting archived rows opt out of the active progress bar.
- Challenge quick-add buttons should come from a challenge-stable base, not the live required pace. Required pace reacts to progress and debt recovery, while quick-add is an affordance for common entry sizes; tying the two together made the action buttons shift as the user used them.
- The recovery target is calculated from the balance at the start of today and stays stable while entries are added during that day. For daily challenges it keeps at least the original daily target, is capped by the start-of-day balance, and the remaining value subtracts today’s progress exactly once.
- Challenge category tags should use the same solid category color and contrast foreground as the category management list. Keeping one category-chip treatment across management, list, and detail screens makes category identity feel stable instead of status-like.
- Progress-entry rows are clearer when row content stays read-only and edit/delete move behind a trailing actions menu. That keeps archived history naturally read-only and leaves destructive actions behind an explicit menu without changing the underlying ViewModel operations.
- Challenge Activity entries should first exhaust existing action metadata before expanding logging contracts. Quantity, entry date, target, category, date range, and recovery state already make progress events much more useful, while avoiding new replay or schema compatibility concerns.
- Challenge progress percentages should describe real progress even when the bar fill is visually capped. Showing values above 100% preserves the meaning of exceeded challenges without changing the stable progress-bar affordance.
- Trophy family ordering is a presentation concern. Moving Challenges in the UI sort list keeps persisted trophy IDs and domain definitions stable while still preventing new feature families from jumping ahead of established trophy groups.
- Shared empty-state alignment belongs in the component, not in each screen. Giving the inner column the card width keeps centered content centered across empty lists, detail states, and future callers.
- Completion feedback is strongest when persistent recognition and transient celebration are separate. A derived achievement hero remains visible from current challenge status, while a short Konfetti burst and confirmation haptic run only when progress crosses the completion threshold; no persisted "seen" flag is needed.
- Challenge completion confetti should originate from the achievement moment, not from unrelated screen edges. Center-origin bursts moving laterally feel tied to the completed card, and seeding the palette with the challenge category color keeps the celebration connected to the challenge identity.
- Progress percentages need display precision that preserves semantic truth. One decimal gives useful feedback, but incomplete progress must never round to 100.0%; the visual bar can still cap at 100% independently.
- A History date header can summarize existing entries without changing persistence. Summing quantities per date gives users the day's completed amount while individual entry actions remain unchanged.
- Nested challenge screens should identify themselves in the toolbar. The list uses the collection title, while detail uses the selected challenge title and falls back to the editor label only while selection is unavailable.
- Challenge demo data should exercise detail-screen states, not just list rows. Mixing daily and total targets, repeated same-day entries, no-progress starts, active completions, debt, and archived completions keeps the developer preview useful for validating summary metrics, history grouping, entry menus, hero states, and progress percentages together.
- Backup import diagnostics need one cross-layer tag and stage-specific messages. Document access, decoding, relationship validation, snapshot validation, transactional writes, settings side effects, and final success fail at different boundaries; relationship failures should name the relation and stable IDs, while payload contents and user-authored fields stay out of logs.
- Reversible snackbars should use the shared neutral surface instead of Material's inverse default colors. A delete with Undo is completed feedback with a recovery action, so `surfaceVariant`, `onSurfaceVariant`, and `primary` keep it consistent across light and dark themes without implying an unrecoverable error.
- Challenge progress deletion and restore actions still need the parent challenge metadata even though the changed entity is a progress entry. Without `challenge_title`, old Activity records should fall back to generic challenge-progress titles because the formatter does not have repository access. Multi-part Activity subtitles are easier to scan as separate lines than as sentences joined by bullet separators.
- Challenge completion is best represented as presentation over the existing progress action when metadata says `was_completed=false` and `is_completed=true`. That gives users a distinct completion Activity card and Completions filter entry without double-logging the same state change or adding persisted action contracts.
- Challenge lifecycle Activity titles already carry the state transition intent. Subtitles should show durable context such as target, dates, and category, while target-change copy should be emitted only when old and new target values are both present and truly different; snapshots like lifecycle or create defaults should not be rendered as before/after diffs.
- Quick-add controls should use symbolic labels such as `+ value` when the action context is already established by the surrounding card. This keeps equal-width buttons stable across locales without duplicating a translated verb in every action.
- Challenge creation trophies should follow the same three-level cadence as nearby challenge milestones. Using 1/5/15 keeps "Challenge Accepted" retroactive from existing create logs, while related names and a shared icon make the series read as one block instead of three unrelated rewards.
- Developer demo seeding must restore default categories before creating category-linked fixtures. Startup seeding should still initialize only an empty category table, but demo presets rely on the stable IDs for Run, Cycling, Strength, Swim, Mobility, and Other; otherwise a dev backup can export orphaned workout, challenge, or Personal Record references that strict import validation correctly rejects.
- Numeric parsing is only the first challenge-validity boundary. Daily targets must also fit their inclusive date range, accumulated progress must remain representable, and proportional calculations should avoid overflowing an intermediate value when the final result still fits.
- Versioned backup decoders must convert malformed dates and nullable-field type errors into structured failures before repository validation. Letting parser exceptions escape breaks the import contract even when the transactional write layer is safe.
- Room migration coverage should test every new step and the complete supported upgrade chain. Verifying the final column shape catches gaps that a table-existence-only test cannot see.
- The pre-PR verification gate must include ktlint or the full Gradle build. Compilation, Detekt, lint, and tests can all pass while source-set-specific formatting checks still fail in CI, especially for instrumentation-test fakes with long generic signatures.
- Challenge recovery detection must account for dates that have no progress entries. Checking the scheduled checkpoint immediately before each recorded entry catches missed whole days without expanding long challenges into one row per calendar day.
- Backup import validation needs to validate aggregate quantities, not only each individual row. A set of individually valid progress entries can still overflow the calculator's representable total and should fail before replace-mode import writes anything.
- Trophy replay should treat Activity metadata as untrusted historical input. Malformed challenge dates should skip the affected replay action instead of crashing recomputation for every trophy.
- Saveable Compose state should store primitive representations for temporal values. Persisting a nullable epoch day keeps progress dialogs alive across recreation without adding custom savers or widening UI state ownership.
- Release notes for a broad feature should separate the core workflow, live guidance, interaction details, and cross-feature integrations. This keeps Challenges understandable to users without exposing database, backup-schema, or navigation implementation details.
- Refactors that simplify nullable state-derived conditions need behavior-level tests, because Kotlin smart casts can prove a value non-null inside one branch without proving that the surrounding branch is redundant. Static analysis is useful for finding dead declarations and resources, but existing tests remain the guardrail that separates cleanup from a silent behavior change.
- Keeping one `strings.xml` per locale can still be maintainable if every locale follows the same feature-block order. Reordering by resource key preserves Android compatibility while making misplaced Activity, Browse, and feature strings easier to spot.
- Shared constants should describe stable domain concepts, not every repeated literal. Time/measurement conversions and `StateFlow` sharing timeouts benefit from central definitions, while demo values, trophy thresholds, UI presets, and undo windows remain clearer near their owning feature.
- Eliminating `!!` is most valuable when paired with a Detekt rule. Tests can keep the same fail-fast intent by asserting non-null before comparing values, while production code should capture nullable state once and branch from that snapshot.
- Moving Room and Hilt from kapt to KSP should keep Room schema output explicitly configured, because instrumentation tests read those schema assets. Pairing AGP and Gradle updates in the same build commit makes compatibility warnings easier to separate from app refactors.
- Dependency updates are safest when constrained by the installed Android SDK. Compose BOM `2026.08.00`, AndroidX Core `1.19.0`, Lifecycle `2.11.0`, and Hilt Navigation Compose `1.4.0` require compile SDK 37, so SDK 36 branches should stop at the latest versions that compile locally and defer the rest to an explicit SDK bump.
- Tooling major updates can be larger than dependency refreshes. `ktlint-gradle` 14.2.0 enables style expectations that touch many androidTest files, so it should be handled as its own formatting migration instead of bundled with runtime/test library bumps.
- Kotlin/KSP updates can surface stronger Compose lint and compiler diagnostics without requiring behavior changes. Locale-sensitive UI formatting should read the observable Compose locale and pass it into pure helpers, while ViewModel defaults can keep using platform locale until locale state is explicitly modeled there.
- Repeated infrastructure configuration should become a named project contract before large-screen decomposition starts. A shared `stateInWhileSubscribed` helper keeps ViewModels aligned on the same subscription policy, while unit-to-meter helpers keep Pace Calculator from re-declaring measurement constants already owned by settings/domain concepts.
- Personal Record editor defaults are a presentation rule with domain dependencies, not composable state. Computing the preferred unit, current-best seed, normalized time parts, validation, and submission through pure inputs keeps create and edit behavior characterizable while dialogs retain only ephemeral UI state.
- Personal Record dialogs form a stable boundary when route state identifies the active family or result and the dialog owns only temporary controls such as menus, wheels, and the date picker. Delete confirmation can use the same rule: the route performs the mutation while the dialog renders state and emits intent.
- Personal Record grouping is presentation logic worth characterizing separately from Compose. Sorting categories and series before rendering lets shelf cards, empty categories, and the uncategorized tail keep one deterministic contract while detail history remains focused on a single family.
- Pace Calculator presets carry stable measurement values while their labels belong to resources. Representing presets as resource IDs plus meters keeps the builder pure and testable, while the screen controller continues to own session input and the one-time calculation log.
- A large Compose route is small enough when its remaining code describes navigation, active dialogs, screen chrome, and intent forwarding. Personal Records reached that boundary without moving repository mutations, Activity metadata, or persisted models into presentation helpers.
- Locale-sensitive formatting is an app boundary, not a hidden platform read. Injecting a small `LocaleProvider` lets ViewModels keep their current behavior while tests control the locale explicitly, and it leaves Compose-only locale observation in the UI layer where recomposition can react to configuration changes.
- Activity metadata helpers should group repeated key sets by meaning. Category transition metadata appears in multiple challenge actions, so one helper reduces drift without changing persisted metadata keys or expanding the logging contract.
- Test fixtures should use the same shared constants and formatter helpers as production when they assert domain concepts. Replacing local `""`, meter conversion literals, and ad-hoc medium-date formatters makes tests less brittle while still keeping user-visible expected text explicit.
- Large Compose files can be decomposed first at pure presentation seams. Challenge history grouping, inclusive-day pace calculation, status labels, and status colors share one display contract, so extracting them with characterization tests reduces screen ownership without moving state or changing navigation behavior.
- Challenge date input is shared editor infrastructure, not progress-dialog-only UI. Keeping the field and localized picker with the progress dialog while exposing the shared pieces internally avoids duplicate saveable date behavior across the two Challenge editing flows.
- Challenge list tabs own sorting, paging, empty states, and card selection, while the screen route owns navigation and dialogs. Keeping that boundary explicit preserves screen-level state restoration without coupling list rendering to the route controller.
- ViewModels are better decomposed by extracting deterministic rules before extracting mutation coordinators. Challenge editor defaults and arithmetic/date validity rules now accept all inputs explicitly, which makes their behavior testable without repositories, clocks, or coroutine scope.
- Challenge screen chrome and history cards are independent visual responsibilities. Moving them behind narrow data-and-callback inputs keeps route-level navigation separate from list/detail presentation while preserving existing test tags and interaction ownership.
- Completion feedback can be split by lifetime without changing the detail route: the derived achievement hero belongs in a stable presentation component, while the haptic-backed confetti burst keeps its local ephemeral state. That boundary keeps screen-level completion detection and tags intact while making both visual responsibilities independently readable.
- The challenge editor is a feature-level dialog, not route-control logic. It can own its temporary picker visibility, category filtering, target preview, and save/cancel callbacks while the route continues to own the durable editor state and navigation back from category management.
- Detail action cards can be presentation-only even when they display live calculation data. Giving the Today metrics and quick-add controls narrow value-and-callback inputs keeps the detail route responsible for mutations while making the card hierarchy reusable and easier to scan.
- The detail summary is a container around the same summary content rendered by list cards. Extracting only that container preserves one shared fact-and-status composition while preventing the detail route from accumulating another visual wrapper.
- Overflow actions own only ephemeral expansion state and callbacks. Moving that menu out of the route keeps archive/reactivate/delete intent at the caller while making the menu's accessibility labels and dismissal behavior consistent in one place.
- Progress display is a self-contained presentation contract: it owns capped visual fill, localized semantic percentage, and the incomplete-at-99.9% safeguard, while calculation results remain the source of truth for both list and detail views.
- List cards are separate containers over the shared challenge summary. Keeping click handling and active-progress tagging at the card boundary leaves the summary reusable by the detail surface without duplicating status and date presentation.
- The challenge summary is the final shared visual seam: title, tags, dates, optional description, and progress presentation now travel together, leaving the main screen to coordinate routes and dialogs rather than render feature content.
- Settings labels can remain reactive without embedding enum mappings in composables: pure resource selection keeps every option testable, while Compose resolves the current language. Backup date formatting similarly needs explicit locale and zone inputs, including its existing raw-value fallback for malformed timestamps.
- Settings sections are safest to extract along existing card boundaries: units stay inside Workouts, and release-note visibility stays with the content that owns it. External intent launchers can move independently when their resolved messages are passed in and the original fallback, logging, and toast behavior is retained.
- Settings persistence and UI tests cover different failure modes: repository tests verify emitted values and stored tags/names across instances, while Compose tests verify reactive summaries and callback wiring. The release-note UI fixture also needs a supported version; an obsolete version silently turns the version card passive by design.
- A passing Gradle lint task is only evidence for its configured sources. In this checkout ktlintCheck discovered Kotlin build scripts only, so Settings validation additionally supplied its main, unit-test, and instrumentation sources through a temporary init script, without changing project-wide build configuration.
- Weekly Training stays safer to refactor when section assembly, day/date mapping, slot grouping, and slot-policy decisions are pure helpers keyed on `dayOrder`. That keeps the route focused on scroll, drag, and callbacks while exposing the stale-remember bug if the order changes without new workouts.
- Progress summary code stays easier to verify when the date window is spelled out in the rules instead of hidden in the ViewModel. Keeping the weekly readout, trend, category mix, and next-focus selection pure let the screen own only flow combination and formatting edges, and the deterministic tests caught the important boundary cases around stored week starts, display-week windows, and empty history without changing navigation or persistence.
- Progress screen decomposition works best when the route file stops at state selection and the section cards move together into one parts file. That keeps the empty-state branch, section switch, and shared callbacks easy to follow while letting the chart, support cards, and recent-activity layout evolve without turning the route back into a 800-line composable.
- Splitting a large Compose feature is smoother when shared frame helpers are kept separate from the section bodies. Once `ProgressSection` and `ProgressSupportBlock` stood on their own, the readout, trend, mix, support, and activity blocks could move into a dedicated file without changing callbacks, preview behavior, or the tests that exercise the screen end to end.
- Weekly Training was easier to cut once the route stopped owning menu rendering and dialog composition. Keeping the screen focused on state, `WorkoutDialogDraft` forwarding, and mutation dispatch made the add/edit/delete flows easier to verify, while the reusable menu, filters, and dialog wrappers stayed small enough to test and lint in isolation.
- Activity formatter cuts stay safer when title routing keeps entity-first dispatch and the fallback global action title remains the last step. Moving the shared date/label helpers into one support class and keeping the domain builders in their own files preserved the old replay text while making the formatter easier to test by family instead of as one long switch.
- Trophies refactors are safest when the route stays as a controller and the family/section builder owns ordering, grouping, and count rules. Keeping categories without names in the totals but out of rendered sections preserved the old behavior while still giving the UI a pure seam to test.
- Auditing refactor completion requires checking acceptance criteria separately from file extraction: Demo Data now has domain seeders and codec round-trip tests, but ordered writes do not provide the transaction promised by the plan, and codec success alone does not exercise repository import.
- Backup extraction should preserve its existing failure boundaries: Room replacement is transactional, while settings are applied afterward on a best-effort basis. A validation rejection before writing cannot prove rollback after a partial write; that needs a failure injected inside the Room transaction before moving the writer into its own responsibility.
- A fixed ViewModel clock does not make a Compose restoration test deterministic when the screen separately calls `LocalDate.now()`. The Challenges restoration check expects August 28, 2026, while the screen clamps the real current date to the challenge end date; the audit reproduced this failure both in the feature suite and in isolation, so that test boundary needs correction before declaring Challenges verification complete.
- Challenges restoration tests should assert the rendered date value they actually observed, not a guessed calendar day. The screen clamps its default progress date against the live system date, so a fixed ViewModel clock alone does not make Compose state restoration deterministic.
- Backup rollback coverage is strongest when the test injects a failure after partial writes have already started. A real SQLite abort inside the transaction proves the import rolls back the entire snapshot, while a settings-only failure can stay best-effort after the core commit.
- Codec-generated backup snapshots are safer than hand-built raw JSON when the test only cares about downstream import behavior. Building the snapshot object first keeps the fixture aligned with the schema contract and avoids chasing section-order or comma mistakes in string literals.
- Progress presentation mappers belong beside the summary builder when they only translate domain records into UI cards. Keeping activity formatting, trophy-card mapping, and locale conversion outside the ViewModel leaves flow combination as its remaining responsibility, while explicit preview fixtures make empty, partial, complete, and selected-day calendar states easy to inspect.
- Weekly Training’s remaining ViewModel complexity is mutation orchestration, not presentation. Moving category normalization, workout mapping, completion action selection, and delete-bucket calculations into pure rules reduced the controller without changing repository writes, undo ownership, or Activity metadata contracts.
- Refactoring guardrails work best when responsibility boundaries lead and line counts trigger review. A cohesive domain engine or fixture catalog can stay large, while a smaller class mixing state, persistence, formatting, and logging should be split before its size becomes a problem.
- Magic-value cleanup is clearest when constants name intent rather than syntax. Enum-backed parsing preserves tolerant Activity replay behavior, while feature-specific alpha and line-limit names document visual decisions without turning obvious layout weights or mathematical bounds into noise.
- KtLint coverage must be validated against the files it claims to protect. With AGP 9 and the current ktlint Gradle plugin, the built-in Android source-set tasks were not registered, so an explicit CLI-backed source check was needed. The proof should include a failing production `.kt` and test `.kt` in a disposable copy, not only a passing main checkout.
- Migration tests should prove old data survives, not only that Room accepts the final schema. Creating databases at versions 1, 4, 5, and 6 with representative rows catches default-value assumptions for workouts, Personal Records, challenge progress, and nullable columns added later.

- Category delete/reorder commands are safer as feature-level Room transactions than as ViewModel orchestration. Keeping reassignment, category mutation, and Activity logging inside one coordinator lets logger failures roll back the same database state that the user action describes.

- Deleting a manual Personal Record entry should update the selected-current reference with a narrow DAO operation inside the same transaction as the delete and Activity log. That avoids rewriting stale family fields while still preventing orphaned manual selections.
- Completion commands for weekly items need to read the persisted workout inside the Room transaction before logging. That makes repeated completion taps idempotent and keeps Activity aligned with the event type/category actually stored, while the ViewModel can still own optimistic UI and undo presentation.
- Undoing completion should use the same persisted-state command boundary as completion itself. Re-reading the current workout inside the transaction prevents undo logs from relying only on a stale UI snapshot and lets logger failures roll back the restored completion state.
- Move/reorder undo should restore only the positions captured by the pending undo action, then normalize the restored buckets inside the same transaction. Tests should assert that command boundary instead of expecting unaffected rows to be included in the UI snapshot.
- Delete undo needs to restore the full deleted workout snapshot and reapply captured sibling positions before normalizing. Keeping insert, ordering repair, and Activity logging in one transaction prevents a recovered row from surviving when the undo log fails.
- Copy-week undo is also a display-week replacement contract: delete the current 7-day target window, restore the previous snapshot, and log the undo together. Reusing the display-week replacement DAO keeps split storage-week behavior consistent with the forward copy path.
- Creation commands should calculate the next order from Room inside the same transaction that inserts and logs the item. Computing order in the ViewModel leaves a race window where the logged order can differ from the persisted bucket after concurrent edits.
- Weekly deletion is safer when delete, affected-bucket order normalization, and Activity logging share one Room transaction. The ViewModel can still keep the pre-delete UI snapshot for undo, but persisted delete metadata should come from the entity that was actually removed.
- Weekly move/reorder can keep the existing UI ordering rule while moving persistence behind a command that receives explicit schedule changes. The transaction boundary should re-read the moved workout before logging so Activity reflects the stored event type and previous position.
- Weekly details updates need to log from the persisted pre-update entity, not only from the UI snapshot. Moving details, optional date rescheduling, race-event source-bucket normalization, and Activity emission into one Room command keeps edit metadata and database state atomic while preserving ViewModel category normalization.
- Copying the previous week should treat replacement and Activity logging as one command. Returning the replaced workouts from the transactional command keeps undo behavior intact while preventing a copied week from being persisted without its Activity entry.
- Backup import has two honest consistency boundaries: Room replacement can be atomic, while settings restoration is a later DataStore edit. Reporting `partial` when settings fail preserves the imported core data without pretending the whole app state was restored.
- Backup export remains a cohesive aggregation boundary even though it receives several DAOs. Keeping the long-parameter suppression on the exporter is acceptable here because the class has one responsibility: collect a consistent Room snapshot plus one settings snapshot and map them into the versioned JSON model.
- Backup document launchers can stay in Compose while stream and tree access move behind a gateway. That keeps Android activity-result ownership in the UI but removes `ContentResolver` and `DocumentFile` details from the route, making write-result policy easier to test separately.
- Moving backup actions into a dedicated ViewModel can be staged safely by first changing the Browse backup route to call the new owner while leaving the old Settings methods in place. The follow-up cleanup can then focus on constructor and test churn instead of mixing ownership changes with file IO behavior.
- Once Browse routes call a dedicated BackupViewModel, SettingsViewModel should keep only preferences, developer actions, and display state derived from settings flows. Backup mutations and Activity metadata stay with the operation owner, which keeps import/export behavior testable without broadening Settings responsibilities.
- Backup UI operations need an explicit single-owner busy state instead of relying only on disabled buttons. Activity-result callbacks can arrive after recomposition or repeated taps, so the ViewModel should reject concurrent import/export/folder commands and expose that state for presentation.
- Backup import confirmation should persist a private payload token, not the selected JSON itself. A token in SavedStateHandle keeps rotation recoverable, while a missing cache file after process cleanup can be reported as an interrupted operation instead of turning confirm into a no-op.
- AppCompat application locales on API 32 and older need an AppCompat host activity and theme, even when the visible UI is fully Compose. Keeping the language-to-tags rule pure makes the system-language reset and explicit app-language path testable without tying tests to platform LocaleManager state.
- Non-Compose strings need the same effective locale as the app UI. Resolving blank language tags through the app locale provider keeps default categories and Activity summaries aligned with AppCompat or platform application locales instead of falling back to a stale application context.
- App language startup should be idempotent instead of skipping the first observed preference. Applying the saved language on launch and syncing platform changes on resume lets API 33+ settings and in-app preference converge without logging a duplicate in-app language action.
- For an app-managed language picker, App Bundle language splits can remove resources the in-app picker expects to switch to later. Disabling language splits keeps all supported translations installed with the app; release bundle validation may still require cached Compose mapping artifacts or a network-enabled Gradle run.
- Event creation from the Events screen is safer when it enters through the same weekly command boundary as calendar race-event creation. The Events route can still own date validation and UI messages, while insertion order, persisted row creation, and Activity metadata are emitted by the shared command transaction.
- Event edits should reuse the weekly details command when they can change both schedule and content. That keeps date moves, details updates, source-bucket normalization, and Activity metadata in one transaction, while the Events ViewModel keeps only validation and success messaging.
- Race-event completion can share the weekly completion command without losing the Events undo UX. The command should own persisted completion and Activity metadata, while the Events route keeps the pre-change UI snapshot only to present and replay the undo intent.
- Once Events mutations use the weekly command repository end to end, the route no longer needs direct Activity logging. Delete undo can still preserve the Events-specific append-on-restore behavior by passing a restored workout snapshot with the calculated order into the shared undo-delete command.
- Challenge editor restoration should live with the ViewModel state owner, not only with a Compose saver. Persisting selected challenge id and primitive editor fields in SavedStateHandle keeps a recreated ViewModel aligned with the visible draft while preserving the default date window when no saved editor exists.
- Restored challenge selection needs to preserve the requested id separately from the loaded entity. Exposing the selected id while the entity is still null lets the UI keep its navigation intent during initial repository emissions instead of treating loading as no selection.
- Restored challenge drafts need category validation at save time because the category list can change while the editor survives navigation or process recreation. Blocking an unavailable category with localized feedback preserves the user's draft without writing a stale foreign reference.
- A restored challenge selection needs an explicit missing-state signal once repository data has reconciled. Keeping the requested id, marking the entity as missing, and letting the route return to the list avoids rendering an empty detail screen as if it were a valid loading state.
- Challenge editor saves should clear drafts only after the repository write and Activity log complete. Catching save failures inside the ViewModel keeps the user's restored draft editable and surfaces a localized retry message instead of losing fields or leaking coroutine failures.
- Restored challenge edits need to carry the original challenge id through the SavedStateHandle. Saving after ViewModel recreation should update the existing row and then clear the draft, which guards against process recreation turning an edit into a duplicate create.
- Challenge calculations should be driven by challenge/progress/date inputs instead of editor text changes. Splitting the calculation flow from the editor flow lets draft typing remain local UI state while persisted progress or date changes still refresh challenge summaries.
- Progress summaries need an observable date input, not a one-time clock read inside the combine. Feeding the current date as a flow lets week windows advance without repository emissions, and tests should use a stable fake provider so the production midnight timer does not leak into coroutine test scopes.
- Events should classify upcoming and past race events from ViewModel state, not from a fresh Compose `LocalDate.now()` read. Carrying `today` through `EventsUiState` keeps list grouping, countdown labels, and validation aligned with the same observable date source.
- Screens that collect long-lived ViewModel state should use lifecycle-aware Compose collection once the dependency is available. That lets the `WhileSubscribed` state flows pause upstream work while the screen is stopped, including the current-date timer introduced for Progress, Events, and Challenges.
- Activity, Trophy, and Progress state builders can keep their public StateFlow shape while moving list grouping, trophy computation, and summary assembly off the collector context with `flowOn(Dispatchers.Default)`. This preserves ordering/latest-emission semantics while avoiding main-thread presentation aggregation.
- The current-date flow should emit immediately on every new collection, not only after a scheduled midnight delay. That behavior is what lets lifecycle-aware screens catch up after being stopped in the background without waiting for another repository emission.
- Events is easier to evolve when route ownership and content rendering are separate. Keeping dialog state, snackbar handling, and pending draft consumption in the route while moving list grouping/cards into a content file reduces coupling without changing the category/date picker flow.
- Even tiny private UI-state carriers should stay out of ViewModel classes in Hermes. Moving `ChallengeCalculationState` into its own presentation file keeps the ViewModel focused on flow assembly and respects the project boundary for dedicated state types.

- Instrumented repository tests should assert the persisted/logging contract rather than stale UI assumptions: generated Room IDs must flow into Activity assertions, normalized Personal Record values use storage units, and undo-delete fixtures must describe the sibling positions needed to reopen the restored item slot.

- Manual smoke after stabilization should use the same app clock/device date assumptions as the UI. In the 2026-09-13 emulator run, Challenges default dates and Progress next-focus cards reflected the emulator date, while DatePicker needed an explicit day selection before Save would return the chosen date to the event editor.

- PR feedback that changes ViewModel state exposure can require test collectors too: `stateIn(WhileSubscribed)` keeps UI lifecycle behavior honest, but unit tests that assert `.value` after mutations need an active collector or they only observe the initial snapshot.

- CI can expose extra intermediate emissions in Flow-based ViewModel tests that local runs may not hit. When asserting a state after mutating a fake clock/date provider, advance the test scheduler and wait for the semantic state instead of assuming a fixed small number of emissions.
- Material You is safest as an opt-in preference layered over the branded Hermes palette. Persisting it separately from light/dark mode keeps imports from older backups visually stable, while schema v7 can require the boolean only when settings are present and let schemas 1-6 synthesize the branded default.
- Category reordering needs two different interaction contracts over one Activity story. Up/down actions can keep neighbor moves, but drag needs a final index command that shifts the visible range atomically and logs one `REORDER_CATEGORY` entry after the database has accepted the new order.
- Browse works better when it borrows the Categories row grammar without copying its controls. A neutral elevated row, small brand-tinted icon, and trailing chevron preserve navigation affordance while avoiding the oversized icon-container pattern that makes the app feel like a generic dashboard.
- Settings feels more consistent with Browse when preference destinations are standalone quiet rows instead of grouped cards with internal dividers. Keeping detail-choice screens inside cards preserves form density, while the main Settings launcher reads like the rest of the refactored navigation surfaces.
- Backup is clearer when export, import, and folder actions are peers rather than two grouped cards. Separate rows make the operation choices scannable, keep disabled semantics on each action, and align the utility screen with the Browse and Settings launcher grammar.
- Trophies should communicate progress without turning every shelf item into a decorative tile. Neutral locked cards plus restrained unlocked accents keep the achievement system readable while preserving the badge artwork as the focus.
- Events cards are easier to scan when category color behaves like metadata rather than the full card background. A neutral surface with a slim accent strip keeps race timing prominent while still letting Run, Cycling, Swim, and Other remain recognizable.
- Personal Records shelf cards should treat category color as a grouping cue, not a badge decoration. A slim rail plus tinted leaderboard icon keeps the record value hierarchy clearer while still aligning families with their training categories.
- Calculator screens benefit from a clear output anchor even when the inputs stay form-like. A restrained result rail and primary-colored calculated value make the answer easier to find without making the whole utility screen feel decorative.
- Activity feeds read better when timeline meaning is expressed as a narrow structural accent instead of another icon or filled card. Keeping the event body neutral preserves dense history scanning while the rail gives the log a stronger chronological rhythm.
- Challenge list cards can use category color as a structural cue without changing the progress vocabulary. A narrow rail keeps category identity visible while leaving target chips, status chips, and progress bars responsible for their own meanings.
- Progress support blocks work better as neutral, bordered sub-surfaces than as filled panels. That keeps charts and readouts dominant while still making secondary actions like Next focus feel tappable.
- Weekly workout rows need category color to identify training type without owning the whole card. Neutral card bodies with category borders keep dense planning readable while completion controls, chips, and descriptions remain visually stable.
- Challenge detail works best when celebratory state is structural rather than a full filled banner. A primary border and icon can still signal completion while the neutral surface keeps Today metrics and history from competing with the summary.
- Personal Record detail benefits from matching the shelf grammar at a smaller scale. A slim category rail carries the family identity through current-best and history cards without turning every record value into a colored tile.
- Small affordances should follow the same quiet surface language as larger cards. The Home TBD help button stays discoverable with a border and icon while avoiding another filled bubble competing with workout rows.
- Dialog fields should not introduce a different visual accent language from the screen that opened them. Using quiet field fills and outline-variant borders keeps forms readable without making every inactive field look like a selected state.
- A final screenshot pass needs explicit navigation target verification, not just scripted taps. Bottom navigation hit areas sit above the gesture bar, so regression captures should confirm the destination title before treating files as valid.
- Categories still benefit from the established `TitleChip` pattern even after the row shell becomes quieter. Pairing color and name in one chip keeps category identity consistent with workout rows, event cards, and picker fields.
- Backup actions need grouping even when each action is a standalone row. Export/import share a data-transfer context, while backup folder selection is a storage preference, so a subtle separator helps without adding extra copy.
- Trophy shelf items feel less generated when category color is structural rather than decorative. Replacing full colored frames with a single left rail keeps the card neutral while category-tinted icons preserve the achievement identity.
- Trophy rails need a neutral frame to keep card boundaries legible. The category rail can own the left edge while a thinner low-alpha surface frame defines the remaining edges without making the category color feel like decoration.
- Trophy card borders make text proximity more noticeable than borderless cards. Title blocks need their own horizontal inset so the label reads as card content instead of touching the structural frame.
- Event cards should share the Trophy rail/frame grammar when category color is structural. A category-only left rail plus neutral hairline frame keeps Events connected to Trophies without letting every card edge compete for attention.
- Personal Record cards should use the same rail/frame vocabulary as Trophies and Events. Keeping the category rail at the shared width and the remaining frame neutral makes category-owned surfaces feel connected across feature shelves.

- Pace calculator results should not borrow category-card rail language when there is no category metadata. A distinct result container tone makes the computed output read as an answer instead of another input or category-owned card.

- Activity timeline rails should share the same physical rail and neutral-frame vocabulary as later category-owned cards, even though their color represents chronology rather than category metadata. Keeping the geometry consistent makes the UI family feel intentional.

## Home schedule state rows stay neutral

Rest, unavailable, and sick rows on Home are not category-backed planner blocks, so they should not inherit the full category-color treatment used by workouts and race events. A neutral surface with the standard outline keeps them readable as schedule states while preserving the stronger calendar-like color language for actionable training items.

## Challenge list and detail share one summary surface

Challenge detail headers should use the same summary container as challenge list cards instead of copying the rail, frame, spacing, chips, and progress arrangement. Sharing the component keeps category identity, target tags, progress state, and border treatment connected across list and detail while leaving detail-only metric and action cards separate.

## Help icon buttons share one neutral treatment

Help affordances appear in Home, Categories, and Settings detail screens, so they should come from one shared component instead of repeating local circle surfaces. The shared neutral bordered treatment makes help read as secondary guidance across destinations without inheriting feature/category colors.

## Dialog field labels should blend with dialog surfaces

Outlined dialog fields read calmer when the field container is transparent and the floating label notch shares the dialog surface. This preserves the form boundary without creating small contrast islands around labels, especially in dark mode.

## Event card dividers should respect the category rail

When a card uses a structural category rail, internal separators should begin after that rail instead of crossing it. This keeps the colored rail visually continuous while preserving the footer/content division inside the neutral card body.

## Category drag should follow measured rows

Category reordering feels smoother when drag targets come from actual row bounds instead of a shared row-height estimate. Updating the target both during drag deltas and during edge autoscroll keeps quick drops responsive while still supporting stationary autoscroll near the list edges.

## Release notes should track the release shape

When a release is mostly stabilization and polish, the in-app notes still need to describe user-facing outcomes instead of mirroring commit-level or implementation detail. Keeping Added, Changed, and Fixed sections in the current release resources lets Settings present a concise product summary while the changelog preserves the fuller engineering context.

## README positioning should follow the shipped product

Hermes has grown beyond a weekly planner, so public docs should describe the full user journey: plan the week, track progress, prepare events, follow challenges, keep records, and own local data. Screenshot galleries should favor current high-signal surfaces over older utility screens when space is limited.

## Built-in category labels need translation history independent of the last switch

Category rows store their rendered name, so a language change must decide whether that value is still an automatic built-in label or a user rename. Matching only the immediately previous locale loses that distinction after an interrupted or rapid switch; comparing against every supported built-in translation lets stale labels recover while leaving unrelated custom names alone. The compatibility rule intentionally treats a custom name that exactly equals a built-in translation as automatic because the existing schema has no rename marker.

Language reconciliation is serialized with a mutex and reads the latest persisted preference before processing. The app also reconciles after applying the platform locale and on resume, which covers system-language changes and avoids making the stored category text depend on a stale locale snapshot.

Automatic reconciliation is derived localization state, so it does not emit separate category-rename Activity entries; the existing language-change action remains the user-visible history event.

## Presentation dispatcher tests need the same scheduler as the test scope

Moving a `StateFlow` transformation to `Dispatchers.Default` keeps production collection work off the UI context, but it also makes virtual-time tests depend on a real worker thread. Injecting the computation dispatcher preserves the production default while allowing tests to run the complete flow on their controlled scheduler, preventing a green pull-request run from becoming a flaky post-merge build.

## Challenge charts describe recorded quantities over elapsed time

A challenge chart must keep the elapsed interval visible even when recording began late. Zero-filled past buckets expose the inactive months, while stopping at today or the challenge end avoids presenting future days as missed activity. Weekly and monthly points are sums, so the UI labels the grouping and the exact clipped interval rather than implying that a weekly value was recorded in one day.

Chart aggregation stays in a deterministic presentation function over existing entries; it needs no storage or backup changes. Filters and point selection are temporary viewing state and intentionally do not create Activity events. Existing progress mutations retain their Activity logging.

The chart, summary calculations, and progress-entry defaults now share the ViewModel's observable date. Using a separate system-date call in Compose would otherwise let a fixed test clock or midnight update disagree with the data shown on the same screen. Horizontal chart gestures are separate from vertical scrolling, and accessibility actions provide the same point-by-point inspection without requiring precise touch.

The plot and date labels now share a column so the value axis only reserves room for its actual labels. One elapsed day is a single observation: show the value immediately and omit filters that would all display the same date. Completing a longer challenge early leaves its history readable through today or the scheduled end. Seed chart examples alongside chart changes so a fresh demo dataset exercises same-day totals, sparse history, and every time grouping without manual setup.

## Android CI must select CPU emulation explicitly

The persistence job installs the current stable emulator, so fixing the Android API level does not fix the emulator binary version. Emulator 37.3.10 rejects the action's `-accel off` fallback unless software CPU emulation is explicitly enabled. Give the job user access to KVM when the device exists, and opt into TCG with a longer boot allowance otherwise. If boot times out, check the emulator's first startup error before investigating test code or increasing the wait.

## Release notes need a nonempty tag match

The release workflow used an awk range whose end pattern also matched its opening heading. The following `sed` then removed that single line, which explains the empty GitHub release body for v1.13.1. Start collecting after the matching heading, stop at the next version, and reject empty results and tag/app-version mismatches before building artifacts.

## Main tab labels can carry the screen title

The selected tab identifies the screen, so repeating its label in the content spends vertical space before the first calendar, card, or section. Removing the title and its spacing recovers that space on Home, Progress, Events, and Browse. Events starts directly with its event sections after removing the introductory subtitle and its grid item. Browse detail screens still need their own titles because the tab navigation is hidden there.

Screen headings and navigation labels have separate resource keys even when their text matches. Removing a heading requires checking each key's callers, then removing its unused translations across every locale. Home shares its heading key with navigation, so that resource still serves the tab label.

## Session notes and the Knowledge Base

The Knowledge Base makes notes from different weeks visible together. A shared list can read session notes from their source rows and later combine them with standalone notes. Editing through either entry point should update one record, so the list follows changes to the session and its undo lifecycle.

Session notes are persisted as nullable fields on the shared workout row. This keeps notes attached to both workouts and race events, preserves the existing one-tap completion path, and allows older backups and databases to restore with empty notes. The note command normalizes blank text to null and records its own edit timestamp.

## Notes need one owner and two ways to reach it

The Knowledge Base uses the original workout or race ID for session edits across weeks. Standalone notes have their own IDs, so list keys must include the source to avoid collisions. A legacy standalone row labeled SESSION has no link to recover. Treating it as a general note keeps it editable without guessing which workout it describes.

A missing draft leaves a note alone. A deliberately blank draft clears it. Keeping that distinction across the category picker protects edits, and sharing the save transaction prevents a partially updated workout. Activity records the action and source without copying private note text.

A compact-screen check with the keyboard open caught obscured dialog actions even after Compose tests passed. The form needs visible keyboard insets so its body can scroll while Save and Cancel stay reachable. A note indicator on the specific session also avoids competing with the calendar completion check.

## Retiring the Important label

The retired label never stored a reminder rule. Reading standalone rows as general notes keeps existing text, dates and IDs intact without rewriting the database or generating misleading Activity edits. The version 8 decoder still accepts the old label. Edits, restores and new exports use the general kind.

## Keeping session editors compact

Placing date and category first groups the two pickers together. The session note starts at one line and grows to three in both the session editor and Knowledge Base. Scrolling inside the field keeps longer reflections editable without pushing the rest of the form farther away.

The note indicator shares the category row across the planner, its drag preview and Events. Giving the chip the remaining width reserves space for the icon even when a category name needs to be shortened.

Date and category can share a row because each has a way to show more detail. The date switches to the locale’s short format when the medium format exceeds the available text width. The category menu uses the full form width so users can distinguish names that start with the same words, even when their chips look identical.

The shared keyboard height cap hid the picker row even with room above the dialog. Workout and event forms can use the space Material leaves after keyboard insets, title and actions. The pickers stay above the scrolling fields while there is room for the row and a three-line note. On shorter viewports the whole form scrolls so a pinned row cannot crowd out the cursor.

Descriptions and session notes share a three-line display limit. Compose scrolls the remaining text inside each field, so a long training plan leaves room for the reflection. Checking the full description passed to Save catches accidental truncation that a height check alone would miss.

## Looking up a session while writing a note

The note editor owns its draft while the linked session preview is visible. Swapping the dialog content keeps Back local to the Knowledge Base and avoids two active editors for the same note. The picker filters by category ID so renaming a category or giving two sessions the same title cannot change which session is selected. Its search includes training descriptions, while note search stays focused on titles and reflections.

Session-note category filters apply only within Sessions and keep their selection separate from the session picker. Switching to All or General clears the note category so a hidden filter cannot remove unrelated notes. The shared session heading displays the category badge in both the library and picker.

Empty-state explanations need their own sentence resources instead of reusing control labels. Keeping metadata above the title-and-category row also makes a badge belong visually to the session title in both lists.

Center empty states in the remaining content area, following Personal records, instead of placing them as the first list item. General notes use the same top-right X as workout and event cards. Deletion starts from the card and requires confirmation, while tapping the card body opens the editor.

Room versions track upgrade paths users actually need. Consolidating the unreleased notes schemas lets version 7 install the final tables directly. An emulator with an intermediate build still needs separate handling. Only the final development schema shared the new version 8 identity, so earlier development databases cannot safely be relabeled by version alone.

Notes trophies count creation events in Activity history. This preserves earned milestones across edits and deletions without reading private text. Restoring notes without their history cannot reconstruct earlier milestones.

Keyboard capitalization is a hint that pasted text can bypass. Applying the shared first-character helper during edits keeps note fields consistent with workout titles while leaving existing notes untouched when opened.

The Knowledge Base can offer the same confirmed delete action for every saved note because the entry key distinguishes general notes from sessions with the same numeric ID. Linked deletion clears only the reflection and its timestamp. The session picker stays selection-only.

## Harness rollout — 2026-12-23

The local main branch, GitHub main and the notes checkout contained 30, 31 and 33 instrumented test files respectively. Pinning discovery to a commit prevents branch differences from looking like lost coverage. Keep runtime test IDs separate from file counts so a silently filtered suite is visible.

## Harness execution evidence — 2026-12-24

The connected test task returned success twice while its runner could not reach the emulator. Conversely, an earlier XML file survived later commands that executed no tests. Pair each invocation with its task outcome and fresh report before crediting coverage. Comparing IDs alone also hides changes in failure cause, as the session editor reached different assertions on consecutive runs.

## Harness preflight — 2026-12-26

A matching serial and completed boot establish reachability only for the ADB client that made those probes. A Gradle subprocess can still use a different endpoint. Keep doctor evidence separate from executed test IDs, and fingerprint the working files on both sides of the probes so an edit during preflight invalidates the result. ADB diagnostics on stderr can echo the requested serial even when stdout is empty. Only stdout should supply device evidence.

## Harness verification — 2026-12-26

H0's JVM XML uses individual suites while Android nests suites in a single report. Comparing exact class and method IDs reconciled all 396 JVM and 187 device cases across those shapes. A successful process, a matching count, or an unchanged XML file alone cannot show that the requested tests ran. Archive per-command evidence before later Gradle tasks replace it, and require a separate profile match during review.

## Host CI evidence — 2026-12-26

Gradle can print a failed task banner long before the useful source location. Prefer that location in the compact summary and keep the whole sanitized log for context. Bash pipefail preserves the launcher failure through tee, while separate always-run steps can still upload evidence and link it. Host review checks fresh JVM IDs even when Gradle exits zero, a failure mode H0 exposed on devices.

## Android runtime proof — 2026-12-26

An APK on disk, an installed package and a visible screen answer different questions. Pulling the installed base APK costs an extra transfer but catches a stale installation before launch. A cold start followed by a package-scoped Home assertion catches failures that a successful activity-manager exit can hide. Keep the emulator leased through instrumentation so another harness run cannot swap the installation between checks.

On a warm build, assembleDebug stayed up to date even with --rerun. Targeting packageDebug produced fresh packaging evidence. On API 32, Compose exposed selection on the tab parent and Home on a child. Checking that subtree keeps an unselected Home label elsewhere from satisfying the assertion.

## Unfiltered device evidence — 2026-12-26

A suite can fail while every expected test still ran. Collect later reports before reporting failure and compare ID multiplicities so a duplicate cannot conceal a missing migration. Keep the unfiltered run independently triggerable while known device failures are investigated. A complete inventory alone cannot justify removing the required migration job.

## Settings release-notes fixture — 2026-12-26

The version-card test kept requesting 1.12.0-dev after the release notes moved to 1.14.0. Using the same generated version as SettingsScreen keeps the positive case aligned with the installed build and exposes missing notes for a new release. The negative case still uses a deliberately unsupported version so it exercises the passive card independently.

## Filtered migration coverage — 2026-12-26

The comma-separated class filter returned success with only five of ten migration tests in the XML, both locally and on GitHub. Running one class per invocation adds two Gradle starts but makes each selection independently verifiable. Archive the reports before the next invocation reuses their paths and compare fresh IDs with the Kotlin declarations.

## Quick Add on shorter screens — 2026-12-26

The first hosted full run executed all 187 device IDs, yet the total challenge test failed before tapping +1. Reducing the API 32 emulator height from 1920 to 1620 pixels at 420 dpi reproduced the failure. Scrolling the lazy list to the Quick Add card and bringing the card into view kept the visibility assertions meaningful across both sizes. Keep the migration job until the corrected suite passes on GitHub.

## Guidance as a change grows — 2026-12-27

A pure Kotlin edit can grow into a screen change with translated copy and Activity logging. Review each Git layer separately so a rename or an unstaged reversal cannot hide a path from the guidance list. Filenames alone cannot reveal whether a feature mutates state, so the task description still matters. Keep verification independent of those hints.

## Architecture checks on compiled Kotlin — 2026-12-27

Scanning debug classes resolves import aliases and lets the harness follow indirect dependencies. It also sees compiler output. Compose adds StabilityInferred to plain domain models, so counting every Compose reference would reject valid code. Excluding that marker and listing existing drag dependencies individually keeps new platform references visible. The trade-off is that even the check profile now needs debug Kotlin compilation.

## UI syntax and locale-specific plurals — 2026-12-27

A compiled number no longer tells us whether the author wrote a literal dimension or imported a design token. Inspecting Kotlin syntax preserves that distinction and skips comments. For translations, comparing arguments by index permits Japanese word order while still catching type changes. Arabic sometimes conveys the count in words, so exceptions are limited to specific resource keys and quantities. Identical translated copy warrants review because shared terms can be valid.

## Reviewing exception growth and test changes — 2026-12-27

Counting suppressions per file catches a second copy even when the rule name already exists. Comparing test calls also needs the receiver. A Compose assertion can keep the same name and arguments while checking the wrong node. Report changed calls against the base revision so reviewers can find the old expectation even when the line has disappeared. The finding alone cannot establish that coverage weakened.

### H3e — Changed verification and test dependencies

A feature folder alone cannot prove isolation. The pace calculator domain also supplies a type to shared debug fixtures. For personal record ordering, selection and normalization, a small explicit mapping lets us run the entire host suite during edits and keep dependent JVM tests in scope. Missing companion tests or unfamiliar paths expand verification. Recomputing the route at review matters because staging a change and reverting only its working copy can leave the same file contents while widening the paths under review.

### H3f — Checking helper dependencies in pure rules

A class-level dependency search correctly caught indirect platform calls but also linked weekly training rules to Compose through a pure calendar extension. Kotlin compiles unrelated top-level functions into the same file class. Following the exact static method descriptor keeps overloads separate, while including the class initializer accounts for work that runs before the helper. This avoids a calendar-specific exemption that could conceal a future regression.

### H4a · Recovery and ownership

A silent worker may still own a build. Keep the lock inode stable and let the kernel arbitrate access even after a missed heartbeat. Passing the descriptor to Gradle protects the client if its launcher disappears. Separate journals preserve the interrupted worker’s evidence. A new locale and a new key can each pass independently while their combination lacks a translation, so rerun verification on the combined inputs.

### H4b · Recovering a reviewed task

A worker can stage an edit and restore the working file without changing its visible contents or the list of changed paths. Fingerprinting the index separately catches that difference before a handoff. Keep the last reviewed full pass as history and recheck its evidence on recovery, since a missing report or an interrupted rerun changes what the next worker can claim.

### H4c · Integration freshness

A merge base can stay fixed while remote main advances on another line of work. Even a fresh fetch can leave that older merge base in place. Check ancestry and compare the remote tip on both sides of evidence review. Keeping this network check at integration lets offline verification remain useful without implying that a candidate includes current main.

### H4d · Device selection after waiting

A lease protects the selected serial only when the installer targets that same emulator. Passing Gradle the leased serial closes one gap. Checking the ADB list after each build wait also catches a second device arriving between migration classes. Keep the class filter independent of device selection so the persistence job retains its coverage.

### H5a · Released Room snapshots

Room validates an upgrade against the schema files supplied to the test. Editing a historical file can quietly change the starting database. Pinning the exact bytes from v1.14.0 (9542d8f) catches even formatting changes and works in shallow CI checkouts. Extend the pins from release evidence when a version ships. Until then, keep evolving 7 → 8 and its target in place.

### H5a · Populated upgrade paths

A database upgraded from version 1 passes through version 6 without ever storing a challenge there. Starting with rows written in each released format exposes losses that an empty intermediate table hides. Check the original links before exercising cascades, since a successful delete alone cannot prove the child survived migration.

### H5a · Rollback after Activity insertion

A logger that fails before writing can show that a command rolls back, but an empty log tells us little if no row was inserted. Reading both writes inside the transaction before forcing the failure makes the rollback observable. Checking the exact failure also keeps an unrelated database error from passing the test.

### H5b · Backup decoder routing

An encoder and decoder can change together and still pass a round trip while breaking historical files. Building the input independently keeps old section boundaries visible. Comparing the entire decoded snapshot while varying only the app version catches changes to defaults and restored data as well as an outright rejection.

### H5b · Rejecting broken backup links

An unchanged final snapshot can hide a replacement that started and rolled back. On the in-memory test database, SQLite’s connection-local `total_changes()` also counts rolled-back row changes. A valid import using the same connection confirms the counter advances and that the changed setting is observable. A manual record selection needs an ownership check even when both referenced IDs exist.

### H5b · Mid-import rollback

Equal row counts can hide a replacement with different IDs or contents. Comparing the original Room entities also catches a changed note kind that export would normalize. Retrying the same backup after removing the failing trigger shows the input was valid and distinguishes rollback from the intentional clearing of standalone notes on a successful legacy restore.

### H5b · Settings failure after a Room commit

The final rows alone cannot tell us whether settings restoration started too early. Observing the replacement at the settings call and again after failure checks the order and the outcome. Comparing stored preferences separately catches a reset to defaults that a test starting with empty preferences could miss.

### H5b · V8 export and replacement

Starting with unrelated rows in the destination exposes imports that accidentally merge data. Comparing Room entities directly catches fields that both exports could omit. Comparing the decoded exports as well checks the backup format without tying the test to export time or SQLite’s workout row order.

### H5b · Malformed V8 notes

A decoder that skips malformed rows can report success while losing notes. Starting with two valid IDs and changing one field at a time distinguishes rejection from silent filtering. A session note without a timestamp is valid, while a timestamp without a note would leave orphaned metadata.

### H6a — Events screenshot pilot

Events already accepts today in its UI state. Fixing it makes the countdown reproducible,
while freezing the Compose clock controls frame timing. Neither pins text rasterization.
Keep the emulator image, renderer and font checks alongside the fixture and compare decoded
pixels so PNG compression changes do not count as layout changes. A repeatable capture can
still show a bug, so a disposable reference proves stability and requires separate visual
approval before it becomes a golden.

The approved ARM golden is specific to the pinned emulator. Keep its comparison
separate from the general suite until other renderers have independent evidence.

### H6b — Weekly training screenshots

Selecting Monday with no unscheduled items keeps the initial list position independent
of competing scroll effects. Completed and planned sessions exercise different card
states in one viewport. Sharing the capture setup makes the approved Events image a
control for renderer changes while each screen retains its own visual baseline.

### H6c — Knowledge Base screenshots

A standalone note takes its display date from a timestamp while a scheduled session
uses its calendar day. Pinning the library zone to UTC keeps a midnight timestamp
on the intended date. Giving both notes the same numeric ID and asserting both bodies
also exercises the distinction between session and standalone keys.

### H6d — Settings screenshots

Passing a back callback selects the Settings layout used by Browse, including
its header and padding. Supplying fixed preferences and a version directly keeps
the capture independent of device settings and version bumps. Existing interaction
tests still cover callbacks and release notes separately.

### H6e — Dialog screenshots

A Compose dialog has its own window. Capturing the host viewport could miss
the form even when its fields pass semantic assertions. Targeting the dialog
node checks its content and dimensions, leaving placement and the surrounding
scrim outside the comparison. Screen captures retain their fixed viewport.

### H6f — Visual configuration matrix

A parent composition locale changed the progress title while the dialog window
kept English controls. A configured view context gives both windows the same
resources and font scale. Layout direction is a separate input, so verify it
on the rendered viewport as well. Keeping the fixture text fixed across locales
makes changes to translated UI and date formatting easier to spot.

### Settings navigation in RTL

Compose moves the trailing icon to the opposite edge in RTL, but a fixed chevron still points right. Choosing the glyph from the local layout direction keeps it aligned with forward navigation even when a fixture overrides the device locale.

### Workout persistence across process death

A Compose callback test and an in-memory Room transaction test can both pass while a cold launch still loses the workout. A host driver can observe the app PID disappear and change, then read the same Home and Activity surfaces a user sees. The unscheduled section sits above today's rows, so an absence check needs a positive landmark at the start of the week. A fresh disposable install also makes duplicate history entries observable without deleting an existing user's data.

### Category assignment in a journey

Home already shows default category names in its filters. A screen-wide match can pass even if the workout never saved its category. Checking the title and category within the same row after process death ties the assertion to the workout. Pairing each Activity subtitle with its action also catches swapped creation and edit metadata.

### Distinguishing personal records from recent results

A second result below the first distinguishes a higher-is-better rule from simply displaying the latest entry. The editor prefilled the prior value during the journey, so appending digits could accidentally turn a weaker result into a stronger one. Checking the replacement before saving protects the fixture. Two valid Activity rows share a title, so their individual values distinguish the intended pair from a duplicate.

### Challenge completion in Activity

Hermes formats the progress entry that crosses the target as the completion action. Expecting a separate completion row would reward double logging. Distinct increments below and up to the target let the journey check both the transition and which quantity belongs to each action.

### What survives a backup round trip

The export action is logged after Hermes takes the snapshot. Restoring that file should recover the workout’s original Activity entry and add one import entry. Keeping the export entry would suggest that newer history survived replacement. Changing the distance unit between clear and restore also checks the separate settings write, which can fail even when Room restores successfully.

### Language and theme across process death

Applying an app language can recreate the Activity while the same process stays alive. Checking localized Settings before force-stop separates that transition from loading the saved preferences in a new process. A dark-mode label alone cannot show that the theme reached the UI. Sampling the center of the same Settings screen before and after the change checks the rendered contrast without making a new screenshot golden.

### AppCompat locale startup order

On a fresh API 32 process, the resume callback can see an empty AppCompat locale before the saved language has been applied. Writing that value back competes with the saved preference and can repeatedly recreate MainActivity. Restricting resume-time imports to platforms with system per-app language controls keeps the existing post-apply category reconciliation. The device journey also checks lifecycle events so a loop that eventually settles cannot pass on a lucky UI capture.

### Testing Activity filters with mixed history

A planning filter can look correct on a log containing only workouts even if the filter does nothing. Adding a theme change gives the filter a row to exclude and makes newest-first ordering observable. The Completions filter should then show “No matching activity.” Returning to All and reopening the log in a new process checks that filtering preserved both original entries without logging extra actions.

### Proving an installed Room upgrade

The v1.14.0 tag and the development build both use version code 22, yet they open different Room schemas. Comparing installed APK hashes proves replacement, while a read-only check of SQLite user_version and Room’s identity hash shows which schema the running app opened. Creating a categorized workout through the old UI gives the upgrade something observable to preserve. Checking its original Activity entry again after process death also catches a migration that loses or duplicates history.

### Clipboard and standalone notes

Copying a mixed-case word from Knowledge Base search gives the emulator a known clipboard value without a helper app. The same text exercises two different rules. Search preserves the query verbatim, while pasting into a title or body capitalizes only the first character. Keeping a second note through deletion makes accidental removal of both notes observable. Activity supplies an independent count of committed changes because cancelled edits and deletions should leave no entry.

### Checking a workout note from both screens

A missing Knowledge Base row can mean the note was removed, the workout was deleted or a filter hid the row. Reopening the workout after process death lets the test distinguish these cases. The labelled reflection field must first contain the edited text and later be present and empty on the same categorized workout. A standalone note also gives Activity two identical creation titles. Only the session entry should name the workout, and neither should reveal the note body.

### Following a race note across screens

The Events list and the session picker show a race date, while Activity groups the creation under the week containing that date. Scheduling the 15th of next month on the emulator keeps the event selectable even at month end and outside the current training week. Checking the date and category after each restart connects the Knowledge Base edit to the scheduled race. The empty reflection field after deletion confirms that the event itself survived.

### Note trophies after deletion

Hermes derives note milestones from creation history. Deleting the only note makes the library empty while leaving one creation in Activity. That difference lets the device test distinguish an earned trophy from a count of current notes. Checking the unlock date and progress on all three tiers immediately after deletion and again in a new process covers both the live update and reconstruction from storage.

### H5c — Observing language changes

The one-minute timeout reproduced both alone and after the units test. The
stack only identified the test deadline, so the exact cause remains open.
Reading the initial System value from one subscription before writing makes
each later assertion check the next emission. Returning to System last also
exercises a real change. Check the stored spelling separately because a
case-insensitive read can hide a change from `pt-BR` to `pt-br`.

### H5d — Activity after a committed change

A first progress entry can hide a mix-up between the amount added and the
running total. Starting at 7 and adding 4 against a target of 10 separates
all three values. Waiting for the logging coroutine to finish also makes a
second insert visible before counting rows.

An empty history after rollback proves that a failed edit left no new row.
Starting with a committed edit also proves the earlier history survived.
Checking its exact metadata before formatting catches private text even
when the current title and subtitle would never display it.

## Full verification and independent controls

A run and its reviewer can agree on an incomplete profile when both trust
the same edited list. Pin the mandatory order and compare it with the
reviewed base. Compare Room exports directly with the released commit too.
A passing upgrade alone cannot detect edits to an older export.

An instrumentation pass can exercise Compose fixtures without comparing
their pixels. Keep that result distinct on x86. ARM full verification pays
for a fresh emulator per journey so backups, language and installed versions
cannot leak across cases. Keep each case with the run that produced it.

## H8a — Replaying one generated case

A seed for a whole suite ties a failure to the order of all earlier draws.
Giving each case its own seed let us replay a rounding error immediately,
even though it first appeared on the sixteenth input. Run the fixed cases
after a successful replay so a leftover environment variable cannot narrow
verification. Keep an independent check of the unit scale alongside inverse
operations because two conversions can agree on the same wrong scale.

## H8b — Interpreting survivors

A passing suite after a mutation can mean that no input distinguishes the
two rules. A parse position can reach the end of its input but cannot pass
it. Changing how those two bounds are compared gave us no useful new test.
Zero, on the other hand, distinguished the quantity rules immediately.

A failing build alone gives little evidence about a test. Running the same
method before, during and after a single change lets us check its assertion
and catch failures caused by a broken build or stale output.

## H9a — Main can advance during review

A candidate can keep the same files and HEAD while the remote advances.
Moving only the disposable remote during test discovery isolates the final
freshness check. Fetching then changes the evidence base even when the
candidate already contains the new tip, so recovery needs a fresh run.

## H9b — Keep the failed launch available after recovery

An APK digest proves which build reached the device. The process can still
crash before Home appears. Reviewing the fresh run and then reopening the
failed one checks both recovery and whether the original diagnosis survives.

## H9c — Test contention through the launcher

A lock can work in isolation while two worktrees use different keys.
Pausing one build until the other reports contention makes the ordering
observable even on a slow machine. Checking both reports afterward catches
a queue that blocks the second build but never lets it finish.

## H9d — Verification and approval answer different questions

A fresh owner can recheck the same passing report while the commit decision
is still pending. Keeping different staged and unstaged versions in the
rehearsal makes an accidental change to the proposed commit visible even
when the working file looks unchanged.

## H9e — Catch empty discovery before execution

Test files can survive a change that makes every test invisible to the
scanner. Leaving the files and previous reports in place isolates that
failure. Checking the recovered IDs against the original run also catches
a partial restoration that would otherwise look healthy.

## H9f — Separate report freshness from test coverage

A silent device command can exit successfully while leaving every expected
test ID on disk from a previous run. Starting with a complete passing suite
isolates the freshness check. Rewriting the same results must then pass,
because a legitimate rerun can produce byte-identical evidence.

## H9g — Recheck device prerequisites during review

A host run can legitimately record an unavailable emulator. Copying that
blocker into an otherwise passing full report exposed a gap between
execution and review. Both now use the required smoke check to decide when
device prerequisites matter. A pending instrumentation step and an unmet
prerequisite each block sign-off independently.

## H9h — Follow the evidence paths a reader sees

A test that locates the latest log on disk can pass even when the printed
link is broken. Following the summary's paths and checking the log digest
ties the diagnostic to that run. Counting attempted and unrun checks
together also exposes a missing lane or a duplicate in the summary.

Redaction deliberately masks the rest of a line after a secret. When the
runner sanitized the assembled blocker, that also erased the appended log
count and path. Putting those details first preserves them without relaxing
the redaction rule.

## H9i — Separate APK transfer failures from identity mismatches

An ADB progress line can be the last output before a disconnect. Even a
complete-looking local file cannot establish identity when the pull exits
with an error. Querying the same serial immediately afterward helps
distinguish an offline device from a local write error. That observation
can change as the transport reconnects, so preserve the original failure
and both output streams. Only a fresh successful run can establish identity.

## H9j — Observe the workout title before and after input

Ten captures showed the same focused field containing `IPlot` after the
driver requested `Pilot`. They tell us what was on screen after typing,
but cannot tell us when the field gained focus or why the letters changed.
Waiting for the labeled editor and its original text gives us that missing
checkpoint. Checking the same field afterward prevents an unrelated label
from hiding a bad edit. Retyping would erase the evidence.

## H9k — Measure progress while scrolling to Settings

A successful swipe command says little about how far the list moved.
After restart, Atividades moved up 359 pixels and stayed there across
twelve captures. Configurações was still below the viewport.
Using the row as a landmark lets the driver continue a partial scroll
once. A stalled list still fails. The measured distance explains the
missed target, but the cause of the shortened scroll remains unknown.

## H9l — Check the boundaries of discovery

A complete match between discovered and executed test IDs can hide an
entire source set when both sides look only in familiar directories.
Three disposable examples passed full verification with fake Gradle
before the guard. Scanning app sources first makes new variant trees
visible for review even when they contain no test annotations. Supporting
a new tree also means checking which build and quality tasks cover it.

## H9m — Test decoder registration separately from implementation

Removing only the V7 route kept the decoder compilable and exposed a
specific compatibility failure for schema 7. Deleting the class could
have stopped the build before any backup was decoded. The existing
routing test identified the version and error, so the rehearsal needed
no new fixture or production change.

## H9n — Distinguish startup symptoms from UI evidence

The Bluetooth shell command failed on two fresh guests that still
launched into Home. Two other guests showed repeated Bluetooth crashes
and also passed. A crash buffer alone cannot explain a missing tab.
Recording a category for each unsuccessful capture preserves the order
of observations without copying screen text into the failure report.

## H9o — Separate build output state from daemon health

Gradle clean removes project outputs but leaves the compiler process
and dependency caches in play. A slow build coincided with repeated
code cache exhaustion. A separate single-use daemon finished much
faster on the same revision. Keeping both results makes the uncertainty
visible and avoids treating the faster control as the original baseline.

## H9p — Recover from the latest observation

A checkpoint can retain an earlier full pass after the next run stops.
Checking the latest report against the current inputs prevents a resume
from silently skipping unfinished work. The short agent entry point
links to one recovery guide so operators can find the right evidence
without replaying every rollout note.
