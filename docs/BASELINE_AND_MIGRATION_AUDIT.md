# NichMarket — Baseline and Migration Audit

Date: 2026-11-29
Branch: `feature/free-first-backend-foundation`
Scope: read-only audit of the current Android implementation. This document does not change runtime behavior.

## Safety boundary

- All findings were collected from the independent development branch.
- Do not merge this branch into `main` as part of the foundation work.
- No production backend, database, credentials, or new payment configuration was created.
- No application source files or bundled question files were modified during this audit.
- A build or test run was not performed as part of this audit; CI status must be checked separately before implementation.

## Verified current baseline

- Native Android: Kotlin, Jetpack Compose, Material 3, MVVM / ViewModel / StateFlow.
- Question content is loaded from JSON assets via `QuestionRepository`.
- User state is stored in Preferences DataStore as JSON strings:
  - purchased SKU set
  - bookmark key list
  - latest 100 exam results
- Myket Billing SDK dependency is `ir.myket:billing:2.2`.
- The app can load question content locally without a backend.
- The checked source currently contains the placeholder `REPLACE_WITH_YOUR_MYKET_PUBLIC_KEY`; billing setup intentionally does not start until a real public key is configured.
- The GitHub Actions workflow originally built on pushes to `main` and supported manual `workflow_dispatch`. During this audit, its push filter was extended on the feature branch to include `feature/free-first-backend-foundation`, so subsequent pushes to this branch should trigger the debug/release workflow. No run was visible immediately after the workflow change; verify the Actions run before treating the baseline build as passed.

## Question-bank inspection

The index currently references four category files. Parsed structural checks produced:

| Category | Packs | Questions |
|---|---:|---:|
| General employment exams | 2 | 25 |
| Education / teaching | 2 | 18 |
| Banks | 2 | 18 |
| Judiciary | 2 | 18 |
| **Total** | **8** | **79** |

Checks performed on all 79 parsed question objects:
- Each question has four options.
- Each answer index is an integer in the range 0–3.
- Question IDs are unique within each pack.
- Every question has a non-empty explanation.

These are structural checks only. They do not establish factual accuracy, source provenance, exam-year relevance, or copyright permission. The bank remains far below the previously discussed 1,000-question target.

## Findings and risks

### P0 — Paid-pack access must be enforced below the UI

The category screen hides the start button for an unowned paid pack, but `ExamViewModel.load(packId)` loads a pack directly from the repository and does not independently check whether its SKU is owned. Navigation/UI visibility is not an authorization boundary.

**Required change before any new access paths are introduced:** create one centralized entitlement/access policy and enforce it when an exam session is created, not only when rendering the category screen. Preserve free-pack access and offline behavior. Add tests for free pack, purchased pack, unpurchased pack, unknown pack, and stale entitlement state.

### P0 — Local purchase cache is not a cross-device entitlement authority

On a successful Myket callback, `MyketBillingManager` writes the SKU to local DataStore. The category screen then treats that local SKU as sufficient to unlock the pack. This is a useful local cache for the current offline product, but it cannot independently prove ownership to a remote service or a second device.

**Required change before account sync:** document the provider-supported purchase verification and restore contract; retain provider purchase identifiers and verification evidence only as permitted; design server entitlements around verified purchase records. Do not trust a client-supplied SKU or success flag. Do not remove the existing Myket flow while the replacement is being validated.

The code currently has a placeholder public key. Do not insert a private credential into source control. Confirm the exact public-key configuration process and Myket verification API/contract from current official provider documentation before implementing server verification.

### P1 — DataStore JSON decoding needs corruption and migration handling

The three DataStore flows decode serialized JSON directly. Malformed or partially written legacy values may throw during collection. Before adding Room or sync, introduce safe decoding/migration behavior with explicit fallback and diagnostics that do not log personal data or secrets.

Keep DataStore for small preferences and sync metadata. Move structured, queryable content or large local history to Room only when a tested migration path exists. Preserve the current keys and data semantics until migration tests pass.

### P1 — Question repository error handling is too broad

The repository catches `Throwable` around asset loading and silently skips invalid category files, and its outer catch returns an empty category list. This can hide a broken or partially loaded question bank. Add validation/reporting for missing index files, invalid JSON, duplicate IDs, invalid answer indices, and missing pack references. Avoid swallowing fatal VM errors.

### P1 — Question content needs versioned releases before remote delivery

Current content is bundled and immutable for an installed app version. Remote content should be introduced as signed-off, immutable releases with schema version, monotonically increasing release ID, checksum, validation status, and rollback pointer. Download to a temporary location, validate fully, then atomically activate. Never replace content mid-exam; pin each exam attempt to the content release it started with.

### P1 — Exam attempts and bookmarks need stable sync identity

Bookmarks currently use `packId:questionId`; question IDs are only unique within a pack. This is acceptable for current local lookup, but the server schema must use a stable composite identity or a globally unique question UUID and preserve legacy mappings.

