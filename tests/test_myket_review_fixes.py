import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]


class MyketReviewFixesTest(unittest.TestCase):
    def test_app_rechecks_owned_purchases_when_resumed(self):
        source = (ROOT / "app/src/main/java/com/parsaapps/nichmarket/MainActivity.kt").read_text()
        self.assertIn("override fun onResume()", source)
        self.assertIn("Graph.billing.refreshPurchases()", source)

    def test_myket_inventory_recovers_pending_purchase(self):
        source = (ROOT / "app/src/myket/java/com/parsaapps/nichmarket/billing/MyketBillingManager.kt").read_text()
        self.assertIn("private var pendingSku: String? = null", source)
        self.assertIn("h.queryInventoryAsync(true, repository.allSkus)", source)
        self.assertIn("if (awaiting in owned)", source)
        self.assertIn("inventoryRefreshRequested = true", source)
        self.assertIn("if (retry) refreshPurchases()", source)
        self.assertIn("userStore.addPurchases(owned)", source)

    def test_about_products_link_to_the_selected_store(self):
        source = (ROOT / "app/src/main/java/com/parsaapps/nichmarket/ui/screens/about/AboutScreen.kt").read_text()
        self.assertIn('ProductLink("جزیره فندقی"', source)
        self.assertIn('ProductLink("نیچ مارکت"', source)
        self.assertIn("openWeb(BuildConfig.FANDOGHI_STORE_URL)", source)
        self.assertIn("openWeb(BuildConfig.NICHMARKET_STORE_URL)", source)
        self.assertEqual(source.count("openWeb("), 3)
        self.assertNotIn("myket.ir", source)
        self.assertNotIn("cafebazaar.ir", source)
        gradle = (ROOT / "app/build.gradle.kts").read_text()
        myket = gradle.split('create("myket")', 1)[1].split('create("bazaar")', 1)[0]
        bazaar = gradle.split('create("bazaar")', 1)[1].split('signingConfigs', 1)[0]
        self.assertIn("https://myket.ir/app/com.parsaapps.amoozesh_fandoghi", myket)
        self.assertIn("https://myket.ir/app/com.parsaapps.nichmarket", myket)
        self.assertNotIn("cafebazaar.ir", myket)
        self.assertIn("https://cafebazaar.ir/app/com.parsaapps.amoozesh_fandoghi", bazaar)
        self.assertIn("https://cafebazaar.ir/app/com.parsaapps.nichmarket.bazaar", bazaar)
        self.assertNotIn("myket.ir", bazaar)
        self.assertNotIn("github.com", source)

    def test_about_screen_keeps_email_support_but_removes_social_links(self):
        source = (ROOT / "app/src/main/java/com/parsaapps/nichmarket/ui/screens/about/AboutScreen.kt").read_text()
        self.assertIn('SectionTitle("پشتیبانی")', source)
        self.assertIn('mailto:$SUPPORT_EMAIL', source)
        self.assertIn('Text("ارتباط با پشتیبانی از طریق ایمیل")', source)
        for forbidden in ("t.me/", "instagram.com", "TELEGRAM", "INSTAGRAM", "ارتباط با ما"):
            self.assertNotIn(forbidden, source)


if __name__ == "__main__":
    unittest.main()
