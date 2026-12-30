"""Upgrade a populated v1.14.0 debug install on a fresh disposable English API 32 AVD."""

import json
import subprocess
import tempfile
from pathlib import Path

from activity import WORKOUT, timeline
from leases import claim
from run import ERRORS, command, execute, sanitize
from smoke import APK, PACKAGE, smoke
from workout import Journey, run_journey


RELEASE = "9542d8ff3255cbc6f8f8e41bcc364ca8c9408f05"  # v1.14.0
SCHEMAS = Path("app/schemas/com.rafaelfelipeac.hermes.core.database.HermesDatabase")


def install_release(journey, env, handles):
    serial = env["ANDROID_SERIAL"]
    log = journey.directory / "release.log"
    step = {"name": "release"}
    with tempfile.TemporaryDirectory() as temp, claim("build", wait=True) as build:
        source = Path(temp)
        archive = source / "release.tar"
        subprocess.run(["git", "archive", "-o", archive, RELEASE], check=True)
        subprocess.run(["tar", "-xf", archive, "-C", source], check=True)
        execute([*command("smoke", None), "--project-dir", temp], log, env, step, (*handles, build))
        smoke(step, serial, log, sanitize, apk=source / APK)
    journey.release = step["runtime"]
    (journey.directory / "release.json").write_text(json.dumps(journey.release, indent=2))
    journey.record(f"Release {RELEASE}")
    journey.create_workout()
    journey.check_history("before-upgrade")
    journey.check_schema(7)


class UpgradeJourney(Journey):
    def assign_category(self, current, target):
        # v1.14.0 exposes the value on both the picker and its child label.
        def fields(ui):
            return [node for node in ui.get(current, []) if node.get("class") == "android.widget.EditText"]

        ui = self.wait("release-picker", lambda ui, _: len(fields(ui)) == 1)
        self.tap_node(fields(ui)[0])
        self.tap(target)
        self.wait("release-category", lambda ui, _: target in ui and current not in ui and "Title" in ui)

    def check_history(self, stage):
        self.home("Pilot", "Run")
        self.tap("Browse")
        self.tap("Activities")
        self.wait(stage, timeline(WORKOUT))

    def check_schema(self, version):
        schema = json.loads((SCHEMAS / f"{version}.json").read_text())["database"]
        result = self.call("shell", "run-as", PACKAGE, "sqlite3", "-readonly", "databases/hermes.db",
                           "'PRAGMA user_version; SELECT identity_hash FROM room_master_table WHERE id=42;'")
        if result.splitlines() != [str(version), schema["identityHash"]]:
            raise ValueError(f"Expected Room schema {version}, got {result}")
        self.record(f"Room {version} {schema['identityHash']}")

    def run(self):
        current = json.loads((self.directory / "runtime.json").read_text())
        if self.release["installedSha256"] == current["installedSha256"]:
            raise ValueError("Expected a different APK after replacement")
        self.check_history("upgraded")
        self.check_schema(8)
        self.restart()
        self.check_history("history")
        self.check_schema(8)


if __name__ == "__main__":
    try:
        run_journey("upgrade", UpgradeJourney, before_install=install_release)
    except ERRORS as error:
        raise SystemExit(f"Upgrade journey failed. {error}")
