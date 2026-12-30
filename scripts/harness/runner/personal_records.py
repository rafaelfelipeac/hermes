"""Run on a fresh disposable AVD with the same settings as workout.py."""

from xml.etree import ElementTree as ET

from run import ERRORS
from workout import Journey, exact_history, row_contains, row_details, run_journey


class RecordsJourney(Journey):
    def enter(self, label, value, previous=""):
        self.tap(label)
        self.wait("focused", lambda _, xml: any(
            node.get("focused") == "true" and node.get("class") == "android.widget.EditText"
            and node.get("text") == previous for node in ET.fromstring(xml).iter("node")
        ))
        if previous:
            self.call("shell", "input", "keyevent", "MOVE_END", *(["DEL"] * len(previous)))
        self.call("shell", "input", "text", value)
        self.wait("typed", lambda ui, _: value in ui)
        if "mInputShown=true" in self.call("shell", "dumpsys", "input_method"):
            self.call("shell", "input", "keyevent", "BACK")

    def add_result(self, value, previous=""):
        self.tap("Add result")
        self.enter("Value", value, previous)
        self.tap("Save PR")
        self.wait("saved", lambda ui, _: "History" in ui and f"{value} km" in ui)

    def run(self):
        self.tap("Browse")
        self.tap("Personal records")
        self.wait("empty", lambda ui, _: "No PR series yet." in ui)
        self.tap("Add")
        self.tap("New PR series")
        self.enter("Series title", "Trail")
        self.wait("series", lambda ui, _: "Distance" in ui and "Higher is better" in ui)
        self.tap("Create series")
        self.tap("Trail")
        self.add_result("12")
        self.add_result("7", previous="12")
        self.wait("best", best_matches)
        self.restart()
        self.tap("Browse")
        self.tap("Personal records")
        self.wait("shelf", lambda ui, _: "2 entries" in ui and "12 km" in ui)
        self.tap("Trail")
        self.wait("persisted", best_matches)
        self.tap("Back")
        self.tap("Back")
        self.tap("Activities")
        self.wait("history", records_history)


def best_matches(ui, xml):
    root = ET.fromstring(xml)
    return ("Trail" in ui and "History" in ui and len(ui.get("12 km", [])) == 2
            and len(ui.get("7 km", [])) == 1 and row_contains(root, "Current best", "12 km")
            and row_contains(root, "12 km", "Current PR") and len(ui.get("Current PR", [])) == 1)


def records_history(ui, xml):
    series = "You created a Distance PR series."
    result = "You added a Trail PR result."
    root = ET.fromstring(xml)
    values = sorted([line for line in lines if line.endswith(" km")] for lines in row_details(root, result))
    return (exact_history(ui, root, {series: 1, result: 2})
            and row_contains(root, series, "Higher is better") and values == [["12 km"], ["7 km"]])


if __name__ == "__main__":
    try:
        run_journey("personal_records", RecordsJourney)
    except ERRORS as error:
        raise SystemExit(f"Personal records journey failed. {error}")
