import json
import os
import shutil
import subprocess
import unittest

import test_doctor


class RunnerTest(unittest.TestCase):
    file = test_doctor.DoctorTest.file

    def setUp(self):
        test_doctor.DoctorTest.setUp(self)
        shutil.copytree(test_doctor.ROOT / "scripts/harness", self.root / "scripts/harness",
                        dirs_exist_ok=True, ignore=shutil.ignore_patterns("test_*.py", "__pycache__"))
        self.file("scripts/harness/runner/test_example.py",
                  "import unittest\nclass Test(unittest.TestCase):\n    def test_ok(self): pass")
        for lane in ("test", "androidTest"):
            self.file(f"app/src/{lane}/ExampleTest.kt", "package demo\nclass ExampleTest {\n@Test fun works() {}\n}")
        self.file(".sdk/platform-tools/adb", """
case "$1" in
devices) printf 'List of devices attached\\nemulator-5554\\tdevice\\n';;
*) if [ "$3" = get-serialno ]; then echo "$2"; else echo 1; fi;;
esac
""")
        self.file("gradlew", """
task=${1##*:}
if [ "$MODE" = cached ]; then echo "> Task :app:$task UP-TO-DATE"; exit 0; fi
echo "> Task :app:$task"
case "$MODE" in
edit) echo changed > new.kt;;
noise)
    echo "w: Old.kt:1 deprecated"
    echo "> Task :app:$task FAILED"
    yes before | head -120
    echo "error Example.kt:42 token=hidden"
    yes after | head -120
    exit 23;;
interrupt) kill -INT "$PPID"; exit 1;;
esac
case "$task" in
testDebugUnitTest)
    [ "$MODE" != emptyHost ] || exit 0
    dir=app/build/test-results/testDebugUnitTest;;
connectedDebugAndroidTest)
    [ "$ANDROID_SERIAL" = emulator-5554 ] || exit 11
    [ "$MODE" != empty ] || exit 0
    dir=app/build/outputs/androidTest-results/connected/debug;;
*) exit 0;;
esac
mkdir -p "$dir"
echo '<testsuite tests="1"><testcase classname="demo.ExampleTest" name="works">'"${CASE}"'</testcase></testsuite>' > "$dir/TEST-demo.xml"
""")
        self.file("app/.gitignore", "/build")
        self.file("bin/git", f"""
if [ "$1" = ls-tree ]; then exit 0; fi
exec "{shutil.which('git')}" "$@"
""")
        self.env["PATH"] = str(self.root / "bin") + os.pathsep + self.env["PATH"]

    def invoke(self, *args, code=0):
        proc = subprocess.run(["./hermes", *args], cwd=self.root, env=self.env, capture_output=True, text=True)
        self.assertEqual(proc.returncode, code, proc)
        self.assertLessEqual(len((proc.stdout + proc.stderr).splitlines()), 30 if not code else 100)
        return proc.stdout

    def latest(self):
        return max((self.root / ".superpowers/runs").glob("*/result.json"), key=lambda p: p.stat().st_mtime_ns)

    def test_full_review_rejects_changed_evidence(self):
        self.invoke("verify", "--full")
        self.invoke("review")
        report = self.latest()
        (report.parent / "device-0.xml").unlink()
        self.invoke("review", code=1)

    def test_host_cannot_be_promoted_or_reused_after_edit(self):
        self.invoke("verify")
        self.invoke("review", code=1)
        self.invoke("review", "--profile", "host")
        self.file("extra.kt", "new")
        self.assertIn("Stale", self.invoke("review", "--profile", "host", code=1))

    def test_zero_exit_and_old_xml_do_not_credit_device(self):
        self.env["MODE"] = "empty"
        self.invoke("verify", "--changed", code=1)
        previous = self.root / "app/build/outputs/androidTest-results/connected/debug/TEST-old.xml"
        previous.parent.mkdir(parents=True, exist_ok=True)
        previous.write_text((self.root / "app/build/test-results/testDebugUnitTest/TEST-demo.xml").read_text())
        self.assertIn("Stale", self.invoke("verify", "--full", code=1))

    def test_zero_exit_without_host_xml_fails(self):
        self.env["MODE"] = "emptyHost"
        self.invoke("verify", code=1)
        result = json.loads(self.latest().read_text())
        self.assertEqual(result["steps"][-1]["name"], "jvm")
        self.assertEqual(result["steps"][-1]["exitCode"], 0)
        self.assertEqual(result["status"], "failed")

    def test_noisy_failure_preserves_diagnostic_log_and_exit(self):
        self.env["MODE"] = "noise"
        output = self.invoke("verify", code=23)
        self.assertIn("Example.kt:42", output)
        log = (self.latest().parent / "detekt.log").read_text()
        self.assertGreater(len(log.splitlines()), 240)
        self.assertNotIn("hidden", log + output)
        self.assertEqual(json.loads(self.latest().read_text())["exitCode"], 23)

    def test_skip_and_interruption(self):
        self.env["CASE"] = "<skipped/>"
        self.assertIn("1 skips", self.invoke("verify", code=1))
        self.env["MODE"] = "interrupt"
        self.assertIn("interrupted", self.invoke("check", code=130))

    def test_cached_task_and_mid_run_edit_cannot_pass(self):
        self.env["MODE"] = "cached"
        self.assertIn("Missing fresh Gradle task", self.invoke("check", code=1))
        self.env["MODE"] = "edit"
        self.assertIn("Inputs changed", self.invoke("check", code=1))

    def test_disabled_test_blocks_check(self):
        self.file("app/src/test/Disabled.kt", "@Ignore")
        self.assertIn("Disabled tests", self.invoke("check", code=1))

    def test_invalid_or_missing_evidence(self):
        self.invoke("review", code=1)
        self.invoke("check")
        path = self.latest()
        data = json.loads(path.read_text())
        data["steps"].pop()
        for content in (json.dumps(data), "", "{"):
            path.write_text(content)
            self.invoke("review", "--profile", "check", code=1)
