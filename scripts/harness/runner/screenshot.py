"""Opt-in screenshot comparisons. Capture never writes a golden. See screenshots/README.md."""

import argparse
import os
import shutil
import subprocess
import tempfile
from pathlib import Path

from doctor import sdk_root, snapshot
from leases import claim, ownership
from run import ERRORS, device_environment, execute, run_step
from smoke import PACKAGE, validate_runtime

ROOT = Path("scripts/harness/screenshots")
CLASSES = {
    "challenge-progress": "com.rafaelfelipeac.hermes.features.challenges.presentation.ChallengeProgressScreenshotTest",
    "delete-series": "com.rafaelfelipeac.hermes.features.personalrecords.presentation.DeleteSeriesScreenshotTest",
    "events": "com.rafaelfelipeac.hermes.features.events.presentation.EventsScreenshotTest",
    "knowledge-base": "com.rafaelfelipeac.hermes.features.browse.presentation.KnowledgeBaseScreenshotTest",
    "settings": "com.rafaelfelipeac.hermes.features.settings.presentation.SettingsScreenshotTest",
    "weekly-training": "com.rafaelfelipeac.hermes.features.weeklytraining.presentation.WeeklyTrainingScreenshotTest",
}
BASE_METHODS = {
    "challenge-progress": "editProgressLight",
    "delete-series": "confirmDeletionLight",
    "events": "populatedLight",
    "knowledge-base": "populatedLight",
    "settings": "mainLight",
    "weekly-training": "populatedLight",
}
VARIANTS = {"dark": "dark", "pt-br": "portugueseBrazil", "rtl": "arabicRtl", "large": "largeText"}
SCREEN_TESTS = {name: f"{suite}#{BASE_METHODS[name]}" for name, suite in CLASSES.items()}
for name, suite in CLASSES.items():
    if name != "events":
        SCREEN_TESTS.update({f"{name}-{suffix}": f"{suite}#{method}" for suffix, method in VARIANTS.items()})
    if name in ("weekly-training", "knowledge-base"):
        SCREEN_TESTS[f"{name}-empty"] = f"{suite}#emptyLight"

IMAGE = "google/sdk_gphone64_arm64/emulator64_arm64:12/SE1B.240122.005/11418786:userdebug/dev-keys"
ROBOTO = "f10a4d95fb922a38aeeae842005dfdc4c7ef1e7a66308f6379d749c44133b876"


def render(directory, serial, handles, targets):
    env = device_environment(serial)
    sdk = Path(sdk_root())
    adb = [sdk / "platform-tools/adb", "-s", serial]

    def shell(*args):
        return subprocess.check_output([*adb, "shell", *args], text=True, timeout=120).strip()

    pins = {
        "getprop ro.build.fingerprint": IMAGE,
        "wm density": "Physical density: 420",
        "wm size": "Physical size: 1080x1920",
        "settings get global animator_duration_scale": "0",
        "settings get global window_animation_scale": "0",
        "settings get global transition_animation_scale": "0",
        "sha256sum /system/fonts/Roboto-Regular.ttf": ROBOTO + "  /system/fonts/Roboto-Regular.ttf",
    }
    for command, expected in pins.items():
        if shell(*command.split()) != expected:
            raise ValueError(f"Rendering profile mismatch for {command}")
    if ("SwiftShader" not in shell("dumpsys", "SurfaceFlinger")
            or "Pkg.Revision=37.3.10" not in (sdk / "emulator/source.properties").read_text().splitlines()):
        raise ValueError("Expected SwiftShader and emulator 37.3.10")

    inputs = snapshot()
    result = dict(inputs, device=serial, steps=[])
    execute(["./gradlew", ":app:assembleDebugAndroidTest"], directory / "build.log",
            env, {"name": "assemble"}, handles)
    run_step(result, "smoke", directory, handles)
    validate_runtime(result["steps"][-1], serial)
    apk = "app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
    subprocess.run([*adb, "install", "-r", apk], check=True, timeout=120)
    paths = {name: f"cache/{name}.png" for name in targets}
    shell("run-as", PACKAGE, "rm", "-f", *paths.values())
    selector = ",".join(SCREEN_TESTS[name] for name in targets)
    report = shell("am", "instrument", "-w", "-e", "class", selector, "-e", "hermesCapture", "true",
                   PACKAGE + ".test/androidx.test.runner.AndroidJUnitRunner")
    (directory / "instrumentation.log").write_text(report)
    count = len(targets)
    if f"OK ({count} test{'s' if count != 1 else ''})" not in report.splitlines():
        raise ValueError(f"Expected {count} successful captures. See {directory}/instrumentation.log")
    for name, target in targets.items():
        data = subprocess.check_output([*adb, "exec-out", "run-as", PACKAGE, "cat", paths[name]], timeout=30)
        if not data.startswith(b"\x89PNG\r\n\x1a\n"):
            raise ValueError(f"Missing capture for {name}")
        (target / "actual.png").write_bytes(data)
    if snapshot() != inputs:
        raise ValueError("Source changed during capture")


def compare(targets):
    failures = []
    for name, target in targets.items():
        if not (target / "expected.png").exists():
            failures.append(f"{name}: missing reference")
            continue
        print(name, flush=True)
        if subprocess.run(["java", ROOT / "Compare.java", target]).returncode:
            failures.append(f"{name}: comparison failed")
    if failures:
        raise ValueError("; ".join(failures) + ". Review actual.png. No golden written.")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    selection = parser.add_mutually_exclusive_group()
    selection.add_argument("--screen", choices=SCREEN_TESTS, default="events")
    selection.add_argument("--matrix", action="store_true", help="Check all screens and variants")
    parser.add_argument("--reference", type=Path, help="Disposable control only, never golden verification")
    args = parser.parse_args()
    if args.matrix and args.reference:
        parser.error("--reference applies to a single screen only")
    serial = os.environ.get("HERMES_DISPOSABLE_SERIAL")
    if not serial or os.environ.get("ANDROID_SERIAL", serial) != serial:
        raise ValueError("Select one isolated HERMES_DISPOSABLE_SERIAL")
    archive = Path(".superpowers/screenshots")
    archive.mkdir(parents=True, exist_ok=True)
    directory = Path(tempfile.mkdtemp(dir=archive))
    print(directory, flush=True)
    with ownership(directory, serial, actions=["verify"], owner=directory.name) as handles:
        targets = {name: directory / name for name in SCREEN_TESTS} if args.matrix else {args.screen: directory}
        for name, target in targets.items():
            target.mkdir(exist_ok=True)
            reference = args.reference or ROOT / f"{name}.png"
            if reference.is_file():
                shutil.copyfile(reference, target / "expected.png")
        with claim("build", wait=True) as build:
            render(directory, serial, (*handles, build), targets)
        if args.reference:
            print("Disposable comparison only", flush=True)
        compare(targets)


if __name__ == "__main__":
    try:
        main()
    except ERRORS as error:
        raise SystemExit(f"Screenshot failed. {error}")
