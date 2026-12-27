"""Run each filtered migration class separately and retain its own Gradle reports."""

import os
import shutil
import sys
import tempfile
from pathlib import Path
from xml.etree import ElementTree as ET

from evidence import collect, ids, stamps
from leases import claim, ownership
from run import ERRORS, device_environment, execute

FILTER = "-Pandroid.testInstrumentationRunnerArguments.class="
ARCHIVE = Path(".superpowers/migrations")
OUTPUTS = (Path("app/build/outputs/androidTest-results"), Path("app/build/reports/androidTests"))


def selection(argument):
    classes = argument.removeprefix(FILTER).split(",")
    suites = {}
    for source in Path("app/src/androidTest").rglob("*Migration*Test.kt"):
        for test in ids(source.read_text()):
            suites.setdefault(test.split("#")[0], []).append(test)
    if not argument.startswith(FILTER) or sorted(classes) != sorted(suites):
        raise ValueError(f"Migration filter must match discovered classes: {sorted(suites)}")
    return {name: sorted(suites[name]) for name in classes}


def run(argument):
    suites = selection(argument)
    ARCHIVE.mkdir(parents=True, exist_ok=True)
    directory = Path(tempfile.mkdtemp(dir=ARCHIVE))
    serial = os.getenv("HERMES_DISPOSABLE_SERIAL")
    if not serial:
        raise ValueError("Set HERMES_DISPOSABLE_SERIAL to a disposable emulator")
    if os.getenv("ANDROID_SERIAL") and os.environ["ANDROID_SERIAL"] != serial:
        raise ValueError("ANDROID_SERIAL conflicts with the disposable emulator")
    with ownership(directory, serial, actions=["verify"], owner=directory.name) as handles:
        return run_suites(suites, directory, handles, serial)


def run_suites(suites, directory, handles, serial):
    status = 0
    for name, expected in suites.items():
        target = directory / name
        target.mkdir()
        before = stamps("device")
        command = ["./gradlew", ":app:connectedDebugAndroidTest", "--rerun", FILTER + name]
        step = {"name": name}
        with claim("build", wait=True) as build:
            env = device_environment(serial)
            try:
                execute(command, target / "gradle.log", env, step, (*handles, build))
            except ValueError as error:
                print(f"{name}: {error}")
        code = step["exitCode"]
        for path in OUTPUTS:
            if path.exists():
                shutil.copytree(path, target / path.name)
        try:
            collect("device", before, expected, target, step, filtered=True)
        except (ValueError, KeyError, ET.ParseError) as error:
            print(f"{name}: {error}. Expected {expected}, observed {step['executed']}")
            code = code or 1
        if code:
            print(f"{name} failed. See {target}/gradle.log")
            status = status or code
        else:
            print(f"{name}: {len(expected)} IDs passed", flush=True)
    return status


if __name__ == "__main__":
    try:
        sys.exit(run(sys.argv[1]))
    except ERRORS as error:
        sys.exit(f"Migration verification stopped. {error}")
