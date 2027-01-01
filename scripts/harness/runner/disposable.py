"""Boot a private, single-use journey AVD while the primary emulator remains leased."""

import subprocess
import tempfile
import time
import uuid
from contextlib import contextmanager
from pathlib import Path

from doctor import sdk_root
from leases import claim
from smoke import lease


CONFIG = """abi.type = arm64-v8a
hw.cpu.arch = arm64
hw.cpu.ncore = 2
hw.ramSize = 2048
hw.lcd.width = 1080
hw.lcd.height = 1920
hw.lcd.density = 420
hw.keyboard = yes
hw.gpu.enabled = yes
image.sysdir.1 = system-images/android-32/google_apis/arm64-v8a/
tag.id = google_apis
tag.display = Google APIs
disk.dataPartition.size = 6442450944
"""


def journey_serial(primary):
    return "emulator-5584" if primary != "emulator-5584" else "emulator-5582"


@contextmanager
def fresh_avd(directory, primary, handles):
    from run import device_environment

    env = device_environment(primary)
    serial = journey_serial(primary)
    port = serial.split("-")[1]
    sdk = Path(sdk_root())
    adb = [sdk / "platform-tools/adb", "-s", serial]

    def call(*args):
        return subprocess.check_output([*adb, *args], timeout=15, text=True, stderr=subprocess.DEVNULL).strip()

    with claim(serial) as lock, lease(serial), tempfile.TemporaryDirectory() as temp:
        name = "Hermes" + uuid.uuid4().hex
        avd = Path(temp) / (name + ".avd")
        avd.mkdir()
        (avd / "config.ini").write_text(f"AvdId = {name}\n" + CONFIG)
        (Path(temp) / (name + ".ini")).write_text(f"path={avd}\ntarget=android-32\n")
        env.update(ANDROID_AVD_HOME=temp, ANDROID_SERIAL=serial, HERMES_DISPOSABLE_SERIAL=serial)
        command = [sdk / "emulator/emulator", "-avd", name, "-port", port, "-no-window", "-no-audio",
                   "-no-snapshot", "-gpu", "swiftshader", "-no-boot-anim", "-no-metrics"]
        with (directory / "boot.log").open("w") as log:
            process = subprocess.Popen(command, env=env, stdout=log, stderr=subprocess.STDOUT,
                                       pass_fds=(*handles, lock))
            try:
                for _ in range(100):
                    if process.poll() is not None:
                        raise ValueError(f"Emulator exited. See {directory}/boot.log")
                    try:
                        if call("shell", "getprop", "sys.boot_completed") == "1":
                            break
                    except subprocess.CalledProcessError:
                        pass
                    time.sleep(2)
                else:
                    raise ValueError("Journey AVD did not boot")
                if call("emu", "avd", "name").partition("\n")[0] != name:
                    raise ValueError("Unexpected journey emulator")
                try:
                    call("shell", "svc", "bluetooth", "disable")
                except subprocess.CalledProcessError:
                    call("shell", "settings", "put", "global", "bluetooth_on", "0")
                call("shell", "svc", "power", "stayon", "true")
                call("shell", "wm", "dismiss-keyguard")
                for scale in ("window_animation_scale", "transition_animation_scale", "animator_duration_scale"):
                    call("shell", "settings", "put", "global", scale, "0")
                yield env, (*handles, lock)
            finally:
                process.terminate()
                try:
                    process.wait(timeout=30)
                except subprocess.TimeoutExpired:
                    process.kill()
                    process.wait()
        for _ in range(10):
            try:
                device_environment(primary)
                return
            except ValueError:
                time.sleep(1)
        device_environment(primary)
