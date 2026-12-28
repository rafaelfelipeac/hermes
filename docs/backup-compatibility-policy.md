# Backup Compatibility Policy

## Goal
Keep backup import stable across app releases by versioning the JSON schema explicitly.

## Compatibility contract
- Import compatibility is decided by `schemaVersion`, not by `appVersion`.
- `appVersion` is metadata for diagnostics and support triage only.
- Unknown future schemas must fail fast with a friendly import error.
- Export reads Room data in one short transaction and reads settings as a separate DataStore snapshot. Room and DataStore are intentionally not presented as one durable transaction.
- Replace-mode import commits Room data transactionally before applying settings. If settings restoration fails after the Room commit, return `ImportBackupResult.Success` with `settingsImported = false`, the source schema version and the imported row counts. Keep the replacement data and preserve the previous preferences.

## Current policy
- Current supported schema(s): `1`, `2`, `3`, `4`, `5`, `6`, `7`, `8`
- Decoder routing:
  - `schemaVersion = 1` -> `BackupV1Decoder`
  - `schemaVersion = 2` -> `BackupV2Decoder`
  - `schemaVersion = 3` -> `BackupV3Decoder`
  - `schemaVersion = 4` -> `BackupV4Decoder`
  - `schemaVersion = 5` -> `BackupV5Decoder`
  - `schemaVersion = 6` -> `BackupV6Decoder`
  - `schemaVersion = 7` -> `BackupV7Decoder`
  - `schemaVersion = 8` -> `BackupV8Decoder`
  - Any other value -> unsupported schema error

## Current schema notes
- `schemaVersion = 2` adds `settings.weekStartDay`.
- `schemaVersion = 1` backups remain importable and default missing `weekStartDay` to `MONDAY` during decode.
- `schemaVersion = 3` adds the `RACE_EVENT` enum value to `workouts.eventType` and keeps the JSON shape otherwise unchanged.
- `schemaVersion = 4` adds `settings.distanceUnit`, `settings.paceUnit`, `settings.weightUnit`, `personalRecordFamilies`, and `personalRecordEntries`.
- `schemaVersion = 1`, `2`, and `3` backups continue to import with empty personal-record collections and default unit preferences when those fields are absent from the older schema.
- `schemaVersion = 5` adds `challenges` and `challengeProgressEntries`.
- `schemaVersion = 5` challenge records include stable target types, integer target quantities, and no unit field; progress records keep integer quantities, ISO dates, and timestamps.
- `schemaVersion = 1`, `2`, `3`, and `4` backups continue to import with empty challenge collections when those fields are absent from the older schema.
- `schemaVersion = 6` adds nullable `categoryId` to challenge records.
- `schemaVersion = 5` backups import challenge categories as `null`.
- `schemaVersion = 6` requires the `categoryId` member and accepts either `null` or an integer reference present in the category list; missing or malformed values fail as invalid fields.
- Challenge dates, daily target totals, and aggregate challenge progress totals are validated so malformed dates and numeric overflow return a structured invalid-field error instead of escaping the import flow or being persisted for later crashes.
- `schemaVersion = 1`, `2`, `3`, `4`, and `5` backups continue to import with uncategorized challenges when `categoryId` is absent.
- `schemaVersion = 7` adds `settings.useDynamicColor`.
- `schemaVersion = 7` requires `settings.useDynamicColor` when the optional settings object is present; missing or non-boolean values fail as invalid fields.
- `schemaVersion = 1`, `2`, `3`, `4`, `5`, and `6` backups continue to import with `useDynamicColor = false`.

- Version 8 requires a `knowledgeNotes` array. Each standalone note has a unique positive integer ID, title and body strings, kind (`NOTE` or `IMPORTANT`) and integer creation and update times in milliseconds.
- The version 8 decoder still accepts legacy `IMPORTANT` values. Restore writes them as `NOTE`, and exports use `NOTE` for all standalone rows. IDs, titles, bodies and timestamps survive this conversion.
- New standalone notes require a nonblank body in the editor. The decoder accepts empty strings to preserve notes saved by early builds, including title-only entries.
- Session notes stay on their workout or race. Optional `note` must contain text and optional `noteUpdatedAt` requires a note and integer milliseconds. Early version 7 exports with session notes remain readable.
- Versions 1–7 restore an empty standalone collection. Restore replaces both collections in the same Room transaction.

## Version 8 round trip
Restore a current export over unrelated data. Compare the source and restored rows across all eight Room tables, including IDs, relationships, session and standalone notes, timestamps and Activity metadata. Compare all backed-up settings. Re-export with the same app version and compare decoded snapshots, allowing a new export time and comparing workouts by ID. Apply the legacy note conversion described above when comparing older data.

## Reference validation
Reject missing category references on workouts, challenges and personal record families. Progress must reference an existing challenge, and each record entry must belong to an existing family. A manual current entry must exist and belong to the family selecting it. Return `INVALID_REFERENCE` before replacing Room data or settings.

## Decoder routing checks
`BackupSchemaRoutingTest` builds JSON independently of the exporter. For each supported schema, it checks that omitting or changing `appVersion` affects only that metadata. A known release number cannot supply a missing schema or make a future schema readable. When adding a decoder, extend the fixture with its required sections and advance the unsupported version case.

## Rules for future schema changes
1. Add a new decoder (`BackupV2Decoder`, etc.) instead of rewriting old decoders.
2. Keep old decoders for all schemas we still support.
3. Add routing in `BackupJsonCodec.decode(...)` by explicit schema version.
4. Preserve import behavior:
   - invalid JSON -> invalid file error
   - missing required sections -> missing section error
   - unsupported schema -> unsupported version error
   - older schemas may omit newer sections, but the decoder must synthesize safe defaults instead of rejecting them
5. Add tests for:
  - `v1` backups importing on current app
  - unknown future schema failing gracefully
  - missing required sections failing gracefully
  - `v4` round-trip coverage for personal records and unit preferences
  - `v5` round-trip coverage for challenges and challenge progress entries
  - `v6` round-trip coverage for challenge category assignments
  - `v7` round-trip coverage for Material You color preference
  - `v8` round-trip and malformed note coverage, including non-array sections, malformed entries alongside valid notes, duplicate or nonpositive IDs, unsupported kinds, invalid field types and session timestamps without notes

## Notes
- If a Room write fails during replacement, return `WRITE_FAILED`, roll back every table including session notes, standalone notes and Activity, and leave stored preferences untouched. An older backup clears standalone notes only after a successful Room commit.
- Backward compatibility should be additive whenever possible to avoid breaking existing backups.
