import unittest
from xml.etree import ElementTree as ET

from test_personal_records import screen
from workout_notes import editor, history


HEADER = ("Activity Log",)
WORKOUT = ('You created the workout "Pilot".', 'Category "Run".')
ADDED = ("You added a note.", "Pilot")
GENERAL = ("You added a note.",)
EDITED = ("You edited a note.", "Pilot")
DELETED = ("You removed a note.", "Pilot")


def workout(value, label="How did it go?", category="Run", heading="Edit workout"):
    ui, xml = screen((heading, "Pilot", category))
    root = ET.fromstring(xml)
    field = ET.SubElement(root, "node", {"class": "android.widget.EditText", "text": value})
    ET.SubElement(field, "node", text=label)
    return ui, ET.tostring(root)


class WorkoutNotesTest(unittest.TestCase):
    def test_note_must_belong_to_the_workout_editor(self):
        matches = editor("EaSyRun")
        self.assertTrue(matches(*workout("EaSyRun")))
        self.assertFalse(matches(*workout("Easyrun")))
        self.assertFalse(matches(*workout("EaSyRun", category="Cycling")))
        self.assertFalse(matches(*workout("EaSyRun", label="Description")))

    def test_deletion_requires_empty_field_on_surviving_workout(self):
        matches = editor("")
        self.assertTrue(matches(*workout("")))
        self.assertFalse(matches(*workout("EaSyRun")))
        self.assertFalse(matches(*workout("", label="Description")))
        self.assertFalse(matches(*screen(("Edit workout", "Pilot", "Run"))))

    def test_activity_distinguishes_workout_and_standalone_actions(self):
        self.assertTrue(history(*screen(HEADER, DELETED, EDITED, ADDED, GENERAL, WORKOUT)))
        self.assertFalse(history(*screen(HEADER, DELETED, EDITED, GENERAL, ADDED, WORKOUT)))
        self.assertFalse(history(*screen(HEADER, DELETED, (EDITED[0], "Other"), ADDED, GENERAL, WORKOUT)))
        self.assertFalse(history(*screen(HEADER, DELETED, EDITED, ADDED, ADDED, WORKOUT)))

    def test_activity_rejects_extra_writes_and_private_text(self):
        for extra in (EDITED, DELETED, ("You updated the workout.",), ("Note: EaSyRun",), ("Discard",)):
            with self.subTest(extra=extra):
                self.assertFalse(history(*screen(HEADER, extra, DELETED, EDITED, ADDED, GENERAL, WORKOUT)))
