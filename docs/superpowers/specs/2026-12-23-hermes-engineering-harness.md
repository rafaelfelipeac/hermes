# Hermes engineering harness

Updated 24 December 2026 · Ready for H0 · Static inventory complete · Execution baseline pending

## Decision and scope

Complete H0–H9 on Android before starting KMP implementation. Merge independently useful, green PRs into main. Rehearse the complete workflow on the resulting main commit. Start the migration from that exact revision after reconciling its inventory and approvals. Keep the Android app shippable throughout.

The harness owns verification, evidence and isolated execution. Hermes owns its behavioral contracts. Keep them in this repo with separate runner and policy directories. Defer extraction into another repository. No product changes, new application APIs, navigation changes, schema changes, release, signing or automatic merging are in scope. Stop for approval if a fix crosses a protected boundary.

## Session guide

Start a new chat for each independently reviewable change. Use the same short request each time. Read this guide, the relevant rollout row, its efficiency requirements and only the applicable sections below. Follow AGENTS.md and load matching project guidance. Do not replay previous chats.

> Continue the Hermes harness from the first unfinished slice. Verify main and the last handoff, implement and test only that slice, show the diff and leave a short handoff. Stop before committing.

| Start | Deliverable for this chat | Where to stop |
| --- | --- | --- |
| H0a · chore/harness-baseline | Follow PR 1 steps 1–3. Add a reproducible read-only inventory command and test it against the pinned tree. Report CI filters, test file counts, missing prerequisites and resource limits. | Review the diff. Leave CI and app code untouched. |
| H0b · same worktree | Follow steps 4–6. Measure clean and warm runs, including unfiltered device tests, and compare executed IDs. | Prepare PR 1 evidence. Record missing runs as blocked. |
| H1a · after H0 lands | Build the launcher, doctor and minimal structured result with tests for missing prerequisites and stale inputs. | Review locally before expanding commands. |
| H1b · same worktree | Add check, verify, full and review with compact summaries, failure handling and runner tests. | Prepare PR 2 evidence. |
| H2 onward | Follow the next unmerged row in the merge sequence. Split large rows by acceptance test and keep the same worktree until integrated. | Verify the row before moving to its dependents. |

At the end of each slice, write a local handoff outside tracked files at `$(git rev-parse --git-common-dir)/hermes-harness/latest.md` resolved from the repository root. Use this pointer for the serial rollout only. For concurrent tasks use separate task files and a single coordinator for the pointer. Record phase, status, absolute worktree, branch, base and HEAD, changed paths including new files, verification results and log paths, pending approvals, blocker and exact next action. Aim for 150 words. Do not store secrets. If the Git directory is read-only, use `$HOME/.local/state/hermes-harness/latest.md` if writable, otherwise return the handoff in chat. Check these locations on resume. Confirm the recorded state against Git and CI. Without a handoff, inspect existing worktrees and merged deliverables before choosing a slice. Never equate a local pass with a merge.

## Agent operating contract

- **Hermes scope.** Use descriptive branches and existing Hermes tools. No ticket system, corporate routing, automatic external updates, terminal naming or IDE automation is required. Keep the primary checkout untouched. Create dedicated worktrees outside the source directory.
- **Control.** Default to supervised execution. Show the diff including new files before requesting commit approval. Keep hooks enabled. Treat commits, pushes, PR creation, external posts and merges as separate permissions. Show exact external wording for approval. Only explicit, scoped instructions can preauthorize local checkpoint commits. A handoff never grants permission. All commit steps below follow this rule.
- **H0–H1 freshness and progress.** Fetch and compare remote, base and local revisions at setup and before integration. If fetch fails, verify the SHA through GitHub and check local object availability. Report unknown freshness and block dependent decisions when unverifiable. During long builds show elapsed time and current task about every 30 seconds on an interactive terminal. Keep transient progress separate from the final summary and measure captured output honestly.
- **H2 runtime proof.** Add `./hermes smoke` to device verification. Record the built debug APK digest, install on the leased disposable emulator, compare the installed APK with the expected artifact, launch and assert the initial UI. Capture crash logs on failure. Require this evidence for integration, screenshots and full runs. Keep host-only verification labeled separately.
- **H3 review.** Search nearby and shared components before adding UI. Review affected callers, generated file ownership, unnecessary visibility and DI scopes. Default to no new comments. Flag added comments for review without deleting required documentation. Cite file and line for findings. H5 tests should distinguish source values such as a distance delta and a new total.
- **H4 coordination.** Allow one heavy harness build per machine across worktrees. Queue others and report contention. Keep lightweight checks parallel. Expose verified status, last update, blockers and next action through `./hermes status`. Mark stale observations explicitly.
- **H9 rehearsal.** Prove detection of remote movement, wrong installed APK, launch crash, competing builds and resumed work awaiting approval. For the KMP handoff identify platform-sensitive behavior, the Android reference, where the analogy breaks and the native test needed when that target exists.

