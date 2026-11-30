# راه‌اندازی بک‌اند رایگان نیچ‌مارکت

## وضعیت فعلی پروژه

- پروژه Supabase ساخته شده و فعلاً روی پلن Free نگه داشته می‌شود.
- مالک پروژه گزارش کرده هر دو migration با پیام `Success. No rows returned` اجرا شده‌اند. این پیام برای دستورهای DDL طبیعی است؛ بااین‌حال برای اطمینان از وجود جدول‌ها، policyها، bucket و functionها، بخش «راستی‌آزمایی» را اجرا کنید.
- ثبت‌نام ایمیلی آزمایش شده و کاربر در Authentication → Users دیده شده است. این فقط ایجاد حساب را ثابت می‌کند، نه تحویل موفق ایمیل به همه کاربران عمومی یا کارکرد کامل بازیابی رمز.
- هیچ دامنه یا سرویس SMTP پولی خریداری/فعال نمی‌شود. SMTP حرفه‌ای و ارسال عمومی ایمیل‌ها به مرحله آماده‌سازی انتشار موکول است.
- قالب‌های HTML برند Parsa Apps در GitHub موجودند، اما هنوز خودکار به تنظیمات Supabase منتقل نشده‌اند.
- تمام تغییرات اپ در شاخه `integration/complete-professional-build` انجام می‌شود؛ شاخه `main` و نسخه منتشرشده دست‌نخورده می‌مانند.

## 1) اطلاعات اتصال پروژه

از Supabase Dashboard → Project Settings → API این دو مقدار را بردارید:

- Project URL
- Publishable key (یا anon key قدیمی)

در GitHub مخزن → Settings → Secrets and variables → Actions این دو Secret را تنظیم کنید:

- `SUPABASE_URL`: آدرس HTTPS پروژه
- `SUPABASE_ANON_KEY`: کلید عمومی Publishable/anon

این کلید عمومی برای کلاینت است و فقط همراه RLS امن محسوب می‌شود. هرگز `service_role`، کلید `sb_secret_...` یا رمز دیتابیس را در اپ، BuildConfig، فایل env عمومی، GitHub Actions مربوط به APK یا مخزن قرار ندهید.

## 2) Migrationها

این مرحله برای پروژه‌ای است که هنوز schema را دریافت نکرده است. چون migrationها قبلاً توسط مالک اجرا شده‌اند، آن‌ها را بی‌دلیل دوباره اجرا نکنید؛ ابتدا بخش راستی‌آزمایی را انجام دهید.

اگر پروژه تازه‌ای ساخته شد یا migration اجرا نشده بود:

1. Supabase → SQL Editor → New query.
2. محتوای `migrations/0001_initial_schema.sql` را اجرا کنید.
3. سپس محتوای `migrations/0002_storage_and_publish.sql` را اجرا کنید.
4. خطای SQL را نادیده نگیرید؛ صرف دیدن صفحه سبز یا پیام موفقیت را جایگزین بررسی خروجی و schema نکنید.

## 3) راستی‌آزمایی ساختار دیتابیس

در SQL Editor اجرا کنید:

```sql
select table_schema, table_name
from information_schema.tables
where table_schema = 'public'
  and table_name in (
    'profiles',
    'question_bank_releases',
    'bookmarks',
    'exam_attempts',
    'purchase_entitlements',
    'admin_roles'
  )
order by table_name;

select schemaname, tablename, rowsecurity
from pg_tables
where schemaname = 'public'
  and tablename in (
    'profiles',
    'question_bank_releases',
    'bookmarks',
    'exam_attempts',
    'purchase_entitlements',
    'admin_roles'
  )
order by tablename;

select id, name, public
from storage.buckets
where id = 'question-banks';

select routine_schema, routine_name
from information_schema.routines
where routine_schema = 'public'
  and routine_name in ('is_admin', 'publish_question_bank_release')
order by routine_name;
```

باید شش جدول، فعال بودن RLS روی همه آن‌ها، bucket خصوصی `question-banks` و دو function بالا را ببینید. اگر هر موردی غایب بود، قبل از استفاده عمومی علت را بررسی کنید؛ migration را کورکورانه تکرار نکنید.

## 4) تنظیمات Authentication در حالت رایگان

1. Supabase → Authentication → Providers → Email را فعال نگه دارید.
2. در Authentication → URL Configuration، فقط آدرس‌های بازگشت واقعی و تحت کنترل خودتان را ثبت کنید. مسیر Deep Link اندروید باید پیش از فعال‌سازی بازیابی رمز در نسخه عمومی، در اپ و داشبورد با هم تست شود.
3. فعلاً هیچ SMTP پولی یا دامنه‌ای اضافه نکنید.
4. ارسال‌کننده پیش‌فرض Supabase محدودیت نرخ و گیرندگان دارد و برای تحویل قابل‌اتکا به کاربران عمومی طراحی نشده است. بنابراین این وضعیت را فقط برای توسعه و تست حساب‌ها در نظر بگیرید.
5. تست ثبت‌نام و مشاهده کاربر در Auth به‌تنهایی اثبات نمی‌کند که ایمیل تأیید یا بازیابی به همه آدرس‌ها تحویل می‌شود. بازیابی رمز و بازگشت به اپ هنوز باید end-to-end تست شود.

