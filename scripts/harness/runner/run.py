"""Run Hermes checks or validate an archived run against this checkout."""

import argparse
import io
import json
import os
import platform
import re
import subprocess
import sys
import tempfile
import time
import uuid
from contextlib import nullcontext, redirect_stdout
from datetime import datetime, timezone
from pathlib import Path
from xml.etree import ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parent))
from changes import findings
from doctor import git, prerequisites, save, sdk_root, snapshot
from evidence import REPORTS, check_architecture_log, collect, digest, discover, stamps, translation_warnings
from guidance import changed_paths, route
from leases import claim, configure, ownership, status, task
from smoke import smoke

POLICY = Path("scripts/harness/policy/profiles.json")
RUNS = Path(".superpowers/runs")
TASKS = {"architecture": ":app:checkHermesArchitecture",
         "detekt": "detekt", "ktlint": "ktlintCheck", "build": "build",
         "lint": ":app:lintDebug", "jvm": ":app:testDebugUnitTest",
         "smoke": ":app:packageDebug", "device": ":app:connectedDebugAndroidTest"}
ERRORS = (OSError, ValueError, KeyError, TypeError, AttributeError, ET.ParseError, subprocess.SubprocessError)


MINIMUM = {
    "check": ["diff", "changes", "schemas", "inventory", "localization", "detekt", "ktlint", "architecture"],
    "host": ["build", "lint", "jvm"],
    "full": ["selfTests", "inventoryTests", "smoke", "device", "mutations", "screenshots", "journeys"],
}


def required(profile, base):
    if profile not in ("check", "host", "full", "instrumented", "smoke"):
        raise ValueError("Expected a resolved verification profile")
    policy = json.loads(POLICY.read_text())
    if policy != MINIMUM:
        raise ValueError("Profile differs from mandatory checks or order")
    reviewed = json.loads(git("show", f"{base}:{POLICY}"))
    for group, checks in reviewed.items():
        if group not in policy or [item for item in policy[group] if item in checks] != checks:
            raise ValueError(f"Removed or reordered reviewed {group} checks")
    if profile == "smoke":
        return ["inventory", "smoke"]
    checks = policy["check"]
    if profile != "check":
        checks += policy["host"]
    if profile in ("full", "instrumented"):
        checks += policy["full"]
    return checks[:checks.index("mutations")] if profile == "instrumented" else checks


def released_schemas():
    from upgrade import RELEASE, SCHEMAS

    for version in range(1, 8):
        path = SCHEMAS / f"{version}.json"
        if path.is_symlink() or not path.is_file() or path.read_bytes() != git("show", f"{RELEASE}:{path}"):
            raise ValueError(f"Released schema differs from v1.14.0: {path}")
    return f"Verified Room schemas 1-7 against {RELEASE}"


def command(name, base):
    if name in ("changes", "schemas", "inventory", "mutations", "screenshots", "journeys"):
        return ["internal", name]
    if name == "diff":
        return ["git", "diff", "--check", base]
    if name == "localization":
        return [sys.executable, "-I", "-B", "scripts/harness/runner/localization.py", base]
    if name == "inventoryTests":
        return [sys.executable, "-B", "scripts/test_harness_inventory.py"]
    if name == "selfTests":
        return [sys.executable, "-B", "-m", "unittest", "discover", "-s", "scripts/harness/runner"]
    cmd = ["./gradlew", TASKS[name], "--rerun"]
    if name == "architecture":
        cmd.extend([":scripts:harness:architecture:test", "--rerun"])
    return [*cmd, "--console=plain"]


def sanitize(text):
    text = text.replace(str(Path.cwd()), "<repo>").replace(str(Path.home()), "<home>")
    text = re.sub(r"(?i)(password|token|secret|authorization|api[_-]?key)\s*[:=].*", r"\1=<redacted>", text)
    return re.sub(r"https?://[^/\s]+@", "https://<redacted>@", text)


