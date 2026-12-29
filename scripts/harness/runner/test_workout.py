import unittest
from xml.etree import ElementTree as ET

from workout import history_matches


class WorkoutHistoryTest(unittest.TestCase):
    create = 'You created the workout "Pilot".'
    update = 'You updated the workout "PilotRevised".'
    delete = 'You deleted the workout "PilotRevised".'

    def matches(self, *titles, scrollable=False):
        root = ET.Element("node", scrollable=str(scrollable).lower())
        ui = {}
        for title in ("Activity Log", *titles):
            ui.setdefault(title, []).append(ET.SubElement(root, "node", text=title))
        return history_matches(ui, ET.tostring(root))

    def test_exact_visible_history(self):
        self.assertTrue(self.matches(self.delete, self.update, self.create))

    def test_missing_or_stale_title(self):
        self.assertFalse(self.matches(self.delete, self.create))
        self.assertFalse(self.matches(self.delete, self.update.replace("Revised", ""), self.create))

    def test_duplicate_or_incomplete_viewport(self):
        self.assertFalse(self.matches(self.delete, self.update, self.create, self.create))
        self.assertFalse(self.matches(self.delete, self.update, self.create, scrollable=True))
