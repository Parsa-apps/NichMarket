# NichMarket — Free-First Backend Foundation

Status: implementation foundation committed on `integration/complete-professional-build`. The owner has created a Supabase project, reports that migrations `0001` and `0002` both returned “Success. No rows returned”, and has tested signup with a user visible in Supabase Auth. These dashboard actions are user-reported; this repository integration cannot independently inspect the private Supabase project or prove the migration state. No published release or `main` branch has been changed.

## Current verified architecture

- Native Android app: Kotlin, Jetpack Compose, Material 3.
- MVVM with ViewModel / StateFlow and Navigation Compose.
- Question packs start as bundled JSON assets under `app/src/main/assets/questions/`; published remote releases can now be downloaded, SHA-256 checked, and cached locally.
- User state (purchased SKU cache, bookmarks, exam results) is stored locally with Preferences DataStore; account session is encrypted with Android Keystore.
- Myket billing SDK is integrated.
- Optional Supabase Auth, incremental bookmark/result sync, and a static admin panel have been added behind environment configuration.

## Implemented foundation status — 2026-11-29

- `PackAccessPolicy` gates direct exam entry for paid packs, not only the category UI.
- `UserStore` tolerates malformed/older JSON values and retains a 100-result history.
- Supabase Auth REST flow includes email sign-up, password sign-in, recovery request, refresh and sign-out. Session material is encrypted with AES-GCM using Android Keystore.
- Incremental cloud sync currently unions bookmarks and appends immutable exam attempts. Deletion tombstones and richer conflict resolution remain future work.
- Published question bank releases are fetched from Supabase Storage, checked against SHA-256 metadata and cached offline. The home/category screens observe remote catalog updates.
- A static admin panel uploads JSON releases and publishes them through an RLS-protected RPC.
- GitHub Actions reads `SUPABASE_URL` and `SUPABASE_ANON_KEY` secrets for builds.

## Current deployment state and remaining production gates

- Supabase project: created by the owner on the Free plan (owner-reported).
- SQL migrations `0001_initial_schema.sql` and `0002_storage_and_publish.sql`: owner reports successful execution in SQL Editor. The “Success. No rows returned” message is consistent with successful DDL execution, but does not by itself verify every resulting table, policy, bucket, or function. Run the SQL verification checks in `supabase/SETUP_FA.md` before production use.
- GitHub Actions secrets `SUPABASE_URL` and `SUPABASE_ANON_KEY`: previously configured by the owner (owner-reported). The public client key is not a substitute for RLS.
- Email Auth: signup was tested and the new user was visible under Supabase Authentication → Users (owner-reported). This does not establish that confirmation/recovery emails are deliverable to arbitrary public recipients.
- SMTP: deliberately deferred. No paid domain or SMTP service is to be purchased or configured in the current no-cost phase. The five branded HTML templates are committed in the repository, but have not thereby been installed in the Supabase Dashboard.
- Myket server-side receipt validation and cross-device purchase entitlements are not implemented. Client-side purchase cache must not be treated as server-verified ownership.
- Live end-to-end tests for email recovery/deep links, cross-account RLS isolation, sync, storage access and admin publishing remain pending.
- Current bookmark sync is additive; deleting a local bookmark does not delete its cloud row.

## Goals

1. Keep the published `main` branch and existing store build unchanged.
2. Add optional accounts and cross-device synchronization.
3. Support centrally managed question banks and controlled content updates.
4. Provide a path to an admin console, usage metrics, and secure purchase entitlement checks.
5. Preserve offline exam-taking and local access to already-synced content.
6. Start on free tiers, with no mandatory monthly bill; document quotas, pause policies, backup limitations, and upgrade triggers.

## Selected initial service

The project currently uses **Supabase Free** for PostgreSQL, Auth, Storage and Row Level Security. Keep the existing project on the Free plan during the no-cost development phase. Recheck quotas, inactivity/pause behavior, backup limitations and regional availability before public launch.

