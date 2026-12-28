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
SCREENS = {
    "challenge-progress": "com.rafaelfelipeac.hermes.features.challenges.presentation.ChallengeProgressScreenshotTest",
    "delete-series": "com.rafaelfelipeac.hermes.features.personalrecords.presentation.DeleteSeriesScreenshotTest",
    "events": "com.rafaelfelipeac.hermes.features.events.presentation.EventsScreenshotTest",
    "knowledge-base": "com.rafaelfelipeac.hermes.features.browse.presentation.KnowledgeBaseScreenshotTest",
    "settings": "com.rafaelfelipeac.hermes.features.settings.presentation.SettingsScreenshotTest",
    "weekly-training": "com.rafaelfelipeac.hermes.features.weeklytraining.presentation.WeeklyTrainingScreenshotTest",
}
IMAGE = "google/sdk_gphone64_arm64/emulator64_arm64:12/SE1B.240122.005/11418786:userdebug/dev-keys"
ROBOTO = "f10a4d95fb922a38aeeae842005dfdc4c7ef1e7a66308f6379d749c44133b876"


def render(directory, serial, handles, screen):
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
    path = f"cache/{screen}.png"
    shell("run-as", PACKAGE, "rm", "-f", path)
    report = shell("am", "instrument", "-w", "-e", "class", SCREENS[screen], "-e", "hermesCapture", "true",
                   PACKAGE + ".test/androidx.test.runner.AndroidJUnitRunner")
    (directory / "instrumentation.log").write_text(report)
    if "OK (1 test)" not in report.splitlines():
        raise ValueError(f"Expected one successful {screen} capture")
    data = subprocess.check_output([*adb, "exec-out", "run-as", PACKAGE, "cat", path], timeout=30)
    if not data.startswith(b"\x89PNG\r\n\x1a\n") or snapshot() != inputs:
        raise ValueError("Missing capture or source changed during capture")
    (directory / "actual.png").write_bytes(data)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--screen", choices=SCREENS, default="events")
    parser.add_argument("--reference", type=Path, help="Disposable control only, never golden verification")
    args = parser.parse_args()
    serial = os.environ.get("HERMES_DISPOSABLE_SERIAL")
    if not serial or os.environ.get("ANDROID_SERIAL", serial) != serial:
        raise ValueError("Select one isolated HERMES_DISPOSABLE_SERIAL")
    archive = Path(".superpowers/screenshots")
    archive.mkdir(parents=True, exist_ok=True)
    directory = Path(tempfile.mkdtemp(dir=archive))
    print(directory, flush=True)
    with ownership(directory, serial, actions=["verify"], owner=directory.name) as handles:
        reference = args.reference or ROOT / f"{args.screen}.png"
        if reference.is_file():
            shutil.copyfile(reference, directory / "expected.png")
        with claim("build", wait=True) as build:
            render(directory, serial, (*handles, build), args.screen)
        if not (directory / "expected.png").exists():
            raise ValueError("Missing reference. Review actual.png. No golden written.")
        if args.reference:
            print("Disposable comparison only", flush=True)
        subprocess.run(["java", ROOT / "Compare.java", directory], check=True)


if __name__ == "__main__":
    try:
        main()
    except ERRORS as error:
        raise SystemExit(f"Screenshot failed. {error}")
