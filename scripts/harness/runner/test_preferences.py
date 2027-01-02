import struct
import unittest

from preferences import PreferencesJourney, brightness, history, localized_settings, verify_launch
from smoke import PACKAGE, home_visible
from test_personal_records import screen


class PreferencesTest(unittest.TestCase):
    def test_locale_recreation_must_settle(self):
        create = "wm_on_create_called: [1,com.rafaelfelipeac.hermes.features.app.MainActivity,performCreate]\n"
        self.assertEqual(verify_launch(create), 1)
        self.assertEqual(verify_launch(create * 2), 2)
        with self.assertRaises(ValueError):
            verify_launch(create * 3)
        with self.assertRaises(ValueError):
            verify_launch(create.replace("MainActivity", "OtherActivity"))

    def test_localized_home_does_not_change_smoke_default(self):
        xml = f'<hierarchy><node package="{PACKAGE}" selected="true" text="Início"/></hierarchy>'
        self.assertFalse(home_visible(xml))
        self.assertTrue(home_visible(xml, "Início"))
        self.assertFalse(home_visible(xml.replace("true", "false"), "Início"))
        self.assertFalse(home_visible(xml.replace(PACKAGE, "other"), "Início"))

    def test_brightness_ignores_alpha_and_screen_edges(self):
        header = struct.pack("<4I", 128, 128, 1, 0)
        frame = bytearray(header + bytes([255] * 4) * (128 * 128))
        self.assertEqual(brightness(frame), 255)
        for y in range(32, 96):
            offset = 16 + 4 * (128 * y + 32)
            frame[offset:offset + 256] = bytes([10, 20, 30, 255]) * 64
        self.assertEqual(brightness(frame), 20)
        with self.assertRaises(ValueError):
            brightness(frame[:-1])

    def test_settings_require_both_persisted_values(self):
        labels = ("Configurações", "Tema", "Idioma", "Português (Brasil)")
        self.assertTrue(localized_settings(*screen(labels, ("Escuro",))))
        self.assertFalse(localized_settings(*screen(labels, ("Usar padrão do sistema",))))

    def test_localized_changes_are_unique_and_paired(self):
        title = ("Registro de Atividades",)
        language = ("Você mudou o idioma.", 'De "Sistema" para "Português (Brasil)".')
        theme = ("Você mudou o tema.", 'De "Sistema" para "Escuro".')
        self.assertTrue(history(*screen(title, language, theme)))
        self.assertFalse(history(*screen(title, language, theme, theme)))
        self.assertFalse(history(*screen(title, language, (theme[0], language[1]))))
        self.assertFalse(history(*screen(("Activity Log",), language, theme)))
        self.assertFalse(history(*screen(title, language, theme, ("You changed the theme.",))))


class BrowseScrollTest(unittest.TestCase):
    def frame(self, top, targets=0):
        ui, _ = screen(("Atividades",), ("Configurações",) * targets)
        ui["Atividades"][0].set("bounds", f"[147,{top}][320,{top + 53}]")
        return ui

    def driver(self, *frames):
        actions = []
        captures = iter([screen(("Explorar",))[0], *frames])

        class Driver(PreferencesJourney):
            def __init__(self):
                self.events = []

            def wait(self, stage, predicate):
                for ui in captures:
                    if predicate(ui, ""):
                        return ui
                raise ValueError(f"Timed out waiting for {stage}")

            def tap_node(self, node):
                actions.append(node.get("text"))

            def call(self, *args):
                actions.append(args[2])

            def record(self, message):
                self.events.append(message)

        return Driver(), actions

    def test_tap_visible_settings_without_overscrolling(self):
        for frames, swipes in [([self.frame(791, 1)], 0), ([self.frame(1585), self.frame(791, 1)], 1)]:
            driver, actions = self.driver(*frames)
            driver.settings("Explorar", "Atividades", "Configurações")
            self.assertEqual(actions, ["Explorar"] + ["swipe"] * swipes + ["Configurações"])

    def test_partial_scroll_advances_to_the_localized_target(self):
        driver, actions = self.driver(self.frame(1585), self.frame(1226), self.frame(791, 1))
        driver.settings("Explorar", "Atividades", "Configurações")
        self.assertEqual(actions, ["Explorar", "swipe", "swipe", "Configurações"])
        self.assertEqual(driver.events, ["Scroll to Configurações from Atividades at y=1585",
                                         "Scroll to Configurações from Atividades at y=1226"])

    def test_missing_or_ambiguous_target_never_causes_blind_swipes(self):
        for frames, swipes in [
            ([self.frame(1585), self.frame(1585), self.frame(1600)], 1),
            ([self.frame(1585), {}, screen(("Atividades", "Atividades"))[0]], 1),
            ([self.frame(1585), self.frame(1226, 2)], 1),
            ([self.frame(1585), self.frame(1226), self.frame(791)], 2),
        ]:
            driver, actions = self.driver(*frames)
            with self.assertRaisesRegex(ValueError, "Timed out waiting for Configurações"):
                driver.settings("Explorar", "Atividades", "Configurações")
            self.assertEqual(actions, ["Explorar"] + ["swipe"] * swipes)
