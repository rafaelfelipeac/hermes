"""Check fresh main and full evidence in a clean linked checkout."""

import json
import os
import subprocess
from pathlib import Path

from doctor import git
from leases import worktree_claim


def revisions():
    if git("status", "--porcelain=v1", "--untracked-files=all", "--ignore-submodules=none"):
        raise ValueError("Integration requires a clean worktree and index")
    head = git("rev-parse", "HEAD").decode().strip()
    main = git("rev-parse", "--verify", "refs/remotes/origin/main").decode().strip()
    if git("merge-base", head, main).decode().strip() != main:
        raise ValueError("Candidate does not include fetched origin/main")
    return head, main


def remote_main():
    try:
        output = subprocess.check_output(
            ["git", "ls-remote", "--exit-code", "origin", "refs/heads/main"],
            env=dict(os.environ, GIT_TERMINAL_PROMPT="0"), timeout=30,
            stderr=subprocess.DEVNULL, text=True)
    except subprocess.SubprocessError as error:
        raise ValueError("Cannot verify remote main. Check access and retry.") from error
    sha, ref = output.split()
    if ref != "refs/heads/main":
        raise ValueError("Unexpected remote reference")
    return sha


def integration(evidence):
    if not Path(".git").is_file() or git("rev-parse", "--git-dir") == git("rev-parse", "--git-common-dir"):
        raise ValueError("Use a dedicated linked worktree for integration")
    with worktree_claim():
        head, main = revisions()
        if remote_main() != main:
            raise ValueError("Remote main moved. Fetch and refresh the candidate.")
        result = evidence()
        if not result["verified"] or result["head"] != head:
            raise ValueError(result["reason"])
        directory = Path(result["report"]).parent
        owner = json.loads((directory / "owner.json").read_text())
        if (owner["worktree"] != str(Path.cwd()) or owner["owner"] != directory.name
                or owner["state"] != "finished" or owner["base"] != main):
            raise ValueError("Full run ownership does not match the integration worktree and base")
        if remote_main() != main or revisions() != (head, main):
            raise ValueError("Revisions changed during integration review")
        print(f"Integration review passed for {head} on main {main}")
        print(result["report"])
