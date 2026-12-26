# H0b · Android execution baseline

24 December 2026 · PR 1 evidence for `37234e381c4d330b7a97e9fb26e562c506a532b0`. See [H0a](h0a.md) for inventory, host limits and [the runbook](specs/2026-12-23-hermes-engineering-harness.md#pr-1-runbook) for command order. The successful filtered [push run](https://github.com/rafaelfelipeac/hermes/actions/runs/51643786108) covers three migration classes.

## Conditions

macOS arm64, Zulu 17.0.14, Gradle 9.7.1, SDK 36. The fresh worktree had no build outputs. The wrapper, dependency cache and daemon were already available. The clean build overlapped the emulator image download. Warm retained project outputs. No task reported FROM-CACHE. Timings include process startup and exclude archiving. Each invocation ran separately with combined stdout and stderr captured before summarization. Snapshots include prior reports, so only count execution when confirmed by the task log.

The disposable API 32 Google APIs ARM64 image (revision 8, catalog checksum verified) booted in 23.561 s on Hypervisor.Framework with two cores, 2048 MiB RAM, SwiftShader and a 1080 × 1920 display at 420 dpi. CI uses Linux x86_64. The first five clean commands ran before boot. Both device runs used the same AVD, without a class filter. Scope ADB to the disposable serial and verify the same target is reachable from the runner and its subprocesses.

## Measurements

Each cell gives exit code / elapsed seconds / lines / bytes. Commands use ./gradlew except the Git check.

| Command | Clean sequence | Warm sequence |
| --- | ---: | ---: |
| clean build, then build without clean | 0 / 240.67 / 257 / 24638 | 0 / 2.59 / 160 / 7623 |
| test | 0 / 1.69 / 59 / 2911 | 0 / 1.34 / 59 / 2911 |
| :app:lintDebug | 0 / 0.98 / 55 / 2686 | 0 / 1.84 / 55 / 2683 |
| detekt | 0 / 0.56 / 19 / 1003 | 0 / 1.63 / 19 / 1000 |
| ktlintCheck | 0 / 7.97 / 23 / 1188 | 0 / 8.93 / 23 / 1188 |
| :app:connectedDebugAndroidTest | 1 / 226.40 / 123 / 6061 | 1 / 260.01 / 123 / 6061 |
| git diff --check | 0 / 0.08 / 0 / 0 | 0 / 0.16 / 0 / 0 |

**Device recovery.** The initial clean device command (0 / 17.05 / 162 / 22866) built the test APK. A single-use daemon retry (0 / 12.84 / 139 / 8471) also exited zero. Both logged AndroidTestRunner failure resolving the serial through ADB and produced zero XML test IDs. Their Git checks passed (0 / 0.96 / 0 / 0 and 0 / 0.08 / 0 / 0). Using the same explicit loopback address on both ADB servers restored execution. The table shows the first complete device run, which reused compiled APKs. Its timing excludes those failed attempts and cannot represent cold compilation.

The clean build executed 119 of 120 actionable tasks. Warm executed 2 of 119. Both skipped preDebugAndroidTestBuild, lintVitalReportRelease and lintVitalRelease. Debug lint reported 0 errors and 170 warnings. Detekt XML had no findings. Standalone lint reused analysis, Detekt was up-to-date and ktlintKotlinSourceCheck executed both times. Gradle warned about the experimental Kotlin source-set option and deprecated features incompatible with Gradle 10.

Session token usage and repeated file-read telemetry for the build were unavailable. Output sizes measure command volume only.

## Test outcomes and integration blockers

Compared package, class and method in JUnit XML against the pinned source declarations per variant. Each complete run matched every expected suite and method exactly once. Zero skips, XML errors, missing IDs or extra IDs.

| Variant | Suites | First execution | Warm |
| --- | ---: | ---: | ---: |
| testDebugUnitTest | 70 | 396 passed | 396 reused |
| connectedDebugAndroidTest | 33 | 185 passed, 2 failed | 184 passed, 3 failed |

Only testDebugUnitTest was listed by :app:tasks --all. Both standalone test commands and the warm build reused the clean build's JVM results. After the warm sequence, `./gradlew :app:testDebugUnitTest --rerun` (0 / 4.42 / 59 / 3014) freshly passed the same 396 IDs. Both complete device commands executed instrumentation, including the three CI suites, KnowledgeBaseContentTest and BackupRepositoryImplTest. All five passed twice.

**Keep unfiltered instrumentation blocked as a required gate.** Investigate in separate fixes before integration. All other device IDs passed in both runs.

- SettingsContentTest.tappingVersionCardOpensReleaseNotesWhenVersionHasNotes failed twice at line 154. The fixture supplies 1.12.0-dev (line 32). ReleaseNotes.kt selects 1.14.0, so the card lacks the expected click action.
- SessionDialogTest.workoutEditorHasOneDialogAndSeparateNoteAndDescription failed twice. Line 163 expected 64.0 dp and measured 63.999985 dp on the first run. On warm, line 166 found session_note_field outside the displayed area. Investigate visibility independently of rounding.
- SettingsRepositoryImplTest.languageChangesEmitAndPersistTheirExistingTags passed first and timed out after one minute on warm. The coroutine test body did not complete. The two observations do not establish a root cause.

The baseline is local. Recheck the combined merge candidate after fixes, including the unfiltered device runs. Keep the zero-exit missing-report case as a regression scenario for the runner.
