"""Hermes Kotlin discovery and fresh JUnit evidence for the current Android variants."""

import hashlib
import re
import xml.etree.ElementTree as ET
from collections import Counter
from pathlib import Path

from doctor import git

ARCHITECTURE = Path("scripts/harness/architecture")
SOURCES = {
    "jvm": Path("app/src/test"),
    "device": Path("app/src/androidTest"),
    "architecture": ARCHITECTURE / "src/test",
}
REPORTS = {
    "architecture": ARCHITECTURE / "build/test-results/test",
    "jvm": Path("app/build/test-results/testDebugUnitTest"),
    "device": Path("app/build/outputs/androidTest-results/connected/debug"),
}


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def ids(source):
    if re.search(r"@(Ignore|Disabled|EnabledIf|DisabledIf)\b", source):
        raise ValueError("Disabled tests require review")
    methods = re.findall(r"@Test\b(?:\s+@Suppress\([^)]*\))?\s+fun (\w+)\(", source)
    if len(methods) != len(re.findall(r"@Test\b", source)):
        raise ValueError("Unrecognized test declaration")
    if not methods:
        return []
    package = re.search(r"(?m)^package ([\w.]+)", source)
    classes = re.findall(r"(?m)^(?:internal )?class (\w+Test)\b", source)
    if not package or len(classes) != 1:
        raise ValueError("Unrecognized test class")
    return [f"{package[1]}.{classes[0]}#{method}" for method in methods]


def discover(base):
    roots = (Path("app/src/main"), SOURCES["jvm"], SOURCES["device"])
    for path in sorted(Path("app/src").rglob("*")):
        if path.suffix in {".kt", ".java"} and not any(path.is_relative_to(root) for root in roots):
            raise ValueError(f"Unverified source tree: {path}")

    lanes = {}
    for lane, root in SOURCES.items():
        found = []
        if any(root.rglob("*.java")):
            raise ValueError("Java test discovery requires a policy update")
        for path in root.rglob("*.kt"):
            found.extend(ids(path.read_text()))
        if not found or len(found) != len(set(found)):
            raise ValueError(f"Empty or duplicate {lane} discovery")
        previous = set()
        for path in git("ls-tree", "-r", "--name-only", base, "--", str(root)).decode().splitlines():
            if path.endswith(".kt"):
                previous.update(ids(git("show", f"{base}:{path}").decode()))
        missing = previous - set(found)
        if missing:
            raise ValueError(f"Removed test requires review: {min(missing)}")
        lanes[lane] = sorted(found)
    return lanes


def translation_warnings(log):
    if not re.search(r"(?m)^Localization passed for [1-9]\d* keys across [1-9]\d* locales$", log):
        raise ValueError("Missing localization evidence")
    return [line for line in log.splitlines() if line.startswith("Review translation:")]


def check_architecture_log(log):
    if not re.search(r"(?m)^Hermes architecture passed for [1-9]\d* debug classes$", log):
        raise ValueError("Missing architecture scan evidence")
    if not re.search(r"(?m)^Hermes UI policy passed for [1-9]\d* Kotlin files$", log):
        raise ValueError("Missing UI policy evidence")


def stamps(lane):
    return {p: (p.stat().st_mtime_ns, p.stat().st_ino) for p in REPORTS[lane].rglob("TEST-*.xml")}


def device_coverage(expected, executed):
    workflow = Path(".github/workflows/build-and-lint.yml").read_text()
    selection, = re.findall(r"RunnerArguments\.class=([^\s]+)", workflow)
    migrations = selection.split(",")
    suites = sorted({test.split("#")[0] for test in expected})
    if not set(migrations) < set(suites):
        raise ValueError("Unfiltered discovery must include and extend the migration filter")
    wanted, actual = Counter(expected), Counter(executed)
    return dict(migrationSuites=migrations, suites=suites,
                missing=sorted((wanted - actual).elements()),
                unexpected=sorted((actual - wanted).elements()))


def collect(lane, before, expected, directory, step, *, filtered=False):
    executed, failures, skips = [], [], []
    step.update(executed=executed, failures=failures, skips=skips, reports={})
    invalid_totals = False
    for path, stamp in sorted(stamps(lane).items()):
        if before.get(path) == stamp:
            raise ValueError(f"Stale {lane} XML")
        suite = ET.parse(path).getroot()
        cases = suite.findall(".//testcase")
        if suite.tag not in ("testsuite", "testsuites") or not cases or int(suite.get("tests", "-1")) != len(cases):
            raise ValueError(f"Invalid {lane} suite")
        clean = ET.Element("testsuite", tests=str(len(cases)))
        for case in cases:
            test = case.attrib["classname"] + "#" + case.attrib["name"]
            executed.append(test)
            outcome = "passed"
            if case.find("skipped") is not None:
                skips.append(test)
                outcome = "skipped"
            fault = case.find("failure")
            if fault is None:
                fault = case.find("error")
            if fault is not None:
                failures.append(test)
                frame = re.search(r"\bat " + re.escape(case.attrib["classname"]) + r"\.[^(\n]+\((\w+\.kt:\d+)\)",
                                  fault.text or "")
                if frame:
                    step.setdefault("locations", {})[test] = frame[1]
                outcome = "failed"
            ET.SubElement(clean, "testcase", id=test, outcome=outcome)
        target = directory / f"{lane}-{len(step['reports'])}.xml"
        ET.ElementTree(clean).write(target)
        step["reports"][target.name] = digest(target)
        if any(int(suite.get(k, 0)) for k in ("failures", "errors", "skipped")):
            invalid_totals = True
    if lane == "device" and not filtered:
        step["coverage"] = device_coverage(expected, executed)
    if invalid_totals or not executed or sorted(executed) != expected or failures or skips:
        raise ValueError(f"{lane} expected {len(expected)} IDs, got {len(executed)}, "
                         f"{len(failures)} failures, {len(skips)} skips")
