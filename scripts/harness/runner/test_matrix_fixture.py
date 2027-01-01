"""Fake only the device work in temporary CLI test checkouts."""

import json
import shutil

from disposable import journey_serial
from doctor import snapshot
from evidence import digest
from screenshot import ROOT, SCREEN_TESTS
from smoke import APK, COMPONENT


def proof(serial):
    return dict(serial=serial, activity=COMPONENT, selectedTab="Home",
                builtSha256=digest(APK), installedSha256=digest(APK))


def screenshots(root, serial, handles):
    report = dict(snapshot(), device=serial, steps=[dict(runtime=proof(serial), status="passed")])
    (root / "result.json").write_text(json.dumps(report))
    (root / "instrumentation.log").write_text("OK (28 tests)")
    for name in SCREEN_TESTS:
        target = root / name
        target.mkdir()
        for image in ("actual.png", "expected.png", "diff.png"):
            shutil.copyfile(ROOT / f"{name}.png", target / image)


def journeys(root, serial, handles):
    from matrix import JOURNEYS

    for name, (_, count) in JOURNEYS.items():
        target = root / name
        target.mkdir()
        runtime = proof(journey_serial(serial))
        (target / "runtime.json").write_text(json.dumps(runtime))
        (target / "01-history.xml").write_text("<hierarchy><node/></hierarchy>")
        events = [f"PID {i} -> absent -> {i+1}" for i in range(count)]
        if name == "upgrade":
            release = dict(runtime, builtSha256="old", installedSha256="old")
            (target / "release.json").write_text(json.dumps(release))
            events.extend(["Room 7 old", "Room 8 new", "Room 8 new"])
        events.append(name.replace("_", " ").capitalize() + " journey passed")
        (target / "events.log").write_text("\n".join(events) + "\n")
