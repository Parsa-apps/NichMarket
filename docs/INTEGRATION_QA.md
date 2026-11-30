# NichMarket integration QA

## Automated checks already completed

- Question bank: 743 questions across 9 categories and 22 packages; structural validation found no duplicate package IDs or malformed questions.
- Python suite: 26 tests passed.
- Myket and Bazaar debug variants built successfully.
- Myket and Bazaar release variants passed the unsigned release preflight.
- Signed Myket release APK and AAB built successfully; signature and package/version checks passed.
- Bazaar/Myket coexistence smoke test installed and launched both application IDs successfully.

Evidence: GitHub Actions run 46332672744.

## Remaining end-to-end checks

These checks require a real configured Supabase project, store accounts, or a physical device and are not claimed as completed:

- New and existing Supabase account registration, login, email confirmation and password recovery.
- Bookmark and exam-history synchronization between two devices.
- Download and checksum validation of a newly published question-bank release from the private Storage bucket.
- Actual Myket and Bazaar purchase/restore flows and confirmation that the release signing certificate matches the currently published app.
- Subject-matter review of question wording, explanations and answer correctness; structural validation does not prove academic accuracy.
