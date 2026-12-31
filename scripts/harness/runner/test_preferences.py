import struct
import unittest

from preferences import brightness, history, localized_settings, verify_launch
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
