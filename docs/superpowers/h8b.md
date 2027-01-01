# H8b targeted mutation checks

Run `./hermes verify --full` and `./hermes review --profile full` with the
[disposable ARM setup](../../scripts/harness/screenshots/README.md). The host
and instrumented profiles run the ordinary JVM tests. Only full verification
also changes operators in a temporary project and checks that the intended
test detects each change.

## What a kill proves

[The policy](../../scripts/harness/policy/mutations.json) selects a unique
source line and one discovered JUnit method for each rule. The runner changes
the first matching operator on that line. When the rule moves, review the
anchor and test together. A missing or ambiguous site blocks verification.

| Rule | Operator change | Expected observation |
| --- | --- | --- |
| Pace per unit | Replace the outer division with multiplication | The seeded property detects the wrong pace at the independent unit-scale assertion. |
| Positive whole challenge quantity | Make the lower bound strict in the rejection condition | The parser returns zero where the boundary test expects no value. |

Each selected test must pass on the original, fail with its own assertion
on the changed copy, then pass again after restoration. The runner leases
each Gradle build, disables the build cache and reruns the test task offline.
It uses the same wrapper, Android plugin, Kotlin compiler and JUnit 4 engine
as the app. This keeps the scope small without adding a plugin. It does
require a separate initial compile and depends on the exact source lines.

Inspect `mutations.log` in the run directory and each phase's `gradle.log`
and `test.xml` under `mutations/`. The two expected exit codes of 1 belong
to the mutant phases. A survivor, build error, skipped test or unexpected
exception blocks full verification. Review checks the six phases, their
source and evidence digests, the selected IDs and the run identity.

## Trial and survivor review

The first experiment ran all 410 JVM tests for each change. The baseline
took 48.419 s. The pace change took 8.112 s and failed three tests including
the seeded property. Both parser changes survived. The restored suite passed.

- Accepting zero (8.324 s) exposed a gap. With the new zero, negative and
  positive examples, only the new test failed on the same change (6.523 s).
  All 411 tests passed before and after it.
- Replacing the parse position inequality with a less-than comparison
  (7.476 s) was equivalent. On success, `NumberFormat.parse` stops just
  after the last consumed character. The index cannot exceed the length
  of that same string. Exclude this change from the required checks.

The focused six-phase trial took 39.955 s including the temporary build.
These local timings support two explicit checks. They do not establish a
project-wide mutation score or timing threshold.
