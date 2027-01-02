# H9o · Android clean and warm comparison

Measured `5ed77d5728bdcbdc348a3180af9f92fe36e62825` against the
[H0b runbook and results](h0b.md) at `37234e381c4d330b7a97e9fb26e562c506a532b0`.
The seven commands took 1052.653 s clean and 109.699 s warm. H0 took
478.35 s and 276.50 s respectively, including failed device tests.

## Command measurements

All exits were zero. Cells give elapsed seconds / combined output lines /
bytes before filtering. Each command ran separately under a build lease.
Timings exclude report archiving and separate APK identity and Home checks.

| Command | Clean | Warm |
| --- | ---: | ---: |
| build (clean first) | 925.409 / 279 / 25925 | 1.465 / 181 / 9005 |
| `test` | 1.424 / 70 / 3602 | 1.075 / 70 / 3605 |
| `:app:lintDebug` | 0.691 / 55 / 2686 | 0.822 / 55 / 2686 |
| `detekt` | 0.474 / 19 / 1003 | 0.483 / 19 / 1003 |
| `ktlintCheck` | 5.882 / 31 / 1776 | 6.589 / 31 / 1776 |
| `:app:connectedDebugAndroidTest` | 118.730 / 141 / 24533 | 99.224 / 110 / 5619 |
| `git diff --check` | 0.043 / 0 / 0 | 0.041 / 0 / 0 |

Clean output grew from 536 lines and 38,487 bytes to 595 and 59,525.
Warm grew from 439 and 21,466 to 466 and 23,694. The first device command
compiled test sources and emitted long Kotlin warnings. H0's complete
device run reused APKs after earlier failed attempts. H0 also overlapped
an image download and booted its guest later. These differences limit
direct comparisons.

## Build and device evidence

The linked worktree used macOS ARM64, Zulu 17, Gradle 9.7.1, SDK 36,
a 2 GiB heap and 640 MiB reserved code cache. Gradle clean removed
project outputs. Dependencies, daemon and local caches were warm.
The build executed 130 of 132 actionable tasks, then 2 of 130 warm.
No FROM-CACHE results appeared. Detekt was up-to-date and the Kotlin
CLI lint task ran in both sequences. The warm build and both standalone
test commands reused the clean build's JVM results.

The clean build took 925.409 s against H0's 240.67 s. During the build,
the long-lived daemon reported compilation disabled after 76 code cache
exhaustions. A thread sample showed Android lint resolving Kotlin types.
A separate clean build from a disposable archive of the same commit
with a single-use daemon took 169.412 s, executed 130 tasks and passed
all 411 JVM IDs. The large slowdown did not reproduce. The daemon,
workspace, emulator load and cache history differed, so the comparison
cannot isolate a cause. Keep the first measurement and check daemon
health before interpreting a slow build as a source regression.

Both unfiltered device commands ran on the same leased API 32 Google APIs
ARM64 guest, two cores, 2 GiB RAM, SwiftShader, 1080 × 1920 at 420 dpi.
Discovery retained all 396 JVM and 187 device IDs from H0, adding 15 and
44 respectively. XML matched 411 JVM IDs in 76 suites and 231 device IDs
in 42 suites without skips or failures. H0 had two and three device
failures. Their absence here does not explain the historical Settings
timeout. The shorter device times include differences in failure paths.

## Measurement boundaries

One instrumented discovery call opened 126 working-tree Kotlin test
files with 126 distinct paths and zero repeat opens. This counts Python
read opens only, excluding Git object reads, Gradle and agent activity.
Agent-wide reads, H0 read counts and actual token telemetry were unavailable.
Output volume cannot establish token savings. These raw commands exclude
the extra full-profile gates such as screenshots, journeys and mutations.
The clean-main rehearsal remains separate.
