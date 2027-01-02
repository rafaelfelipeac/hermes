"""Runtime proof for the disposable API 32 English emulator."""

import fcntl
import os
import re
import subprocess
import tempfile
import time
from contextlib import contextmanager
from pathlib import Path
from xml.etree import ElementTree as ET

from doctor import sdk_root
from evidence import digest

APK = Path("app/build/outputs/apk/debug/app-debug.apk")
PACKAGE = "com.rafaelfelipeac.hermes.dev"
COMPONENT = PACKAGE + "/com.rafaelfelipeac.hermes.features.app.MainActivity"


@contextmanager
def lease(serial):
    lock = Path(tempfile.gettempdir()) / f"hermes-{os.getuid()}-{serial}.lock"
    with lock.open("a") as handle:
        try:
            fcntl.flock(handle, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except BlockingIOError:
            raise ValueError(f"Disposable emulator {serial} already in use")
        yield


def home_visible(output, label="Home"):
    xml, end, _ = output.partition("</hierarchy>")
    if not end:
        return False
    nodes = ET.fromstring(xml + end).iter("node")
    for tab in nodes:
        if tab.get("package") == PACKAGE and tab.get("selected") == "true":
            return any(child.get("package") == PACKAGE and label in (child.get("text"), child.get("content-desc"))
                       for child in tab.iter("node"))
    return False


def validate_runtime(step, serial, *, apk=APK):
    proof = step["runtime"]
    if not (re.fullmatch(r"emulator-\d+", serial) and proof["serial"] == serial
            and proof["builtSha256"] == proof["installedSha256"] == digest(apk)
            and proof["activity"] == COMPONENT and proof["selectedTab"] == "Home"):
        raise ValueError("Invalid smoke evidence or changed debug APK")


def smoke(step, serial, log, sanitize, *, apk=APK):
    adb = Path(sdk_root()) / "platform-tools/adb"
    proof = step["runtime"] = {"serial": serial, "builtSha256": digest(apk)}

    def call(*args, timeout=30):
        proc = subprocess.run([adb, "-s", serial, *args], capture_output=True, text=True,
                              errors="replace", timeout=timeout)
        if not proc.returncode:
            return proc.stdout.strip()
        if args[0] != "pull":
            raise ValueError(f"ADB {args[0]} failed ({proc.returncode}): {proc.stderr or proc.stdout}")
        try:
            state = call("get-state", timeout=5)
        except (OSError, ValueError, subprocess.SubprocessError) as error:
            state = str(error).strip()
        details = "\n".join(part.strip() for part in (proc.stderr, proc.stdout) if part.strip())
        message = f"ADB pull failed ({proc.returncode}). State after pull: {state}\n{details}"
        raise ValueError(sanitize(message.rstrip()))

    try:
        if call("shell", "getprop", "ro.build.version.sdk") != "32":
            raise ValueError("Smoke requires a running API 32 emulator")
        install = call("install", "-r", str(apk), timeout=120)
        if "Success" not in install.splitlines():
            raise ValueError(f"Debug APK install failed: {install}")
        path = call("shell", "pm", "path", PACKAGE)
        if not re.fullmatch(r"package:/data/app/\S+/base\.apk", path):
            raise ValueError("Expected one installed debug base APK")
        with tempfile.TemporaryDirectory() as temp:
            installed = Path(temp) / "base.apk"
            call("pull", path.removeprefix("package:"), str(installed), timeout=120)
            proof["installedSha256"] = digest(installed)
        if proof["builtSha256"] != proof["installedSha256"]:
            raise ValueError("Installed APK differs from built debug APK")
        launch = call("shell", "am", "start", "-S", "-W", "-n", COMPONENT)
        if "Status: ok" not in launch.splitlines() or f"Activity: {COMPONENT}" not in launch.splitlines():
            raise ValueError(f"Debug launch failed: {launch}")
        proof["activity"] = COMPONENT
        for _ in range(5):
            if home_visible(call("exec-out", "uiautomator", "dump", "/dev/tty")):
                proof["selectedTab"] = "Home"
                validate_runtime(step, serial, apk=apk)
                return
            time.sleep(1)
        raise ValueError("Expected selected Home tab in debug app after launch")
    except (OSError, ValueError, ET.ParseError, subprocess.SubprocessError) as error:
        try:
            crash = call("logcat", "-b", "crash", "-d", timeout=10)
        except (OSError, ValueError, subprocess.SubprocessError) as failure:
            crash = f"Crash buffer unavailable: {failure}"
        with log.open("a") as stream:
            stream.write(sanitize(f"\n{error}\n{crash or 'Crash buffer empty'}\n"))
        step["exitCode"] = 1
        raise
