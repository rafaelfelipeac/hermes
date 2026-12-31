import unittest

from note_trophies import detail, empty, family, history, notes_button
from test_personal_records import screen


class NoteTrophiesTest(unittest.TestCase):
    def test_view_all_must_belong_to_notes(self):
        heading = {"bounds": "[0,400][100,460]"}
        nearby = {"bounds": "[800,430][970,490]"}
        other = {"bounds": "[800,50][970,110]"}
        ui = {"Notes": [heading], "View all": [other, nearby]}
        self.assertEqual(notes_button(ui), nearby)
        ui["View all"] = [other]
        self.assertIsNone(notes_button(ui))
        ui["View all"] = [nearby, nearby]
        self.assertIsNone(notes_button(ui))

    def test_only_first_tier_unlocks_and_later_tiers_keep_progress(self):
        labels = ("Notes", "1 of 3 unlocked", "First note. Progress: 1 / 1", "Field notes. Progress: 1 / 10")
        complete = screen(labels, ("Training journal. Progress: 1 / 50",))
        self.assertTrue(family(1)(*complete))
        self.assertFalse(family(0)(*complete))
        self.assertFalse(family(1)(*screen(labels, ("Training journal. Progress: 0 / 50",))))

    def test_locked_preview_cannot_prove_an_unlock(self):
        title = ("First note", "Close")
        locked = screen(title, ("Notes needed to unlock: 1", "Progress: 0 / 1"))
        self.assertTrue(detail(False)(*locked))
        self.assertFalse(detail(True)(*locked))
        earned = ("Notes written: 1", "Progress: 1 / 1", "Share trophy")
        unlocked = screen(title, earned, ("Unlocked on Dec 31, 2026.",))
        self.assertTrue(detail(True)(*unlocked))
        self.assertFalse(detail(False)(*unlocked))
        self.assertFalse(detail(True)(*screen(title, earned)))
        self.assertFalse(detail(True)(*screen(title, earned, ("Unlocked on unknown.",))))

    def test_library_must_be_empty_after_restart(self):
        title = ("Knowledge Base",)
        self.assertTrue(empty(*screen(title, ("No notes yet.",))))
        self.assertFalse(empty(*screen(title, ("No matches found.",))))
        self.assertFalse(empty(*screen(title, ("No notes yet.", "Delete note"))))

    def test_one_creation_and_one_removal_only(self):
        title = ("Activity Log",)
        add = ("You added a note.",)
        remove = ("You removed a note.",)
        self.assertTrue(history(*screen(title, remove, add)))
        self.assertFalse(history(*screen(title, add)))
        self.assertFalse(history(*screen(title, add, remove)))
        self.assertFalse(history(*screen(title, remove, add, add)))
        self.assertFalse(history(*screen(title, remove, remove, add)))
