import unittest
from xml.etree import ElementTree as ET

from personal_records import best_matches, records_history


def screen(*rows, scrollable=False):
    root = ET.Element("node", scrollable=str(scrollable).lower())
    ui = {}
    for labels in rows:
        row = ET.SubElement(root, "node")
        for label in labels:
            ui.setdefault(label, []).append(ET.SubElement(row, "node", text=label))
    return ui, ET.tostring(root)


class PersonalRecordsTest(unittest.TestCase):
    def test_best_must_be_the_higher_value(self):
        def detail(best, current):
            return screen(("Trail",), ("Current best", best), ("History",),
                          (current, "Current PR"), ("7 km" if current == "12 km" else "12 km",))

        self.assertTrue(best_matches(*detail("12 km", "12 km")))
        self.assertFalse(best_matches(*detail("7 km", "7 km")))
        self.assertFalse(best_matches(*detail("12 km", "7 km")))

    def history(self, *values, scrollable=False):
        return screen(("Activity Log",), ("You created a Distance PR series.", '"Uncategorized"\nDistance\nHigher is better'),
                      *(("You added a Trail PR result.", value + "\nDec 29, 2026") for value in values),
                      scrollable=scrollable)

    def test_identical_titles_require_distinct_results(self):
        self.assertTrue(records_history(*self.history("7 km", "12 km")))
        self.assertFalse(records_history(*self.history("12 km", "12 km")))
        self.assertFalse(records_history(*self.history("7 km", "12 km", "7 km")))
        self.assertFalse(records_history(*self.history("7 km", "12 km", scrollable=True)))
