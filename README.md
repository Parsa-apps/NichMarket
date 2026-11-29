# نیچ مارکت 📚

**اپلیکیشن اندروید بانک سوالات و آزمون‌های استخدامی دستگاه‌های اجرایی** — فروش بسته‌های تست از طریق پرداخت درون‌برنامه‌ای **مایکت**.

سازنده: **پارسا اپس** (سازنده «جزیره فندقی؛ آموزش و بازی کودک»)

---

## امکانات

- 🏠 **دسته‌بندی آزمون‌ها** بر اساس دستگاه‌های استخدامی (عمومی، آموزش و پرورش، بانک‌ها، دادگستری و …)
- 🧪 **آزمون شبیه‌ساز زمان‌دار** با شمارش معکوس و نوار پیشرفت
- ✅ **نمره‌گذاری خودکار** + کارنامه با درصد، تعداد درست/غلط/بی‌جواب
- 🔍 **مرور تشریحی سوالات** بعد از آزمون (پاسخ صحیح + توضیح)
- ❤️ **علاقه‌مندی‌ها** (بوکمارک سوال‌های مهم)
- 📊 **تاریخچه کارنامه‌ها** با درصد و رتبه‌بندی قبلی
- 🛒 **پرداخت درون‌برنامه‌ای مایکت** با بازیابی خریدها
- 🌙 پشتیبانی کامل **فارسی و RTL** + تم تیره/روشن؛ بانک پایه و داده‌های محلی در حالت آفلاین هم در دسترس‌اند.
- 👤 حساب کاربری: ثبت‌نام، ورود، بازیابی رمز و خروج با Supabase Auth.
- ☁️ همگام‌سازی افزایشی بوکمارک‌ها و کارنامه‌ها بین دستگاه‌ها.
- 📚 دریافت نسخه‌های منتشرشده بانک سؤال از سرور با اعتبارسنجی SHA-256 و cache آفلاین.
- 🛠️ پنل استاتیک مدیریت بانک سؤال در `admin/index.html`.
- 🤖 **بیلد خودکار APK** با GitHub Actions (پوش کنید، APK آماده دانلود شود)

## تکنولوژی‌ها

| مورد | انتخاب |
|---|---|
| زبان | Kotlin |
| UI | Jetpack Compose + Material 3 |
| معماری | MVVM (ViewModel + StateFlow) |
| ناوبری | Navigation Compose |
| ذخیره‌سازی | DataStore + cache فایل محلی + kotlinx.serialization |
| حساب کاربری | Supabase Auth REST + Android Keystore |
| بک‌اند | Supabase PostgreSQL + RLS + Storage |
| داده سوالات | JSON محلی + نسخه‌های منتشرشده Supabase Storage |
| پرداخت | SDK رسمی مایکت (`ir.myket:billing:2.2`) |
| CI | GitHub Actions → خروجی APK |

---

## راه‌اندازی سریع

### ۱. باز کردن پروژه

پروژه را در **Android Studio** (نسخه Ladybug به بعد) باز کنید و اجازه دهید Gradle Sync شود.

> 💡 فایل `gradle/wrapper/gradle-wrapper.jar` (باینری) در مخزن قرار داده نشده است. قبل از اولین Sync آن را از **فایل ZIP سورس** همین پروژه کپی کنید، یا از یکی از پروژه‌های اندرویدی قبلی خودتان پوشه `gradle/wrapper` را کپی کنید، یا اگر Gradle نصب دارید در ریشه پروژه اجرا کنید:
> ```bash
> gradle wrapper --gradle-version 8.10.2
> ```

### ۲. ساخت اپ در پنل مایکت

