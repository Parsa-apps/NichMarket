import re, unittest
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
class AccountBrandTests(unittest.TestCase):
 def test_email_templates(self):
  for name in ('confirmation','recovery','email-change','magic-link','invite'):
   text=(ROOT/'supabase/email-templates'/f'{name}.html').read_text()
   self.assertIn('پارسا اپس',text)
   self.assertIn('{{ .TokenHash }}',text)
   self.assertIn('#token_hash=',text)
   self.assertNotIn('Supabase',text)
   self.assertIn('dir="rtl"',text)
 def test_account_web_does_not_store_access_tokens(self):
  js=(ROOT/'supabase/account-web/account.js').read_text()
  self.assertIn('history.replaceState',js)
  self.assertNotIn('localStorage',js)
  self.assertNotIn('sessionStorage',js)
  self.assertIn('/auth/v1/verify',js)
  self.assertIn('/auth/v1/user',js)
  self.assertIn('pw!==',js)
 def test_db_grants_and_rls(self):
  sql=(ROOT/'supabase/migrations/0003_ferdowsi_least_privilege.sql').read_text()
  self.assertIn('grant select on public.purchase_entitlements,public.admin_roles to authenticated',sql)
  self.assertNotIn('grant insert on public.purchase_entitlements to authenticated',sql)
  self.assertIn("('myket','bazaar')",sql)
 def test_parsa_logo_and_confirmation_in_form(self):
  s=(ROOT/'app/src/main/java/com/parsaapps/nichmarket/ui/screens/account/AccountScreen.kt').read_text()
  self.assertIn('R.drawable.parsa_apps_logo',s)
  self.assertIn('confirmation == password',s)
  self.assertIn('recoverPassword(email)',s)
  self.assertIn('حساب پارسا اپس',s)
