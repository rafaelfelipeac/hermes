"""Report relevant guides without narrowing the verification profile."""

import os
from pathlib import PurePosixPath

from doctor import git


def changed_paths(base):
    paths = set()
    for args in (("diff", base, "HEAD"), ("diff", "--cached"), ("diff",)):
        paths.update(git(*args, "--no-renames", "--name-only", "-z").split(b"\0"))
    paths.update(git("ls-files", "--others", "--exclude-standard", "-z").split(b"\0"))
    return {os.fsdecode(path) for path in paths if path}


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
    print("Path hints:", ", ".join(guidance(changed_paths(base))) or "none")
    print("Also apply behavior triggers in AGENTS.md. Changed verification runs the full profile.")
