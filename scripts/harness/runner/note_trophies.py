"""Check the First note trophy on a fresh disposable English API 32 AVD."""

import re
from xml.etree import ElementTree as ET

from notes import DELETE, KEEP, NotesJourney, library
from run import ERRORS
from workout import exact_history, run_journey


def notes_button(ui):
    def center(node):
        _, top, _, bottom = map(int, re.findall(r"-?\d+", node.get("bounds")))
        return (top + bottom) // 2

    if len(ui.get("Notes", [])) != 1:
        return None
    heading = ui["Notes"][0]
    _, top, _, bottom = map(int, re.findall(r"-?\d+", heading.get("bounds")))
    buttons = [node for node in ui.get("View all", []) if top <= center(node) <= bottom + (bottom - top)]
    return buttons[0] if len(buttons) == 1 else None


def family(count):
    labels = {"Notes", f"{count} of 3 unlocked", f"First note. Progress: {count} / 1",
              f"Field notes. Progress: {count} / 10", f"Training journal. Progress: {count} / 50"}
    return lambda ui, _: labels <= ui.keys()


def detail(unlocked):
    def matches(ui, _):
        dates = [label for label in ui if label.startswith("Unlocked on ")]
        if not {"First note", "Close"} <= ui.keys():
            return False
        if unlocked:
            return ({"Notes written: 1", "Progress: 1 / 1", "Share trophy"} <= ui.keys() and len(dates) == 1
                    and re.fullmatch(r"Unlocked on [A-Z][a-z]{2} [0-9]{1,2}, [0-9]{4}\.", dates[0]) is not None)
        return ({"Notes needed to unlock: 1", "Progress: 0 / 1"} <= ui.keys()
                and not dates and "Share trophy" not in ui)

    return matches


def history(ui, xml):
    expected = {"You removed a note.": 1, "You added a note.": 1}
    root = ET.fromstring(xml)
    actions = [node.get("text") for node in root.iter("node") if node.get("text") in expected]
    return exact_history(ui, root, expected) and actions == list(expected)


class NoteTrophiesJourney(NotesJourney):
    def check_trophy(self, stage, count):
        self.tap("Trophies")
        for _ in range(12):
            ui = self.wait("shelf", lambda ui, _: "Trophies" in ui and "View all" in ui)
            button = notes_button(ui)
            if button is not None:
                self.tap_node(button)
                break
            self.call("shell", "input", "swipe", "540", "1500", "540", "600", "600")
        else:
            raise ValueError("Notes trophy family not found")
        cards = self.wait("family", family(count))
        self.tap_node(cards[f"First note. Progress: {count} / 1"][0])
        ui = self.wait(stage, detail(count))
        self.tap("Close")
        self.tap("Back")
        self.tap("Back")
        return next((label for label in ui if label.startswith("Unlocked on ")), None)

    def run(self):
        self.tap("Browse")
        self.check_trophy("locked", 0)
        self.tap("Knowledge Base")
        self.add()
        self.enter("Title", KEEP[0])
        self.enter("Note", KEEP[1])
        self.tap("Save")
        self.wait("created", library(KEEP))
        self.tap("Back")
        date = self.check_trophy("unlocked", 1)
        self.tap("Knowledge Base")
        self.tap(DELETE)
        self.wait("confirm", lambda ui, _: "Delete note?" in ui)
        self.tap(DELETE)
        self.wait("deleted", empty)
        self.tap("Back")
        if self.check_trophy("after-delete", 1) != date:
            raise ValueError("First note unlock date changed after deletion")
        self.restart()
        self.open_library()
        self.wait("still-empty", empty)
        self.tap("Back")
        if self.check_trophy("persisted", 1) != date:
            raise ValueError("First note unlock date changed after restart")
        self.tap("Activities")
        self.wait("history", history)


def empty(ui, _):
    return {"Knowledge Base", "No notes yet."} <= ui.keys() and DELETE not in ui


if __name__ == "__main__":
    try:
        run_journey("note_trophies", NoteTrophiesJourney)
    except ERRORS as error:
        raise SystemExit(f"Note trophies journey failed. {error}")
