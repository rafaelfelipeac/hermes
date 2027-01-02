"""Run with python3 -B scripts/harness/runner/workout.py on a fresh isolated English API 32 AVD (1080x1920, 420 dpi)."""

import json
import os
import re
import subprocess
import tempfile
import time
from pathlib import Path
from xml.etree import ElementTree as ET

from doctor import sdk_root
from leases import claim, ownership
from run import ERRORS, command, device_environment, execute, sanitize
from smoke import COMPONENT, PACKAGE, home_visible, smoke


class Journey:
    def __init__(self, directory, serial):
        self.directory = directory
        self.adb = [Path(sdk_root()) / "platform-tools/adb", "-s", serial]
        self.count = 0
        self.events = directory / "events.log"

    def record(self, message):
        with self.events.open("a") as log:
            print(message, file=log)
        print(message, flush=True)

    def call(self, *args):
        return subprocess.check_output([*self.adb, *args], text=True, timeout=30).strip()

    def wait(self, stage, predicate):
        deadline = time.monotonic() + 25
        while True:
            raw = self.call("exec-out", "uiautomator", "dump", "/dev/tty")
            xml, end, _ = raw.partition("</hierarchy>")
            if end:
                self.count += 1
                (self.directory / f"{self.count:02}-{stage}.xml").write_text(xml + end)
                nodes = {}
                for node in ET.fromstring(xml + end).iter("node"):
                    if node.get("package") == PACKAGE:
                        label = node.get("text") or node.get("content-desc")
                        if label:
                            nodes.setdefault(label, []).append(node)
                if predicate(nodes, xml + end):
                    self.record(stage)
                    return nodes
            if time.monotonic() >= deadline:
                raise ValueError(f"Timed out waiting for {stage}")

    def tap(self, label):
        nodes = self.wait(label, lambda ui, _: len(ui.get(label, [])) == 1)
        self.tap_node(nodes[label][0])

    def tap_node(self, node):
        x, y, right, bottom = map(int, re.findall(r"-?\d+", node.get("bounds")))
        self.call("shell", "input", "tap", str((x + right) // 2), str((y + bottom) // 2))

    def enter(self, label, value, previous=""):
        self.tap(label)
        self.wait("focused", lambda _, xml: any(
            node.get("focused") == "true" and node.get("class") == "android.widget.EditText"
            and node.get("text") == previous for node in ET.fromstring(xml).iter("node")
        ))
        if previous:
            self.call("shell", "input", "keyevent", "MOVE_END", *(["DEL"] * len(previous)))
        self.call("shell", "input", "text", value)
        self.wait("typed", lambda ui, _: value in ui)
        if "mInputShown=true" in self.call("shell", "dumpsys", "input_method"):
            self.call("shell", "input", "keyevent", "BACK")

    def restart(self, home="Home", empty="Nothing planned yet."):
        old = self.call("shell", "pidof", PACKAGE)
        self.call("shell", "am", "force-stop", PACKAGE)
        stopped = subprocess.run([*self.adb, "shell", "pidof", PACKAGE], capture_output=True, timeout=10)
        if stopped.returncode != 1 or stopped.stdout or stopped.stderr:
            raise ValueError("Process exit not confirmed")
        launch = self.call("shell", "am", "start", "-W", "-n", COMPONENT)
        new = self.call("shell", "pidof", PACKAGE)
        if not (old.isdigit() and new.isdigit() and old != new and f"Activity: {COMPONENT}" in launch.splitlines()):
            raise ValueError("Expected a fresh Hermes process")
        self.record(f"PID {old} -> absent -> {new}")
        self.wait("relaunch", lambda ui, raw: home_visible(raw, home) and empty in ui)

    def assign_category(self, current, target):
        self.tap(current)
        self.tap(target)
        self.wait(f"selected-{target}", lambda ui, _: target in ui and current not in ui and "Title" in ui)

    def home(self, title=None, category=None):
        def scroll_to_start():
            self.call("shell", "input", "swipe", "540", "710", "540", "1600", "120")

        def matches(ui, raw):
            if not home_visible(raw):
                return False
            monday = any(label.startswith("Monday •") for label in ui)
            if "To be defined" not in ui and (title or not monday):
                scroll_to_start()
                return False
            if title:
                return ("To be defined" in ui and len(ui.get(title, [])) == 1
                        and len(ui.get("Delete workout", [])) == 1
                        and row_contains(ET.fromstring(raw), title, category)
                        and ("Pilot" not in ui or title == "Pilot"))
            return (monday and "Nothing planned yet." in ui
                    and not ui.keys() & {"To be defined", "Pilot", "PilotRevised", "Delete workout"})

        scroll_to_start()
        self.wait(title or "empty", matches)

    def type_workout_title(self, value, previous=""):
        self.tap(previous or "Title")
        self.wait("focused-title", focused_title(previous))
        if previous:
            self.call("shell", "input", "keyevent", "KEYCODE_MOVE_END")
        self.call("shell", "input", "text", value)
        self.wait("edited" if previous else "typed", focused_title(previous + value))

    def create_workout(self):
        self.home()
        self.tap("Add")
        self.tap("Add workout")
        self.assign_category("Uncategorized", "Run")
        self.type_workout_title("Pilot")
        self.tap("Add")
        self.wait("created", lambda ui, raw: home_visible(raw) and "Pilot" in ui)

    def run(self):
        self.create_workout()
        self.restart()
        self.home("Pilot", "Run")
        self.tap("Pilot")
        self.wait("editor", lambda ui, _: "Edit workout" in ui and "Run" in ui)
        self.assign_category("Run", "Cycling")
        self.type_workout_title("Revised", previous="Pilot")
        self.tap("Save")
        self.wait("saved", lambda ui, raw: home_visible(raw) and "PilotRevised" in ui)
        self.restart()
        self.home("PilotRevised", "Cycling")
        self.tap("Delete workout")
        self.wait("confirm", lambda ui, _: "Delete workout?" in ui)
        self.tap("Delete workout")
        self.wait("deleted", lambda ui, raw: home_visible(raw) and "PilotRevised" not in ui)
        self.restart()
        self.home()
        self.tap("Browse")
        self.tap("Activities")
        self.wait("history", history_matches)
        self.record("Category history verified")


def focused_title(expected):
    def matches(_, xml):
        return any(
            node.get("package") == PACKAGE and node.get("class") == "android.widget.EditText"
            and node.get("focused") == "true" and node.get("text") == expected
            and any(child.get("text") == "Title" for child in node)
            for node in ET.fromstring(xml).iter("node")
        )

    return matches


def row_details(root, title):
    for row in root.iter("node"):
        if any(child.get("text") == title for child in row):
            yield [line for node in row.iter("node") for line in node.get("text", "").splitlines()]


def row_contains(root, title, detail):
    return any(detail in lines for lines in row_details(root, title))


def exact_history(ui, root, expected, heading="Activity Log", prefix="You "):
    for container in root.iter("node"):
        if container.get("scrollable") == "true" and any(
            child.get("text") in expected for child in container.iter("node")
        ):
            return False
    actions = {label: len(nodes) for label, nodes in ui.items() if label.startswith(prefix)}
    return heading in ui and actions == expected


def history_matches(ui, xml):
    expected = {'You created the workout "Pilot".', 'You updated the workout "PilotRevised".',
                'You deleted the workout "PilotRevised".'}
    root = ET.fromstring(xml)
    return (exact_history(ui, root, dict.fromkeys(expected, 1))
            and row_contains(root, 'You created the workout "Pilot".', 'Category "Run".')
            and row_contains(root, 'You updated the workout "PilotRevised".', 'Category from "Run" to "Cycling".'))


def run_journey(name, driver, *, before_install=None):
    serial = os.environ.get("HERMES_DISPOSABLE_SERIAL")
    if not serial or os.environ.get("ANDROID_SERIAL", serial) != serial:
        raise ValueError("Select one isolated disposable emulator")
    archive = Path(".superpowers") / name
    archive.mkdir(parents=True, exist_ok=True)
    directory = Path(tempfile.mkdtemp(dir=archive))
    print(directory, flush=True)
    with ownership(directory, serial, actions=["verify"], owner=directory.name) as handles:
        env = device_environment(serial)
        drive(name, driver, directory, env, handles, before_install)


def drive(name, driver, directory, env, handles, before_install=None):
    serial = env["ANDROID_SERIAL"]
    journey = driver(directory, serial)
    if journey.call("shell", "pm", "list", "packages", "-u", PACKAGE):
        raise ValueError("Start a fresh disposable AVD without Hermes")
    if before_install:
        before_install(journey, env, handles)
    step = {"name": "smoke"}
    log = directory / "smoke.log"
    with claim("build", wait=True) as build:
        execute(command("smoke", None), log, env, step, (*handles, build))
        smoke(step, serial, log, sanitize)
    (directory / "runtime.json").write_text(json.dumps(step["runtime"], indent=2))
    try:
        journey.run()
    except ERRORS:
        crash = journey.call("logcat", "-b", "crash", "-d")
        (directory / "crash.log").write_text(sanitize(crash))
        raise
    journey.record(f"{name.replace('_', ' ').capitalize()} journey passed")


if __name__ == "__main__":
    try:
        run_journey("workout", Journey)
    except ERRORS as error:
        raise SystemExit(f"Workout journey failed. {error}")
