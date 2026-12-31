"""Exercise workout notes from Knowledge Base on a fresh English API 32 AVD."""

from xml.etree import ElementTree as ET

from activity import WORKOUT
from notes import KEEP, NotesJourney, library
from run import ERRORS
from workout import exact_history, row_contains, row_details, run_journey


FIELD = "How did it go?"
FIRST = "HiLLs"
EDITED = "EaSyRun"


def editor(body, heading="Edit workout"):
    def matches(ui, xml):
        fields = [node.get("text") for node in ET.fromstring(xml).iter("node")
                  if node.get("class") == "android.widget.EditText"
                  and any(child.get("text") == FIELD for child in node)]
        return {heading, "Pilot", "Run"} <= ui.keys() and fields == [body]

    return matches


def history(ui, xml, creation=WORKOUT, detail='Category "Run".'):
    added = "You added a note."
    edited = "You edited a note."
    deleted = "You removed a note."
    expected = {creation: 1, added: 2, edited: 1, deleted: 1}
    root = ET.fromstring(xml)
    titles = [n.get("text") for n in root.iter("node") if n.get("text") in expected]
    return (exact_history(ui, root, expected) and titles == [deleted, edited, added, added, creation]
            and row_contains(root, creation, detail)
            and row_contains(root, edited, "Pilot") and row_contains(root, deleted, "Pilot")
            and ["Pilot" in row for row in row_details(root, added)] == [True, False]
            and not any(value in label for label in ui for value in (FIRST, EDITED, *KEEP, "Discard")))


class SessionNotesJourney(NotesJourney):
    def exercise_notes(self, session_label=None):
        self.open_library()
        self.add()
        self.enter("Title", KEEP[0])
        self.enter("Note", KEEP[1])
        self.tap("Save")
        self.wait("kept", library(KEEP))
        self.copy_search("hiLLs")
        self.tap("Add note")
        self.tap("Session note")
        self.enter("Search workouts and events", "piLot")
        labels = {"piLot", "Pilot", "Choose a session", "Run"}
        if session_label:
            labels.add(session_label)
        self.wait("session", lambda ui, _: labels <= ui.keys())
        self.tap("Pilot")
        self.paste(FIRST, label=FIELD)
        self.tap("Save")
        self.wait("created-note", library(KEEP, ("Pilot", FIRST)))
        self.copy_search("eaSyRun")
        self.tap(FIRST)
        self.paste(EDITED, FIRST)
        self.tap("Save")
        target = ("Pilot", EDITED)
        self.wait("edited-note", library(KEEP, target))
        self.reopen(EDITED)
        self.cancel_then_delete(target, "eaSy")
        self.reopen("")
        self.wait("survived", library(KEEP))
        self.tap("Back")
        self.tap("Activities")


class WorkoutNotesJourney(SessionNotesJourney):
    def reopen(self, body):
        self.restart()
        self.home("Pilot", "Run")
        self.tap("Pilot")
        self.wait("workout-editor", editor(body))
        self.tap("Cancel")
        self.open_library()

    def run(self):
        self.create_workout()
        self.exercise_notes()
        self.wait("history", history)


if __name__ == "__main__":
    try:
        run_journey("workout_notes", WorkoutNotesJourney)
    except ERRORS as error:
        raise SystemExit(f"Workout notes journey failed. {error}")
