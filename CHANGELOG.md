# Changelog

All notable changes to this project will be documented in this file.

## [Unreleased]

## [v1.14.0]
### Added
- See how much you logged over time with an interactive chart in challenge details. Switch between recent periods and the full challenge, then tap or drag to inspect a day, week, or month.
- The chart shows elapsed periods without entries at zero and summarizes a one-day challenge with a single point and its total.

## [v1.13.1]
### Fixed
- Built-in category names now recover correctly after changing the app language more than once.
- Challenge delay now compares planned and completed progress through today without double-counting today’s progress.

## [v1.13.0]
### Added
- Material You theme preference for devices that support dynamic colors.

### Changed
- Refined the visual system across Browse, Settings, Backup, Activity, Trophies, Events, Personal Records, Challenges, Progress, Weekly planning and dialog fields.
- Stabilized category, weekly/event, backup, language, challenge and date-sensitive flows.
- Transactional command handling now covers category, weekly, event, backup and personal-record mutation paths more consistently.
- Events rendering is split between route/dialog ownership and reusable content/cards.
- Build, dependency, string-resource and presentation helpers were cleaned up as part of the release stabilization pass.

### Fixed
- Challenge editor restoration now preserves drafts, selected items and save-failure recovery paths.
- Progress, Events and Challenges now refresh from an observable current-date source instead of waiting for unrelated data changes.
- Activity, Trophies and Progress presentation aggregation now runs off the collector context.
- In-app language resources stay available in app-bundle installs, and non-Compose strings resolve through the selected app locale.

## [v1.12.0]
### Added
- Challenges with daily or total goals, flexible date ranges and optional categories
- Live pacing guidance with today’s target, carried debt and progress needed to recover
- Quick progress updates, dated history, editing, archiving and completion celebrations
- Challenge support across Activity history, trophies, demo data and backup/restore

## [v1.11.0]
### Added
- Personal Records with customizable series, result history and automatic or manual best-result selection
- Pace calculator for solving pace, time or distance with common distance presets
- Distance, pace and weight unit preferences in Settings
- Personal Record support across Activity history, trophies, demo data and backup/restore

## [v1.10.2]
### Fixed
- Week-start settings now apply correctly to workout and event date pickers in release builds

## [v1.10.1]
### Fixed
- Week-start settings now apply correctly to workout and event date pickers

## [v1.10.0]
### Added
- Browse tab and navigation polish for backup/import, settings, activities and developer destinations
- Progress screen coaching summary, activity preview and chart improvements
- Weekly planner polish across completion, date picker and workload scaling

## [v1.9.0]
### Added
- Events screen for planning upcoming races and other non-workout events separately from workouts
- Event creation, editing, completion, deletion and undo support using the shared weekly planner data model
- Event Activity history, trophy progress and backup schema v3 support

## [v1.8.0]
### Added
- Release notes in Settings so shipped changes are available inside the app
- Haptic feedback when completing workouts and dragging weekly items

## [v1.7.0]
### Added
- Trophy families with overview, detail and celebration banners
- Developer Settings previews for mixed, locked and completed trophy states

### Changed
- Trophy events now appear in Activity with trophy metadata and naming
- Settings developer copy now uses completed-trophies terminology

### Fixed
- Trophy progress, thresholds and grid layout regressions
- Trophy copy polish across locales and debug previews

## [v1.6.0]
### Added
- Activity filters by type, category and week
- Category-aware Activity filter context for supported workout history
- Backup schema v2 with `weekStartDay` restore support

### Changed
- Weekly drag-and-drop now uses measured slot bounds for more accurate slot targeting
- Backup import/export handling now treats `appVersion` as metadata while routing compatibility by `schemaVersion`
- Repo-local Hermes skills documentation and review guidance

### Fixed
- Backup restore now preserves the configured start-of-week setting during import
- Backup decode paths now fail more gracefully for malformed optional data and forward-compatible user-action payloads
- Drag preview/drop alignment regressions in slot mode

## [v1.5.0]
### Added
- Configurable start of the week (any day, Monday through Sunday) in Settings
- Weekly header summary with progress and completion feedback
- Activity timeline entry for weekly-completion milestone

### Changed
- Weekly week-guardrails and cross-week handling when display-week boundaries change
- Weekly summary copy now highlights completion and non-workout context more clearly
- Weekly training ViewModel tests split into focused suites with shared test support helpers

### Fixed
- Weekly header summary assertion/test coverage for secondary line rendering
- Completion transition handling to avoid duplicate milestone feedback in rapid toggles

## [v1.4.0]
### Added
- JSON backup export/import support with schema-versioned compatibility handling
- Backup folder actions in Settings (save default folder and clear default folder)
- Backup compatibility policy documentation

## [v1.3.0]
### Added
- Slot mode for weekly planning with morning/afternoon/night grouping
- New non-workout events: rest, busy, and sick (including slot-aware placement)
- Slot mode settings detail screen with help dialog
- Activity support for slot mode changes and event-specific busy/sick/rest actions

### Changed
- Weekly day indicator ownership now prioritizes the last workout on mixed days
- Drag and drop feedback with live drop preview and improved slot targeting behavior
- Settings structure: Slot mode moved under Workouts section
- Demo data seeding expanded to cover slot mode and new weekly event flows

### Fixed
- Ghost/drag selection and drop-position consistency issues in slot mode
- Localization consistency across locales for new weekly event and slot-mode strings
- Help icon sizing/alignment consistency across Categories, Settings, and Weekly screens

## [v1.2.0]
### Added
- Categories management (create/edit/reorder/hide/restore defaults) with color support
- Demo data seeding completion feedback in Settings

### Changed
- Settings navigation flows and safer external intent handling
- Updated Compose BOM to support typed menu anchors

### Fixed
- Localization consistency across multiple locales
- Workout row chip/checkmark contrast behavior

## [v1.1.0]
### Added
- Undo support for delete, move/reorder and completion actions
- “Copy last week” to duplicate the previous week into the current one

### Fixed
- Test stability and lint/detekt compliance improvements

## [v1.0.0]
### Added
- First public app release
- Weekly training planner (calendar-style weekly view)
- “To be defined” section for unscheduled sessions
- Drag & drop rescheduling across days
- Rest day support and completion states
- Light/Dark themes and multi-language support
- Offline-first local storage

## [v0.1.0]
### Added
- Initial feature foundation and internal build
