# H8a seeded JVM properties

Use the existing JUnit 4.13.2 runner and `java.util.Random`. The trial compiled
offline with Kotlin 2.4.10, JVM target 11, JDK 17, AGP 9.4.0 and Gradle 9.7.1.
Ordinary `@Test` methods keep discovery and XML reconciliation intact. A new
test engine would need a separate discovery trial. This approach gives up
automatic shrinking, so cases stay small and each failure reports its own seed.

Each method starts a fresh stream at 8001 and draws 128 independent case
seeds. A case has its own generator. Reproduce on the same revision because
changing the generator can change what the same seed produces. In a leased
checkout, coordinate direct Gradle calls with the [build lease](h4a.md).
Use the method and signed seed from the failure, for example

```sh
HERMES_REPLAY_SEED=-4884672650939233586 ./gradlew :app:testDebugUnitTest --rerun \
  --tests '*PaceCalculatorPropertyTest.paceRecoversTimeAndDistanceInEachUnit'
```

Replay runs first. A passing replay still runs the fixed corpus. Use
`--tests '*PropertyTest'` without the variable for the six properties.
Host, instrumented and full verification all include them through the JVM
suite. Only full verification includes the ARM visual and journey checks.

| Existing examples | Generated checks |
| --- | --- |
| PaceCalculatorTest uses kilometer examples | 1–200,000 m and 1–86,400 s, both unit scales, inverse calculations, zero results and invalid divisors |
| DurationPartsTest covers minute and hour boundaries | Durations below 14 days, normalized parts, reconstruction and negative clamping |
| WeekDateUtilsTest covers fixed weeks | Month ends ±3 days in 1900–2100, every start day, date recovery and Monday storage buckets |
| BackupJsonCodecTest and BackupSchemaRoutingTest cover versioned fixtures | V8 snapshots with 2–6 notes, escaped and multilingual text, optional metadata, both readable kinds and invalid IDs |

The backup property checks in-memory codec fidelity. Room restore and legacy
kind normalization remain separate device contracts.

## Local trial

Temporarily truncating computed pace below 10 km in the test failed at case
15 (zero-based). The seed above reproduced 5,376 m and 57,816 s on the first
attempt, with 10,754 instead of 10,754.464285714286 seconds per kilometer.
Restoring the test passed replay and the fixed corpus. Two warm offline runs
of all six properties took 1.143 s and 1.638 s including Gradle. JUnit suite
times summed to 0.102 s and 0.128 s. These are observations on one machine.
