import json
import tempfile
import unittest
from pathlib import Path

from evidence import digest
from smoke import COMPONENT, validate_runtime
from upgrade import UpgradeJourney


class FakeUpgrade(UpgradeJourney):
    def __init__(self, directory):
        self.directory = directory
        self.release = {"installedSha256": "same"}

    def record(self, message):
        self.message = message

    def call(self, *args):
        return self.output


class UpgradeTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.directory = Path(temp.name)
        self.journey = FakeUpgrade(self.directory)

    def test_room_requires_version_and_matching_identity(self):
        identity = "bb8ac3fae66649d5242ecf655165418e"
        self.journey.output = f"7\n{identity}"
        self.journey.check_schema(7)
        self.assertEqual(self.journey.message, f"Room 7 {identity}")
        for output in (f"8\n{identity}", "7\nwrong", "7", ""):
            with self.subTest(output=output), self.assertRaises(ValueError):
                self.journey.output = output
                self.journey.check_schema(7)

    def test_reinstalling_the_same_apk_is_not_an_upgrade(self):
        (self.directory / "runtime.json").write_text(json.dumps(self.journey.release))
        with self.assertRaisesRegex(ValueError, "different APK"):
            self.journey.run()

    def test_release_smoke_is_bound_to_its_own_apk_and_home(self):
        apk = self.directory / "release.apk"
        apk.write_bytes(b"release")
        serial = "emulator-5586"
        proof = dict(serial=serial, builtSha256=digest(apk), installedSha256=digest(apk),
                     activity=COMPONENT, selectedTab="Home")
        validate_runtime({"runtime": proof}, serial, apk=apk)
        for change in (dict(selectedTab="Browse"), dict(installedSha256="other")):
            with self.assertRaises(ValueError):
                validate_runtime({"runtime": {**proof, **change}}, serial, apk=apk)
        apk.write_bytes(b"current")
        with self.assertRaises(ValueError):
            validate_runtime({"runtime": proof}, serial, apk=apk)
