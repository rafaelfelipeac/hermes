import unittest

from backup import backup_history, documents, export_name
from test_personal_records import screen


class BackupTest(unittest.TestCase):
    def test_only_the_system_picker_can_supply_a_file(self):
        name = "hermes-backup-2026-12-30T08-11-12.736.json"
        xml = (f'<hierarchy><node package="other" text="{name}"/>'
               f'<node package="com.google.android.documentsui" text="{name}"/></hierarchy>')
        self.assertEqual([node.get("text") for node in documents(xml)], [name])

    def test_export_requires_empty_downloads_and_unique_name(self):
        name = "hermes-backup-2026-12-30T08-11-12.736.json"

        def suggested(*labels):
            nodes = "".join(f'<node package="com.android.documentsui" text="{label}"/>' for label in labels)
            return export_name(f"<hierarchy>{nodes}</hierarchy>")

        self.assertEqual(suggested("Downloads", "No items", name), name)
        self.assertIsNone(suggested("Downloads", name))
        self.assertIsNone(suggested("Recent", "No items", name))
        self.assertIsNone(suggested("Downloads", "No items", name, name))

    def test_import_replaces_post_snapshot_activity(self):
        workout = ('You created the workout "Pilot".', 'Category "Run".')
        export = "You exported a backup."
        restore = "You imported a backup."

        def matches(action, *rows):
            return backup_history(*screen(("Activity Log",), *rows), action)

        self.assertTrue(matches(export, (export,), workout))
        self.assertTrue(matches(restore, (restore,), workout))
        self.assertFalse(matches(restore, (restore,), (export,), workout))
        self.assertFalse(matches(restore, (restore,), (restore,), workout))
        self.assertFalse(matches(restore, (restore,), (workout[0], 'Category "Cycling".')))
