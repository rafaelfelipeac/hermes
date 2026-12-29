import tempfile
import unittest
from pathlib import Path

from evidence import ids
from screenshot import SCREEN_TESTS, compare


class ScreenshotTest(unittest.TestCase):
    def test_matrix_matches_instrumentation_methods_exactly(self):
        sources = Path(__file__).resolve().parents[3] / "app/src/androidTest"
        methods = [test for file in sources.rglob("*ScreenshotTest.kt") for test in ids(file.read_text())]
        self.assertCountEqual(methods, SCREEN_TESTS.values())
        self.assertEqual(len(methods), len(set(methods)))

    def test_missing_baselines_fail_together_and_leave_candidates_untouched(self):
        with tempfile.TemporaryDirectory() as temp:
            targets = {name: Path(temp) / name for name in ("first", "second")}
            for folder in targets.values():
                folder.mkdir()
                (folder / "actual.png").write_bytes(b"candidate")
            with self.assertRaises(ValueError) as failure:
                compare(targets)
            for name, folder in targets.items():
                self.assertIn(f"{name}: missing reference", str(failure.exception))
                self.assertFalse((folder / "expected.png").exists())
                self.assertEqual((folder / "actual.png").read_bytes(), b"candidate")
