"""Exercise JSON export and replacement on a fresh disposable API 32 emulator."""

import re
from xml.etree import ElementTree as ET

from run import ERRORS
from workout import Journey, exact_history, row_contains, run_journey

DOCUMENTS = {"com.google.android.documentsui", "com.android.documentsui"}
FILE = re.compile(r"hermes-backup-[0-9T.-]+\.json")
CREATED = 'You created the workout "Pilot".'
EXPORTED = "You exported a backup."
IMPORTED = "You imported a backup."


def documents(xml):
    return [n for n in ET.fromstring(xml).iter("node") if n.get("package") in DOCUMENTS]


def export_name(xml):
    labels = [n.get("text", "") for n in documents(xml)]
    names = [label for label in labels if FILE.fullmatch(label)]
    if "Downloads" in labels and "No items" in labels and len(names) == 1:
        return names[0]
    return None


def backup_history(ui, xml, action):
    root = ET.fromstring(xml)
    return (exact_history(ui, root, {CREATED: 1, action: 1})
            and row_contains(root, CREATED, 'Category "Run".'))


class BackupJourney(Journey):
    def tools(self):
        self.wait("browse", lambda ui, _: "Activities" in ui)
        self.call("shell", "input", "swipe", "540", "1540", "540", "380", "200")
        self.wait("tools", lambda ui, _: "Developer mode" in ui and "Backup and Import" in ui)

    def pick(self, stage, predicate):
        matches = []

        def ready(_, xml):
            matches[:] = [(n, xml) for n in documents(xml) if predicate(n)]
            return len(matches) == 1

        self.wait(stage, ready)
        return matches[0]

    def export(self):
        self.tap("Backup and Import")
        self.tap("Export backup (JSON)")
        save, xml = self.pick("save", lambda n: n.get("text", "").upper() == "SAVE")
        name = export_name(xml)
        if not name:
            raise ValueError("Expected one suggested backup filename in empty disposable Downloads")
        self.tap_node(save)
        self.wait("exported", lambda ui, _: any(label.startswith("Last exported: ") and
                                                label != "Last exported: Never" for label in ui))
        self.tap("Back")
        self.tap("Activities")
        self.wait("before-clear", lambda ui, xml: backup_history(ui, xml, EXPORTED))
        self.tap("Back")
        return name

    def run(self):
        self.create_workout()
        self.tap("Browse")
        self.tools()
        name = self.export()
        self.tools()
        self.tap("Developer mode")
        self.tap("Clear database")
        self.wait("confirm-clear", lambda ui, _: "Clear database?" in ui)
        self.tap("Continue")
        self.wait("cleared", lambda ui, _: "Clear database" in ui and "Continue" not in ui)
        self.restart()
        self.home()
        self.tap("Browse")
        self.tap("Activities")
        self.wait("empty-history", lambda ui, xml: "No activity yet." in ui and exact_history(ui, ET.fromstring(xml), {}))
        self.tap("Back")
        self.tools()
        self.tap("Settings")
        self.wait("default", lambda ui, _: "km, min/km, kg" in ui)
        self.tap("Units")
        self.tap("mi")
        self.tap("Back")
        self.wait("changed", lambda ui, _: "mi, min/km, kg" in ui)
        self.tap("Back")
        self.tools()
        self.tap("Backup and Import")
        self.tap("Import backup (JSON)")
        document, _ = self.pick("open", lambda n: n.get("text") == name)
        self.tap_node(document)
        self.wait("confirm-import", lambda ui, _: "Import will replace your current data." in ui)
        self.tap("Replace")
        self.wait("imported", lambda ui, _: any(label.startswith("Last imported: ") and
                                                label != "Last imported: Never" for label in ui))
        self.restart()
        self.home("Pilot", "Run")
        self.tap("Browse")
        self.tap("Activities")
        self.wait("history", lambda ui, xml: backup_history(ui, xml, IMPORTED))
        self.tap("Back")
        self.tools()
        self.tap("Settings")
        self.wait("restored", lambda ui, _: "km, min/km, kg" in ui)


if __name__ == "__main__":
    try:
        run_journey("backup", BackupJourney)
    except ERRORS as error:
        raise SystemExit(f"Backup journey failed. {error}")
