import os
import subprocess
import tempfile
import unittest
from pathlib import Path

from changes import findings, inspect, size_review


class ChangeReviewTest(unittest.TestCase):
    def test_size_thresholds_are_strict_and_advisory(self):
        self.assertIsNone(size_review(500))
        for count, expected in ((501, "review cohesion"), (800, "review cohesion"), (801, "in the PR"),
                                (1000, "document cohesion"), (1001, "refactor candidate")):
            errors, notes = inspect(Path("Feature.kt"), "", "val value = 1\n" * count)
            self.assertFalse(errors)
            self.assertEqual(len(notes), 1)
            self.assertIn(f"Feature.kt:{count}", notes[0])
            self.assertIn(expected, notes[0])

    def test_new_suppressions_block_but_existing_and_removed_do_not(self):
        for name, marker in (("Feature.kt", '@file:Suppress(\n    "LargeClass",\n)'),
                             ("Feature.kt", 'import kotlin.Suppress as Hide\n@Hide("TooManyFunctions")'),
                             ("Feature.kt", '@android.annotation.SuppressLint("NewApi")'),
                             ("Feature.java", '@SuppressWarnings("unchecked")'),
                             ("Feature.kt", "//noinspection unused"),
                             ("Feature.kts", "/* ktlint-disable naming */"),
                             ("Feature.xml", '<view tools:ignore="UnusedResources"/>')):
            path = Path(name)
            with self.subTest(marker=marker):
                self.assertTrue(inspect(path, "", marker)[0])
                self.assertFalse(inspect(path, marker, "\n" + marker)[0])
                self.assertFalse(inspect(path, marker, "")[0])
                self.assertTrue(inspect(path, marker, marker + "\n" + marker)[0])

    def test_expansion_and_scope_change_are_detected(self):
        old = '@Suppress("LargeClass")'
        self.assertFalse(inspect(Path("Feature.kt"), '@Suppress("LargeClass", "LongMethod")', old)[0])
        for new in ('@Suppress("LargeClass", "LongMethod")', '@file:Suppress("LargeClass")'):
            self.assertIn("suppression", inspect(Path("Feature.kt"), old, new)[0][0])

    def test_comments_and_strings_are_not_live_exceptions(self):
        old = 'val url = "https://example.org"\nval example = """@Suppress("Something")"""\n'
        self.assertEqual(([], []), inspect(Path("Example.kt"), "", old))
        new = old + '/* Keep documentation for callers. */\nval id = 1 // note\n'
        errors, notes = inspect(Path("Example.kt"), old, new)
        self.assertFalse(errors)
        self.assertEqual([n.split()[0] for n in notes], ["Example.kt:3", "Example.kt:4"])
        self.assertEqual(([], []), inspect(Path("Example.kt"), new, "\n" + new))
        self.assertEqual(([], []), inspect(Path("guide.md"), "", "## title\n// example"))

    def test_assertion_arguments_and_receivers(self):
        path = Path("app/src/androidTest/java/ScreenTest.kt")
        old = "fun verifies() {\n    assertEquals(\n        12, repository.total(),\n    )\n    field.assertIsDisplayed()\n}"
        self.assertFalse(inspect(path, old, old + "\n")[1])
        for new in (old.replace("12,", "13,"), old.replace("assertIsDisplayed", "assertExists"),
                    old.replace("field.assertIsDisplayed()", ""), old.replace("assertEquals", "//assertEquals"),
                    old.replace("field.", "other.")):
            errors, notes = inspect(path, old, new)
            self.assertFalse(errors)
            self.assertTrue(any("(base)" in note and "assertion" in note for note in notes))
        chain = 'onNodeWithTag("target")\n    .assertIsDisplayed()'
        self.assertTrue(inspect(path, chain, chain.replace("target", "other"))[1])
        self.assertFalse(inspect(Path("app/src/main/Logic.kt"), old, "")[1])
        self.assertTrue(inspect(Path("test_logic.py"), "self.assertEqual(1, result)", "self.assertTrue(result)")[1])

    def test_baseline_growth_and_replacement(self):
        path = Path("config/detekt/baseline.xml")
        old = "<SmellBaseline><CurrentIssues><ID>LargeClass:Feature</ID></CurrentIssues></SmellBaseline>"
        self.assertEqual(([], []), inspect(path, old, old))
        errors, notes = inspect(path, old, "<SmellBaseline/>")
        self.assertFalse(errors)
        self.assertTrue(notes)
        self.assertTrue(inspect(path, old, old.replace("LargeClass", "LongMethod"))[0])
        issue = '<issue id="NewApi"><location file="Example.kt"/></issue>'
        self.assertTrue(inspect(Path("lint-baseline.xml"), "", f"<issues>{issue}</issues>")[0])
        with self.assertRaisesRegex(ValueError, "malformed analysis baseline"):
            inspect(path, old, "<broken>")
        self.assertTrue(inspect(Path("config/detekt/detekt.yml"), "", "active: false")[1])

    def test_net_candidate_includes_committed_staged_local_and_untracked_files(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.addCleanup(os.chdir, Path.cwd())
        os.chdir(temp.name)

        def git(*args):
            return subprocess.check_output(["git", "-c", "user.name=Test", "-c", "user.email=test@example.invalid",
                                            *args]).decode().strip()

        git("init", "-q")
        Path("old.kt").write_text("val old = 1\n")
        git("add", ".")
        git("commit", "-qm", "base")
        base = git("rev-parse", "HEAD")
        Path("old.kt").write_text("// committed")
        git("commit", "-qam", "change")
        Path("staged.kt").write_text("// staged")
        Path("reverted.kt").write_text("// reverted")
        git("add", ".")
        Path("reverted.kt").unlink()
        Path("new file.kt").write_text("// untracked")
        Path("local.kt").write_text("")
        git("add", "local.kt")
        Path("local.kt").write_text("// local")
        errors, notes = findings(base)
        self.assertFalse(errors)
        self.assertEqual({"old.kt", "staged.kt", "new file.kt", "local.kt"}, {n.split(":")[0] for n in notes})
