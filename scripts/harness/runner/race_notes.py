"""Exercise scheduled race notes on a fresh English API 32 AVD."""

from datetime import date, timedelta
from xml.etree import ElementTree as ET

from run import ERRORS
from workout import run_journey
from workout_notes import SessionNotesJourney, editor, history


EVENT = 'You created the event "Pilot".'


def race_date(today):
    return (today.replace(day=28) + timedelta(days=4)).replace(day=15)


def event_week(day):
    monday = day - timedelta(days=day.weekday())
    return f"Week of {monday:%b} {monday.day}, {monday.year}."


def date_picker(xml):
    """The date control is the unlabeled clickable sibling immediately before Category."""
    candidates = [left for parent in ET.fromstring(xml).iter("node")
                  for left, right in zip(parent, parent[1:])
                  if left.get("clickable") == "true" and right.get("clickable") == "true"
                  and any(child.get("text") == "Category" for child in right)]
    if len(candidates) != 1:
        raise ValueError("Expected a single date picker beside Category")
    return candidates[0]


class RaceNotesJourney(SessionNotesJourney):
    def open_events(self):
        self.tap("Events")
        self.wait("upcoming", lambda ui, _: {"Upcoming events", "Pilot", "Run", self.label} <= ui.keys())

    def reopen(self, body):
        self.restart()
        self.open_events()
        self.tap("Pilot")
        self.wait("event-editor", editor(body, "Edit event"))
        self.tap("Cancel")
        self.open_library()

    def schedule(self, day):
        def open_picker(ui, xml):
            if "Category" not in ui or "Pilot" not in ui:
                return False
            self.tap_node(date_picker(xml))
            return True

        self.wait("pickers", open_picker)
        self.tap("Change to next month")
        self.tap(day.strftime("%A, %B %d, %Y"))
        self.tap("Save")

    def run(self):
        day = race_date(date.fromisoformat(self.call("shell", "date", "+%F")))
        self.label = day.strftime("%b %d, %Y")
        self.tap("Events")
        self.tap("Add event")
        self.assign_category("Uncategorized", "Run")
        self.enter("Title", "Pilot")
        self.schedule(day)
        self.tap("Add")
        self.open_events()
        self.exercise_notes(f"Event · {self.label}")
        self.wait("history", lambda ui, xml: history(ui, xml, EVENT, event_week(day)))


if __name__ == "__main__":
    try:
        run_journey("race_notes", RaceNotesJourney)
    except ERRORS as error:
        raise SystemExit(f"Race notes journey failed. {error}")