Alternative: **Neon Free** is a PostgreSQL-only option if the project later adopts a separately hosted backend and authentication/storage are provided elsewhere.

Do not connect a mobile app directly to a raw PostgreSQL endpoint. Do not embed database passwords, service-role keys, or other privileged secrets in the APK.

## Prisma decision

Prisma is a server-side ORM and migration tool, not an Android database client or a hosted backend by itself. It is **not required for the first Supabase-backed milestone**. The Kotlin app should use a supported Supabase client or a narrow HTTPS API. If a custom Node.js/TypeScript backend is introduced later, Prisma can be evaluated there. Never ship Prisma credentials or privileged database access in the Android app.

## Target architecture

- Android client: Kotlin + Compose; current release cache uses versioned JSON files in app-private storage; DataStore holds preferences, bookmarks, purchase cache and exam results. Room remains a future migration if query volume requires it.
- Identity: Supabase Auth; anonymous/offline use remains possible where product rules allow.
- Server data: PostgreSQL with Row Level Security (RLS) enabled and deny-by-default policies.
- Content: admin-managed question bank with immutable/versioned releases; app downloads and caches approved releases for offline use.
- Sync: idempotent, retryable sync operations; conflict rules and schema versioning documented before implementation.
- Admin: begin with restricted Supabase dashboard access; build a separate admin web console only when workflows justify it.
- Analytics/crash reporting: add only after privacy review and explicit event minimization. Do not send question answers, phone numbers, tokens, or payment secrets as analytics events.
- Payments: Myket remains the purchase provider. Treat local DataStore purchase flags as cache only; grant account-level entitlements only after a trusted verification flow. Never trust a client-supplied SKU or success flag alone.

## Database domains (defined in migrations; deployment status is owner-reported)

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
- Keep this work on `integration/complete-professional-build`.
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

## No-cost operating mode (current decision)

- Keep the existing Supabase project on its Free plan. Do not enable paid add-ons, purchase a domain, or subscribe to an SMTP provider in this phase.
- Keep account signup and sign-in available only to the extent supported by the project's current Supabase Auth email configuration and its default email sender limits. Treat this as development/testing, not dependable public email delivery.
- Do not promise branded `Parsa Apps` From-address delivery to arbitrary users until an owned domain is authenticated (SPF/DKIM, and DMARC where supported) and an SMTP provider is configured.
- The branded templates in `supabase/email-templates/` are source files only. They must be copied into Authentication → Email Templates manually when email delivery is ready; committing them to GitHub does not apply them to the Supabase project.
- Revisit SMTP/domain costs only when preparing a public launch. Choose a provider based on its then-current free limits and domain-verification requirements; do not assume a free provider removes the need for domain ownership.

Free plans are capacity-limited and may pause inactive projects or omit automatic backups. A free tier is suitable for controlled validation, not unlimited production capacity. Before public launch, define usage alerts, export/backup cadence, and thresholds for upgrading. Payment gateway charges, SMS, domains, and some third-party services may still cost money.

## Explicit non-goals for the first milestone

- No migration of the published `main` branch.
- No database password or API secret committed to Git.
- No direct PostgreSQL connection from Android.
- No mandatory account requirement for offline study.
- No removal of the current Myket billing integration.
- No Prisma dependency added to the Android app.
- Do not create additional production resources or enable paid billing until ownership, region, access controls, backups, and billing terms are confirmed.

## Acceptance criteria before implementation

- Baseline debug build succeeds.
- Published branch and release artifacts remain unchanged.
- Room migration preserves existing bookmarks, results, and purchase cache.
- App remains usable in airplane mode.
- RLS tests prove users cannot read or modify another user's records.
- No privileged key appears in source, APK resources, logs, or CI artifacts.
- Sync is retryable and does not duplicate records.
- Question release can be rolled back safely.
