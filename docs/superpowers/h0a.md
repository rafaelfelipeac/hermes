# H0a · Android inventory

Run from the repository root with Python 3.9+ and Git history containing the merge.

```sh
python3 scripts/harness-inventory.py 37234e381c4d330b7a97e9fb26e562c506a532b0
python3 scripts/test_harness_inventory.py -v
```

Omitting the revision selects committed HEAD. Add `--details` for paths and matching lines. The command reads Git objects without configuring Gradle. Its patterns follow the pinned tree's naming, annotations and workflow layout. Review those patterns after source moves or syntax changes. Counts describe text matches. Runtime discovery, skips and outcomes remain open for H0b.

| Source set | Kotlin files | Test.kt | Test classes | @Test lines | Disable/condition markers |
| --- | ---: | ---: | ---: | ---: | ---: |
| main | 365 | — | — | — | — |
| test | 73 | 70 | 70 | 396 | 0 |
| androidTest | 33 | 33 | 33 | 187 | 0 |

[Push CI](https://github.com/rafaelfelipeac/hermes/actions/runs/51643786108) passed build, test, detekt and ktlintCheck. The connectedDebugAndroidTest class argument selected only HermesMigrationDataTest, ChallengesMigrationTest and PersonalRecordsMigrationTest. The other 30 device classes include KnowledgeBaseContentTest and BackupRepositoryImplTest. The ktlint CLI covers all three current source sets. Details list 66 source suppression lines, analysis settings, Room schemas 1–8 and default strings plus eight locales.

## Local prerequisites · 24 December 2026

- macOS 26.7 arm64, 12 logical CPUs, 16 GiB RAM, 347 GiB free at inspection, Gradle heap cap 2048 MiB. Offline wrapper version check passed with Gradle 9.7.1 and Zulu JDK 17.0.14. CI uses Ubuntu and Temurin 17.
- SDK platform 36, build-tools 36.0.0 and adb present. Export `ANDROID_HOME="$HOME/Library/Android/sdk"` for H0b. Neither SDK environment variable nor local.properties was set in the new worktree.
- Emulator 37.3.10 reported Hypervisor.Framework acceleration available. CI requests API 32 Google APIs x86_64 with a 1200-second boot timeout. Installed arm64 images are API 34 Google APIs and API 33/36 Google Play. No API 32 image or modern cmdline-tools installed. Only legacy tools/bin/sdkmanager found.
- Device baseline blocked pending a disposable compatible image. Check API 32 Google APIs arm64 availability before provisioning and document any deviation. Keep personal devices excluded. No emulator launched or Gradle tasks executed in H0a.
