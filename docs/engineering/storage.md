# Hermes storage

## Persistence
- Use one Room version bump and one migration from the last released schema for all unreleased changes. Update that migration, its target schema and migration tests in place. Preserve released schemas and migration paths. Back up affected development databases before consolidating intermediate versions and verify the data afterward.
- Room is the source of truth for entities and DAOs; map `*Entity` ↔ domain models in the data layer.
- DataStore (Preferences) is only for settings (theme/language).
- Backup JSON compatibility is schema-driven: use `schemaVersion` as the import gate, keep versioned decoders (`BackupV1Decoder`, `BackupV2Decoder`, ...), and do not use `appVersion` to decide compatibility.
- For any backup export/import contract change (schema, decode, migration, validation), you must follow `docs/backup-compatibility-policy.md` and keep it updated in the same task.
