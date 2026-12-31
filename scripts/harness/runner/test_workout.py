import unittest
from xml.etree import ElementTree as ET

from workout import history_matches, row_contains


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
