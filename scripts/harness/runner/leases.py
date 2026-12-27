"""Local cooperative ownership for linked tasks and verification."""

import argparse
import fcntl
import json
import os
import re
import socket
import stat
import subprocess
import sys
import threading
import time
import uuid
from contextlib import ExitStack, contextmanager
from pathlib import Path

from doctor import git, save, snapshot
from guidance import changed_paths
from smoke import lease

LOCKS = Path("/tmp")
SHARED = ("gradlew/", "gradlew.bat/", "gradle/", ".github/", "app/schemas/", "scripts/harness/policy/", "config/")


@contextmanager
def claim(key, wait=False):
    path = LOCKS / f"hermes-h4-{key}.lock"
    fd = os.open(path, os.O_RDONLY | os.O_CREAT | os.O_NOFOLLOW | os.O_NONBLOCK, 0o644)
    try:
        if not stat.S_ISREG(os.fstat(fd).st_mode):
            raise ValueError(f"Invalid lock for {key}")
        try:
            fcntl.flock(fd, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except BlockingIOError:
            if not wait:
                raise ValueError(f"{key} already in use") from None
            print(f"Waiting for Hermes {key}", file=sys.stderr, flush=True)
            fcntl.flock(fd, fcntl.LOCK_EX)
        yield fd
    finally:
        os.close(fd)


def shared(path):
    name = path.lower().rstrip("/") + "/"
    return (path == "." or path.lower().endswith((".gradle", ".gradle.kts", "gradle.properties"))
            or any(name.startswith(prefix) or prefix.startswith(name) for prefix in SHARED))


@contextmanager
def ownership(directory, serial=None, paths=(), **details):
    root = Path.cwd()
    info = root.stat()
    with ExitStack() as stack:
        handles = [stack.enter_context(claim(f"tree-{info.st_dev}-{info.st_ino}"))]
        if any(map(shared, paths)):
            handles.append(stack.enter_context(claim("shared-edits")))
        if serial:
            if not re.fullmatch(r"emulator-[1-9][0-9]*", serial):
                raise ValueError("Expected a disposable emulator serial")
            handles.append(stack.enter_context(claim(serial)))
            stack.enter_context(lease(serial))
        directory.mkdir(parents=True, exist_ok=True)
        record = dict(details, pid=os.getpid(), host=socket.gethostname(), uid=os.getuid(),
                      worktree=str(root), device=serial, paths=paths, started=time.time())
        path = directory / "owner.json"
        stop = threading.Event()

        def publish(state):
            record.update(heartbeat=time.time(), state=state)
            save(path, record)

        def pulse():
            while not stop.wait(5):
                publish("holding")

        publish("holding")
        thread = threading.Thread(target=pulse, daemon=True)
        thread.start()
        try:
            yield tuple(handles)
        finally:
            stop.set()
            thread.join()
            publish("finished")


def inputs(base):
    return dict(snapshot(), paths=sorted(changed_paths(base)),
                main=git("rev-parse", "origin/main").decode().strip())


def status(directory):
    journal = json.loads((directory / "checkpoint.json").read_text())
    current = (journal["worktree"] == str(Path.cwd())
               and journal["branch"] == git("branch", "--show-current").decode().strip()
               and journal["inputs"] == inputs(journal["base"]))
    owner = json.loads((directory / "owner.json").read_text())
    print(f"{journal['objective']} • {journal['branch']} • {journal['inputs']['head']}")
    print(f"Checkpoint {directory} updated {journal['updated']}, last heartbeat {owner['heartbeat']}")
    if owner["state"] == "holding" and time.time() - owner["heartbeat"] > 15:
        print("Stale heartbeat. Confirm ownership with a fresh lease.")
    for key in ("completed", "decision", "blocker", "next"):
        print(key, journal[key])
    print("Inputs current" if current else "Stale inputs. Reconcile before starting a new task.")
    return current


def task(args):
    base = git("rev-parse", "--verify", "--end-of-options", args.base + "^{commit}").decode().strip()
    root = args.tree.resolve()
    if args.minutes <= 0 or args.branch.startswith(("codex/", "-")):
        raise ValueError("Expected a positive budget and descriptive branch")
    for path in args.path:
        if not path or Path(path).is_absolute() or ".." in Path(path).parts or str(Path(path)) != path:
            raise ValueError("Use normalized repository-relative paths")
    if args.branch == "main" or (args.create and args.resume):
        raise ValueError("Use a task branch and choose create or resume")
    if args.resume:
        args.resume = args.resume.resolve()
    if args.create:
        if root.exists() or Path.cwd() in root.parents:
            raise ValueError("Choose a new worktree outside this checkout")
        subprocess.run(["git", "worktree", "add", "-q", "-b", args.branch, str(root), base], check=True)
    common = Path(git("rev-parse", "--git-common-dir").decode().strip()).resolve()
    os.chdir(root)
    if Path(git("rev-parse", "--git-common-dir").decode().strip()).resolve() != common:
        raise ValueError("Expected a worktree of this repository")
    if (not Path(".git").is_file() or git("branch", "--show-current").decode().strip() != args.branch
            or common == Path(git("rev-parse", "--git-dir").decode().strip()).resolve()):
        raise ValueError("Expected the specified linked task branch")
    subprocess.run(["git", "merge-base", "--is-ancestor", base, "HEAD"], check=True)
    directory = Path(".superpowers/tasks") / uuid.uuid4().hex
    with ownership(directory, args.device, args.path, branch=args.branch, base=base,
                   owner=args.owner, objective=args.objective, actions=args.action, minutes=args.minutes):
        if args.resume:
            previous = json.loads((args.resume / "checkpoint.json").read_text())
            if previous["base"] != base or not status(args.resume):
                raise ValueError("Cannot resume this checkpoint")
        journal = dict(worktree=str(root), branch=args.branch, base=base, objective=args.objective,
                       owner=args.owner, paths=args.path, actions=args.action, minutes=args.minutes,
                       previous=str(args.resume) if args.resume else None)

        def checkpoint():
            journal.update(updated=time.time(), inputs=inputs(base), completed=args.completed,
                           decision=args.decision, blocker=args.blocker, next=args.next)
            save(directory / "checkpoint.json", journal)

        while True:
            checkpoint()
            print(directory.resolve(), flush=True)
            if input("Lease held. Type save to checkpoint or Enter after stopping work. ") != "save":
                break
        checkpoint()


def configure(commands):
    parser = commands.add_parser("task")
    parser.add_argument("tree", type=Path)
    parser.add_argument("--create", action="store_true")
    parser.add_argument("--device")
    parser.add_argument("--resume", type=Path)
    parser.add_argument("--completed", default="Setup only")
    parser.add_argument("--decision", default="Keep isolated pending review")
    parser.add_argument("--blocker", default="Verification pending")
    parser.add_argument("--next", default="./hermes verify --full")
    commands.add_parser("status").add_argument("directory", nargs="?", type=Path)
    for field in ("branch", "base", "owner", "objective"):
        parser.add_argument("--" + field, required=True)
    parser.add_argument("--minutes", type=int, required=True)
    parser.add_argument("--path", action="append", required=True)
    parser.add_argument("--action", action="append", choices=("edit", "verify"), required=True)
