# Compose screenshot comparisons

Run from the repository root with JDK 17 and the Hermes disposable device setup.
Use an isolated ADB server with only the fresh emulator listed. Set
`HERMES_DISPOSABLE_SERIAL` to its serial. Never select a development AVD.

Use Android Emulator 37.3.10 and a clean API 32 Google APIs arm64-v8a
revision 4 AVD, 1080×1920 at 420 dpi, English (US), default system fonts,
`-no-snapshot -gpu swiftshader`, with all three animation scales set to zero.
The runner checks the image fingerprint, renderer, display, animation settings
and Roboto Regular digest before installing. The default Compose fixture renders
420×720 dp at 2 pixels per dp, normal text scale, static light colors and
a fixed date. Its clock advances 1024 ms then stays frozen.

Run `python3 -B scripts/harness/runner/screenshot.py`. Each invocation prints
a fresh directory under `.superpowers/screenshots`. Check the smoke proof
in `result.json` and inspect `actual.png`. A missing golden fails the command.
For a disposable repeatability experiment only, pass `--reference PATH`
pointing to a previous capture. This does not approve the reference.

Review expected.png, actual.png and diff.png at native size. Pink marks every
changed pixel, including changes to alpha. A single changed pixel fails.
Only after explicit reviewer approval of the exact image and its SHA-256
may a maintainer copy it here as `<screen>.png`. Review that file in the diff
and rerun without overrides. There is no update mode.

Full verification runs this matrix after unfiltered instrumentation. The
manual x86_64 workflow uses `./hermes verify --instrumented` and
`./hermes review --profile instrumented`. That profile includes host checks,
harness and inventory tests, smoke and unfiltered instrumentation. It cannot
authorize integration. The x86_64 image has no approved baseline.

For `./hermes verify --full`, keep the isolated ADB server running and leave
port pair 5584/5585 free (5582/5583 if the primary uses 5584). Each of the
11 journeys boots its own leased, temporary ARM AVD on that port. The primary
remains leased throughout. Allow memory for both emulators and keep full Git
history including v1.14.0 for the upgrade and released schema checks.

Run `./hermes review --profile full` before integration. Keep the screenshots
and journeys directories alongside result.json in the run directory. Review
checks each case, the APK and Home evidence, and the archived file digests.
For the two-order H7 rehearsal, repeat the standalone drivers in reverse
order on fresh AVDs.

Events remains the default. Run the same command with `--screen weekly-training`
for the populated week of December 28, 2026. This compares one screen.
Weekly training requires its own reviewed `weekly-training.png` in this directory.
The general device suite checks all fixtures for visible content. Only the
screenshot runner requests PNG output and checks pixels.

Use `--screen knowledge-base` for the unfiltered library with a standalone
note and a workout note. Its approved reference belongs in `knowledge-base.png`.

Use `--screen settings` for the top of Settings as opened from Browse.
The fixture uses English, light mode, a Monday week start, metric units
and a fixed app version. Its reviewed reference belongs in `settings.png`.

Use `--screen challenge-progress` for the populated Edit progress dialog and
`--screen delete-series` for the confirmation showing 12 results. These fixtures
capture the Compose dialog node in its own window. The image follows the dialog
bounds, so a size change also fails comparison. The host viewport and surrounding
scrim are outside this check. Neither fixture submits a change.

## Visual matrix

Run `python3 -B scripts/harness/runner/screenshot.py --matrix` to install and
verify the APK once and run all 28 cases. Each case has a directory under
the printed run path. Missing references fail the run after capturing all
candidates. Review the PNGs and approve each baseline explicitly. Matrix
mode does not accept `--reference`.

Use `--screen settings-rtl` or another case name for a focused run. Apply
one suffix at a time to weekly-training, knowledge-base, settings,
challenge-progress or delete-series.

| Suffix | Change from the English light fixture |
| --- | --- |
| `-dark` | Static dark theme |
| `-pt-br` | Brazilian Portuguese resources and dates |
| `-rtl` | Arabic resources and right-to-left layout |
| `-large` | 150% font scale |
| `-empty` | No workouts or notes, only for weekly-training and knowledge-base |

The six original fixtures retain their unsuffixed names. Events remains
the pilot control. Workout and note text stays fixed as user-entered content.
The host emulator stays in US English. Overrides apply to the fixture and
its dialog window, without changing device preferences.