def execute(cmd, log, env, step, handles):
    start = time.monotonic()
    with tempfile.TemporaryFile(mode="w+", errors="replace") as stream:
        proc = subprocess.Popen(cmd, stdout=stream, stderr=subprocess.STDOUT, env=env, pass_fds=handles)
        try:
            while True:
                try:
                    step["exitCode"] = proc.wait(timeout=30)
                    break
                except subprocess.TimeoutExpired:
                    if sys.stderr.isatty():
                        print(f"{step['name']} {time.monotonic() - start:.0f}s", file=sys.stderr)
        except KeyboardInterrupt:
            proc.terminate()
            proc.wait()
            raise
        finally:
            stream.seek(0)
            output = sanitize(stream.read())
            log.write_text(output)
    if proc.returncode:
        lines = output.splitlines()
        diagnostic = next((s for s in lines if not s.startswith("w:")
                           and re.search(r"(?i)\.kts?:\d+|^e:|\berror\b", s)), None)
        if not diagnostic:
            diagnostic = next((s for s in lines if re.search(r"(?i)failed|exception", s)),
                              lines[-1] if lines else "Command failed")
        raise ValueError(f"({len(lines)} log lines at {log}) {diagnostic[:220]}")
    return output


def inventory(result):
    names = git("ls-files", "-z", "--others", "--exclude-standard").decode().split("\0")
    for name in filter(None, names):
        path = Path(name)
        if path.is_file() and not path.is_symlink():
            data = path.read_bytes()
            if b"\0" not in data and re.search(rb"[ \t]+\r?$", data, re.M):
                raise ValueError(f"Trailing whitespace in {name}")
    result["discovered"] = discover(result["base"])
    return json.dumps(result["discovered"])


def device_environment(serial):
    root = sdk_root()
    if not root:
        raise ValueError("Configure the Android SDK before device verification")
    adb = Path(root) / "platform-tools/adb"
    devices = subprocess.check_output([adb, "devices"], text=True, stderr=subprocess.DEVNULL, timeout=10)
    if devices.strip().splitlines() != ["List of devices attached", serial + "\tdevice"]:
        raise ValueError("Isolate the disposable emulator before running Gradle")
    return dict(os.environ, ANDROID_SERIAL=serial)


def run_step(result, name, directory, handles):
    log = directory / f"{name}.log"
    step = dict(name=name, status="running", log=log.name, exitCode=None)
    result["steps"].append(step)
    start = time.monotonic()
    try:
        cmd = command(name, result["base"])
        step["command"] = cmd
        if name == "changes":
            errors, notes = findings(result["base"])
            log.write_text(json.dumps({"errors": errors, "review": notes}, indent=2))
            step.update(findings=notes, exitCode=int(bool(errors)))
            if errors:
                raise ValueError(f"{errors[0]} ({len(errors)} violations, see {log})")
        elif name == "schemas":
            log.write_text(released_schemas())
            step["exitCode"] = 0
        elif name == "mutations":
            from mutations import run_mutations

            run_mutations(result, step, directory, handles)
            step["exitCode"] = 0
        elif name in ("screenshots", "journeys"):
            from matrix import run_matrix

            run_matrix(result, step, directory, handles)
            step["exitCode"] = 0
        elif name == "inventory":
            log.write_text(inventory(result))
            step["exitCode"] = 0
        else:
            env = device_environment(result["device"]) if name in ("smoke", "device") else os.environ.copy()
            before = stamps(name) if name in REPORTS else {}
            try:
                output = execute(cmd, log, env, step, handles)
            except ValueError:
                if name in REPORTS:
                    try:
                        collect(name, before, result["discovered"][name], directory, step)
                    except ERRORS as error:
                        result["blockers"].append(sanitize(str(error)))
                raise
            if name == "device":
                failure = next((line for line in output.splitlines() if "via ADB (exit code:" in line
                                or "AndroidTestRunner failed on" in line), None)
                if failure:
                    result["blockers"].append(failure[:220])
            if name in ("selfTests", "inventoryTests") and not re.search(r"Ran [1-9]\d* tests? .*\s+OK\s*$", output):
                raise ValueError(f"Missing or skipped runner tests. See {log}")
            if name in TASKS:
                task = TASKS[name].split(":")[-1]
                step["task"] = task
                if not re.search(rf"(?m)^> Task (?:\S*:)?{task}\s*$", output):
                    raise ValueError(f"Missing fresh Gradle task {task}. See {log}")
            if name == "localization":
                step["warnings"] = translation_warnings(output)
            if name == "architecture":
                check_architecture_log(output)
            if name == "smoke":
                smoke(step, result["device"], log, sanitize)
            if name in REPORTS:
                collect(name, before, result["discovered"][name], directory, step)
                if name == "device" and failure:
                    raise ValueError("Device runner failed despite zero exit")
        step["status"] = "passed"
    except KeyboardInterrupt:
        step["status"] = "interrupted"
        raise
    except ERRORS:
        step["status"] = "failed"
        if not log.exists():
            log.write_text("Check failed before command output was available.")
        raise
    finally:
        step["durationSeconds"] = round(time.monotonic() - start, 3)
        if log.is_file():
            step["digest"] = digest(log)
        save(directory / "result.json", result)


