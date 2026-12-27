"""Resolve path guidance and conservative changed verification."""

import os
from pathlib import Path, PurePosixPath

from doctor import git
from evidence import ids


def changed_paths(base):
    paths = set()
    for args in (("diff", base, "HEAD"), ("diff", "--cached"), ("diff",)):
        paths.update(git(*args, "--no-renames", "--name-only", "-z").split(b"\0"))
    paths.update(git("ls-files", "--others", "--exclude-standard", "-z").split(b"\0"))
    return {os.fsdecode(path) for path in paths if path}


DOMAIN = "java/com/rafaelfelipeac/hermes/features/personalrecords/domain"
RULE_TESTS = {
    f"app/src/main/{DOMAIN}/PersonalRecord{rule}.kt": f"app/src/test/{DOMAIN}/PersonalRecord{rule}Test.kt"
    for rule in ("HistoryOrderer", "BestSelector", "ValueNormalizer")
}
HOST_PATHS = set(RULE_TESTS) | set(RULE_TESTS.values())


def route(paths):
    inputs = paths - {"LEARNING.md"}
    if not inputs:
        return {"scope": "full", "reason": "No mapped Kotlin inputs"}
    for name in sorted(inputs):
        path = Path(name)
        if name not in HOST_PATHS or not path.is_file() or path.is_symlink():
            return {"scope": "full", "reason": f"Outside host scope: {name}"}
        test = Path(RULE_TESTS.get(name, name))
        if not test.is_file() or test.is_symlink() or not ids(test.read_text()):
            return {"scope": "full", "reason": f"Missing companion tests: {test}"}
    return {"scope": "host", "reason": "Personal record rules and all JVM dependents"}


def guidance(paths):
    guides = set()
    for name in paths:
        path = PurePosixPath(name)
        parts = set(path.parts)
        if path.suffix == ".kt":
            guides.add("kotlin")
        if parts & {"presentation", "ui", "theme", "res"}:
            guides.add("ui")
            if "res" not in parts:
                guides.add("hermes-compose-guardrails")
        if "strings" in parts or path.name == "strings.xml":
            guides.add("ui")
        if path.name == "strings.xml":
            guides.add("hermes-localization-check")
        if parts & {"data", "database", "schemas", "backup"} or "Repository" in path.stem:
            guides.add("storage")
        if "backup" in parts:
            guides.add("backup-compatibility-policy")
        if parts & {"activity", "useraction"} or "UserAction" in path.stem or "ViewModel" in path.stem:
            guides.update(("activity", "hermes-activity-logging-check"))
    return sorted(guides)


if __name__ == "__main__":
    base = git("merge-base", "origin/main", "HEAD").decode().strip()
    paths = changed_paths(base)
    print("Path hints:", ", ".join(guidance(paths)) or "none")
    selection = route(paths)
    print("Changed verification:", selection["scope"], selection["reason"])
    print("Also apply behavior triggers in AGENTS.md.")
