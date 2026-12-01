"""Protect publisher identity, direct support contact and per-launch welcome UX."""
# Covers the exact 1024px publisher asset and the per-launch RTL cinematic intro.
import struct
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ABOUT = ROOT / 'app/src/main/java/com/parsaapps/nichmarket/ui/screens/about/AboutScreen.kt'
LOGO = ROOT / 'app/src/main/res/drawable-nodpi/parsa_apps_logo.png'


class PublisherIdentityTest(unittest.TestCase):
    def test_about_shows_products_and_email_support_without_social_or_github_links(self):
        text = ABOUT.read_text(encoding='utf-8')
        for value in ('farshadparsa2019@gmail.com', 'SUPPORT_EMAIL',
                      'فرشاد پارسا', 'جزیره فندقی', 'نیچ مارکت', 'به\u200cزودی',
                      'ارتباط با پشتیبانی از طریق ایمیل', 'openSupportEmail()'):
            self.assertIn(value, text)
        for forbidden in ('https://t.me/', 'https://instagram.com/', 'https://parsa-apps.github.io/',
                          'https://github.com/Parsa-apps', 'گیت‌هاب'):
            self.assertNotIn(forbidden, text)

    def test_cinematic_welcome_runs_on_each_fresh_app_launch(self):
        splash = (ROOT / 'app/src/main/java/com/parsaapps/nichmarket/MainActivity.kt').read_text(encoding='utf-8')
        typography = (ROOT / 'app/src/main/java/com/parsaapps/nichmarket/ui/theme/Type.kt').read_text(encoding='utf-8')
        nav = (ROOT / 'app/src/main/java/com/parsaapps/nichmarket/ui/navigation/AppNavGraph.kt').read_text(encoding='utf-8')
        self.assertIn('پارسا اپس ورود شما را به دنیای نیچ‌مارکت خوش آمد می‌گوید', splash)
        self.assertIn('Vazirmatn', typography)
        self.assertIn('R.font.vazirmatn_regular', typography)
        self.assertIn('R.drawable.parsa_apps_logo', splash)
        self.assertIn('mutableStateOf(true)', splash)
        self.assertIn('delay(4_600)', splash)
        self.assertNotIn('welcome_seen_v1', nav)

    def test_brand_logo_is_a_valid_png_header(self):
        data = LOGO.read_bytes()
        self.assertEqual(b'\x89PNG\r\n\x1a\n', data[:8])
        self.assertEqual(b'IHDR', data[12:16])
        self.assertEqual((1024, 1024), struct.unpack('>II', data[16:24]))


if __name__ == '__main__':
    unittest.main()
