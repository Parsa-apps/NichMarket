import unittest
from pathlib import Path
import xml.etree.ElementTree as ET
ROOT=Path(__file__).resolve().parents[1]
A='{http://schemas.android.com/apk/res/android}'
class ReturnToAppTest(unittest.TestCase):
 def test_browsable_exact_route(self):
  root=ET.parse(ROOT/'app/src/main/AndroidManifest.xml').getroot()
  activity=root.find('./application/activity')
  self.assertEqual(activity.attrib[A+'launchMode'],'singleTop')
  filters=activity.findall('intent-filter')
  route=next(f for f in filters if f.find('data') is not None)
  self.assertEqual(route.find('data').attrib,{A+'scheme':'nichmarket',A+'host':'account',A+'path':'/login'})
  self.assertIn('android.intent.category.BROWSABLE',[x.attrib[A+'name'] for x in route.findall('category')])
 def test_native_link_ignores_tokens_and_routes_login(self):
  base=ROOT/'app/src/main/java/com/parsaapps/nichmarket'
  activity=(base/'MainActivity.kt').read_text()
  nav=(base/'ui/navigation/AppNavGraph.kt').read_text()
  account=(base/'ui/screens/account/AccountScreen.kt').read_text()
  self.assertIn('uri.query == null && uri.fragment == null',activity)
  self.assertIn('handleAccountLink(intent)',activity)
  self.assertIn('override fun onNewIntent',activity)
  self.assertIn('showWelcome && accountLoginRequest == 0',activity)
  self.assertIn('navController.navigate(Routes.ACCOUNT)',nav)
  self.assertIn('registerMode = false',account)
  self.assertIn('recoveryMode = false',account)
 def test_website_fallback_initially_hidden_until_flow_is_known(self):
  html=(ROOT/'supabase/account-web/index.html').read_text()
  self.assertIn('id="next-step" hidden',html)
  self.assertIn('ورود به نیچ‌مارکت',html)
  self.assertIn('https://parsa-apps.ir/#projects',html)