Exam results currently retain the last 100 records and include selected answers. Decide explicitly whether selected answers are synced; minimize collected data. Add stable client-generated IDs, idempotency keys, schema versions, and conflict rules before sync.

### P2 — Application lifecycle and UI state deserve review

The global graph starts the billing helper from `Application.onCreate()`. Review SDK lifecycle/disposal, activity context use, process recreation, and concurrent purchase attempts as part of a dedicated billing hardening pass. The current category screen disables purchase buttons while the state is Buying, but the manager itself should also reject overlapping purchase attempts.

### P2 — Build/test baseline is not yet evidenced

The workflow uses Gradle 8.10.2 and JDK 17, and its push trigger is limited to `main` plus manual dispatch. Before source changes:
1. Run the baseline debug build on this branch via manual workflow dispatch.
2. Confirm whether unit/instrumentation tests exist and run them.
3. Add branch CI coverage for pull requests or this feature branch.
4. Keep signing secrets out of logs and generated artifacts.

No successful build/test result is claimed by this audit.

## Recommended implementation order

1. Add baseline tests and central paid-pack access policy; close the UI-only access gap.
2. Harden Myket flow and define the official verification/restore contract; do not invent a server endpoint.
3. Add robust DataStore decoding and export/import migration tests.
4. Define stable IDs and schema/version rules for question releases, bookmarks, and exam attempts.
5. Introduce Room for structured local data with migration from existing DataStore/asset formats.
6. Add optional authentication and sync for bookmarks/results first; guest/offline mode remains first-class.
7. Add admin publishing workflow and immutable question-bank releases.
8. Add server-verified entitlements and operational controls only after provider verification requirements are confirmed.

## Acceptance gates

- Existing guest and airplane-mode exam flow remains functional.
- A paid pack cannot be opened by bypassing the category UI.
- A failed or cancelled purchase never grants access.
- Restore behavior does not accidentally erase valid entitlements on transient network/provider failure.
- Legacy bookmarks, results, and local purchase cache survive migration.
- Sync is idempotent and cannot read or write another user's records.
- No privileged server key or database password is present in APK/source/logs.
- Every remote question release is validated and rollbackable.
- Baseline and post-change builds/tests have recorded CI evidence.


## اجرا و تغییرات مرحله اول — 2026-11-29
- سیاست مرکزی `PackAccessPolicy` اضافه شد و مسیر ورود مستقیم به آزمون نیز قبل از بارگذاری سؤال، مالکیت بسته پولی را از DataStore بررسی می‌کند.
- خواندن مقادیر JSON در `UserStore` در برابر داده خراب/قدیمی مقاوم شد؛ بوکمارک‌ها یکتا می‌شوند و سقف 100 کارنامه حفظ می‌شود.
- migration اولیه Supabase با RLS برای پروفایل، نسخه بانک سؤال، بوکمارک، تلاش آزمون، entitlement و نقش مدیر اضافه شد.
- نوشتن entitlement از کلاینت عمداً ممنوع است؛ تأیید خرید باید در سرویس مورداعتماد انجام شود.
- این مرحله هنوز شامل اتصال حساب واقعی، sync ابری، endpoint تأیید مایکت یا پنل عملیاتی نیست؛ برای آن‌ها پروژه Supabase و پیکربندی امن لازم است.


## مرحله دوم — حساب، همگام‌سازی و بانک مرکزی — 2026-11-29
- صفحه حساب به ناوبری اضافه شد: ثبت‌نام، ورود، بازیابی رمز و خروج از طریق Supabase Auth.
- session با AES-GCM و کلید Android Keystore نگهداری می‌شود و refresh token هنگام نیاز refresh می‌شود.
- همگام‌سازی افزایشی بوکمارک‌ها و کارنامه‌ها پیاده‌سازی شد؛ سیاست فعلی اجتماع بوکمارک‌ها و append-only برای کارنامه‌هاست، بنابراین حذف بوکمارک هنوز tombstone ندارد.
- دریافت نسخه‌های منتشرشده بانک سؤال از Supabase Storage با اعتبارسنجی SHA-256 و cache آفلاین پیاده‌سازی شد؛ بانک محلی در شکست شبکه باقی می‌ماند.
- پنل استاتیک مدیر برای بارگذاری و انتشار نسخه بانک سؤال اضافه شد؛ دسترسی با RLS و نقش admin کنترل می‌شود.
- Workflow ساخت APK اکنون مقادیر عمومی Supabase را از GitHub Actions Secrets می‌خواند.
- محدودیت باقی‌مانده: migration و Secretها هنوز باید در پروژه واقعی Supabase اعمال/تنظیم و جریان‌های ثبت‌نام، ایمیل، sync و انتشار بانک روی سرویس واقعی تست شوند. تأیید سروری خرید مایکت و انتقال entitlement بین دستگاه‌ها هنوز پیاده‌سازی نشده است.