## H0 • Observed baseline

GitHub main at `37234e381c4d330b7a97e9fb26e562c506a532b0` includes session notes and Knowledge Base. GitHub compared this merge with local HEAD `9fdfd8b` and reported zero changed files. Local main and origin/main were stale at review time. Resolve the remote SHA again before creating a worktree.

[Push run 157](https://github.com/rafaelfelipeac/hermes/actions/runs/51643786108) passed for this revision. Its instrumentation filter excludes KnowledgeBaseContentTest and BackupRepositoryImplTest. The clean and warm unfiltered runs remain outstanding.

| On GitHub main | Evidence | Gap to close |
| --- | --- | --- |
| 70 JVM and 33 instrumented files ending in Test.kt | 73 JVM Kotlin sources including three support files, plus 33 device sources | Count executed test IDs per variant from reports. File counts cannot establish success. |
| Build, test, Detekt, ktlintCheck | .github/workflows/build-and-lint.yml | Capture actual task outcomes, lint reports, skipped work and elapsed time. |
| API 32 emulator selects HermesMigrationDataTest, ChallengesMigrationTest and PersonalRecordsMigrationTest | Same workflow, class argument | Exercise all suites including BackupRepositoryImplTest and Room command repositories. |
| CLI ktlint lists main, test and androidTest | app/build.gradle.kts | Detect new source sets outside the configured checks. |
| Default strings and eight translations | app/src/main/res/values*/strings.xml | Compare keys and format arguments across ar, de, es, fr, hi, it, ja and pt-rBR. |
| Room schemas 1–8 | app/schemas and HermesMigrationDataTest | Preserve 7 → 8 and 1 → 8 checks. Confirm the last shipped version from release evidence before freezing schemas. |
| Backup decoders V1–V8 | docs/backup-compatibility-policy.md | Validate V8 notes independently of database upgrades. |

## Merge sequence and acceptance checklist

Each row is a review unit. Split large rows by independently testable behavior. Branch from refreshed main after dependencies land. Independent work can run concurrently in separate worktrees. Recheck the combined merge candidate before landing. Never bundle KMP changes or unrelated fixes into a harness PR.

| PR | Work | Required proof |
| --- | --- | --- |
| 1 · H0 | Prepare this spec, a reproducible inventory command and measured baseline. Record tool versions, suites, runtime and existing failures. | Compare a clean run and a warm run. Explain discovery differences. Resolve existing failures in separate fixes before making the affected check required. |
| 2 · H1 | Implement the root launcher, doctor, check, verify, full, review, report schema and runner tests. | Local and CI invocations agree. A missing report, failed command, interrupted run or edited source cannot return green. |
| 3 · H2 | Use the launcher in CI. Preserve migration coverage while enabling unfiltered instrumentation. Publish reports even on failure. | Reconcile every discovered suite with executed IDs. Remove the narrow filter only once the full job proves equivalent and broader coverage. |
| 4 · H3 | Add repository rules, architecture checks and changed-file routing. | Each rule has a passing example and a failing example. Unknown paths expand verification. |
| 5 · H4 | Add isolated task setup, resource leases, atomic checkpoints, resume and integration verification. | Two writers cannot claim the same worktree or device. Demonstrate interruption, restart and a combined failure after independent passes. |
| 6 · H5 | Strengthen persistence, backup, settings and Activity contracts. | Run the fixture matrix below on the merged base. A deliberate compatibility regression fails the intended test. |
| 7 · H6 | Pilot screenshot comparisons, then cover representative screens and states. | Repeated identical runs match. A spacing change produces a reviewable diff. |
| 8 · H7 | Automate critical journeys with disposable app data. | Verify visible outcomes, persistence after restart and expected Activity entries. Run the entire suite twice without order dependencies. |
| 9 · H8 | Add seeded property tests and targeted mutation testing for pure rules. | Replay a failing seed. Demonstrate a killed mutant and review surviving mutations. Record scope and time cost. |
| 10 · H9 | Consolidate harness self-tests, timing trends, agent instructions, recovery guide and final rehearsal. | All negative controls fail for their intended reason. Full verification passes on clean main and the evidence is independently readable. |

## Agent efficiency and context management

Include the following work and evidence in the corresponding PRs above. Reduce how much an agent must read to decide what to do next. Preserve every required gate, suite, diagnostic and approval boundary. A compact summary can never certify a run on its own.

| Phase | Work and acceptance evidence |
| --- | --- |
| H0 | During the clean and warm runs in the PR 1 runbook, record output lines and bytes per command. For a representative task, record repeated file reads and actual token usage when session telemetry exposes them. Mark missing metrics unavailable. Keep transcripts private and report only aggregate counts. |
| H1 | Default to a compact result with profile, status, duration, check outcomes, suite totals, skips, retries, blockers and report paths. On failure show the failing check, first actionable diagnostic, source location when available and a pointer to the relevant log. Test a noisy failure with important details in the middle of the log. Preserve the original exit status, full sanitized logs and structured report even when the summary truncates details. |
| H2 | Publish the same summary in CI with artifact links. Prove a failed job exposes the diagnostic and complete evidence without requiring the agent to read the entire build log. |
| H3 | Keep universal rules, safety stops and a trigger index in `AGENTS.md`. Load detailed guidance by task and affected paths. Demonstrate a pure Kotlin edit and a change spanning UI, localization and Activity. Verify all applicable rules remain discoverable and enforced, including when scope expands. |
| H4 | Give each worker a scoped objective, ownership, constraints and relevant references. Extend the checkpoint with decisions and rationale, changed paths, verified results, evidence links and the next action. Return concise findings and unresolved risks. Demonstrate a fresh session resuming from the checkpoint without the prior conversation and detecting a subsequent source edit. |
| H9 | Repeat the H0 scenarios under comparable conditions. Record revision, profile, cache state and workload differences. Compare the output an agent sees, repeated reads and available token counts. Reconcile required checks and executed test IDs against the complete reports. Explain regressions and include results in the KMP handoff. |

### Initial benchmarks

Aim for at most 30 lines on success, 100 lines in the initial failure summary, 500 words per handoff and 100 lines in the root `AGENTS.md` where practical. Count combined launcher stdout and stderr, excluding separately stored artifacts. Report omitted detail counts and retrieval paths when output is shortened. Treat size targets as advisory and measure token use separately. Never infer token savings from line counts.

Fail the harness self-tests if compact output masks a failure, skip, missing lane or stale result, changes the exit status, or loses access to evidence. Efficiency work must remove zero required checks and cause no loss of coverage.

## PR 1 runbook

1. Confirm GitHub main, local object availability and a clean dedicated worktree on `chore/harness-baseline`. Record the full SHA. If main advanced, reconcile this inventory against the new tree. Copy only the reviewed harness spec and relevant learning note from planning. Preserve all unrelated edits.
2. Inventory tracked sources, Gradle tasks, CI filters, test annotations, suites, disabled cases, schemas, resource directories, toolchains and current suppressions. Separate tracked inventory from runtime discoveries.
3. Check JDK 17, SDK, Gradle wrapper, free space and emulator acceleration. Use a disposable API 32 Google APIs emulator matching CI where supported. Keep personal devices out of the runner. Record host and image differences.
4. Run each command separately with logs and exit status. Archive each report before the next invocation can overwrite it.

```sh
./gradlew clean build
./gradlew test
./gradlew :app:lintDebug
./gradlew detekt
./gradlew ktlintCheck
./gradlew :app:connectedDebugAndroidTest
git diff --check
```

5. Repeat without clean, distinguish cache reuse from fresh execution and compare IDs per suite and variant. Inspect XML failures, skips and missing suites. Record blockers explicitly. Never interpret a device startup failure as a passing test run.
6. Prepare the reproducible inventory and a sanitized summary. Keep raw logs in ignored per-run storage and CI artifacts. Review the diff against the recorded base and verify again on the merge candidate.

## Runner contract

| Invocation | Required behavior |
| --- | --- |
| ./hermes doctor | Report prerequisites by lane and actionable blockers. Never install, wipe or choose a personal device automatically. |
| ./hermes check | Diff hygiene, source coverage, repository policies, Detekt and ktlint. |
| ./hermes verify | Check plus build, explicit Android lint and JVM tests. Label this result host-only. |
| ./hermes verify --changed | Include committed, staged, unstaged, deleted, renamed and untracked inputs. Select affected tests and dependencies. Escalate shared code, unknown paths, configuration, runner or policy changes to full. |
| ./hermes verify --full | Host, all instrumented tests, contracts, screenshots, journeys, property and scoped mutation checks, and harness self-tests as introduced. |
| ./hermes review | Validate evidence against the current tree and required profile. Show policy changes, omissions, risky diffs and next actions. Never promote a partial profile to full. |

Run focused checks during edits. Require host and full device coverage for integration. Run expensive mutation and expanded visual matrices on scheduled builds and explicitly before milestones, including KMP kickoff. Use a named integration profile for PRs that omit those expensive checks. Reserve full success for runs containing every required suite. Changed-only success cannot authorize a merge. Keep existing CI checks active until replacements demonstrate coverage. Set required check names in repository settings only with authorization. Revert a broken harness slice independently while retaining previous checks. A missing required lane blocks sign-off.

Store versioned JSON per run under ignored build output outside directories cleared by Gradle clean. Include run ID, requested profile, required checks, base and HEAD, input fingerprint including untracked source, tool versions, device, commands, timestamps, durations, exit codes, task outcomes, discovered and executed IDs, failures, skips, retries, report paths and digests. Exclude secrets, local settings and personal data. Write atomically after each command. CI independently derives required checks from reviewed policy and runs against the candidate tree.

A profile passes only when every required check has matching evidence and inputs still match. Fail on absent, empty, stale or malformed evidence, unexplained skips, disabled or removed tests and lost discovery. Require reviewed mappings for legitimate renames. Distinguish blocked, failed, running and interrupted from passed. Cache reuse needs matching inputs and verifiable reports. Require fresh execution at final acceptance. Record transient infrastructure retries separately and retain the first failure.

## Hermes policies and fixtures

- Enforce UI → ViewModel → repository boundaries, Hilt wiring, platform-free pure rules and no new nested models in ViewModels. Use symbol-aware checks where aliases or indirect dependencies matter.
- Check Dimens, MaterialTheme imports, UI strings and tags, category and theme constants, translation keys and indexed placeholder types. Flag suspicious untranslated values for human review. Check size thresholds and rationale per AGENTS.md. Review new suppressions, weakened assertions and baseline changes. Keep existing exceptions explicit and prevent growth.
- Protect released schemas by comparison with the confirmed release. Test each supported upgrade path with populated data, relationships and indices. Verify command transaction rollback. Apply the one-unreleased-migration rule. Never touch a development database for these tests.
- Follow docs/backup-compatibility-policy.md. Exercise every supported decoder, future versions, malformed references, export/import equivalence, rollback and settings failure after Room commit. Verify schemaVersion governs compatibility independently of appVersion. Require the V8 knowledgeNotes array, reject duplicate IDs and invalid kinds, and verify legacy IMPORTANT restores as NOTE with identity, text and timestamps preserved. Check earlier backups without standalone notes.
- Assert action type, metadata, formatter, localized titles and subtitles, and no duplicate or failed-mutation logs. Use fakes for deterministic JVM tests and real disposable storage for integration.
- Pin rendering environment, fonts, clock, locale, density and animations. Cover weekly training, Knowledge Base, settings and dialogs across light/dark, empty/populated, pt-BR, RTL and large text. Publish expected, actual and diff images. Require reviewed golden changes. Never auto-accept output.
- Exercise workout create/edit/delete, category assignment, personal records, challenge completion, backup/clear/restore, language/theme, Activity and installed database upgrade. Build on KnowledgeBaseContentTest and RoomWeeklyTrainingCommandRepositoryTest. Create and edit standalone, workout and race notes. Test pasted sentence capitalization with remaining case preserved, unchanged search input, cancellation and confirmed deletion of only the selected note. Verify the underlying session survives, notes round-trip after restart and unlocked note trophies persist after deletion. Before KMP, reconcile any absent features explicitly against the migration scope.
- Generate bounded dates, units, durations and backup payloads. Check round trips, invalid input rejection and invariants. Start mutation testing with pure pace and validation rules. Measure cost and survivors before setting thresholds. Choose compatible tools by a small reproducibility trial before broad adoption.

## Concurrent agents and recovery

Give each task a base SHA, ownership paths, allowed actions, time budget, unique branch and worktree. Lease shared resources with owner identity and heartbeat. Serialize shared Gradle configuration, schema, CI and policy edits. Isolate build outputs, emulator data and ports. Reclaim a stale lease only after verifying the previous owner stopped. Never clear another agent’s files.

Checkpoint intent, completed steps, last green revision, current diff fingerprint, remaining commands and blockers outside volatile build directories. On resume reconcile Git and the journal, preserve uncommitted work and rerun incomplete checks. Review shared-file conflicts and verify combined changes in a clean integration worktree. Independent reports cannot certify a different tree.

## Final rehearsal and KMP handoff

From PR 2 onward, test the harness with disposable faults. Include an illegal UI dependency, hardcoded dimension, missing translation, altered released schema, missing decoder, omitted source tree, empty discovery, stale XML, pending device lane, interrupted writer and conflicting parallel edits. Verify the expected diagnostic and a clean passing control after each trial. Never commit injected faults.

After H0–H9 land, run doctor and fresh full verification on clean GitHub main. Record the exact SHA, CI link, report digests, suite totals, timings, known limitations and recovery rehearsal. Confirm no outstanding required checks or unexplained failures. Update AGENTS.md and LEARNING.md with the proven workflow.

Refresh the KMP inventory against this SHA, reconcile shipped contracts, and review the migration decisions. Only then create the migration branch. Register shared and iOS checks when their targets exist and prove each can catch a failing example before moving production code. Android verification remains required throughout.