1. در [پنل توسعه‌دهندگان مایکت](https://developers.myket.ir) یک اپ جدید با شناسه `com.parsaapps.nichmarket` بسازید.
2. برای هر بسته پولی، یک **محصول درون‌برنامه‌ای (In-App Product)** بسازید و **SKU** آن را دقیقاً مثل فایل JSON وارد کنید. SKUهای فعلی:
   - `pkg_omoomi_full_1`
   - `pkg_amoozesh_full_1`
   - `pkg_bank_full_1`
   - `pkg_dadgostari_full_1`
   > ⚠️ قیمت درج‌شده در پنل مایکت باید با `priceToman` فایل JSON یکی باشد.
3. کلید عمومی RSA که برای همین اپ ارائه شده در تنظیمات BuildConfig قرار داده شده است. اگر کلید پنل مایکت تغییر کرد، مقدار `IAB_PUBLIC_KEY` را به‌روزرسانی کنید. کلید عمومی برای اعتبارسنجی است؛ هرگز کلید خصوصی را در اپ یا مخزن قرار ندهید.

### ۳. بیلد و تست

- بیلد دیباگ: `./gradlew assembleDebug` (در لینوکس/مک اگر خطای دسترسی گرفتید: `sh ./gradlew assembleDebug`)
- روی گوشی با **مایکت نصب و لاگین‌شده** تست خرید کنید (در حالت دیباگ، مایکت پرداخت آزمایشی دارد).

### ۴. انتشار

نسخه Release با فایل امضا (keystore) بسازید و فایل AAB/APK را در پنل مایکت بارگذاری کنید:
```bash
./gradlew bundleRelease
```

---

## بیلد خودکار APK با GitHub Actions 🤖

فایل `.github/workflows/build-apk.yml` در ریپو موجود است و به‌صورت **خودکار** بیلد می‌گیرد:

- **Debug APK** — هر بار که به شاخه `main` پوش کنید (یا از تب Actions دستی اجرا کنید). خروجی قابل نصب برای تست است و در بخش **Artifacts** همان اجرا دانلود می‌شود. نیازی به `gradle-wrapper.jar` ندارد (Gradle در CI نصب می‌شود).
- **Release APK امضاشده** — فقط در صورتی که ۴ Secret زیر را در Settings → Secrets and variables → Actions تنظیم کنید:
  | Secret | مقدار |
  |---|---|
  | `ANDROID_KEYSTORE_B64` | فایل keystore شما به‌صورت Base64 (`base64 -w0 my-release-key.jks`) |
  | `ANDROID_KEYSTORE_PASSWORD` | رمز فایل keystore |
  | `ANDROID_KEY_ALIAS` | نام alias کلید |
  | `ANDROID_KEY_PASSWORD` | رمز کلید |

  سپس در ریپو از تب **Actions → Build APK → Run workflow** اجرا کنید؛ APK امضاشده در Artifacts ظاهر می‌شود و آماده انتشار در مایکت است.

> نکته: کلید عمومی مایکت (`IAB_PUBLIC_KEY`) برای بیلد لازم نیست — فقط برای عملکرد خرید داخل اپ. برای بیلد امن در CI می‌توانید آن را به‌صورت Secret به BuildConfig تزریق کنید.

---

## راه‌اندازی حساب، همگام‌سازی و بانک مرکزی

راهنمای کامل در [`supabase/SETUP_FA.md`](supabase/SETUP_FA.md) است. خلاصه مراحل:

1. پروژه رایگان Supabase بسازید و migration فایل `supabase/migrations/0001_initial_schema.sql` را در SQL Editor اجرا کنید.
2. در GitHub → Settings → Secrets and variables → Actions دو مقدار `SUPABASE_URL` و `SUPABASE_ANON_KEY` را ثبت کنید.
3. حساب‌های کاربری از صفحه «حساب» ساخته می‌شوند. همگام‌سازی فعلی بوکمارک‌ها افزایشی و کارنامه‌ها append-only است؛ حذف همگام‌شده هنوز tombstone ندارد.
4. برای پنل مدیریت، حساب مدیر را در `admin_roles` ثبت کنید و `admin/index.html` را روی هاست استاتیک HTTPS قرار دهید.

**محدودیت انتشار:** تأیید سروری خرید مایکت و انتقال entitlement پولی بین دستگاه‌ها هنوز کامل نشده است. تا زمان پیاده‌سازی و تست آن، مالکیت بسته پولی فقط با خرید/بازیابی محلی مایکت روی دستگاه معتبر است. برای دیدن مراحل و محدودیت‌ها، راهنمای Supabase را بخوانید.

## افزودن / ویرایش بانک سوالات

سوالات در `app/src/main/assets/questions/` نگهداری می‌شوند:

- `index.json` لیست فایل‌های دسته‌بندی است.
- هر فایل یک **دسته (Category)** با چند **بسته (Pack)** است:

```json
{
  "id": "bank",
  "title": "استخدامی بانک‌ها",
  "emoji": "🏦",
  "description": "توضیح کوتاه دسته",
  "packages": [
    {
      "id": "bank_free_demo",
      "title": "بسته رایگان آشنایی",
      "description": "...",
      "sku": null,
      "priceToman": 0,
      "durationMinutes": 8,
      "questions": [
        {
          "id": 1,
          "text": "متن سوال؟",
          "options": ["گزینه ۱", "گزینه ۲", "گزینه ۳", "گزینه ۴"],
          "answerIndex": 2,
          "explanation": "پاسخ تشریحی"
        }
      ]
    }
  ]
}
```

**قواعد:**

- `sku: null` ⇒ بسته رایگان است؛ اگر SKU محصول مایکت را بگذارید، بسته پولی و قابل خرید می‌شود.
- `answerIndex` از صفر شروع می‌شود (۰ = گزینه اول).
- `id` سوال در هر بسته باید یکتا باشد (بوکمارک‌ها بر اساس `packId:questionId` ذخیره می‌شوند).
- بعد از افزودن فایل جدید، نامش را در `index.json` اضافه کنید.
- ⚠️ سوالات فعلی **نمونه** هستند؛ قبل از انتشار، بانک سوالات واقعی (سوالات سال‌های اخیر آزمون‌ها) را جایگزین کنید.

---

## ساختار پروژه

```
app/src/main/java/com/parsaapps/nichmarket/
├── NichMarketApp.kt            # Application + ServiceLocator (Graph)
├── MainActivity.kt             # نقطه ورود Compose
├── data/
│   ├── model/Models.kt         # مدل‌های Category / Pack / Question / Result
│   ├── QuestionRepository.kt   # بارگذاری JSON از assets
│   └── UserStore.kt            # خریدها/بوکمارک/کارنامه با DataStore
├── billing/
│   └── MyketBillingManager.kt  # پیاده‌سازی خرید درون‌برنامه‌ای مایکت
└── ui/
    ├── theme/                  # Material 3 + دارک مود
    ├── navigation/             # NavHost + BottomBar
    ├── components/             # کامپوننت‌های مشترک
    └── screens/
        ├── home/               # خانه (دسته‌بندی‌ها)
        ├── category/           # لیست بسته‌ها + خرید
        ├── exam/               # آزمون زمان‌دار
        ├── result/             # کارنامه + مرور تشریحی
        ├── bookmarks/          # علاقه‌مندی‌ها
        ├── results/            # تاریخچه کارنامه
        └── about/              # درباره + لینک جزیره فندقی
```

## نکته‌های فروش (درآمدزایی)

- **بسته رایگان** (نمونه ۱۰ سوالی) برای جذب کاربر و نمایش کیفیت؛ بسته‌های پولی قیمت ۳۹ تا ۴۹ هزار تومان دارند (قابل تغییر در JSON و پنل مایکت).
- با رشد کاربران، **بسته‌های جدید** (سال‌های جدید آزمون، دستگاه‌های بیشتر) فقط با اضافه‌کردن JSON و محصول در پنل مایکت عرضه می‌شوند — بدون تغییر کد.
- در صفحه «درباره»، لینک **جزیره فندقی** در مایکت و بازار برای تبلیغ متقابل اپ‌هایتان قرار دارد.

## لینک‌های مفید

- اپ‌های پارسا: [جزیره فندقی در مایکت](https://myket.ir/app/com.parsaapps.amoozesh_fandoghi) | [جزیره فندقی در بازار](https://cafebazaar.ir/app/com.parsaapps.amoozesh_fandoghi)
- مستندات SDK پرداخت مایکت: [myketstore/billing-sample-android](https://github.com/myketstore/billing-sample-android)

---

*ساخته‌شده با ❤️ توسط پارسا اپس*
