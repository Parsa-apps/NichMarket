"""Protect the official publisher details embedded in the offline About page."""
# Covers the exact 1024px publisher asset and the one-time RTL welcome intro.
import struct
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ABOUT = ROOT / 'app/src/main/java/com/parsaapps/nichmarket/ui/screens/about/AboutScreen.kt'
LOGO = ROOT / 'app/src/main/res/drawable-nodpi/parsa_apps_logo.png'


class PublisherIdentityTest(unittest.TestCase):
    def test_about_shows_products_without_exposing_email_or_github(self):
        text = ABOUT.read_text(encoding='utf-8')
        for value in ('https://parsa-apps.github.io/', 'farshadparsa2019@gmail.com',
                      'https://t.me/Parsaappsadmin', 'https://instagram.com/parsa_apps',
                      'فرشاد پارسا', 'جزیره فندقی', 'نیچ مارکت', 'به\u200cزودی',
                      'ارتباط از طریق ایمیل'):
            self.assertIn(value, text)
        self.assertNotIn('https://github.com/Parsa-apps', text)
        self.assertNotIn('Text(EMAIL', text)
        self.assertNotIn('کپی ایمیل', text)
        self.assertNotIn('گیت‌هاب', text)

    def test_cinematic_welcome_uses_persian_copy_and_bundled_font(self):
        splash = (ROOT / 'app/src/main/java/com/parsaapps/nichmarket/ui/navigation/CinematicWelcomeScreen.kt').read_text(encoding='utf-8')
        typography = (ROOT / 'app/src/main/java/com/parsaapps/nichmarket/ui/theme/Type.kt').read_text(encoding='utf-8')
        self.assertIn('پارسا اپس ورود شما را به دنیای نیچ‌مارکت خوش آمد می‌گوید', splash)
        self.assertIn('Vazirmatn', typography)
        self.assertIn('R.font.vazirmatn_regular', typography)
        self.assertIn('R.drawable.parsa_apps_logo', splash)
        self.assertIn('welcome_seen_v1', (ROOT / 'app/src/main/java/com/parsaapps/nichmarket/ui/navigation/AppNavGraph.kt').read_text(encoding='utf-8'))

    def test_brand_logo_is_a_valid_png_header(self):
        data = LOGO.read_bytes()
        self.assertEqual(b'\x89PNG\r\n\x1a\n', data[:8])
        self.assertEqual(b'IHDR', data[12:16])
        self.assertEqual((1024, 1024), struct.unpack('>II', data[16:24]))


if __name__ == '__main__':
    unittest.main()
