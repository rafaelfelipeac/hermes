import unittest
from datetime import date

from race_notes import EVENT, date_picker, event_week, race_date
from test_personal_records import screen
from test_workout_notes import ADDED, DELETED, EDITED, GENERAL, HEADER, WORKOUT, workout
from workout_notes import editor, history


class RaceNotesTest(unittest.TestCase):
    def test_next_month_is_selectable_across_year_and_leap_boundaries(self):
        self.assertEqual(race_date(date(2026, 12, 31)), date(2027, 1, 15))
        self.assertEqual(race_date(date(2028, 1, 31)), date(2028, 2, 15))
        self.assertEqual(race_date(date(2028, 2, 29)), date(2028, 3, 15))
        self.assertEqual(event_week(date(2027, 1, 15)), "Week of Jan 11, 2027.")
        self.assertEqual(event_week(date(2026, 2, 15)), "Week of Feb 9, 2026.")

    def test_picker_requires_one_clickable_neighbor_of_category(self):
        pair = ('<node clickable="true" bounds="date"/>'
                '<node clickable="true"><node text="Category"/></node>')
        self.assertEqual(date_picker(f"<node>{pair}</node>").get("bounds"), "date")
        for invalid in (pair * 2, pair.replace("true", "false"), pair.replace("Category", "Title")):
            with self.assertRaises(ValueError):
                date_picker(f"<node>{invalid}</node>")

    def test_workout_editor_cannot_stand_in_for_event(self):
        matches = editor("", "Edit event")
        self.assertFalse(matches(*workout("")))
        self.assertTrue(matches(*workout("", heading="Edit event")))
        self.assertFalse(matches(*workout("EaSyRun", heading="Edit event")))

    def test_activity_requires_race_creation_in_the_scheduled_week(self):
        week = "Week of Jan 11, 2027."

        def matches(created):
            ui, xml = screen(HEADER, DELETED, EDITED, ADDED, GENERAL, created)
            return history(ui, xml, EVENT, week)

        self.assertTrue(matches(('You created the event "Pilot".', week)))
        self.assertFalse(matches((EVENT, "Week of Jan 4, 2027.")))
        self.assertFalse(matches(WORKOUT))
