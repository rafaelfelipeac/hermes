import unittest

from notes import history, library, search_result
from test_personal_records import screen


HEADER = ("Knowledge Base",)
KEEP = ("ShOes", "KeepDry", "Delete note")
EDITED = ("Ridge", "NeWRidge", "Delete note")


class NotesTest(unittest.TestCase):
    def test_library_requires_exact_case_and_corresponding_bodies(self):
        matches = library(KEEP[:2], EDITED[:2])
        self.assertTrue(matches(*screen(HEADER, EDITED, KEEP)))
        self.assertFalse(matches(*screen(HEADER, ("Shoes", "KeepDry", "Delete note"), EDITED)))
        self.assertFalse(matches(*screen(HEADER, KEEP, ("Ridge", "Newridge", "Delete note"))))
        self.assertFalse(matches(*screen(HEADER, ("ShOes", "NeWRidge", "Delete note"),
                                         ("Ridge", "KeepDry", "Delete note"))))

    def test_deleting_one_note_preserves_only_the_other(self):
        matches = library(KEEP[:2])
        self.assertTrue(matches(*screen(HEADER, KEEP)))
        self.assertFalse(matches(*screen(HEADER, EDITED)))
        self.assertFalse(matches(*screen(HEADER, KEEP, EDITED)))
        self.assertFalse(matches(*screen(HEADER, KEEP, scrollable=True)))

    def test_search_preserves_query_and_isolates_target(self):
        matches = search_result("riDge", EDITED[:2])
        self.assertTrue(matches(*screen(HEADER, ("riDge",), EDITED)))
        self.assertFalse(matches(*screen(HEADER, ("RiDge",), EDITED)))
        self.assertFalse(matches(*screen(HEADER, ("riDge",), KEEP, EDITED)))

    def test_history_excludes_cancelled_actions_and_duplicates(self):
        title = ("Activity Log",)
        add = ("You added a note.",)
        edit = ("You edited a note.",)
        delete = ("You removed a note.",)
        self.assertTrue(history(*screen(title, delete, edit, add, add)))
        self.assertFalse(history(*screen(title, delete, edit, add)))
        self.assertFalse(history(*screen(title, edit, delete, add, add)))
        for extra in (edit, delete, add):
            self.assertFalse(history(*screen(title, extra, delete, edit, add, add)))
