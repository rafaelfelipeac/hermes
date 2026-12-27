import os
import re
import subprocess
import tempfile
import unittest
from pathlib import Path

from guidance import HOST_PATHS, changed_paths, guidance, route


class GuidanceTest(unittest.TestCase):
    def test_scope_expands_without_dropping_pure_rules(self):
        paths = {"features/training/domain/Pace.kt"}
        self.assertEqual(["kotlin"], guidance(paths))
        paths.update({"features/training/presentation/EditScreen.kt", "res/values-fr/strings.xml",
                      "core/useraction/model/UserActionType.kt"})
        self.assertEqual({"kotlin", "ui", "activity", "hermes-compose-guardrails",
                          "hermes-localization-check", "hermes-activity-logging-check"},
                         set(guidance(paths)))

    def test_storage_and_unknown_paths(self):
        self.assertEqual(["backup-compatibility-policy", "kotlin", "storage"],
                         guidance(["features/backup/data/Decoder.kt"]))
        self.assertEqual(["kotlin", "ui"], guidance(["core/strings/StringProvider.kt"]))
        self.assertEqual([], guidance(["unknown.file"]))

    def test_changed_route_requires_only_known_rules_and_tests(self):
        self.assertEqual(6, len(HOST_PATHS))
        for name in HOST_PATHS:
            self.assertEqual("host", route({name, "LEARNING.md"})["scope"], name)
        self.assertEqual("full", route(set())["scope"])
        self.assertEqual("full", route({"LEARNING.md"})["scope"])
        for name in ("app/src/main/java/core/Shared.kt", "unknown", "config/detekt.yml",
                     "scripts/harness/runner/run.py", "AGENTS.md", "app/build.gradle.kts",
                     "app/src/main/res/values/strings.xml", "features/activity/EditScreen.kt"):
            self.assertEqual("full", route(HOST_PATHS | {name})["scope"], name)

    def test_index_and_skills_resolve(self):
        index = Path("AGENTS.md").read_text()
        for guide in ("kotlin", "ui", "storage", "activity"):
            link = f"docs/engineering/{guide}.md"
            self.assertIn(link, index)
            self.assertTrue(Path(link).read_text().strip())
        skills = set(re.findall(r"`(hermes-[a-z-]+)`", index))
        self.assertEqual({p.parent.name for p in Path("docs/skills").glob("*/SKILL.md")}, skills)
        self.assertIn("stop and ask", index.lower())
        self.assertIn("docs/backup-compatibility-policy.md", index)
        for link in re.findall(r"\]\((docs/[^)]+)\)", index):
            self.assertTrue(Path(link).is_file(), link)

    def test_git_layers_include_renames_deletions_and_cancelled_edits(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.addCleanup(os.chdir, Path.cwd())
        os.chdir(temp.name)

        def git(*args):
            subprocess.run(["git", "-c", "user.name=Test", "-c", "user.email=test@example.invalid",
                            *args], check=True, capture_output=True)

        git("init")
        for name in ("old.kt", "deleted.kt", "reverted.kt", "unstaged.kt"):
            Path(name).write_text(name)
        git("add", ".")
        git("commit", "-m", "base")
        git("mv", "old.kt", "new.kt")
        git("commit", "-m", "move")
        Path("deleted.kt").unlink()
        Path("reverted.kt").write_text("staged")
        git("add", "reverted.kt")
        Path("reverted.kt").write_text("reverted.kt")
        Path("unstaged.kt").write_text("updated")
        Path("untracked file.kt").touch()
        self.assertEqual({"old.kt", "new.kt", "deleted.kt", "reverted.kt", "unstaged.kt",
                          "untracked file.kt"}, changed_paths("HEAD~1"))
