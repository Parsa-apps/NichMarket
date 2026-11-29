# NichMarket — Free-First Backend Foundation

Status: architecture plan only. No production app behavior, database credentials, payment logic, or published release artifacts are changed by this document.

## Current verified architecture

- Native Android app: Kotlin, Jetpack Compose, Material 3.
- MVVM with ViewModel / StateFlow and Navigation Compose.
- Question packs are bundled JSON assets under `app/src/main/assets/questions/`.
- User state (purchased SKU cache, bookmarks, exam results) is stored locally with Preferences DataStore.
- Myket billing SDK is integrated.
- The repository README describes the app as fully offline and currently without a server.

## Goals

1. Keep the published `main` branch and existing store build unchanged.
2. Add optional accounts and cross-device synchronization.
3. Support centrally managed question banks and controlled content updates.
4. Provide a path to an admin console, usage metrics, and secure purchase entitlement checks.
5. Preserve offline exam-taking and local access to already-synced content.
6. Start on free tiers, with no mandatory monthly bill; document quotas, pause policies, backup limitations, and upgrade triggers.

## Recommended initial service choice

Use **Supabase Free** as the first candidate because this product needs PostgreSQL plus authentication, storage, and row-level security—not just a database. Confirm regional availability, account eligibility, current quotas, and project settings before creating production resources.

Alternative: **Neon Free** is a good PostgreSQL-only option if the project later adopts a separately hosted backend and authentication/storage are provided elsewhere.

Do not connect a mobile app directly to a raw PostgreSQL endpoint. Do not embed database passwords, service-role keys, or other privileged secrets in the APK.

## Prisma decision

Prisma is a server-side ORM and migration tool, not an Android database client or a hosted backend by itself. It is **not required for the first Supabase-backed milestone**. The Kotlin app should use a supported Supabase client or a narrow HTTPS API. If a custom Node.js/TypeScript backend is introduced later, Prisma can be evaluated there. Never ship Prisma credentials or privileged database access in the Android app.

## Target architecture

- Android client: Kotlin + Compose; Room for structured offline question/content cache; DataStore for small preferences and local sync metadata.
- Identity: Supabase Auth; anonymous/offline use remains possible where product rules allow.
- Server data: PostgreSQL with Row Level Security (RLS) enabled and deny-by-default policies.
- Content: admin-managed question bank with immutable/versioned releases; app downloads and caches approved releases for offline use.
- Sync: idempotent, retryable sync operations; conflict rules and schema versioning documented before implementation.
- Admin: begin with restricted Supabase dashboard access; build a separate admin web console only when workflows justify it.
- Analytics/crash reporting: add only after privacy review and explicit event minimization. Do not send question answers, phone numbers, tokens, or payment secrets as analytics events.
- Payments: Myket remains the purchase provider. Treat local DataStore purchase flags as cache only; grant account-level entitlements only after a trusted verification flow. Never trust a client-supplied SKU or success flag alone.

## Proposed data domains (not yet migrated)

- profiles: user identity metadata; no passwords stored by the app.
- question_bank_releases: release version, status, checksum, publication time.
- question_categories, question_packs, questions: normalized content and explanations, or immutable JSON release payloads.
- user_bookmarks: user-owned bookmarks, unique by user + question.
- exam_attempts: user-owned exam summaries; avoid collecting unnecessary per-answer data.
- purchase_events / entitlements: server-verified purchase records and current access grants; append-only audit trail where practical.
- sync_cursors: per-user version/cursor for incremental sync if needed.

All user-owned rows must be protected by RLS. Admin write access must be separate from ordinary user permissions.

## Phased rollout

### Phase 0 — safety and baseline
- Keep this work on `feature/free-first-backend-foundation`.
- Capture the published baseline and existing branch heads.
- Run the current build and tests before app changes.
- Audit Myket purchase flow, question-pack format, and data migration needs.
- Do not delete, rename, or rewrite existing question assets.

### Phase 1 — local data foundation
- Introduce Room only for structured content/cache that benefits from queries and migrations.
- Keep DataStore for preferences and small settings.
- Add import/migration tests from bundled JSON and existing DataStore state.
- Preserve full offline functionality when network is unavailable.

### Phase 2 — optional identity and sync
- Add sign-in as an optional feature; do not block guest users from free/offline content.
- Define RLS policies and test access as anonymous, authenticated user A, authenticated user B, and admin.
- Sync bookmarks and exam summaries first; question content sync follows after versioning is ready.
- Add retries, idempotency, conflict handling, and clear sync status UI.

### Phase 3 — content administration
- Define a reviewed publishing workflow for question bank releases.
- Validate question schema, unique IDs, four options, valid answer index, explanation, category/pack references, and duplicate detection before publication.
- Add checksums and rollback to the prior content release.
- Never silently replace content already used by an active exam attempt.

### Phase 4 — payments and operational readiness
- Verify Myket purchases through a trusted server-side flow supported by the provider.
- Add entitlements, restore/reconciliation, audit logs, and failure handling.
- Configure backups/export, monitoring, privacy policy, retention, and incident recovery before broad rollout.

## Free-tier caveats

Free plans are capacity-limited and may pause inactive projects or omit automatic backups. A free tier is suitable for a controlled launch and validation, not a promise of unlimited production capacity. Before launch, define usage alerts, export/backup cadence, and thresholds for upgrading. Payment gateway charges, SMS, domains, and some third-party services may still cost money.

## Explicit non-goals for the first milestone

- No migration of the published `main` branch.
- No database password or API secret committed to Git.
- No direct PostgreSQL connection from Android.
- No mandatory account requirement for offline study.
- No removal of the current Myket billing integration.
- No Prisma dependency added to the Android app.
- No production database created until ownership, region, access controls, backups, and billing terms are confirmed.

## Acceptance criteria before implementation

- Baseline debug build succeeds.
- Published branch and release artifacts remain unchanged.
- Room migration preserves existing bookmarks, results, and purchase cache.
- App remains usable in airplane mode.
- RLS tests prove users cannot read or modify another user's records.
- No privileged key appears in source, APK resources, logs, or CI artifacts.
- Sync is retryable and does not duplicate records.
- Question release can be rolled back safely.
