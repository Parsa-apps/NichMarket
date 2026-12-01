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

    def test_about_products_have_no_outbound_store_links(self):
        source = (ROOT / "app/src/main/java/com/parsaapps/nichmarket/ui/screens/about/AboutScreen.kt").read_text()
        section = source.split('SectionTitle("محصولات و پروژه‌های پارسا اپس")', 1)[1].split('SectionTitle("ارتباط با ما")', 1)[0]
        self.assertIn('ProductLink("جزیره فندقی"', section)
        self.assertIn('ProductLink("نیچ مارکت"', section)
        self.assertIn("https://myket.ir/app/com.parsaapps.amoozesh_fandoghi", section)
        self.assertIn("https://myket.ir/app/com.parsaapps.nichmarket", section)
        self.assertEqual(section.count("openWeb("), 2)
        self.assertNotIn("cafebazaar.ir", section)
        self.assertNotIn("github.com", section)


if __name__ == "__main__":
    unittest.main()
