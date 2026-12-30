"""Exercise standalone Knowledge Base notes on a fresh English API 32 AVD."""

import re
from xml.etree import ElementTree as ET

from run import ERRORS
from workout import Journey, exact_history, row_contains, run_journey


KEEP = ("ShOes", "KeepDry")
ORIGINAL = ("Trail", "MiXedTrail")
EDITED = ("Ridge", "NeWRidge")
DELETE = "Delete note"


def library(*rows):
    def matches(ui, xml):
        root = ET.fromstring(xml)
        return ("Knowledge Base" in ui and len(ui.get(DELETE, [])) == len(rows)
                and not any(n.get("scrollable") == "true" for n in root.iter("node"))
                and all(len(ui.get(title, [])) == 1 and row_contains(root, title, body)
                        for title, body in rows))

    return matches


def search_result(query, target):
    return lambda ui, xml: query in ui and KEEP[0] not in ui and library(target)(ui, xml)


def history(ui, xml):
    added = "You added a note."
    edited = "You edited a note."
    deleted = "You removed a note."
    root = ET.fromstring(xml)
    return (exact_history(ui, root, {added: 2, edited: 1, deleted: 1})
            and [n.get("text") for n in root.iter("node") if n.get("text") in (added, edited, deleted)]
            == [deleted, edited, added, added])


class NotesJourney(Journey):
    def open_library(self):
        self.tap("Browse")
        self.tap("Knowledge Base")

    def dismiss_keyboard(self):
        if "mInputShown=true" in self.call("shell", "dumpsys", "input_method"):
            self.call("shell", "input", "keyevent", "BACK")

    def copy_search(self, query):
        self.enter("Search notes", query)
        self.tap(query)
        ui = self.wait("query", lambda ui, _: query in ui and "Clear search" in ui)
        node = ui[query][0]
        left, top, _, bottom = map(int, re.findall(r"-?\d+", node.get("bounds")))
        point = (str(left + 65), str((top + bottom) // 2))
        self.call("shell", "input", "swipe", *point, *point, "800")
        self.call("shell", "input", "keyevent", "KEYCODE_COPY")
        self.dismiss_keyboard()
        self.tap("Clear search")

    def add(self):
        self.tap("Add note")
        self.tap("Note")

    def paste(self, expected, previous="", label="Note"):
        self.tap(previous or label)
        if previous:
            self.call("shell", "input", "keyevent", "MOVE_END", *(["DEL"] * len(previous)))
        self.call("shell", "input", "keyevent", "KEYCODE_PASTE")
        self.wait("pasted", lambda ui, _: expected in ui and "Save" in ui)
        self.dismiss_keyboard()

    def cancel_then_delete(self, target, query):
        self.wait("persisted", library(KEEP, target))
        self.tap(target[1])
        self.enter(target[1], "Discard", target[1])
        self.tap("Cancel")
        self.wait("cancelled", library(KEEP, target))
        self.enter("Search notes", query)
        filtered = search_result(query, target)
        self.wait("filtered", filtered)
        self.tap(DELETE)
        self.tap("Cancel")
        self.wait("retained", filtered)
        self.tap(DELETE)
        self.wait("confirm", lambda ui, _: "Delete note?" in ui)
        self.tap(DELETE)
        self.wait("removed", lambda ui, _: "No matches found." in ui and target[0] not in ui)
        self.tap("Clear search")
        self.wait("remaining", library(KEEP))

    def run(self):
        self.open_library()
        self.wait("empty-library", lambda ui, _: "No notes yet." in ui)
        self.copy_search("shOes")
        self.add()
        self.paste(KEEP[0], label="Title")
        self.enter("Note", KEEP[1])
        self.tap("Save")
        self.wait("kept", library(KEEP))
        self.copy_search("miXedTrail")
        self.add()
        self.enter("Title", ORIGINAL[0])
        self.paste(ORIGINAL[1])
        self.tap("Save")
        self.wait("created", library(KEEP, ORIGINAL))
        self.copy_search("neWRidge")
        self.tap(ORIGINAL[0])
        self.enter(ORIGINAL[0], EDITED[0], ORIGINAL[0])
        self.paste(EDITED[1], ORIGINAL[1])
        self.tap("Save")
        self.wait("edited", library(KEEP, EDITED))
        self.restart()
        self.open_library()
        self.cancel_then_delete(EDITED, "riDge")
        self.restart()
        self.open_library()
        self.wait("survived", library(KEEP))
        self.tap("Back")
        self.tap("Activities")
        self.wait("history", history)


if __name__ == "__main__":
    try:
        run_journey("notes", NotesJourney)
    except ERRORS as error:
        raise SystemExit(f"Notes journey failed. {error}")