def run(profile):
    start = time.monotonic()
    directory = RUNS / uuid.uuid4().hex
    directory.mkdir(parents=True)
    path = directory / "result.json"
    result = dict(schemaVersion=1, runId=directory.name, profile=profile, report=str(path),
                  startedAt=datetime.now(timezone.utc).isoformat(), status="running", steps=[],
                  tools={"python": platform.python_version()}, commands={}, device=None,
                  lanes={"host": [], "device": [], "inputs": []}, retries=[], blockers=[])
    save(path, result)
    code = 1
    try:
        before = snapshot()
        result.update(before)
        scope = profile
        if profile == "changed":
            result["route"] = route(changed_paths(before["base"]))
            scope = result["route"]["scope"]
        result["requiredChecks"] = required(scope, before["base"])
        result["policyDigest"] = digest(POLICY)
        prerequisites(result)
        blockers = result["lanes"]["host"][:]
        needs_device = "smoke" in result["requiredChecks"]
        if needs_device:
            blockers.extend(result["lanes"]["device"])
        if blockers:
            result.update(status="blocked", blockers=blockers)
        else:
            with ownership(directory, result["device"] if needs_device else None,
                           base=before["base"], actions=["verify"], owner=directory.name) as handles:
                for name in result["requiredChecks"]:
                    with claim("build", wait=True) if name in TASKS else nullcontext() as build:
                        run_step(result, name, directory, handles if build is None else (*handles, build))
            if profile == "changed" and result["route"] != route(changed_paths(before["base"])):
                raise ValueError("Changed verification scope shifted during verification")
            if before != snapshot():
                raise ValueError("Inputs changed during verification")
            result["status"] = "passed"
            code = 0
    except KeyboardInterrupt:
        result["status"] = "interrupted"
        code = 130
    except ERRORS as error:
        result["status"] = "failed"
        result["blockers"].append(sanitize(str(error)))
        if result["steps"]:
            code = result["steps"][-1]["exitCode"] or 1
            if code < 0:
                code = 128 - code
    result.update(exitCode=code, durationSeconds=round(time.monotonic() - start, 3))
    save(path, result)
    summary(result)
    return code


def summary(result):
    profile = {"host": "host-only"}.get(result["profile"], result["profile"])
    if "route" in result:
        profile = f"changed → {result['route']['scope']} ({result['route']['reason']})"
    print(f"{profile} {result['status']} ({result['durationSeconds']}s)")
    if result["steps"]:
        print(" ".join(f"{s['name']}={s['status']}" for s in result["steps"]))
    for step in result["steps"]:
        if step["name"] == "smoke" and step["status"] == "passed":
            print(f"{result['device']} Home selected • APK SHA-256 {step['runtime']['builtSha256']}")
        if step["name"] == "mutations" and step["status"] == "passed":
            killed = [case["name"] for case in step["cases"] if case["exitCode"] == 1]
            print(f"Mutations killed {len(killed)} • {', '.join(killed)} • {step['durationSeconds']}s")
        if "matrix" in step:
            print(f"{step['name']} {len(step['matrix']['cases'])} cases")
        if step.get("findings"):
            print(f"{len(step['findings'])} items for review • {step['findings'][0]} (see changes.log)")
        if step.get("warnings"):
            print(f"{len(step['warnings'])} translation reviews • {step['warnings'][0]} (see localization.log)")
        if "executed" in step:
            print(f"{step['name']} {len(step['executed'])} IDs, {len(step['failures'])} failures, "
                  f"{len(step['skips'])} skips")
        if "coverage" in step:
            coverage = step["coverage"]
            print(f"Discovered {len(coverage['suites'])} device suites including "
                  f"{len(coverage['migrationSuites'])} migration suites")
            for label, ids in (("Missing", coverage["missing"]), ("Unexpected", coverage["unexpected"]),
                               ("Failed", step["failures"]), ("Skipped", step["skips"])):
                if ids:
                    locations = step.get("locations", {})
                    examples = [f"{test} ({locations[test]})" if test in locations else test for test in ids[:3]]
                    print(f"{label} ({len(ids)}):", ", ".join(examples))
    if not any("executed" in step for step in result["steps"]):
        print("No test execution credited")
    omitted = set(result.get("requiredChecks", [])) - {step["name"] for step in result["steps"]}
    if omitted:
        print("Not run:", ", ".join(sorted(omitted)))
    print(f"Retries {len(result['retries'])} • {result['report']}")
    if result["status"] != "passed" and result["steps"]:
        print("Last check log", Path(result["report"]).parent / result["steps"][-1]["log"])
    for blocker in result["blockers"]:
        print(blocker)


