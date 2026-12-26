import subprocess
import sys
import unittest

BASE = "37234e381c4d330b7a97e9fb26e562c506a532b0"
COMMAND = [sys.executable, "scripts/harness-inventory.py"]


class InventoryTest(unittest.TestCase):
    def test_pinned_tree(self):
        summary = subprocess.check_output(COMMAND + [BASE], text=True)
        details = subprocess.check_output(COMMAND + ["--details", BASE], text=True)
        for line in summary.splitlines()[:-1]:
            self.assertIn(line, details.splitlines())
        self.assertIn(BASE, summary)
        for lane, files, annotations in [("test", 70, 396), ("androidTest", 33, 187)]:
            self.assertIn(f"{lane} Test.kt files: {files}", summary.splitlines())
            self.assertIn(f"{lane} suite declarations: {files}", summary.splitlines())
            self.assertIn(f"{lane} @Test lines: {annotations}", summary.splitlines())
            self.assertIn(f"{lane} disable/condition markers: 0", summary.splitlines())
        selection, = [line for line in summary.splitlines() if "RunnerArguments.class=" in line]
        self.assertEqual(
            [name.split(".")[-1] for name in selection.split("=")[1].split(",")],
            ["HermesMigrationDataTest", "ChallengesMigrationTest", "PersonalRecordsMigrationTest"],
        )
        for marker in ("BackupRepositoryImplTest.kt", "KnowledgeBaseContentTest.kt",
                       "8.json", "values-pt-rBR", "ktlintKotlinSourceCheck", "@Suppress"):
            self.assertIn(marker, details)

    def test_missing_revision_fails(self):
        result = subprocess.run(COMMAND + ["invalid:revision"], capture_output=True)
        self.assertNotEqual(result.returncode, 0)
        self.assertFalse(result.stdout)


if __name__ == "__main__":
    unittest.main()
