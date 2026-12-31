"""Verify Activity filters with mixed history on a fresh English API 32 AVD."""

from xml.etree import ElementTree as ET

from preferences import PreferencesJourney
from run import ERRORS
from workout import exact_history, row_contains, run_journey


WORKOUT = 'You created the workout "Pilot".'
THEME = "You changed the theme."
DETAILS = {WORKOUT: 'Category "Run".', THEME: 'From "System" to "Dark".'}
FILTERED_EMPTY = "No matching activity."


def timeline(*expected):
    def matches(ui, xml):
        root = ET.fromstring(xml)
        if not exact_history(ui, root, {title: 1 for title in expected}):
            return False
        if "No activity yet." in ui or (FILTERED_EMPTY in ui) != (not expected):
            return False
        titles = tuple(node.get("text") for node in root.iter("node") if node.get("text") in DETAILS)
        return titles == expected and all(row_contains(root, title, DETAILS[title]) for title in expected)

    return matches


class ActivityJourney(PreferencesJourney):
    def run(self):
        self.create_workout()
        self.select_dark_theme()
        self.tap("Back")
        self.tap("Activities")
        self.wait("mixed", timeline(THEME, WORKOUT))
        self.tap("Planning")
        self.wait("planning", timeline(WORKOUT))
        self.tap("Completions")
        self.wait("no-completions", timeline())
        self.tap("All")
        self.wait("restored", timeline(THEME, WORKOUT))
        self.restart()
        self.home("Pilot", "Run")
        self.tap("Browse")
        self.tap("Activities")
        self.wait("history", timeline(THEME, WORKOUT))


if __name__ == "__main__":
    try:
        run_journey("activity", ActivityJourney)
    except ERRORS as error:
        raise SystemExit(f"Activity journey failed. {error}")
