# Hermes engineering guide

## Always

- Keep changes small and consistent with nearby code. Avoid mass formatting unless requested.
- Use descriptive branch names. Never use the `codex/` prefix.
- Stop and ask before changing public APIs, navigation or persisted data schemas.
- If an architectural decision is unclear, present options. Ask or state assumptions for missing requirements. Prefer a TODO over speculative behavior.
- Follow existing test patterns. Prefer fakes over mocks and introduce no new mocking frameworks.
- Default to no new code comments. Flag added comments for review without automatically deleting them.
- Check new suppressions, baseline edits, weakened assertions and removed tests. Preserve existing gates.
- Update `LEARNING.md` during the task. Append a short teaching note about intent, trade-offs and consequences learned while reading or changing code. State assumptions when intent is unclear. Avoid line-by-line summaries.

## Verification and recovery

- For isolated work, verification failures, resumption and integration, follow [Harness recovery](docs/engineering/harness.md). Preserve the first failure and rerun the required profile after correction.
- Use only leased disposable emulators and storage for device tests. Never target a development database or automatically accept screenshot changes.
- Include new files in the review diff. Keep commit, push, PR and merge approvals separate.

## Load by task and changed paths

Run `python3 -B scripts/harness/runner/guidance.py` for path hints. Read every matching guide before editing. Consider behavior as well as filenames. Recheck when scope expands and before review. Keep earlier obligations when new ones apply.

| Trigger | Required reading |
| --- | --- |
| Kotlin, architecture, DI, refactoring or file size review | [Kotlin and refactoring](docs/engineering/kotlin.md) |
| UI, Compose, previews, UI tests, theme, resources or text formatting | [UI and resources](docs/engineering/ui.md) |
| Room, repositories, settings storage, migrations, schemas or backup | [Storage](docs/engineering/storage.md) |
| Backup contract, validation, decoding or migration | Also follow and update [backup compatibility](docs/backup-compatibility-policy.md) |
| User-visible or persisted state changes, action logging or Activity | [Activity](docs/engineering/activity.md) |

For unfamiliar paths inspect ownership and dependencies. Use full verification for unknown, shared, configuration, runner and policy changes. Changed-only evidence cannot authorize integration.

## Skills

Open `docs/skills/README.md` before using or updating a skill. Use every explicitly named or clearly applicable skill. Read its `docs/skills/<name>/SKILL.md` first and load additional files only as needed.

| Trigger | Skill |
| --- | --- |
| UI, previews, theme or UI tests | `hermes-compose-guardrails` |
| New copy, translations or values*/strings.xml | `hermes-localization-check` |
| State-changing features and Activity coverage | `hermes-activity-logging-check` |
| Broad pull request review | `hermes-pr-review` |
| Feature or refactor coverage review | `hermes-test-gap-check` |

When updating a skill, keep its `SKILL.md` and `agents/openai.yaml` aligned. Update the skills README if practical guidance changes.
