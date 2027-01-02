import hashlib
import json
import os
import shutil
import subprocess
import time
import unittest

import test_doctor
from test_mutations import install_fixture
from smoke import home_visible, lease


class RunnerTest(unittest.TestCase):
    file = test_doctor.DoctorTest.file

    def setUp(self):
        test_doctor.DoctorTest.setUp(self)
        temp = self.root / ".superpowers/tmp"
        temp.mkdir(parents=True)
        self.env["TMPDIR"] = str(temp)
        shutil.copytree(test_doctor.ROOT / "scripts/harness", self.root / "scripts/harness",
                        dirs_exist_ok=True, ignore=shutil.ignore_patterns("test_*.py", "__pycache__", "src", "build"))
        with (self.root / "scripts/harness/runner/leases.py").open("a") as fixture:
            fixture.write("\nLOCKS = Path(os.environ['TMPDIR'])\n")
        shutil.copytree(test_doctor.ROOT / "app/schemas", self.root / "app/schemas")
        self.file("scripts/test_harness_inventory.py",
                  "import unittest\nclass Inventory(unittest.TestCase):\n    def test_ok(self): pass\nunittest.main()")
        shutil.copy(test_doctor.ROOT / "scripts/harness/runner/test_matrix_fixture.py",
                    self.root / "scripts/harness/runner/fake_device.py")
        with (self.root / "scripts/harness/runner/matrix.py").open("a") as fixture:
            fixture.write("\nfrom fake_device import journeys, screenshots\n")
        for locale in ("values", "values-fr"):
            strings = self.root / "app/src/main/res" / locale / "strings.xml"
            strings.parent.mkdir(parents=True)
            strings.write_text('<resources><string name="item">Item %1$d</string></resources>')
        self.file("scripts/harness/runner/test_example.py",
                  "import unittest\nclass Test(unittest.TestCase):\n    def test_ok(self): pass")
        for lane in ("test", "androidTest"):
            self.file(f"app/src/{lane}/ExampleTest.kt", "package demo\nclass ExampleTest {\n@Test fun works() {}\n}")
        self.file("scripts/harness/architecture/src/test/ExampleTest.kt",
                  "package demo\nclass ExampleTest { @Test fun works() {} }")
        self.file(".github/workflows/build-and-lint.yml", "RunnerArguments.class=demo.MigrationTest")
        self.file("app/src/androidTest/MigrationTest.kt", "package demo\nclass MigrationTest { @Test fun upgrade() {} }")
        self.file(".sdk/platform-tools/adb", """
case "$1" in
devices) printf 'List of devices attached\\nemulator-5554\\tdevice\\n';;
-s)
    [ "$2" = emulator-5554 ] || exit 10
    case "$3 $4" in
    "get-serialno ") echo "$2";;
    "shell getprop") if [ "$5" = ro.build.version.sdk ]; then echo 32; else echo 1; fi;;
    "install -r") echo Success;;
    "shell pm") echo package:/data/app/demo/base.apk;;
    "get-state ")
        if [ "$MODE" = offline ]; then echo "error: device offline" >&2; exit 1; fi
        echo device;;
    "pull "*)
        if [ "$MODE" = wrong ]; then echo old > "$5"; exit 0; fi
        cp app/build/outputs/apk/debug/app-debug.apk "$5" || exit 1
        if [ "$MODE" = offline ]; then
            echo pull >> .superpowers/attempts
            echo "[  0%] /data/app/demo/base.apk" >&2
            echo "transfer stopped token=hidden"
            exit 1
        fi;;
    "shell am")
        if [ "$MODE" = offline ]; then echo launch >> .superpowers/attempts; fi
        if [ "$MODE" = crash ]; then echo "Launch crashed token=hidden" >&2; exit 1; fi
        echo "Status: ok"; echo "Activity: $9";;
    "exec-out uiautomator")
        if [ "$MODE" = obscured ]; then
            echo capture >> .superpowers/captures
            case $(wc -l < .superpowers/captures | tr -d ' ') in
                1) echo incomplete;;
                2) echo '<hierarchy><node package="other" selected="true" text="Home"/></hierarchy>';;
                3) echo '<hierarchy><node package="com.rafaelfelipeac.hermes.dev" text="Home"/></hierarchy>';;
                *) echo '<hierarchy><node package="com.rafaelfelipeac.hermes.dev" selected="true" text="private-label"/></hierarchy>';;
            esac
            exit 0
        fi
        echo '<hierarchy><node package="com.rafaelfelipeac.hermes.dev" selected="true" text="Home"/></hierarchy>';;
    "logcat -b") echo "FATAL EXCEPTION token=hidden";;
    *) exit 12;;
    esac;;
*) exit 11;;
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
checkHermesArchitecture)
    [ "$MODE" = noUi ] || echo 'Hermes UI policy passed for 12 Kotlin files'
    [ "$MODE" = noScan ] || echo 'Hermes architecture passed for 42 debug classes'
    [ "$MODE" != noFixtures ] || exit 0
    dir=scripts/harness/architecture/build/test-results/test
    mkdir -p "$dir"
    echo '<testsuite tests="1"><testcase classname="demo.ExampleTest" name="works"/></testsuite>' > "$dir/TEST-arch.xml"
    exit 0;;
packageDebug)
    mkdir -p app/build/outputs/apk/debug
    echo built > app/build/outputs/apk/debug/app-debug.apk
    exit 0;;
testDebugUnitTest)
    [ "$MODE" != emptyHost ] || exit 0
    dir=app/build/test-results/testDebugUnitTest;;
connectedDebugAndroidTest)
    [ "$ANDROID_SERIAL" = emulator-5554 ] || exit 11
    [ "$MODE" != staleDevice ] || exit 0
    if [ "$MODE" = empty ]; then echo "AndroidTestRunner failed on $ANDROID_SERIAL"; exit 0; fi
    dir=app/build/outputs/androidTest-results/connected/debug;;
*) exit 0;;
esac
mkdir -p "$dir"
if [ "$task" = connectedDebugAndroidTest ]; then
    if [ "$MODE" = duplicate ]; then
        echo '<testsuite tests="1"><testcase classname="demo.ExampleTest" name="works"/></testsuite>' > "$dir/TEST-A.xml"
    elif [ "$MODE" = failed ]; then
        echo '<testsuite tests="1" failures="1"><testcase classname="demo.MigrationTest" name="upgrade"><failure>at demo.MigrationTest.upgrade(MigrationTest.kt:42)</failure></testcase></testsuite>' > "$dir/TEST-A.xml"
    else
        echo '<testsuite tests="1"><testcase classname="demo.MigrationTest" name="upgrade"/></testsuite>' > "$dir/TEST-A.xml"
    fi
fi
echo '<testsuite tests="1"><testcase classname="demo.ExampleTest" name="works">'"${CASE}"'</testcase></testsuite>' > "$dir/TEST-demo.xml"
""")
        install_fixture(self)
        self.file("app/.gitignore", "/build")
        self.file("bin/git", f"""
if [ "$1" = ls-tree ]; then
    if [ "$MODE" = advanceMain ]; then
        exec "{shutil.which('git')}" update-ref refs/heads/main HEAD
    fi
    exit 0
fi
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

    def test_review_reports_expanded_guidance_and_rejects_old_result(self):
        self.file("features/domain/Pace.kt", "package example")
        self.invoke("check")
        self.assertIn("kotlin", self.invoke("review", "--profile", "check"))
        self.file("features/presentation/EditViewModel.kt", "package example")
        self.file("res/values/strings.xml", "<resources/>")
        output = self.invoke("review", "--profile", "check", code=1)
        self.assertIn("Stale inputs", output)
        for skill in ("hermes-compose-guardrails", "hermes-localization-check", "hermes-activity-logging-check"):
            self.assertIn(skill, output)

    def test_changed_host_review_and_expansion(self):
        def git(*args):
            subprocess.run(["git", "-c", "user.name=Test", "-c", "user.email=test@example.invalid",
                            *args], cwd=self.root, capture_output=True, check=True)

        source = "app/src/main/java/com/rafaelfelipeac/hermes/features/personalrecords/domain/PersonalRecordBestSelector.kt"
        companion = self.root / source.replace("/main/", "/test/").replace(".kt", "Test.kt")
        companion.parent.mkdir(parents=True)
        (self.root / "app/src/test/ExampleTest.kt").rename(companion)
        self.file(source, "package demo")
        git("add", "-A")
        git("commit", "-qm", "fixture")
        git("update-ref", "refs/remotes/origin/main", "HEAD")
        self.file(source, "package demo.new")
        self.env.pop("HERMES_DISPOSABLE_SERIAL")
        self.assertIn("changed → host", self.invoke("verify", "--changed"))
        path = self.latest()
        data = json.loads(path.read_text())
        self.assertIn("jvm", data["requiredChecks"])
        self.assertNotIn("device", data["requiredChecks"])
        self.invoke("review", "--profile", "changed")
        self.assertIn("Expected full", self.invoke("review", code=1))
        other = self.root / "Example.kt"
        initial = other.read_text()
        other.write_text("staged change")
        git("add", "Example.kt")
        other.write_text(initial)
        self.assertIn("routing mismatch", self.invoke("review", "--profile", "changed", code=1))
        git("add", "Example.kt")
        data["route"]["scope"] = "full"
        path.write_text(json.dumps(data))
        self.assertIn("routing mismatch", self.invoke("review", "--profile", "changed", code=1))
        original = companion.read_text()
        companion.write_text("package demo")
        self.assertIn("Missing companion tests", self.invoke("verify", "--changed", code=1))
        companion.write_text(original)
        (self.root / source).unlink()
        self.assertIn("changed → full", self.invoke("verify", "--changed", code=1))
        self.file(source, "package demo.new")
        self.file("features/presentation/EditViewModel.kt")
        self.file("res/values-fr/strings.xml")
        self.env["HERMES_DISPOSABLE_SERIAL"] = "emulator-5554"
        self.assertIn("device=passed", self.invoke("verify", "--changed"))
        output = self.invoke("review", "--profile", "changed")
        for skill in ("hermes-compose-guardrails", "hermes-localization-check", "hermes-activity-logging-check"):
            self.assertIn(skill, output)
        self.assertIn("Expected full", self.invoke("review", code=1))

    def combined_checkout(self):
        def git(*args):
            subprocess.run(["git", "-c", "user.name=Test", "-c", "user.email=test@example.invalid",
                            *args], cwd=self.root, capture_output=True, check=True)

        original = self.root
        git("checkout", "-qb", "fixture")
        git("add", "-A")
        git("commit", "-qm", "fixture")
        git("update-ref", "refs/heads/main", "HEAD")
        git("update-ref", "refs/remotes/origin/main", "HEAD")
        git("remote", "set-url", "origin", str(original))
        git("worktree", "add", "-q", "-b", "combined", ".superpowers/combined")
        self.root = original / ".superpowers/combined"
        self.env["PATH"] = str(self.root / "bin") + os.pathsep + os.environ["PATH"]
        return git, original

    def test_competing_host_builds_queue_across_worktrees(self):
        self.file("gradlew", """
if [ "$MODE" = holder ] && [ "$1" = build ]; then
    echo "holder entered build" >> "$TMPDIR/events"
    read -r release || exit 1
    echo "holder leaving build" >> "$TMPDIR/events"
elif [ "$MODE" = waiter ]; then
    echo "waiter entered $1" >> "$TMPDIR/events"
fi
""" + (self.root / "gradlew").read_text())
        _, original = self.combined_checkout()
        events = original / ".superpowers/tmp/events"

        def start(tree, mode):
            with events.open("a") as log:
                proc = subprocess.Popen(["./hermes", "verify"], cwd=tree, env=dict(self.env, MODE=mode),
                                        stdin=subprocess.PIPE, stdout=log, stderr=log, text=True)
            self.addCleanup(stop, proc)
            return proc

        def stop(proc):
            if proc.poll() is None:
                proc.kill()
            proc.communicate(timeout=10)

        def wait_for(proc, message):
            deadline = time.monotonic() + 30
            while message not in events.read_text():
                if proc.poll() is not None or time.monotonic() >= deadline:
                    self.fail(f"Expected {message} while running. Saw {events.read_text()}")
                time.sleep(0.05)

        holder = start(original, "holder")
        wait_for(holder, "holder entered build")
        waiter = start(self.root, "waiter")
        wait_for(waiter, "Waiting for Hermes build")
        self.assertIsNone(holder.poll())
        self.assertIsNone(waiter.poll())
        self.assertNotIn("waiter entered", events.read_text())
        holder.communicate("release\n", timeout=30)
        waiter.communicate(timeout=30)
        trace = events.read_text()
        self.assertEqual((holder.returncode, waiter.returncode), (0, 0), trace)
        self.assertIn("waiter entered build", trace)
        self.assertLess(trace.index("holder leaving build"), trace.index("waiter entered "))
        for tree in (original, self.root):
            review = subprocess.run(["./hermes", "review", "--profile", "host"], cwd=tree, env=self.env,
                                    text=True, capture_output=True, timeout=30)
            self.assertEqual(review.returncode, 0, review)

    def test_integration_rechecks_remote_after_evidence_review(self):
        git, _ = self.combined_checkout()
        git("commit", "--allow-empty", "-qm", "next candidate")
        self.invoke("verify", "--full")
        self.assertIn("review passed", self.invoke("integration"))

        self.env["MODE"] = "advanceMain"
        self.assertIn("Revisions changed during integration review", self.invoke("integration", code=1))
        self.env.pop("MODE")
        self.assertIn("Remote main moved", self.invoke("integration", code=1))

        git("fetch", "origin", "main")
        self.assertIn("Stale inputs", self.invoke("integration", code=1))
        self.invoke("verify", "--full")
        self.assertIn("review passed", self.invoke("integration"))

    def test_integration_requires_clean_combined_head_and_current_main(self):
        self.assertIn("linked worktree", self.invoke("integration", code=1))
        git, original = self.combined_checkout()
        self.assertIn("No evidence", self.invoke("integration", code=1))
        self.invoke("verify", "--full")
        self.assertIn("review passed", self.invoke("integration"))
        owner = self.latest().parent / "owner.json"
        saved = owner.read_text()
        owner.write_text(json.dumps(dict(json.loads(saved), worktree=str(original))))
        self.assertIn("ownership", self.invoke("integration", code=1))
        owner.write_text(saved)
        git("remote", "set-url", "origin", str(original / "missing"))
        self.assertIn("Cannot verify remote main", self.invoke("integration", code=1))
        git("remote", "set-url", "origin", str(original))
        edit = self.root / "extra"
        edit.write_text("preserve")
        self.assertIn("clean worktree", self.invoke("integration", code=1))
        self.assertEqual(edit.read_text(), "preserve")
        edit.unlink()
        git("commit", "--allow-empty", "-qm", "next candidate")
        self.assertIn("Stale inputs", self.invoke("integration", code=1))
        git("update-ref", "refs/heads/main", "HEAD")
        self.assertIn("Remote main moved", self.invoke("integration", code=1))
        git("update-ref", "refs/remotes/origin/main", "HEAD")
        git("checkout", "--detach", "HEAD^")
        self.assertIn("does not include", self.invoke("integration", code=1))
        git("checkout", "combined")
        self.invoke("verify", "--full")
        self.assertIn("review passed", self.invoke("integration"))

    def test_policy_cannot_drop_required_checks(self):
        path = self.root / "scripts/harness/policy/profiles.json"
        original = path.read_text()
        for group, checks in json.loads(original).items():
            for check in checks:
                policy = json.loads(original)
                policy[group].remove(check)
                path.write_text(json.dumps(policy))
                with self.subTest(check=check):
                    self.assertIn("mandatory checks", self.invoke("verify", "--full", code=1))
        path.write_text(original)
        self.invoke("verify", "--full")
        self.invoke("review")

    def test_released_schema_change_or_deletion_blocks_check(self):
        path, = (self.root / "app/schemas").glob("*/3.json")
        original = path.read_bytes()
        path.write_bytes(original + b" ")
        self.assertIn("Released schema", self.invoke("check", code=1))
        path.unlink()
        self.assertIn("Released schema", self.invoke("check", code=1))
        path.write_bytes(original)
        self.invoke("check")

    def test_mutations_require_controls_and_unchanged_evidence(self):
        self.assertIn("Mutations killed 2", self.invoke("verify", "--full"))
        path = self.latest()
        data = json.loads(path.read_text())
        step = next(s for s in data["steps"] if s["name"] == "mutations")
        self.assertEqual([0, 1, 0, 0, 1, 0], [c["exitCode"] for c in step["cases"]])
        self.invoke("review")
        restored = step["cases"].pop()
        path.write_text(json.dumps(data))
        self.assertIn("Incomplete mutation", self.invoke("review", code=1))
        step["cases"].append(restored)
        path.write_text(json.dumps(data))
        xml = path.parent / "mutations/pace-mutant/test.xml"
        xml.write_text(xml.read_text() + " ")
        self.assertIn("Changed mutation", self.invoke("review", code=1))
        self.env["MODE"] = "survive"
        self.assertIn("Survived pace-mutant", self.invoke("verify", "--full", code=1))

    def test_instrumented_is_not_full(self):
        self.invoke("verify", "--instrumented")
        checks = json.loads(self.latest().read_text())["requiredChecks"]
        self.assertNotIn("mutations", checks)
        self.assertEqual(checks[-4:], ["selfTests", "inventoryTests", "smoke", "device"])
        self.invoke("review", "--profile", "instrumented")
        self.assertIn("Expected full", self.invoke("review", code=1))

    def test_full_review_rejects_pending_device_and_recovers(self):
        serial = self.env.pop("HERMES_DISPOSABLE_SERIAL")
        self.invoke("verify")
        blockers = json.loads(self.latest().read_text())["lanes"]["device"]
        self.assertTrue(blockers)
        self.invoke("review", "--profile", "host")

        self.env["HERMES_DISPOSABLE_SERIAL"] = serial
        self.invoke("verify", "--full")
        report = self.latest()
        original = report.read_bytes()
        review = ("review", str(report), "--profile", "full")
        self.invoke(*review)
        for fault, diagnostic in (("step", "device"), ("lane", "Device prerequisites incomplete")):
            with self.subTest(fault=fault):
                data = json.loads(original)
                if fault == "step":
                    device = next(step for step in data["steps"] if step["name"] == "device")
                    device["status"] = "pending"
                else:
                    data["lanes"]["device"] = blockers
                try:
                    report.write_text(json.dumps(data))
                    self.assertIn(f"Review failed: {diagnostic}.", self.invoke(*review, code=1))
                finally:
                    report.write_bytes(original)
                self.invoke(*review)

    def test_full_requires_fresh_screens_and_journey_artifacts(self):
        self.invoke("verify", "--full")
        report = self.latest()
        data = json.loads(report.read_text())
        screens, journeys = data["steps"][-2:]
        self.assertEqual(len(screens["matrix"]["cases"]), 28)
        self.assertEqual(len(journeys["matrix"]["cases"]), 11)
        for relative in ("screenshots/events/actual.png", "journeys/notes/events.log",
                         "journeys/upgrade/release.json", "journeys/backup/01-history.xml"):
            with self.subTest(relative=relative):
                path = report.parent / relative
                original = path.read_bytes()
                path.unlink()
                self.invoke("review", code=1)
                path.write_bytes(original)
        for step in (screens, journeys):
            matrix = step["matrix"]
            for key in ("runId", "fingerprint"):
                old = matrix[key]
                matrix[key] = "other"
                report.write_text(json.dumps(data))
                self.invoke("review", code=1)
                matrix[key] = old
        report.write_text(json.dumps(data))
        self.invoke("review")

    def test_full_review_rejects_changed_evidence(self):
        self.invoke("verify", "--full")
        self.invoke("review")
        report = self.latest()
        (report.parent / "device-0.xml").unlink()
        self.invoke("review", code=1)

    def test_resume_preserves_pending_approval_after_full_review(self):
        git, _ = self.combined_checkout()
        source = self.root / "Example.kt"
        source.write_text("staged")
        git("add", "Example.kt")
        source.write_text("unstaged")
        self.invoke("verify", "--full")

        def task(owner, *args, code=0):
            result = subprocess.run(["./hermes", "task", ".", "--owner", owner, "--minutes", "2", *args],
                                    cwd=self.root, env=self.env, input="\n", capture_output=True,
                                    text=True, timeout=30)
            self.assertEqual(result.returncode, code, result)
            return result

        blocker = "Awaiting local commit approval"
        task("first", "--branch", "combined", "--base", "HEAD", "--objective", "Review edits",
             "--path", "Example.kt", "--action", "verify", "--blocker", blocker, "--next", "Wait for approval")
        tasks = self.root / ".superpowers/tasks"
        original, = tasks.glob("*/checkpoint.json")
        saved = original.read_bytes()
        before = json.loads(saved)
        self.assertTrue(before["verification"]["verified"])
        resume = ("--resume", original.parent)
        refused = task("second", *resume, "--action", "verify", "--action", "edit", code=1)
        self.assertIn("Scope changed", refused.stderr)

        task("second", *resume)
        restored, = (path for path in tasks.glob("*/checkpoint.json") if path != original)
        after = json.loads(restored.read_text())
        self.assertEqual(after["previous"], str(original.parent.resolve()))
        self.assertEqual(after["owner"], "second")
        self.assertEqual(after["actions"], ["verify"])
        self.assertEqual(after["blocker"], blocker)
        self.assertEqual(after["inputs"], before["inputs"])
        self.assertEqual(after["verification"], before["verification"])
        self.assertEqual(after["lastGreen"], before["verification"])
        self.assertEqual(original.read_bytes(), saved)
        self.assertEqual(source.read_text(), "unstaged")
        self.assertEqual(subprocess.check_output(["git", "show", ":Example.kt"], cwd=self.root), b"staged")
        status = self.invoke("status", str(restored.parent))
        self.assertIn(f"blocker {blocker}", status)
        self.assertIn("next Wait for approval", status)
        self.assertIn("Review passed for full only", status)

    def test_checkpoint_evidence_rechecks_full_results(self):
        self.invoke("verify", "--full")
        report = self.latest()
        script = """
import json, sys
sys.path.insert(0, 'scripts/harness/runner')
from run import latest_evidence
print(json.dumps(latest_evidence()))
"""

        def evidence():
            return json.loads(subprocess.check_output(["python3", "-IB", "-c", script],
                                                      cwd=self.root, env=self.env))

        result = evidence()
        self.assertTrue(result["verified"], result)
        self.assertEqual(result["report"], str(report.relative_to(self.root)))
        self.assertEqual(result["fingerprint"], json.loads(report.read_text())["inputFingerprint"])
        (report.parent / "device-0.xml").unlink()
        self.assertFalse(evidence()["verified"])
        report.write_text('{"profile":"full","status":"interrupted"}')
        self.assertIn("incomplete", evidence()["reason"])
        report.write_text("{")
        self.assertIn("Unreadable", evidence()["reason"])

    def test_smoke_requires_selected_home_in_debug_package(self):
        ui = '<hierarchy><node package="com.rafaelfelipeac.hermes.dev" selected="true" content-desc="Home"/></hierarchy>'
        self.assertTrue(home_visible(ui))
        label = '<node package="com.rafaelfelipeac.hermes.dev" text="Home"/>'
        self.assertTrue(home_visible(ui.replace(' content-desc="Home"/>', '>' + label + '</node>')))
        self.assertFalse(home_visible(ui.replace(' content-desc="Home"/>', '/>' + label)))
        for invalid in (ui.replace(".dev", ""), ui.replace("true", "false"), ui.replace("Home", "Browse"), ""):
            self.assertFalse(home_visible(invalid))

    def test_missing_home_reports_capture_sequence_and_recovers(self):
        self.env["MODE"] = "obscured"
        output = self.invoke("smoke", code=1)
        report = self.latest()
        log = (report.parent / "smoke.log").read_text()
        diagnostic = "incomplete, no Hermes, no selection, other selection, other selection"
        self.assertIn(diagnostic, output)
        self.assertIn(diagnostic, log)
        self.assertNotIn("private-label", output + log + report.read_text())
        self.assertEqual((self.root / ".superpowers/captures").read_text().splitlines(), ["capture"] * 5)
        self.assertNotIn("selectedTab", json.loads(report.read_text())["steps"][-1]["runtime"])
        self.assertIn("Run status failed", self.invoke("review", "--profile", "smoke", code=1))
        self.env.pop("MODE")
        self.invoke("smoke")
        self.assertNotEqual(self.latest(), report)
        self.invoke("review", "--profile", "smoke")

    def test_smoke_lease_excludes_another_owner_until_release(self):
        serial = f"emulator-{os.getpid()}"
        with lease(serial):
            with self.assertRaisesRegex(ValueError, "already in use"):
                with lease(serial):
                    self.fail("Second owner acquired the emulator")
        with lease(serial):
            pass

    def test_smoke_requires_matching_apk_and_reviewable_proof(self):
        self.env["MODE"] = "wrong"
        self.assertIn("Installed APK differs", self.invoke("smoke", code=1))
        self.env.pop("MODE")
        self.invoke("smoke")
        self.invoke("review", "--profile", "smoke")
        self.invoke("review", code=1)
        report = self.latest()
        data = json.loads(report.read_text())
        del data["steps"][-1]["runtime"]["selectedTab"]
        report.write_text(json.dumps(data))
        self.invoke("review", "--profile", "smoke", code=1)

    def test_failed_apk_pull_records_transport_state_without_retry_or_launch(self):
        self.env["MODE"] = "offline"
        output = self.invoke("smoke", code=1)
        report = self.latest()
        log = (report.parent / "smoke.log").read_text()
        for text in (output, log):
            self.assertIn("ADB pull failed (1)", text)
            self.assertIn("device offline", text)
            self.assertIn("transfer stopped token=<redacted>", text)
        self.assertIn("[  0%]", log)
        self.assertIn("FATAL EXCEPTION", log)
        self.assertNotIn("hidden", log + output + report.read_text())
        self.assertEqual((self.root / ".superpowers/attempts").read_text().splitlines(), ["pull"])
        step = json.loads(report.read_text())["steps"][-1]
        self.assertEqual(step["status"], "failed")
        self.assertEqual(set(step["runtime"]), {"serial", "builtSha256"})
        self.assertIn("Run status failed", self.invoke("review", "--profile", "smoke", code=1))

        self.env.pop("MODE")
        self.invoke("smoke")
        self.assertNotEqual(self.latest(), report)
        self.invoke("review", "--profile", "smoke")

    def test_launch_failure_archives_sanitized_crash_log_and_stops_full(self):
        self.env["MODE"] = "crash"
        output = self.invoke("verify", "--full", code=1)
        failed = self.latest()
        report = failed.read_text()
        log = failed.parent / "smoke.log"
        crash = log.read_text()
        self.assertIn("smoke=failed", output)
        self.assertIn("Launch crashed", output)
        self.assertIn(str(log.relative_to(self.root)), output)
        self.assertIn("FATAL EXCEPTION", crash)
        self.assertNotIn("hidden", crash + output + report)
        self.assertFalse((failed.parent / "device.log").exists())
        smoke = json.loads(report)["steps"][-1]
        self.assertEqual((smoke["name"], smoke["status"], smoke["exitCode"]), ("smoke", "failed", 1))
        proof = smoke["runtime"]
        self.assertEqual(proof["installedSha256"], proof["builtSha256"])
        self.assertNotIn("selectedTab", proof)

        self.env.pop("MODE")
        self.invoke("verify", "--full")
        recovered = self.latest()
        self.assertNotEqual(recovered, failed)
        self.assertIn(str(recovered.relative_to(self.root)), self.invoke("review", "--profile", "full"))
        self.assertEqual(failed.read_text(), report)
        self.assertEqual(log.read_text(), crash)
        self.assertIn("Run status failed", self.invoke("review", str(failed), "--profile", "full", code=1))

    def test_host_cannot_be_promoted_or_reused_after_edit(self):
        self.invoke("verify")
        self.invoke("review", code=1)
        self.invoke("review", "--profile", "host")
        self.file("extra.kt", "new")
        self.assertIn("Stale", self.invoke("review", "--profile", "host", code=1))

    def test_omitted_source_tree_blocks_inventory_and_recovers(self):
        for name in ("debug/java/Feature.kt", "testDebug/kotlin/FeatureTest.kt", "demo/java/Feature.java"):
            with self.subTest(name=name):
                path = self.root / "app/src" / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text("package demo;")
                try:
                    output = self.invoke("verify", "--full", code=1)
                    failed = json.loads(self.latest().read_text())
                    diagnostic = f"Unverified source tree: app/src/{name}"
                    self.assertIn(diagnostic, output)
                    self.assertEqual(failed["blockers"], [diagnostic])
                    self.assertEqual(failed["steps"][-1]["name"], "inventory")
                    self.assertFalse(any("executed" in step for step in failed["steps"]))
                    self.assertIn("Run status failed", self.invoke("review", code=1))
                finally:
                    path.unlink()

                self.invoke("verify", "--full")
                self.assertNotEqual(json.loads(self.latest().read_text())["runId"], failed["runId"])
                self.invoke("review", "--profile", "full")

    def test_empty_discovery_stops_inventory_and_recovers_each_lane(self):
        roots = {"jvm": "app/src/test", "device": "app/src/androidTest",
                 "architecture": "scripts/harness/architecture/src/test"}
        self.invoke("verify", "--full")
        baseline = json.loads(self.latest().read_text())
        successful_runs = {baseline["runId"]}
        for lane, root in roots.items():
            with self.subTest(lane=lane):
                sources = {p: p.read_bytes() for p in (self.root / root).rglob("*.kt")}
                try:
                    for path, content in sources.items():
                        path.write_bytes(content.replace(b"@Test", b""))
                    output = self.invoke("verify", "--full", code=1)
                    report = self.latest()
                    failed = json.loads(report.read_text())
                    diagnostic = f"Empty or duplicate {lane} discovery"
                    self.assertIn(diagnostic, output)
                    self.assertIn("No test execution credited", output)
                    self.assertIn(str(report.relative_to(self.root)), output)
                    self.assertEqual(failed["blockers"], [diagnostic])
                    self.assertFalse(any("executed" in step for step in failed["steps"]))
                    last = failed["steps"][-1]
                    self.assertEqual((last["name"], last["status"]), ("inventory", "failed"))
                    self.assertIn("Run status failed", self.invoke("review", code=1))
                finally:
                    for path, content in sources.items():
                        path.write_bytes(content)

                self.invoke("verify", "--full")
                restored = json.loads(self.latest().read_text())
                self.assertNotIn(restored["runId"], successful_runs)
                successful_runs.add(restored["runId"])
                self.assertEqual(restored["inputFingerprint"], baseline["inputFingerprint"])
                self.assertEqual(restored["discovered"], baseline["discovered"])
                self.invoke("review", "--profile", "full")

    def test_zero_exit_and_old_xml_do_not_credit_device(self):
        self.env["MODE"] = "empty"
        self.assertIn("AndroidTestRunner failed on emulator-5554", self.invoke("verify", "--changed", code=1))
        previous = self.root / "app/build/outputs/androidTest-results/connected/debug/TEST-old.xml"
        previous.parent.mkdir(parents=True, exist_ok=True)
        previous.write_text((self.root / "app/build/test-results/testDebugUnitTest/TEST-demo.xml").read_text())
        self.assertIn("Stale", self.invoke("verify", "--full", code=1))

    def test_stale_device_xml_requires_fresh_matching_reports(self):
        self.invoke("verify", "--full")
        baseline = json.loads(self.latest().read_text())
        original = next(step for step in baseline["steps"] if step["name"] == "device")

        self.env["MODE"] = "staleDevice"
        self.assertIn("Stale device XML", self.invoke("verify", "--full", code=1))
        failed = self.latest()
        report = json.loads(failed.read_text())
        self.assertEqual(report["blockers"], ["Stale device XML"])
        step = report["steps"][-1]
        self.assertEqual((step["name"], step["status"], step["exitCode"]), ("device", "failed", 0))
        self.assertEqual(step["executed"], [])
        self.assertEqual(step["reports"], {})
        self.assertIn("Run status failed", self.invoke("review", "--profile", "full", code=1))

        self.env.pop("MODE")
        self.invoke("verify", "--full")
        recovered = json.loads(self.latest().read_text())
        self.assertNotIn(recovered["runId"], (baseline["runId"], report["runId"]))
        device = next(step for step in recovered["steps"] if step["name"] == "device")
        self.assertEqual(sorted(device["executed"]), baseline["discovered"]["device"])
        self.assertEqual(device["reports"], original["reports"])
        self.invoke("review", "--profile", "full")
        self.assertEqual(json.loads(failed.read_text()), report)

    def test_device_equal_count_cannot_hide_missing_migration(self):
        self.env["MODE"] = "duplicate"
        output = self.invoke("verify", "--full", code=1)
        self.assertIn("Missing (1): demo.MigrationTest#upgrade", output)
        self.assertIn("Unexpected (1): demo.ExampleTest#works", output)

    def test_failed_first_suite_keeps_later_evidence(self):
        self.env["MODE"] = "failed"
        output = self.invoke("verify", "--full", code=1)
        self.assertIn("Failed (1): demo.MigrationTest#upgrade (MigrationTest.kt:42)", output)
        step = json.loads(self.latest().read_text())["steps"][-1]
        self.assertEqual(len(step["reports"]), 2)
        self.assertEqual(step["coverage"]["missing"], [])
        self.assertEqual(step["coverage"]["migrationSuites"], ["demo.MigrationTest"])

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

    def test_compact_failure_lists_unrun_checks_and_links_evidence(self):
        self.env["MODE"] = "noise"
        output = self.invoke("verify", "--full", code=23)
        self.assertIn("full failed", output)
        self.assertIn("detekt=failed", output)

        def field(prefix):
            matches = [line.removeprefix(prefix) for line in output.splitlines() if line.startswith(prefix)]
            self.assertEqual(len(matches), 1, output)
            return matches[0]

        report = self.root / field("Retries 0 • ")
        log = self.root / field("Last check log ")
        self.assertEqual(report, self.latest())
        failed = json.loads(report.read_bytes())
        self.assertEqual((failed["status"], failed["exitCode"]), ("failed", 23))
        step = failed["steps"][-1]
        self.assertEqual((step["name"], step["status"], step["exitCode"]), ("detekt", "failed", 23))
        self.assertEqual(log, report.parent / step["log"])
        contents = log.read_bytes()
        self.assertEqual(hashlib.sha256(contents).hexdigest(), step["digest"])
        self.assertIn(b"Example.kt:42", contents)
        self.assertIn("Example.kt:42 token=<redacted>", output)
        self.assertNotIn("hidden", output + report.read_text())
        location = f"({len(contents.splitlines())} log lines at {log.relative_to(self.root)})"
        self.assertIn(location, output)
        self.assertIn(location, failed["blockers"][0])
        omitted = field("Not run: ").split(", ")
        self.assertIn("device", omitted)
        attempted = [step["name"] for step in failed["steps"]]
        self.assertCountEqual(attempted + omitted, failed["requiredChecks"])

        self.env.pop("MODE")
        self.assertNotIn("Not run:", self.invoke("verify", "--full"))
        recovered = json.loads(self.latest().read_bytes())
        self.assertNotEqual(recovered["runId"], failed["runId"])
        self.assertEqual([step["name"] for step in recovered["steps"]], failed["requiredChecks"])
        self.invoke("review", "--profile", "full")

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

    def test_changes_block_new_suppression_before_gradle(self):
        self.file("Feature.kt", '@Suppress("LargeClass")')
        output = self.invoke("check", code=1)
        self.assertIn("Feature.kt:2 new or expanded suppression", output)
        report = json.loads(self.latest().read_text())
        self.assertEqual(["diff", "changes"], [s["name"] for s in report["steps"]])
        self.assertEqual("failed", report["steps"][-1]["status"])

    def test_review_bounds_output_and_rejects_hidden_findings(self):
        self.invoke("check")
        baseline = json.loads(self.latest().read_text())
        existing = next(s["findings"] for s in baseline["steps"] if s["name"] == "changes")
        self.file("Feature.kt", "// review this\n" * 9)
        self.invoke("check")
        output = self.invoke("review", "--profile", "check")
        self.assertIn(f"{len(existing) + 4} omitted. See", output)
        path = self.latest()
        report = json.loads(path.read_text())
        step = next(s for s in report["steps"] if s["name"] == "changes")
        added = [f"Feature.kt:{line} review added comment" for line in range(2, 11)]
        self.assertCountEqual(existing + added, step["findings"])
        shown = [line for line in output.splitlines() if line.startswith("Review: ")]
        self.assertEqual([f"Review: {note}" for note in step["findings"][:5]], shown)
        step["findings"].clear()
        path.write_text(json.dumps(report))
        self.assertIn("Changed review findings", self.invoke("review", "--profile", "check", code=1))

    def test_locale_only_edit_and_warning_evidence(self):
        self.assertIn("Review translation:", self.invoke("check"))
        path = self.latest()
        report = json.loads(path.read_text())
        next(s for s in report["steps"] if s["name"] == "localization")["warnings"] = []
        path.write_text(json.dumps(report))
        self.assertIn("Changed translation warnings", self.invoke("review", "--profile", "check", code=1))
        strings = self.root / "app/src/main/res/values-fr/strings.xml"
        strings.write_text(strings.read_text().replace("%1$d", "%1$s"))
        self.assertIn("values-fr/strings.xml item", self.invoke("check", code=1))

    def test_architecture_requires_scan_and_fresh_fixtures(self):
        self.env["MODE"] = "noUi"
        self.assertIn("Missing UI policy evidence", self.invoke("check", code=1))
        self.env["MODE"] = "noScan"
        self.assertIn("Missing architecture scan evidence", self.invoke("check", code=1))
        self.env["MODE"] = "noFixtures"
        self.assertIn("Stale architecture XML", self.invoke("check", code=1))
        self.env["MODE"] = ""
        self.invoke("check")
        (self.latest().parent / "architecture-0.xml").unlink()
        self.invoke("review", "--profile", "check", code=1)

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
