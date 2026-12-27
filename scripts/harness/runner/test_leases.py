import json
import os
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

from leases import claim, shared

ROOT = Path(__file__).resolve().parents[3]


class LeaseTest(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.root = Path(temporary.name).resolve()
        self.repo = self.root / "repo"
        self.repo.mkdir()
        self.git("init", "-q")
        (self.repo / ".gitignore").write_text(".superpowers/\n")
        self.git("add", ".gitignore")
        self.git("-c", "user.name=fixture", "-c", "user.email=test@example.org",
                 "commit", "-qm", "initial")
        self.git("update-ref", "refs/remotes/origin/main", "HEAD")
        self.serial = f"emulator-{os.getpid() + 100000}"

    def git(self, *args):
        subprocess.run(["git", *args], cwd=self.repo, check=True)

    def launcher(self, branch):
        return [sys.executable, "-IB", ROOT / "scripts/harness/runner/run.py", "task", self.root / branch]

    def command(self, branch, *args):
        return [*self.launcher(branch), "--branch", branch, "--base", "HEAD", "--owner", "worker",
                "--objective", "fixture", "--minutes", "1", "--path", "src", "--action", "edit", *args]

    def start(self, *args):
        proc = subprocess.Popen(self.command(*args), cwd=self.repo, stdin=subprocess.PIPE,
                                stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True)
        self.addCleanup(self.stop, proc)
        path = proc.stdout.readline().strip()
        if not path:
            self.fail(proc.communicate(timeout=5))
        return proc, Path(path)

    def stop(self, proc):
        if proc.poll() is None:
            proc.kill()
        proc.communicate(timeout=5)

    def invoke(self, code, *args):
        result = subprocess.run(self.command(*args), cwd=self.repo, input="\n",
                                text=True, capture_output=True, timeout=10)
        self.assertEqual(result.returncode, code, result)
        return result.stdout + result.stderr

    def test_interruption_and_fresh_restart(self):
        proc, directory = self.start("one", "--create", "--device", self.serial)
        self.assertIn("already in use", self.invoke(1, "one"))
        self.assertIn("already in use", self.invoke(1, "two", "--create", "--device", self.serial))
        self.invoke(0, "two")
        self.assertTrue((directory / "checkpoint.json").exists())
        proc.kill()
        proc.wait(timeout=5)
        self.assertEqual(json.loads((directory / "owner.json").read_text())["state"], "holding")
        self.invoke(0, "two", "--device", self.serial)
        self.invoke(0, "one", "--resume", directory)
        source = self.root / "one/src"
        source.write_text("preserve")
        self.assertIn("Stale inputs", self.invoke(1, "one", "--resume", directory))
        self.assertEqual(source.read_text(), "preserve")
        self.invoke(0, "one")

    def test_checkpoint_only_resume_preserves_scope_and_rejects_index_drift(self):
        proc, directory = self.start("one", "--create", "--device", self.serial,
                                     "--decision", "Preserve pending edits", "--next", "Review")
        proc.communicate("\n", timeout=10)
        tree = self.root / "one"
        cmd = self.launcher("one") + ["--owner", "new", "--minutes", "2"]

        def resume(checkpoint, *extra):
            return subprocess.run([*cmd, "--resume", checkpoint, *extra], cwd=self.repo, input="\n", text=True,
                                  capture_output=True, timeout=10)

        refused = resume(directory, "--path", "other")
        self.assertIn("Scope changed", refused.stderr)
        self.assertEqual(refused.returncode, 1)
        result = resume(directory)
        self.assertEqual(result.returncode, 0, result)
        records = list((tree / ".superpowers/tasks").glob("*/checkpoint.json"))
        self.assertEqual(len(records), 2)
        restored = next(p for p in records if p.parent != directory)
        journal = json.loads(restored.read_text())
        self.assertEqual(journal["owner"], "new")
        self.assertEqual(journal["actions"], ["edit"])
        self.assertEqual(journal["decision"], "Preserve pending edits")
        self.assertEqual(journal["next"], "Review")
        self.assertEqual(json.loads((restored.parent / "owner.json").read_text())["device"], self.serial)
        self.assertFalse(journal["verification"]["verified"])
        self.assertIsNone(journal["lastGreen"])
        source = tree / "src"
        source.write_text("first")
        self.invoke(0, "one")
        latest = max((tree / ".superpowers/tasks").glob("*/checkpoint.json"),
                     key=lambda path: path.stat().st_mtime_ns)
        source.write_text("staged")
        self.git("-C", str(tree), "add", "src")
        source.write_text("first")
        result = resume(latest.parent)
        self.assertEqual(result.returncode, 1, result)
        self.assertIn("Stale inputs", result.stdout)
        self.assertEqual(source.read_text(), "first")

    def test_heavy_queue_does_not_block_light_work(self):
        key = f"build-fixture-{os.getpid()}"
        code = f"from leases import claim\nwith claim({key!r}, wait=True): print('acquired')"
        with claim(key, wait=True):
            child = subprocess.Popen([sys.executable, "-B", "-c", code], cwd=Path(__file__).parent,
                                     stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True)
            self.addCleanup(self.stop, child)
            self.assertIn(f"Waiting for Hermes {key}", child.stderr.readline())
            self.invoke(0, "light", "--create")
            self.assertIsNone(child.poll())
        self.assertEqual(child.communicate(timeout=10)[0].strip(), "acquired")

    def test_combined_changes_require_fresh_verification(self):
        def catalog(tree, locale, extra=False):
            path = tree / "app/src/main/res" / locale / "strings.xml"
            path.parent.mkdir(parents=True, exist_ok=True)
            second = '<string name="second">2</string>' if extra else ""
            path.write_text(f'<resources><string name="first">1</string>{second}</resources>')

        def check(tree, code):
            result = subprocess.run([sys.executable, "-B", Path(__file__).with_name("localization.py"),
                                     "HEAD"], cwd=tree, capture_output=True, text=True)
            self.assertEqual(result.returncode, code, result)
            return result.stderr

        for locale in ("values", "values-fr"):
            catalog(self.repo, locale)
        self.git("add", "app")
        self.git("-c", "user.name=fixture", "-c", "user.email=test@example.org",
                 "commit", "-qm", "valid catalogs")
        for branch in ("key", "locale", "combined"):
            tree = self.root / branch
            self.git("worktree", "add", "-q", "-b", branch, str(tree))
            if branch != "locale":
                catalog(tree, "values", True)
                catalog(tree, "values-fr", True)
            if branch != "key":
                catalog(tree, "values-it")
            if branch != "combined":
                check(tree, 0)
        self.assertIn("second missing translation", check(tree, 1))
        catalog(tree, "values-it", True)
        check(tree, 0)

    def test_shared_edits(self):
        for path in ("gradle", "app", "app/build.gradle.kts", ".github", "scripts/harness/policy"):
            self.assertTrue(shared(path))
        self.assertFalse(shared("app/src"))
