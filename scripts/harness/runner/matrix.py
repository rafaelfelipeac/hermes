"""Full-profile rendering and process journeys under the runner's existing ownership."""

import json
import re
import shutil
from contextlib import redirect_stdout
from xml.etree import ElementTree as ET

from activity import ActivityJourney
from backup import BackupJourney
from challenges import ChallengeJourney
from disposable import fresh_avd, journey_serial
from evidence import digest
from leases import claim
from note_trophies import NoteTrophiesJourney
from notes import NotesJourney
from personal_records import RecordsJourney
from preferences import PreferencesJourney
from race_notes import RaceNotesJourney
from screenshot import ROOT, SCREEN_TESTS, compare, render
from smoke import validate_runtime
from upgrade import UpgradeJourney, install_release
from workout import Journey, drive
from workout_notes import WorkoutNotesJourney

JOURNEYS = {
    "workout": (Journey, 3),
    "personal_records": (RecordsJourney, 1),
    "challenges": (ChallengeJourney, 1),
    "backup": (BackupJourney, 2),
    "preferences": (PreferencesJourney, 1),
    "activity": (ActivityJourney, 1),
    "upgrade": (UpgradeJourney, 1),
    "notes": (NotesJourney, 2),
    "workout_notes": (WorkoutNotesJourney, 2),
    "race_notes": (RaceNotesJourney, 2),
    "note_trophies": (NoteTrophiesJourney, 1),
}


def screenshots(root, serial, handles):
    targets = {name: root / name for name in SCREEN_TESTS}
    for name, target in targets.items():
        target.mkdir()
        shutil.copyfile(ROOT / f"{name}.png", target / "expected.png")
    with claim("build", wait=True) as build:
        render(root, serial, (*handles, build), targets)
    compare(targets)


def journeys(root, serial, handles):
    for name, (driver, _) in JOURNEYS.items():
        target = root / name
        target.mkdir()
        print(name, flush=True)
        with fresh_avd(target, serial, handles) as (env, leased):
            drive(name, driver, target, env, leased, install_release if name == "upgrade" else None)
            validate_runtime({"runtime": load(target / "runtime.json")}, env["ANDROID_SERIAL"])


def load(path):
    return json.loads(path.read_text())


def check_journey(target, name, restarts, serial):
    runtime = load(target / "runtime.json")
    validate_runtime({"runtime": runtime}, serial)
    events = (target / "events.log").read_text()
    changes = re.findall(r"^PID (\d+) -> absent -> (\d+)$", events, re.M)
    if (not events.endswith(name.replace("_", " ").capitalize() + " journey passed\n")
            or len(changes) != restarts or len({pid for pair in changes for pid in pair}) != restarts + 1
            or any(a[1] != b[0] for a, b in zip(changes, changes[1:]))):
        raise ValueError(f"Missing journey or restart evidence for {name}")
    histories = sorted(target.glob("*-history.xml"))
    if not histories or ET.parse(histories[-1]).find(".//node") is None:
        raise ValueError(f"Missing Activity evidence for {name}")
    if name == "upgrade":
        release = load(target / "release.json")
        if (release["builtSha256"] != release["installedSha256"] or release["selectedTab"] != "Home"
                or release["installedSha256"] == runtime["installedSha256"]
                or re.findall(r"^Room (\d+) ", events, re.M) != ["7", "8", "8"]):
            raise ValueError("Invalid upgrade evidence")


def manifest(result, name, root):
    serial = result["device"]
    if name == "screenshots":
        report = load(root / "result.json")
        if any(report[k] != result[k] for k in ("head", "base", "inputFingerprint", "device")):
            raise ValueError("Stale screenshot evidence")
        smoke, = report["steps"]
        validate_runtime(smoke, serial)
        if smoke["status"] != "passed" or f"OK ({len(SCREEN_TESTS)} tests)" not in (
                root / "instrumentation.log").read_text().splitlines():
            raise ValueError("Incomplete screenshot capture")
        for screen in SCREEN_TESTS:
            target = root / screen
            if digest(target / "expected.png") != digest(ROOT / f"{screen}.png"):
                raise ValueError(f"Changed reference for {screen}")
            for image in ("actual.png", "diff.png"):
                if not (target / image).read_bytes().startswith(b"\x89PNG\r\n\x1a\n"):
                    raise ValueError(f"Missing image for {screen}")
    else:
        for journey, (_, count) in JOURNEYS.items():
            check_journey(root / journey, journey, count, journey_serial(serial))
    cases = list(SCREEN_TESTS if name == "screenshots" else JOURNEYS)
    return dict(cases=cases, runId=result["runId"], fingerprint=result["inputFingerprint"],
                files={str(p.relative_to(root)): digest(p) for p in root.rglob("*") if p.is_file()})


def run_matrix(result, step, directory, handles):
    name = step["name"]
    root = directory / name
    root.mkdir()
    with (directory / step["log"]).open("w") as log, redirect_stdout(log):
        action = screenshots if name == "screenshots" else journeys
        action(root, result["device"], handles)
        step["matrix"] = manifest(result, name, root)


def validate_matrix(result, step, directory):
    name = step["name"]
    if step["matrix"] != manifest(result, name, directory / name):
        raise ValueError(f"Changed {name} evidence")
