import tempfile
import unittest
from pathlib import Path
from xml.etree import ElementTree as ET

from smoke import PACKAGE
from workout import Journey, history_matches, row_contains


class WorkoutHistoryTest(unittest.TestCase):
    create = 'You created the workout "Pilot".'
    update = 'You updated the workout "PilotRevised".'
    delete = 'You deleted the workout "PilotRevised".'

    def matches(self, *titles, scrollable=False, swapped=False):
        root = ET.Element("node", scrollable=str(scrollable).lower())
        ui = {}
        details = {self.create: 'Category "Run".', self.update: 'Category from "Run" to "Cycling".'}
        if swapped:
            details[self.create], details[self.update] = details[self.update], details[self.create]
        for title in ("Activity Log", *titles):
            row = ET.SubElement(root, "node")
            ui.setdefault(title, []).append(ET.SubElement(row, "node", text=title))
            if title in details:
                ET.SubElement(row, "node", text="Week of Dec 28, 2026.\n" + details[title])
        return history_matches(ui, ET.tostring(root))

    def test_exact_visible_history(self):
        self.assertTrue(self.matches(self.delete, self.update, self.create))

    def test_missing_or_stale_title(self):
        self.assertFalse(self.matches(self.delete, self.create))
        self.assertFalse(self.matches(self.delete, self.update.replace("Revised", ""), self.create))

    def test_duplicate_or_incomplete_viewport(self):
        self.assertFalse(self.matches(self.delete, self.update, self.create, self.create))
        self.assertFalse(self.matches(self.delete, self.update, self.create, scrollable=True))

    def test_category_change_must_belong_to_update(self):
        self.assertFalse(self.matches(self.delete, self.update, self.create, swapped=True))

    def test_filter_is_not_the_workout_category(self):
        root = ET.fromstring('<node><node text="Run"/><node><node text="Pilot"/>'
                             '<node><node text="Cycling"/></node></node></node>')
        self.assertFalse(row_contains(root, "Pilot", "Run"))
        self.assertTrue(row_contains(root, "Pilot", "Cycling"))


class WorkoutTitleTest(unittest.TestCase):
    def field(self, value="", label="Title", focused="true", package=PACKAGE):
        return (f'<node package="{package}" class="android.widget.EditText" focused="{focused}" text="{value}">'
                f'<node text="{label}"/></node>')

    def driver(self, *frames):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        calls = []
        snapshots = iter(frames)

        class Driver(Journey):
            def __init__(self):
                self.directory = Path(temp.name)
                self.count = 0

            def record(self, message):
                calls.append(("stage", message))

            def tap(self, label):
                calls.append(("tap", label))

            def call(self, *args):
                if args[0] == "exec-out":
                    frame = next(snapshots, None)
                    if frame is None:
                        raise ValueError("No more UI captures")
                    calls.append(("dump", frame))
                    return f"<hierarchy>{frame}</hierarchy>"
                calls.append(args)

        return Driver(), calls

    def test_delayed_title_focus_and_exact_input(self):
        pending = [self.field(focused="false"), self.field(label="Description"),
                   self.field(package="other"), self.field("stale"), self.field()]
        typed = self.field("Pilot")
        driver, calls = self.driver(*pending, typed)
        driver.type_workout_title("Pilot")
        self.assertEqual(calls, [("tap", "Title"), *(("dump", frame) for frame in pending),
                                 ("stage", "focused-title"), ("shell", "input", "text", "Pilot"),
                                 ("dump", typed), ("stage", "typed")])

    def test_reordered_title_cannot_pass_via_another_label_or_retype(self):
        wrong = self.field("IPlot") + f'<node package="{PACKAGE}" text="Pilot"/>'
        driver, calls = self.driver(self.field(), wrong, wrong)
        with self.assertRaisesRegex(ValueError, "No more UI captures"):
            driver.type_workout_title("Pilot")
        self.assertEqual(calls.count(("shell", "input", "text", "Pilot")), 1)
        self.assertEqual(calls.count(("dump", wrong)), 2)

    def test_edit_waits_for_original_title_before_appending(self):
        original, edited = self.field("Pilot"), self.field("PilotRevised")
        driver, calls = self.driver(self.field(), original, edited)
        driver.type_workout_title("Revised", previous="Pilot")
        self.assertEqual(calls, [("tap", "Pilot"), ("dump", self.field()), ("dump", original),
                                 ("stage", "focused-title"),
                                 ("shell", "input", "keyevent", "KEYCODE_MOVE_END"),
                                 ("shell", "input", "text", "Revised"), ("dump", edited), ("stage", "edited")])