## 5) سیاست بدون هزینه برای ایمیل‌های Parsa Apps

در این مرحله هیچ خریدی انجام نمی‌دهیم:

- دامنه جدید نخرید.
- سرویس SMTP پولی فعال نکنید.
- آدرس جعلی مثل `no-reply@YOUR-DOMAIN` را به‌عنوان فرستنده واقعی وارد نکنید.
- نام نمایشی `Parsa Apps` در قالب HTML به‌تنهایی نام فرستنده واقعی ایمیل را تعیین نمی‌کند.
- تا وقتی دامنه تحت مالکیت شما با SPF/DKIM (و در صورت پشتیبانی DMARC) احراز نشده و SMTP معتبر پیکربندی نشده، تحویل ایمیل با From اختصاصی Parsa Apps به کاربران عمومی تضمین‌شدنی نیست.

وقتی زمان انتشار عمومی رسید، دامنه و سرویس SMTP رایگانِ واجد شرایط آن زمان را بررسی می‌کنیم. رایگان بودن پلن SMTP لزوماً به معنی رایگان بودن دامنه یا امکان ارسال از Gmail نیست.

## 6) قالب‌های HTML برندشده (برای مرحله بعد)

فایل‌ها در `supabase/email-templates/` هستند:

- `confirmation.html`: تأیید ثبت‌نام
- `recovery.html`: بازیابی رمز
- `magic-link.html`: ورود با لینک یک‌بارمصرف
- `invite.html`: دعوت کاربر
- `email-change.html`: تأیید تغییر ایمیل

این فایل‌ها فقط در مخزن ذخیره شده‌اند. هنگام آماده‌سازی ارسال ایمیل واقعی، محتوای هر فایل را دستی در Supabase Dashboard → Authentication → Email Templates در قالب متناظر کپی کنید و موضوع فارسی مناسب را تنظیم کنید. متغیر `{{ .ConfirmationURL }}` باید بدون تغییر باقی بماند. پس از ذخیره، هر جریان را با ایمیل آزمایشی بررسی کنید.

## 7) امنیت، همگام‌سازی و خرید

- RLS را غیرفعال نکنید؛ داده هر کاربر باید فقط برای همان حساب قابل خواندن/نوشتن باشد.
- جدول entitlement خرید فقط از سرور مورداعتماد باید قابل‌نوشتن باشد. اپ نباید بتواند مالکیت خرید را خودش ثبت کند.
- تا زمان پیاده‌سازی اعتبارسنجی سمت سرور خرید مایکت، cache خرید محلی را entitlement تأییدشده و قابل‌انتقال بین دستگاه‌ها تلقی نکنید.
- همگام‌سازی بوکمارک فعلاً افزایشی است؛ حذف بوکمارک روی یک دستگاه حذف ابری ایجاد نمی‌کند.
- کارنامه‌ها append-only همگام می‌شوند.
- پیش از استفاده عمومی، تست جداسازی دو حساب مستقل (کاربر A و B)، بازیابی رمز، Storage، انتشار بانک و sync ضروری است.

## 8) پنل مدیریت بانک سؤال

فایل `admin/index.html` یک پنل استاتیک است. آن را فقط روی HTTPS میزبانی کنید و با کلید عمومی Supabase و حسابی وارد شوید که در `admin_roles` نقش دارد.

برای ثبت اولین مدیر، پس از ایجاد و تأیید حساب مدیر، UUID را از Authentication → Users بردارید و فقط در SQL Editor اجرا کنید:

```sql
insert into public.admin_roles (user_id, role)
values ('USER-UUID-HERE', 'owner')
on conflict (user_id) do update set role = excluded.role;
```

کلید `service_role` را هرگز به مرورگر یا پنل ندهید. قبل از انتشار بانک، JSON باید از نظر شناسه‌ها، بسته‌ها، گزینه‌ها، پاسخ صحیح، دسته‌بندی و checksum بررسی شود.

## 9) وضعیت تولید

این شاخه هنوز آماده ادغام یا انتشار عمومی نیست. قبل از انتشار باید دست‌کم موارد زیر تکمیل و با شواهد تست شوند:

- بازیابی رمز و Deep Link در Android
- جداسازی RLS بین دو حساب متفاوت
- sync، دانلود Storage و انتشار/بازگشت نسخه بانک
- ارسال ایمیل عمومی با SMTP احراز‌شده (وقتی تصمیم به هزینه/دامنه گرفته شد)
- اعتبارسنجی سروری خرید مایکت و entitlement چنددستگاهی
- نسخه پشتیبان و روش بازیابی داده‌ها

هیچ‌یک از موارد بالا را صرفاً بر اساس موفقیت Build APK، انجام‌شده تلقی نکنید.