def latest_evidence():
    from review import validate

    report = max(RUNS.glob("*/result.json"), key=lambda item: item.stat().st_mtime_ns, default=None)
    result = dict(verified=False, report=str(report) if report else None, reason="No evidence available")
    if report is None:
        return result
    try:
        observed = json.loads(report.read_text())
        result.update(head=observed.get("head"), fingerprint=observed.get("inputFingerprint"),
                      profile=observed.get("profile"), status=observed.get("status"))
        if result["profile"] != "full" or result["status"] != "passed":
            result["reason"] = "Full verification incomplete. Run ./hermes verify --full"
            return result
        output = io.StringIO()
        with redirect_stdout(output):
            code = validate(report, "full", required, POLICY, command)
        result.update(verified=code == 0, reason=output.getvalue().strip().splitlines()[-1])
    except ERRORS as error:
        result["reason"] = f"Unreadable evidence. {error}"
    return result


def main():
    parser = argparse.ArgumentParser(prog="./hermes", description=__doc__)
    commands = parser.add_subparsers(required=True, dest="command")
    commands.add_parser("doctor")
    commands.add_parser("check")
    commands.add_parser("integration")
    commands.add_parser("smoke")
    verify = commands.add_parser("verify")
    flags = verify.add_mutually_exclusive_group()
    flags.add_argument("--full", action="store_const", dest="profile", const="full")
    flags.add_argument("--instrumented", action="store_const", dest="profile", const="instrumented")
    flags.add_argument("--changed", action="store_const", dest="profile", const="changed")
    review = commands.add_parser("review")
    review.add_argument("report", nargs="?", type=Path)
    review.add_argument("--profile", choices=["check", "smoke", "host", "full", "instrumented", "changed"], default="full")
    configure(commands)
    args = parser.parse_args()
    if args.command == "integration":
        from integration import integration
        try:
            integration(latest_evidence)
            return 0
        except ERRORS as error:
            print(f"Integration blocked. {error}")
            return 1
    if args.command == "status":
        try:
            directory = args.directory or max((Path(".superpowers/tasks")).glob("*/checkpoint.json"),
                                             key=lambda item: item.stat().st_mtime_ns).parent
            if not status(directory):
                return 1
            evidence = latest_evidence()
            print(f"Latest evidence {evidence['report']} • {evidence.get('status', 'unknown')}")
            print(evidence["reason"])
            return 0 if evidence["verified"] else 1
        except ERRORS as error:
            print(f"Status unavailable. {error}")
            return 1
    if args.command == "task":
        try:
            task(args, latest_evidence)
            return 0
        except (EOFError, *ERRORS) as error:
            print(f"Task stopped. {error}", file=sys.stderr)
            return 1
    if args.command == "review":
        from review import validate
        try:
            return validate(args.report, args.profile, required, POLICY, command)
        except ERRORS as error:
            print(f"Review failed. Check profile policy. {error}")
            return 1
    return run(args.command if args.command != "verify" else args.profile or "host")


if __name__ == "__main__":
    sys.exit(main())
