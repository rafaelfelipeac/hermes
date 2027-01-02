# H9a · Harness acceptance map

Baseline [PR 41](https://github.com/rafaelfelipeac/hermes/pull/41) merged at
`11654cdedbdd87554a49ca1c9d26d21eda9f01de`. The identical candidate tree passed
109 Python harness tests, two inventory tests and 17 architecture fixtures.
[Main CI](https://github.com/rafaelfelipeac/hermes/actions/runs/53146702826)
covered host and filtered migrations only. See the [rehearsal requirements](specs/2026-12-23-hermes-engineering-harness.md#final-rehearsal-and-kmp-handoff).

Covered means a matching fault and passing control exist at the indicated
level. Partial means a specific assertion or recovery is still needed.
Uncovered means no direct trial was identified. Python tests below live in
`scripts/harness/runner`. RunnerTest uses disposable Git repositories and fake
Gradle and ADB commands. Record real device trials separately.

| Control | Baseline evidence and remaining work |
| --- | --- |
| Remote movement | Partial. RunnerTest checks a moved tip before review and a refreshed candidate. H9a targets movement during review. |
| Wrong installed APK | Covered in RunnerTest with mismatched pulled bytes, then matching smoke and review. H9i also exercises a failed transfer that leaves matching bytes. |
| Launch crash | Partial. RunnerTest checks sanitized crash output and stops before device tests. H9b adds the recovery trial below. |
| Competing builds | Partial. LeaseTest queues a synthetic key while light work runs. H9c exercises the launcher across worktrees below. |
| Resume awaiting approval | Partial. LeaseTest preserves scope and rejects index drift. H9d checks a pending commit decision after full review below. |
| Interrupted writer and conflicting edits | Covered by LeaseTest interruption, reacquisition and stale input checks, plus two passing catalog changes that fail together and pass after repair. |
| Illegal UI dependency and literal dimension | Covered by DependenciesTest and UiPolicyTest with valid counterparts. See [H3](h3.md). |
| Missing translation and altered released schema | Covered by LocalizationTest and the combined catalog trial, plus RunnerTest schema edit, removal and restoration. |
| Missing decoder | H9m removed the V7 route in a disposable archive. Only the supported-schema test failed. All five routing tests passed again after restoration. |
| Omitted source tree | H9l rejects Kotlin and Java outside the three reviewed app source sets. See the recovery trial below. |
| Empty discovery | Uncovered. The original zero XML trials exercise collection. H9e adds discovery and recovery for each Kotlin lane below. |
| Stale XML | Partial. RunnerTest rejects old device XML and recovers stale architecture fixtures. H9f adds a silent device run and fresh recovery below. |
| Pending device lane | Partial. RunnerTest rejects host promotion and missing checks. H9g covers pending execution and unresolved device prerequisites below. |
| Compact output and evidence | Partial. RunnerTest bounds output and checks noisy exit 23, skips, stale inputs and lost artifacts. H9h checks unrun lanes and evidence paths below. |

## Rehearse remote movement

Run `python3 -B -m unittest discover -s scripts/harness/runner -k integration_ -v`.
The new RunnerTest first passes with a candidate one commit ahead. During
evidence discovery the Git fixture advances its local remote to that candidate.
Only the live tip changes. Expect `Revisions changed during integration review`,
then `Remote main moved` on retry and `Stale inputs` after fetching. A fresh
fixture verification must restore integration. Follow [H4](h4a.md) for a real
candidate. This trial grants no integration or publication approval.

## H9b · Rehearse launch failure and recovery

Run `python3 -B -m unittest discover -s scripts/harness/runner -k launch_failure -v`.
The ADB fixture fails the launch after the installed APK matches. Check that
smoke stops the full run before instrumentation and points to a sanitized
crash log. Restoring ADB must produce a separate full report that passes
review. The original log and failed report must survive unchanged and the
failed report must still fail review. See [runtime proof](h2b.md) for device
requirements.

## H9c · Rehearse competing builds

Run `python3 -B -m unittest discover -s scripts/harness/runner -k competing_host -v`.
Two host verifications share a private lock directory in a disposable Git
repository. The first pauses inside the Gradle fixture's build task. The
second runs in a linked checkout and must print `Waiting for Hermes build`
before any of its Gradle tasks start. After release, both runs must finish
and pass host review in their own checkouts. The lock covers one Gradle
command at a time. Later commands from either checkout can run next.

## H9d · Resume while waiting for approval

Run `python3 -B -m unittest discover -s scripts/harness/runner -k resume_preserves_pending -v`.
The fixture checkpoints a passing full review with different staged and
unstaged edits and a pending commit decision. A new owner cannot add editing
to the verification-only scope on resume. Resuming with the original scope
must preserve both edits, the earlier checkpoint and the reviewed evidence.

Check the blocker and next action in `./hermes status` even when it exits
successfully. That exit code confirms current verification. A checkpoint
grants no permission to commit or publish. See [task recovery](h4a.md).

## H9e · Reject empty test discovery

Run `python3 -B -m unittest discover -s scripts/harness/runner -k empty_discovery -v`.
Start with a passing fixture run so earlier reports exist. Remove the test
annotations from one source set at a time, keeping the Kotlin files in place.
For JVM, device and architecture in turn, expect inventory to report
`Empty or duplicate <lane> discovery` and no test execution credit. Full
review must reject the failed result. After each restoration a new full run
must match the original input fingerprint and test IDs and pass review.

## H9f · Reject stale device XML and recover

Run `python3 -B -m unittest discover -s scripts/harness/runner -k stale_device_xml -v`.
Keep the complete device reports from a passing fixture run. Make the next
device command exit zero without writing XML or printing a runner error.
Expect only `Stale device XML`, no credited device IDs or reports, and a
failed full review. Restore normal execution. A new run must reproduce the
original IDs and report digests, pass review and preserve the failed result.

## H9g · Reject pending device evidence

Run `python3 -B -m unittest discover -s scripts/harness/runner -k pending_device -v`.
Review a host run without a disposable serial, then a full fixture run with
one. Keep the full report's passing summary, exit codes and test IDs intact.
Mark only the device step pending and expect `Review failed: device.` In a
separate trial copy only the host run's device blockers into the full report
and expect `Device prerequisites incomplete`. Restore the original fixture
bytes and require full review to pass after each trial. For a real blocked
run, resolve the prerequisite and rerun verification.

## H9h · Follow a compact failure summary

Run `python3 -B -m unittest discover -s scripts/harness/runner -k compact_failure -v`.
The full fixture stops at Detekt with exit 23. Follow the printed report and
last check log paths. Verify the log digest, line count and source location.
The log count and path must survive redaction in the summary and JSON blocker.
The attempted checks and the `Not run` list must account for every required
check exactly once, including device verification. Remove the noisy failure
and require a new full run with all checks, no unrun list and passing review.

## H9i · Diagnose an installed APK pull failure

Run `python3 -B -m unittest discover -s scripts/harness/runner -k failed_apk_pull -v`.
The disposable ADB fixture writes matching bytes but exits unsuccessfully.
Expect one pull, no launch, no installed digest and a rejected review.
The failure must retain the redacted output from both streams and the
serial's state after the pull. A separate clean run must pass smoke review.

For a real failure, preserve the run and its `smoke.log` in the affected
journey or run directory. A progress percentage alone cannot identify the
cause. Check the reported transport state and local write errors. The state
probe is a later observation and can see a reconnected device. Resolve the
issue on isolated hardware and rerun the entire requested profile. Keep
the [APK and launch requirements](h2b.md) intact.

## H9j · Check workout title input

Run `python3 -B -m unittest discover -s scripts/harness/runner -k WorkoutTitleTest -v`.
The driver must wait for the focused Hermes Title editor with its expected
starting text, send the input once and verify the exact result in that field.
A different field, another package or a matching label beside a reordered
title must not satisfy the check. Editing must append to the original title.

On failure inspect the journey's `events.log` and numbered `focused-title`,
`typed` or `edited` XML captures. Compare focus, field label and text before
and after input. Preserve the failed run. Reproduce on a fresh leased AVD
without correcting the title or retrying the keystrokes in place.

## H9k · Scroll to Settings in Browse

Run `python3 -B -m unittest discover -s scripts/harness/runner -k BrowseScrollTest -v`.
In English and Brazilian Portuguese, tap only a unique Settings label. If
it is absent, scroll once. A second swipe requires a unique Activities
label that has moved up and a still absent target. Keep both gestures
within the existing navigation step. Never restart the journey to hide a
missing target.

For a timeout, compare the Activities or Atividades bounds in the numbered
Browse and target XML captures with the swipe positions in `events.log`.
Keep the failed run. On a fresh leased AVD, confirm both settings after
restart, dark rendering, the localized Activity entries and launch count.

## H9l · Detect omitted app source sets

Run `python3 -B -m unittest discover -s scripts/harness/runner -k omitted_source_tree -v`.
The fixture adds a file under debug, testDebug and demo in separate trials.
Each must stop inventory with the offending path, credit no tests and fail
review. Removing the fixture must allow a new full run and review.

For a real failure, check the source set against Gradle compilation,
ktlint, architecture and test discovery. Move misplaced files to the
appropriate existing tree. For an intentional new set, extend the relevant
checks and prove coverage before admitting it. This guard covers Kotlin
and Java under `app/src`. Custom source roots elsewhere need separate review.

## H9m · Rehearse a missing decoder

Under the build lease, extract a disposable Git archive of the candidate.
Run the following command there before, during and after the trial.

```sh
./gradlew :app:testDebugUnitTest --tests '*BackupSchemaRoutingTest' --no-build-cache
```

Archive the JUnit XML after each run and clear the disposable report
before the next. Remove only the V7 branch of the schema switch in the
archived `BackupJsonCodec.kt`. Keep the decoder class and fixtures intact.
Expect exit 1 and a single failure in the supported-schema test reporting
`Schema 7 without appVersion` and `UNSUPPORTED_SCHEMA_VERSION`. A compile
error or missing report invalidates the trial. Restore the original bytes
and require the same test IDs to pass without skips. Discard the archive.

## H9n · Diagnose missing Home after launch

Run `python3 -B -m unittest discover -s scripts/harness/runner -k home -v`.
After five unsuccessful captures, read the ordered categories in the
failure summary and smoke log. An incomplete dump lacks a closing hierarchy.
A complete dump can lack Hermes nodes, have no selected Hermes node or
show a first selected Hermes subtree without the expected Home label.
These observations do not identify the cause or prove a crash.

Preserve the failed report and crash buffer. Verify the leased image,
locale and foreground window before reproducing on a fresh guest. Keep
the installed APK digest and selected Home checks. Never credit a launch
from process presence or Bluetooth service state alone.

## Later acceptance work

- Repeat [H0b](h0b.md) clean and warm on comparable hardware. Record SHA,
  profile, workload, cache reuse, timings, combined lines and bytes, repeated
  reads and actual token counts where available. H0 lacks read and token
  telemetry. Explain regressions and distinguish fresh executions from reuse.
- Reconcile policy order, discovered IDs, executed XML and filtered migrations
  against the full reports. Keep skips, retries, diagnostics and artifact
  digests visible. Retain seed replay, mutation controls, screenshots and journeys.
- Consolidate [recovery](h4a.md) and agent instructions. After H9 merges,
  run doctor and fresh full verification and review on clean main. Record
  the SHA, CI, digests, totals, timings, recovery and unresolved limitations.
  Resolve missing checks and unexplained failures before sign-off.
- Refresh migration inventory only on that verified SHA. Include efficiency
  results, Android references, platform differences and necessary native tests
  in the handoff. Review migration decisions before branching.
