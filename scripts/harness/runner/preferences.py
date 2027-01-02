"""Exercise Brazilian Portuguese and dark mode on a fresh English API 32 AVD."""

import re
import statistics
import struct
import subprocess
from xml.etree import ElementTree as ET

from run import ERRORS
from smoke import COMPONENT, PACKAGE
from workout import Journey, exact_history, row_contains, run_journey


DARK_MAX = 80
LIGHT_MIN = 180


def verify_launch(events):
    activity = COMPONENT.split("/")[1]
    count = sum("wm_on_create_called" in line and activity in line for line in events.splitlines())
    if count not in (1, 2):
        raise ValueError(f"Expected launch and at most one locale recreation, observed {count} creates")
    return count


def brightness(frame):
    if len(frame) < 16:
        raise ValueError("Missing screencap header")
    width, height, pixel_format, _ = struct.unpack_from("<4I", frame)
    if min(width, height) < 4 or pixel_format != 1 or len(frame) != 16 + width * height * 4:
        raise ValueError("Expected an RGBA8888 screencap")
    samples = []
    for y in range(height // 4, 3 * height // 4, 32):
        for x in range(width // 4, 3 * width // 4, 32):
            offset = 16 + 4 * (y * width + x)
            samples.append(sum(frame[offset:offset + 3]) // 3)
    return statistics.median(samples)


def localized_settings(ui, _):
    return {"Configurações", "Tema", "Escuro", "Idioma", "Português (Brasil)"} <= ui.keys()


def history(ui, xml):
    theme = "Você mudou o tema."
    language = "Você mudou o idioma."
    root = ET.fromstring(xml)
    return (exact_history(ui, root, {theme: 1, language: 1}, "Registro de Atividades", ("Você ", "You "))
            and row_contains(root, theme, 'De "Sistema" para "Escuro".')
            and row_contains(root, language, 'De "Sistema" para "Português (Brasil)".'))


class PreferencesJourney(Journey):
    def check_theme(self, stage, dark):
        frame = subprocess.check_output([*self.adb, "exec-out", "screencap"], timeout=30)
        value = brightness(frame)
        with (self.directory / "brightness.log").open("a") as log:
            print(stage, value, file=log)
        if (dark and value > DARK_MAX) or (not dark and value < LIGHT_MIN):
            raise ValueError(f"Unexpected brightness at {stage}: {value}")
        self.record(stage)

    def settings(self, browse, activities, title):
        swipe_tops = []

        def visible(ui, _):
            if title in ui:
                return len(ui[title]) == 1
            if len(ui.get(activities, [])) != 1 or len(swipe_tops) >= 2:
                return False
            _, top, _, _ = map(int, re.findall(r"-?\d+", ui[activities][0].get("bounds", "")))
            if not swipe_tops or top < swipe_tops[-1]:
                swipe_tops.append(top)
                self.record(f"Scroll to {title} from {activities} at y={top}")
                self.call("shell", "input", "swipe", "540", "1540", "540", "380", "200")
            return False

        self.tap(browse)
        ui = self.wait("browse", lambda ui, _: len(ui.get(activities, [])) == 1)
        if not visible(ui, None):
            ui = self.wait(title, visible)
        self.tap_node(ui[title][0])

    def select_dark_theme(self):
        self.settings("Browse", "Activities", "Settings")
        ui = self.wait("defaults", lambda ui, _: len(ui.get("Uses system default", [])) == 2)
        self.check_theme("light", False)
        self.tap_node(ui["Uses system default"][0])
        self.tap("Dark")
        self.tap("Back")
        self.wait("theme", lambda ui, _: "Dark" in ui and "Language" in ui)
        self.check_theme("dark", True)

    def run(self):
        self.select_dark_theme()
        self.tap("Uses system default")
        pid = self.call("shell", "pidof", PACKAGE)
        self.tap("Portuguese (Brazil)")
        self.wait("localized", lambda ui, _: "Idioma" in ui and "Português (Brasil)" in ui)
        self.tap("Voltar")
        self.wait("applied", localized_settings)
        if not pid.isdigit() or self.call("shell", "pidof", PACKAGE) != pid:
            raise ValueError("Unexpected process change during language selection")
        self.restart("Início", "Nada planejado ainda.")
        self.settings("Explorar", "Atividades", "Configurações")
        self.wait("persisted", localized_settings)
        self.check_theme("dark-after-restart", True)
        self.tap("Voltar")
        self.tap("Atividades")
        self.wait("history", history)
        current = self.call("shell", "pidof", PACKAGE)
        events = self.call("logcat", "-b", "events", "--pid=" + current, "-d", "-v", "threadtime")
        (self.directory / "lifecycle.log").write_text(events)
        self.record(f"MainActivity creates: {verify_launch(events)}")


if __name__ == "__main__":
    try:
        run_journey("preferences", PreferencesJourney)
    except ERRORS as error:
        raise SystemExit(f"Preferences journey failed. {error}")
