import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

from localization import arguments, catalog, compare


class LocalizationTest(unittest.TestCase):
    path = Path("values-fr/strings.xml")

    def parse(self, body):
        return catalog(f"<resources>{body}</resources>", self.path)

    def test_removed_catalog_cannot_disappear_from_discovery(self):
        script = Path(__file__).resolve().with_name("localization.py")
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            subprocess.run(["git", "init", "-q"], cwd=root, check=True)
            for folder in ("values", "values-es", "values-fr"):
                path = root / "app/src/main/res" / folder / "strings.xml"
                path.parent.mkdir(parents=True)
                path.write_text('<resources><string name="a">%1$s</string></resources>')
            subprocess.run(["git", "add", "app"], cwd=root, check=True)
            tree = subprocess.check_output(["git", "write-tree"], cwd=root).decode().strip()
            cmd = [sys.executable, "-B", str(script), tree]
            subprocess.run(cmd, cwd=root, check=True, capture_output=True)
            path.unlink()
            result = subprocess.run(cmd, cwd=root, capture_output=True, text=True)
            self.assertNotEqual(0, result.returncode)
            self.assertIn("values-fr/strings.xml", result.stderr)

    def test_indexes_types_and_multiplicity(self):
        expected = arguments("%1$s has %2$d%%")
        self.assertEqual(expected, arguments("%2$d%% pour %1$s"))
        for altered in ("%1$d %2$s", "%1$s %3$d", "%1$s", "%1$s %2$d %2$d", "%1$s %2$f"):
            self.assertNotEqual(expected, arguments(altered))
        self.assertEqual(arguments("%d"), arguments("%1$d"))
        self.assertEqual([], arguments("100%% %n"))
        for broken in ("%1$q", "%s %d", "%0$d", "%1$"):
            with self.assertRaises(ValueError):
                arguments(broken)

    def test_key_type_and_array_parity(self):
        source = '<string name="a">Save</string><string-array name="b"><item>%1$s</item></string-array>'
        base = self.parse(source)
        self.assertEqual(([], []), compare(base, self.parse(source.replace("Save", "Sauver")), self.path))
        for broken in (source.replace('"a"', '"c"'), source.replace("Save", ""),
                       source.replace("%1$s", "%1$d"), source.replace("<item>%1$s</item>", ""),
                       source.replace("<string-array", "<string").replace("</string-array>", "</string>")):
            self.assertTrue(compare(base, self.parse(broken), self.path)[0])
        for invalid in (source + source, "<string>", "", '<plurals name="a"><item quantity="one">a</item></plurals>'):
            with self.assertRaises(ValueError):
                self.parse(invalid)

    def test_plural_rules_and_narrow_arabic_omissions(self):
        def forms(name, quantities, omission=None):
            items = "".join(f'<item quantity="{q}">{"واحد" if q == omission else "%1$d"}</item>' for q in quantities)
            return self.parse(f'<plurals name="{name}">{items}</plurals>')

        key = "personal_records_family_entry_count"
        base = forms(key, ["one", "other"])
        japanese = forms(key, ["other"])
        self.assertFalse(compare(base, japanese, Path("values-ja/strings.xml"))[0])
        self.assertTrue(compare(base, japanese, self.path)[0])
        ar = Path("values-ar/strings.xml")
        all_forms = ["zero", "one", "two", "few", "many", "other"]
        self.assertFalse(compare(base, forms(key, all_forms, "one"), ar)[0])
        self.assertTrue(compare(base, forms(key, all_forms, "many"), ar)[0])
        self.assertTrue(compare(base, base, ar)[0])

    def test_only_changed_translatable_copy_prompts_review(self):
        base = self.parse('<string name="a">Save %1$s</string><string name="b">%1$s</string>'
                          '<string name="c" translatable="false">Hermes</string>')
        self.assertEqual(1, len(compare(base, base, self.path)[1]))
        self.assertEqual([], compare(base, base, self.path, base, base)[1])
        self.assertEqual([], compare(base, dict(a=base["a"], b=base["b"]), self.path)[0])
