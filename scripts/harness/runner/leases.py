"""Local cooperative ownership for linked tasks and verification."""

import hashlib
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


def worktree_claim():
    info = Path.cwd().stat()
    return claim(f"tree-{info.st_dev}-{info.st_ino}")


def shared(path):
    name = path.lower().rstrip("/") + "/"
    return (path == "." or path.lower().endswith((".gradle", ".gradle.kts", "gradle.properties"))
            or any(name.startswith(prefix) or prefix.startswith(name) for prefix in SHARED))


@contextmanager
def ownership(directory, serial=None, paths=(), **details):
    root = Path.cwd()
    with ExitStack() as stack:
        handles = [stack.enter_context(worktree_claim())]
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
                index=hashlib.sha256(git("ls-files", "--stage", "-z")).hexdigest(),
                main=git("rev-parse", "origin/main").decode().strip())


def status(directory):
    journal = json.loads((directory / "checkpoint.json").read_text())
    current = (journal["worktree"] == str(Path.cwd())
               and journal["branch"] == git("branch", "--show-current").decode().strip()
               and journal["inputs"] == inputs(journal["base"]))
    owner = json.loads((directory / "owner.json").read_text())
    print(f"{journal['objective']} • {journal['branch']} • {journal['inputs']['head']}")
    print(f"Checkpoint {directory} updated {journal['updated']}, last heartbeat {owner['heartbeat']}")
    print(f"Scope {journal['actions']} • {journal['paths']} • device {owner['device']}")
    if journal.get("lastGreen"):
        green = journal["lastGreen"]
        print(f"Historical full pass {green['head']} • {green['report']}")
    if owner["state"] == "holding" and time.time() - owner["heartbeat"] > 15:
        print("Stale heartbeat. Confirm ownership with a fresh lease.")
    for key in ("completed", "decision", "blocker", "next"):
        print(key, journal[key])
    print("Inputs current" if current else "Stale inputs. Reconcile before starting a new task.")
    return current


def restore(args):
    args.resume = args.resume.resolve()
    previous = json.loads((args.resume / "checkpoint.json").read_text())
    owner = json.loads((args.resume / "owner.json").read_text())
    scope = dict(branch=previous["branch"], objective=previous["objective"], path=previous["paths"],
                 action=previous["actions"], device=owner["device"])
    for key, value in scope.items():
        if getattr(args, key) is not None and getattr(args, key) != value:
            raise ValueError("Scope changed. Start a new task.")
        setattr(args, key, value)
    if not isinstance(args.action, list) or not set(args.action) <= {"edit", "verify"}:
        raise ValueError("Invalid checkpoint actions")
    args.base = args.base or previous["base"]
    for key in ("completed", "decision", "blocker", "next"):
        if getattr(args, key) is None:
            setattr(args, key, previous[key])
    return previous


def task(args, evidence):
    previous = restore(args) if args.resume else {}
    if not all((args.branch, args.base, args.objective, args.path, args.action)):
        raise ValueError("Supply branch, base, objective, path and action or resume a checkpoint")
    base = git("rev-parse", "--verify", "--end-of-options", args.base + "^{commit}").decode().strip()
    root = args.tree.resolve()
    if args.minutes <= 0 or args.branch.startswith(("codex/", "-")):
        raise ValueError("Expected a positive budget and descriptive branch")
    for path in args.path:
        if not path or Path(path).is_absolute() or ".." in Path(path).parts or str(Path(path)) != path:
            raise ValueError("Use normalized repository-relative paths")
    if args.branch == "main" or (args.create and args.resume):
        raise ValueError("Use a task branch and choose create or resume")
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
            if previous["base"] != base or not status(args.resume):
                raise ValueError("Cannot resume this checkpoint")
        journal = dict(worktree=str(root), branch=args.branch, base=base, objective=args.objective,
                       owner=args.owner, paths=args.path, actions=args.action, minutes=args.minutes,
                       lastGreen=previous.get("lastGreen"), previous=str(args.resume) if args.resume else None)

        def checkpoint():
            current = inputs(base)
            result = evidence()
            if result["verified"]:
                if inputs(base) != current:
                    raise ValueError("Inputs changed during checkpoint review")
                journal["lastGreen"] = result
            journal.update(updated=time.time(), inputs=current, verification=result,
                           completed=args.completed or "Setup only",
                           decision=args.decision or "Keep isolated pending review",
                           blocker=args.blocker if args.blocker is not None else (
                               "Await review" if result["verified"] else "Verification pending"),
                           next=args.next or "./hermes verify --full")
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
    commands.add_parser("status").add_argument("directory", nargs="?", type=Path)
    for field in ("branch", "base", "objective", "completed", "decision", "blocker", "next"):
        parser.add_argument("--" + field)
    parser.add_argument("--owner", required=True)
    parser.add_argument("--minutes", type=int, required=True)
    parser.add_argument("--path", action="append")
    parser.add_argument("--action", action="append", choices=("edit", "verify"))
