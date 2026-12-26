"""Read-only prerequisite checks. Run ./hermes doctor from the checkout."""

import argparse
import hashlib
import json
import os
import platform
import re
import shutil
import subprocess
import sys
import time
import uuid
from datetime import datetime, timezone
from pathlib import Path


def git(*args):
    return subprocess.check_output(["git", *args], stderr=subprocess.DEVNULL)


def snapshot():
    head = git("rev-parse", "--verify", "HEAD").decode().strip()
    base = git("merge-base", "origin/main", head).decode().strip()
    digest = hashlib.sha256()
    files = git("ls-files", "-z", "--cached", "--others", "--exclude-standard")
    for name in sorted(set(files.split(b"\0")) - {b""}):
        path = Path(os.fsdecode(name))
        digest.update(name + b"\0")
        if path.is_symlink():
            digest.update(b"link:" + os.readlink(name) + b"\0")
        if path.is_file():
            digest.update(b"x" if os.access(path, os.X_OK) else b"f")
            digest.update(hashlib.sha256(path.read_bytes()).digest())
        else:
            digest.update(b"-")
    return {"base": base, "head": head, "inputFingerprint": digest.hexdigest()}


def sdk_root():
    local = Path("local.properties")
    if local.is_file():
        for line in local.read_text().splitlines():
            key, _, value = line.partition("=")
            if key.strip() == "sdk.dir":
                return value.strip()
    return os.getenv("ANDROID_HOME") or os.getenv("ANDROID_SDK_ROOT")


def executable(path):
    return path.is_file() and os.access(path, os.X_OK)


def probe(result, name, *command, include_stderr=False):
    try:
        process = subprocess.run(command, capture_output=True, timeout=10)
        result["commands"][name] = process.returncode
    except (OSError, subprocess.TimeoutExpired):
        result["commands"][name] = None
        return ""
    finally:
        save(Path(result["report"]), result)
    if process.returncode:
        return ""
    output = process.stdout + process.stderr if include_stderr else process.stdout
    return output.decode(errors="replace").strip()


def prerequisites(result):
    host = result["lanes"]["host"]
    device = result["lanes"]["device"]
    home = os.getenv("JAVA_HOME")
    java = Path(home) / "bin/java" if home else "java"
    version = re.search(r'version "(17(?:\.[\w.+-]+)?)"', probe(result, "java", java, "-version", include_stderr=True))
    javac = Path(home) / "bin/javac" if home else "javac"
    if version and re.search(r"javac 17(?:\.|$)", probe(result, "javac", javac, "-version", include_stderr=True)):
        result["tools"]["java"] = version[1]
    else:
        host.append("Set JAVA_HOME or PATH to JDK 17")
    wrapper = Path("gradle/wrapper")
    if not (executable(Path("gradlew")) and (wrapper / "gradle-wrapper.jar").is_file()
            and (wrapper / "gradle-wrapper.properties").is_file()):
        host.append("Restore executable gradlew and Gradle wrapper files")
    result["freeBytes"] = shutil.disk_usage(".").free
    root = sdk_root()
    if not root:
        host.append("Set ANDROID_HOME or sdk.dir to the Android SDK")
        device.append("Configure the SDK to check emulator and ADB")
        return
    sdk = Path(root)
    if not (sdk / "platforms/android-36/android.jar").is_file():
        host.append("Provide SDK platform 36")
    if not executable(sdk / "build-tools/36.0.0/aapt2"):
        host.append("Provide SDK build-tools 36.0.0")
    emulator = sdk / "emulator/emulator"
    if not executable(emulator):
        device.append("Provide Android Emulator")
    elif not re.search(r"(?m)^accel:\s*0\s*$", probe(result, "acceleration", emulator, "-accel-check")):
        device.append("Check emulator acceleration with emulator -accel-check")
    abi = "arm64-v8a" if platform.machine() in ("arm64", "aarch64") else "x86_64"
    if not (sdk / "system-images/android-32/google_apis" / abi / "system.img").is_file():
        device.append(f"Provide API 32 Google APIs {abi} image")
    adb = sdk / "platform-tools/adb"
    serial = os.getenv("HERMES_DISPOSABLE_SERIAL", "")
    if not executable(adb):
        device.append("Provide SDK platform-tools/adb")
    elif not re.fullmatch(r"emulator-[0-9]+", serial):
        device.append("Set HERMES_DISPOSABLE_SERIAL to a disposable emulator-NNNN")
    elif (probe(result, "serial", adb, "-s", serial, "get-serialno") != serial
          or probe(result, "boot", adb, "-s", serial, "shell", "getprop", "sys.boot_completed") != "1"):
        device.append("Check disposable serial, boot and matching ADB loopback endpoints")
    else:
        result["device"] = serial


def save(path, result):
    temp = path.with_suffix(".tmp")
    temp.write_text(json.dumps(result, indent=2) + "\n")
    temp.replace(path)


def main():
    parser = argparse.ArgumentParser(prog="./hermes", description=__doc__)
    parser.add_argument("profile", choices=["doctor"])
    args = parser.parse_args()
    start = time.monotonic()
    run = uuid.uuid4().hex
    path = Path(".superpowers/runs") / run / "result.json"
    path.parent.mkdir(parents=True)
    result = dict(schemaVersion=1, report=str(path), runId=run, profile=args.profile, status="running",
                  startedAt=datetime.now(timezone.utc).isoformat(), requiredChecks=["host", "device", "inputs"],
                  lanes={"host": [], "device": [], "inputs": []}, commands={},
                  tools={"python": platform.python_version()}, device=None)
    save(path, result)
    checked = False
    status = "blocked"
    try:
        before = snapshot()
        result.update(before)
        prerequisites(result)
        checked = True
        if snapshot() != before:
            result["lanes"]["inputs"].append("Inputs changed during doctor. Rerun ./hermes doctor")
        if not any(result["lanes"].values()):
            status = "passed"
    except (OSError, subprocess.CalledProcessError, UnicodeError):
        result["lanes"]["inputs"].append("Check Git, origin/main history and readable checkout inputs")
    except KeyboardInterrupt:
        status = "interrupted"
    if not checked:
        for blockers in result["lanes"].values():
            if not blockers:
                blockers.append("Incomplete")
    code = {"passed": 0, "blocked": 1, "interrupted": 130}[status]
    elapsed = round(time.monotonic() - start, 3)
    result.update(status=status, exitCode=code, durationSeconds=elapsed)
    save(path, result)
    print(f"doctor {status} ({elapsed}s) • prerequisites only • no suites run")
    for lane, blockers in result["lanes"].items():
        print(lane, " | ".join(blockers) or "ready")
    print(path)
    return code


if __name__ == "__main__":
    sys.exit(main())
