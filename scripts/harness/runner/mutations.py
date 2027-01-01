"""Exercise selected Kotlin operators in a private copy of the current Gradle inputs."""

import hashlib
import json
import os
import shutil
import tempfile
import time
from pathlib import Path
from xml.etree import ElementTree as ET

from doctor import git, sdk_root
from evidence import REPORTS, digest
from leases import claim

POLICY = Path("scripts/harness/policy/mutations.json")
OPERATORS = {"pace": (" / ", " * "), "quantity": (" <= ", " < ")}
PHASES = ("baseline", "mutant", "restored")


def plan(result, root=Path(".")):
    targets = json.loads((root / POLICY).read_text())
    if not isinstance(targets, dict) or set(targets) != set(OPERATORS):
        raise ValueError("Expected pace and quantity mutation targets")
    for name, (old, new) in OPERATORS.items():
        target = targets[name]
        source = Path(target["source"])
        test = target["test"]
        if (source.is_absolute() or ".." in source.parts or not source.is_relative_to("app/src/main")
                or source.suffix != ".kt" or test not in result["discovered"]["jvm"]):
            raise ValueError(f"Invalid mutation target {name}")
        original = (root / source).read_text()
        anchor = target["line"]
        lines = [line for line in original.splitlines() if line.strip() == anchor]
        if len(lines) != 1 or old not in anchor or original.count(anchor) != 1:
            raise ValueError(f"Expected one {name} mutation site in {source}")
        changed = original.replace(anchor, anchor.replace(old, new, 1))
        for phase in PHASES:
            yield f"{name}-{phase}", phase, source, changed if phase == "mutant" else original, test


def copy_project(root):
    paths = git("ls-files", "-z", "--cached", "--others", "--exclude-standard", "--",
                "app", "gradle", "build.gradle.kts", "settings.gradle.kts", "gradle.properties",
                "scripts/harness/architecture", str(POLICY), "config")
    for name in filter(None, paths.decode().split("\0")):
        path = Path(name)
        if path.is_symlink():
            raise ValueError(f"Unexpected link in mutation inputs: {path}")
        if path.is_file():
            (root / path).parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(path, root / path)


def command(test):
    return ["./gradlew", ":app:testDebugUnitTest", "--rerun", "--offline", "--no-build-cache",
            "--console=plain", "--tests", test.replace("#", "."), "--project-dir", "<temporary>"]


def check_case(folder, phase, test, code):
    mutant = phase == "mutant"
    if mutant and code == 0:
        raise ValueError(f"Survived {folder.name}: {test}")
    lines = (folder / "gradle.log").read_text().splitlines()
    task = "> Task :app:testDebugUnitTest" + (" FAILED" if mutant else "")
    if (code != int(mutant) or task not in lines
            or (phase != "baseline" and "> Task :app:compileDebugKotlin" not in lines)):
        raise ValueError(f"Unexpected Gradle outcome in {folder}/gradle.log")
    suite = ET.parse(folder / "test.xml").getroot()
    cases = suite.findall(".//testcase")
    if (suite.tag != "testsuite" or len(cases) != 1 or suite.get("tests") != "1"
            or suite.get("failures") != str(int(mutant)) or suite.get("errors") != "0"
            or suite.get("skipped") != "0"):
        raise ValueError(f"Incomplete mutation suite in {folder}")
    case, = cases
    if (suite.get("name") != case.get("classname") or case.get("classname") + "#" + case.get("name") != test
            or [item.tag for item in case] != (["failure"] if mutant else [])):
        raise ValueError(f"Expected only {test} in {folder}")
    if mutant:
        failure = case[0]
        frame = "at " + test.replace("#", ".") + "("
        stack = failure.text or ""
        if (failure.get("type") != "java.lang.AssertionError" or frame not in stack
                or any(line.startswith("Caused by: ") and not line.startswith("Caused by: java.lang.AssertionError")
                       for line in stack.splitlines())):
            raise ValueError(f"Expected assertion from {test} in {folder}")


def invoke(root, folder, test, handles):
    from run import execute

    reports = root / REPORTS["jvm"]
    if any(reports.rglob("TEST-*.xml")):
        raise ValueError("Stale mutation XML")
    step = {"name": folder.name}
    env = dict(os.environ, ANDROID_HOME=str(Path(sdk_root()).resolve()))
    cmd = command(test)[:-1] + [str(root)]
    try:
        execute(cmd, folder / "gradle.log", env, step, handles)
    except ValueError:
        if step.get("exitCode") != 1 or not folder.name.endswith("-mutant"):
            raise
    files = list(reports.rglob("TEST-*.xml"))
    if len(files) != 1:
        raise ValueError(f"Expected one fresh JUnit report, see {folder}/gradle.log")
    report = ET.parse(files[0])
    for tag in ("properties", "system-out", "system-err"):
        for node in report.getroot().findall(tag):
            report.getroot().remove(node)
    report.getroot().attrib.pop("hostname", None)
    report.write(folder / "test.xml")
    files[0].unlink()
    return step["exitCode"]


def record(folder, phase, source, content, test, code, seconds):
    check_case(folder, phase, test, code)
    return dict(name=folder.name, source=str(source), sha256=hashlib.sha256(content.encode()).hexdigest(),
                test=test, command=command(test), exitCode=code, durationSeconds=seconds,
                log=digest(folder / "gradle.log"), report=digest(folder / "test.xml"))


def run_mutations(result, step, directory, handles):
    root = directory / "mutations"
    root.mkdir()
    cases = step["cases"] = []
    step["mutationRun"] = dict(runId=result["runId"], fingerprint=result["inputFingerprint"])
    with (directory / step["log"]).open("w") as log, tempfile.TemporaryDirectory() as temp:
        project = Path(temp)
        copy_project(project)
        for name, phase, source, content, test in plan(result, project):
            folder = root / name
            folder.mkdir()
            (project / source).write_text(content)
            print(name, test, file=log, flush=True)
            start = time.monotonic()
            with claim("build", wait=True) as lock:
                code = invoke(project, folder, test, (*handles, lock))
            seconds = round(time.monotonic() - start, 3)
            cases.append(record(folder, phase, source, content, test, code, seconds))
            print(f"{name} exit {code} in {seconds}s", file=log, flush=True)


def validate_mutations(result, step, directory):
    expected = list(plan(result))
    binding = dict(runId=result["runId"], fingerprint=result["inputFingerprint"])
    if step["mutationRun"] != binding or len(step["cases"]) != len(expected):
        raise ValueError("Incomplete mutation evidence")
    for case, (name, phase, source, content, test) in zip(step["cases"], expected):
        folder = directory / "mutations" / name
        seconds = case["durationSeconds"]
        if not 0 <= seconds <= step["durationSeconds"] + 0.001 or case != record(
                folder, phase, source, content, test, case["exitCode"], seconds):
            raise ValueError(f"Changed mutation evidence for {name}")
