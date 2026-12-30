import unittest

from activity import timeline
from test_personal_records import screen


HEADER = ("Activity Log",)
WORKOUT = ('You created the workout "Pilot".', 'Category "Run".')
THEME = ("You changed the theme.", 'From "System" to "Dark".')


class ActivityTest(unittest.TestCase):
    def test_all_requires_unique_newest_first_rows_with_matching_details(self):
        matches = timeline(THEME[0], WORKOUT[0])
        self.assertTrue(matches(*screen(HEADER, THEME, WORKOUT)))
        self.assertFalse(matches(*screen(HEADER, WORKOUT, THEME)))
        self.assertFalse(matches(*screen(HEADER, THEME, WORKOUT, WORKOUT)))
        self.assertFalse(matches(*screen(HEADER, (THEME[0], WORKOUT[1]), (WORKOUT[0], THEME[1]))))
        self.assertFalse(matches(*screen(HEADER, THEME, WORKOUT, scrollable=True)))

    def test_planning_excludes_settings_and_requires_workout(self):
        matches = timeline(WORKOUT[0])
        self.assertTrue(matches(*screen(HEADER, WORKOUT)))
        self.assertFalse(matches(*screen(HEADER, THEME, WORKOUT)))
        self.assertFalse(matches(*screen(HEADER)))
        self.assertFalse(matches(*screen(HEADER, WORKOUT, ("No matching activity.",))))

    def test_filtered_empty_is_distinct_from_an_empty_or_loading_log(self):
        matches = timeline()
        empty = ("No matching activity.",)
        self.assertTrue(matches(*screen(HEADER, empty)))
        self.assertFalse(matches(*screen(HEADER, ("No activity yet.",))))
        self.assertFalse(matches(*screen(HEADER)))
        self.assertFalse(matches(*screen(HEADER, empty, WORKOUT)))
