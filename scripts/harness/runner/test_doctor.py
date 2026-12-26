import json
import os
import platform
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]


class DoctorTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        subprocess.run(["git", "clone", "-q", "--shared", "--no-checkout",
                        ROOT, self.root], check=True)
        subprocess.run(["git", "update-ref", "refs/remotes/origin/main", "HEAD"],
                       cwd=self.root, check=True)
        for name in ("hermes", "scripts/harness/runner/doctor.py", ".gitignore"):
            target = self.root / name
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy(ROOT / name, target)
        self.env = dict(HOME=os.environ["HOME"], TMPDIR=temp.name, PATH=os.environ["PATH"], JAVA_HOME=".jdk", ANDROID_HOME=".sdk",
                        HERMES_DISPOSABLE_SERIAL="emulator-5554")
        self.file("gradlew")
        self.file("gradle/wrapper/gradle-wrapper.jar")
        self.file("gradle/wrapper/gradle-wrapper.properties")
        self.file(".jdk/bin/javac", "echo javac 17.0.1")
        self.file(".jdk/bin/java", 'echo \'openjdk version "17.0.1"\'')
        self.file(".sdk/platforms/android-36/android.jar")
        self.file(".sdk/build-tools/36.0.0/aapt2")
        self.file(".sdk/emulator/emulator", 'echo "accel:"; echo 0')
        abi = "arm64-v8a" if platform.machine() in ("arm64", "aarch64") else "x86_64"
        self.file(f".sdk/system-images/android-32/google_apis/{abi}/system.img")
        self.file(".sdk/platform-tools/adb", """
touch .superpowers/adb-called
[ "$1" = -s ] && [ "$2" = emulator-5554 ] || exit 1
if [ "$3" = get-serialno ]; then echo "${SERIAL-emulator-5554}"; else echo "${BOOT-1}"; fi
""")
        self.file("Example.kt", "initial")
        subprocess.run(["git", "add", "Example.kt"], cwd=self.root, check=True)

    def file(self, name, body=""):
        path = self.root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text("#!/bin/sh\n" + body + "\n")
        path.chmod(0o755)

    def doctor(self, status="blocked"):
        process = subprocess.run(["./hermes", "doctor"], cwd=self.root, env=self.env,
                                 capture_output=True, text=True)
        self.assertEqual(process.returncode, 0 if status == "passed" else 1, process)
        self.assertIn("doctor " + status, process.stdout)
        path = self.root / process.stdout.splitlines()[-1]
        result = json.loads(path.read_text())
        self.assertEqual(result["status"], status)
        self.assertEqual(result["exitCode"], process.returncode)
        self.assertEqual(result["runId"], path.parent.name)
        self.assertEqual(result["schemaVersion"], 1)
        return result

    def test_missing_host_and_device_prerequisites(self):
        del self.env["ANDROID_HOME"]
        self.env["JAVA_HOME"] = "missing"
        (self.root / "gradlew").unlink()
        lanes = self.doctor()["lanes"]
        for diagnostic in ("JDK 17", "gradlew", "ANDROID_HOME"):
            self.assertIn(diagnostic, str(lanes["host"]))
        self.assertTrue(lanes["device"])

    def test_never_select_a_device(self):
        for serial in ("", "personal-phone"):
            self.env["HERMES_DISPOSABLE_SERIAL"] = serial
            result = self.doctor()
            self.assertNotIn(serial or "personal-phone", json.dumps(result))
            self.assertFalse((self.root / ".superpowers/adb-called").exists())

    def test_zero_exit_without_serial_or_boot_proof(self):
        for serial, boot in [("", "1"), ("emulator-5556", "1"), ("emulator-5554", "0")]:
            self.env.update(SERIAL=serial, BOOT=boot)
            result = self.doctor()
            self.assertEqual(result["commands"]["serial"], 0)
            self.assertIsNone(result["device"])
            self.assertIn("ADB", str(result["lanes"]["device"]))

    def test_stderr_is_not_device_evidence(self):
        self.file(".sdk/platform-tools/adb", """
if [ "$3" = get-serialno ]; then echo "$2" >&2; else echo 1; fi
""")
        result = self.doctor()
        self.assertEqual(result["commands"]["serial"], 0)
        self.assertNotIn("boot", result["commands"])
        self.assertTrue(result["lanes"]["device"])

    def test_stale_tracked_and_untracked_inputs(self):
        for name in ("Example.kt", "New file.kt"):
            self.file(name, "before")
            self.file(".jdk/bin/java", f"""echo after > '{name}'
echo 'openjdk version "17.0.1"'""")
            stale = self.doctor()
            self.assertIn("Inputs changed", str(stale["lanes"]["inputs"]))
            fresh = self.doctor("passed")
            self.assertNotEqual(stale["inputFingerprint"], fresh["inputFingerprint"])
            self.assertEqual(fresh["device"], "emulator-5554")

    def test_missing_base_blocks_evidence(self):
        subprocess.run(["git", "update-ref", "-d", "refs/remotes/origin/main"],
                       cwd=self.root, check=True)
        lanes = self.doctor()["lanes"]
        self.assertTrue(lanes["inputs"])
        self.assertEqual(lanes["host"], ["Incomplete"])


if __name__ == "__main__":
    unittest.main()
