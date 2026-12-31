"""Run on a fresh disposable AVD with the same settings as workout.py."""

from xml.etree import ElementTree as ET

from run import ERRORS
from workout import Journey, exact_history, row_contains, row_details, run_journey


class ChallengeJourney(Journey):
    def progress(self, quantity):
        self.tap("Add progress")
        self.enter("Progress quantity", quantity)
        self.tap("Save")

    def run(self):
        self.tap("Browse")
        self.tap("Challenges")
        self.wait("empty", lambda ui, _: "No challenges yet." in ui)
        self.tap("Create challenge")
        self.enter("Title", "Summit")
        self.tap("Total")
        self.enter("Target quantity", "10")
        self.tap("Save")
        self.wait("created", lambda ui, _: "Summit" in ui and "0 / 10 · 0.0%" in ui)
        self.tap("Summit")
        self.progress("4")
        self.wait("partial", lambda ui, _: "4 / 10 · 40.0%" in ui and "Challenge complete!" not in ui)
        self.progress("6")
        self.wait("completed", completed)
        self.restart()
        self.tap("Browse")
        self.tap("Challenges")
        self.wait("list", lambda ui, _: at_target(ui))
        self.tap("Summit")
        self.wait("persisted", completed)
        self.tap("Back")
        self.tap("Back")
        self.tap("Activities")
        self.wait("history", challenge_history)


def at_target(ui):
    return {"Summit", "Completed", "10 / 10 · 100.0%"} <= ui.keys()


def completed(ui, _):
    return at_target(ui) and "Challenge complete!" in ui and "You reached 10 of 10." in ui


def challenge_history(ui, xml):
    created = 'You created the challenge "Summit".'
    partial = 'You logged progress for "Summit".'
    finished = 'You completed the challenge "Summit".'
    root = ET.fromstring(xml)
    return (exact_history(ui, root, {created: 1, partial: 1, finished: 1})
            and row_contains(root, created, "Target: 10 total.")
            and all(any(line.startswith(f"Added {value} on ") for row in row_details(root, title) for line in row)
                    for title, value in [(partial, 4), (finished, 6)]))


if __name__ == "__main__":
    try:
        run_journey("challenges", ChallengeJourney)
    except ERRORS as error:
        raise SystemExit(f"Challenge journey failed. {error}")
