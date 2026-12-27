import os
import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

from migrations import FILTER

SCRIPT = Path(__file__).with_name("migrations.py").resolve()
CLASSES = "demo.MigrationTest,demo.OtherMigrationTest"


class MigrationTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.script = self.root / "runner" / SCRIPT.name
        shutil.copytree(SCRIPT.parent, self.script.parent, ignore=shutil.ignore_patterns("test_*", "__pycache__"))
        with (self.script.parent / "leases.py").open("a") as fixture:
            fixture.write("\nLOCKS = Path.cwd()\n")
        sources = self.root / "app/src/androidTest"
        sources.mkdir(parents=True)
        for suite in CLASSES.split(","):
            name = suite.split(".")[-1]
            (sources / f"{name}.kt").write_text(f"package demo\nclass {name} {{ @Test fun upgrade() {{}} }}")
        wrapper = self.root / "gradlew"
        wrapper.write_text("""#!/bin/sh
set -eu
suite=${3#*=}
dir=app/build/outputs/androidTest-results/connected/debug
mkdir -p "$dir"
if [ "$suite" = demo.OtherMigrationTest ]; then
    [ ! -f omit ] || exit 0
    [ ! -f fail ] || exit 23
fi
echo "<testsuite tests='1'><testcase classname='$suite' name='upgrade'/></testsuite>" > "$dir/TEST-result.xml"
""")
        wrapper.chmod(0o755)

    def invoke(self, code, classes=CLASSES):
        result = subprocess.run([sys.executable, "-B", self.script, FILTER + classes], cwd=self.root,
                                text=True, capture_output=True,
                                env=dict(os.environ, HERMES_DISPOSABLE_SERIAL="", ANDROID_SERIAL=""))
        self.assertEqual(result.returncode, code, result)
        return result.stdout + result.stderr

    def test_archives_each_class_before_overwrite(self):
        self.invoke(0)
        reports = list((self.root / ".superpowers/migrations").rglob("TEST-result.xml"))
        self.assertEqual(len(reports), 2)
        for suite in CLASSES.split(","):
            self.assertTrue(any(suite in path.read_text() for path in reports))

    def test_missing_selector_is_rejected(self):
        self.assertIn("filter must match", self.invoke(1, "demo.MigrationTest"))

    def test_zero_exit_cannot_reuse_previous_report(self):
        (self.root / "omit").touch()
        self.assertIn("Stale device XML", self.invoke(1))

    def test_preserves_gradle_failure(self):
        (self.root / "fail").touch()
        self.invoke(23)
