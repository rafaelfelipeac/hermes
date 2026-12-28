# Compose screenshot comparisons

Run from the repository root with JDK 17 and the Hermes disposable device setup.
Use an isolated ADB server with only the fresh emulator listed. Set
`HERMES_DISPOSABLE_SERIAL` to its serial. Never select a development AVD.

Use Android Emulator 37.3.10 and a clean API 32 Google APIs arm64-v8a
revision 4 AVD, 1080×1920 at 420 dpi, English (US), default system fonts,
`-no-snapshot -gpu swiftshader`, with all three animation scales set to zero.
The runner checks the image fingerprint, renderer, display, animation settings
and Roboto Regular digest before installing. The Compose fixture renders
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
may a maintainer copy it here as `events.png`. Review that file in the diff
and rerun without overrides. There is no update mode.

The approved ARM pilot runs separately from full verification.
The CI x86_64 image has no approved baseline. Do not reuse the ARM reference
there without independent rendering evidence.

Events remains the default. Run the same command with `--screen weekly-training`
for the populated week of December 28, 2026. Each invocation compares one screen.
Weekly training requires its own reviewed `weekly-training.png` in this directory.
The general device suite checks all fixtures for visible content. Only the
screenshot runner requests PNG output and checks pixels.

Use `--screen knowledge-base` for the unfiltered library with a standalone
note and a workout note. Its approved reference belongs in `knowledge-base.png`.

Use `--screen settings` for the top of Settings as opened from Browse.
The fixture uses English, light mode, a Monday week start, metric units
and a fixed app version. Its reviewed reference belongs in `settings.png`.
