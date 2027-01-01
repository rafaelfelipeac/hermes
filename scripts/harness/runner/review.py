"""Reconcile archived evidence with current checkout and policy."""

import json
import subprocess
from pathlib import Path
from xml.etree import ElementTree as ET

from changes import findings
from doctor import snapshot
from guidance import changed_paths, guidance, route
from evidence import REPORTS, check_architecture_log, device_coverage, digest, discover, translation_warnings
from smoke import validate_runtime


def require(condition, detail):
    if not condition:
        raise ValueError(detail)


def check_suite(directory, step, expected):
    actual = []
    for index in range(len(step["reports"])):
        name = f"{step['name']}-{index}.xml"
        path = directory / name
        require(digest(path) == step["reports"][name], f"Changed report {name}")
        suite = ET.parse(path).getroot()
        require(suite.tag == "testsuite" and len(suite) == int(suite.attrib["tests"]) > 0, name)
        for case in suite:
            require(case.tag == "testcase" and case.attrib["outcome"] == "passed", name)
            actual.append(case.attrib["id"])
    require(actual and sorted(actual) == expected and actual == step["executed"]
            and step["failures"] == [] and step["skips"] == [], "Incomplete execution evidence")


def validate(path, profile, required, policy, command):
    try:
        if path is None:
            path = max(Path(".superpowers/runs").glob("*/result.json"),
                       key=lambda item: item.stat().st_mtime_ns, default=None)
        require(path, "No result found")
        result = json.loads(path.read_text())
        current = snapshot()
        paths = changed_paths(current["base"])
        if paths:
            print("AGENTS.md path hints:", ", ".join(guidance(paths)) or "check task triggers")
        risky = sorted(p for p in paths if p.startswith(("scripts/", ".github/", "config/", "app/schemas/", "docs/engineering/", "docs/skills/"))
                       or p.endswith((".gradle.kts", "AGENTS.md", "hermes", "Test.kt")))
        print(f"Policy and sensitive paths ({len(risky)}):", ", ".join(risky[:8]) or "none")
        if len(risky) > 8:
            print(f"{len(risky)-8} omitted. See git diff --name-only {current['base']} and git status -uall")
        require(result["schemaVersion"] == 1 and result["runId"] == path.parent.name, "Invalid run")
        require(result["policyDigest"] == digest(policy), "Policy changed")
        require(result["profile"] == profile, f"Expected {profile}, found {result['profile']}")
        require(result["status"] == "passed" and result["exitCode"] == 0 and result["blockers"] == [],
                f"Run status {result['status']}")
        require(all(result[k] == v for k, v in current.items()), "Stale inputs")
        scope = profile
        if profile == "changed":
            selection = route(paths)
            require(result["route"] == selection, "Changed routing mismatch")
            scope = selection["scope"]
            print(f"Changed → {scope} • {selection['reason']} • integration requires a full run")
        checks = required(scope, current["base"])
        require(result["requiredChecks"] == checks == [s["name"] for s in result["steps"]],
                "Missing or unexpected checks")
        if "smoke" in checks:
            require(result["lanes"]["device"] == [], "Device prerequisites incomplete")
        require(result["discovered"] == discover(current["base"]), "Discovery changed")
        for step in result["steps"]:
            name = step["name"]
            expected = command(name, current["base"])
            require(step["command"] == expected, f"Wrong command for {name}")
            require(step["status"] == "passed" and step["exitCode"] == 0, name)
            require(step["log"] == name + ".log" and digest(path.parent / step["log"]) == step["digest"],
                    f"Missing or changed {name} log")
            if name == "schemas":
                from run import released_schemas
                require((path.parent / step["log"]).read_text() == released_schemas(), "Schema evidence mismatch")
            if name == "mutations":
                from mutations import validate_mutations
                validate_mutations(result, step, path.parent)
            if name in ("screenshots", "journeys"):
                from matrix import validate_matrix
                validate_matrix(result, step, path.parent)
            if name == "changes":
                errors, notes = findings(current["base"])
                archived = json.loads((path.parent / step["log"]).read_text())
                require(not errors and notes == step["findings"] and archived == {"errors": [], "review": notes},
                        "Changed review findings")
                for note in notes[:5]:
                    print(f"Review: {note}")
                if len(notes) > 5:
                    print(f"{len(notes)-5} omitted. See {path.parent / step['log']}")
            if name == "localization":
                require(step["warnings"] == translation_warnings((path.parent / step["log"]).read_text()),
                        "Changed translation warnings")
            if name == "architecture":
                check_architecture_log((path.parent / step["log"]).read_text())
            if name == "smoke":
                validate_runtime(step, result["device"])
            if name in REPORTS:
                check_suite(path.parent, step, result["discovered"][name])
            if name == "device":
                require(step["coverage"] == device_coverage(result["discovered"][name], step["executed"]),
                        "Invalid device coverage")
        if profile == "changed":
            require(paths == changed_paths(current["base"]), "Paths changed during review")
        require(current == snapshot(), "Inputs changed during review")
    except (OSError, ValueError, TypeError, KeyError, AttributeError, ET.ParseError, subprocess.SubprocessError) as error:
        print(f"Review failed: {error}. Rerun the {profile} profile and review its result.")
        return 1
    print(f"Review passed for {profile} only • {path}")
    return 0
