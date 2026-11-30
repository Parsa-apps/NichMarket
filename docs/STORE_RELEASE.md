# Store-specific Android releases

NichMarket uses one shared Kotlin/Compose codebase and two mutually exclusive Android product flavors:

| Flavor | Application ID | Billing SDK | Manifest billing permission |
|---|---|---|---|
| `myket` | `com.parsaapps.nichmarket` | Myket Billing | `ir.mservices.market.BILLING` |
| `bazaar` | `com.parsaapps.nichmarket.bazaar` | Poolakey / Cafe Bazaar | `com.farsitel.bazaar.permission.PAY_THROUGH_BAZAAR` |

The shared source set contains only the `StoreBillingManager` contract. The Myket implementation and dependency live in `app/src/myket` and `myketImplementation`; the Bazaar implementation and dependency live in `app/src/bazaar` and `bazaarImplementation`. The main manifest uses flavor placeholders, so only the selected store's permission and billing-service query are merged into an APK.

## Build locally

- Myket: `./gradlew assembleMyketDebug assembleMyketRelease bundleMyketRelease`
- Bazaar: `./gradlew assembleBazaarDebug assembleBazaarRelease bundleBazaarRelease`

Each output is a separate APK/AAB. Do not upload one store's artifact to the other store.

## GitHub Actions secrets

The workflow always builds and tests both debug flavors and runs `tools/verify_store_isolation.py` against each APK. The verifier checks the DEX files, embedded flavor-specific public billing key, merged manifest permission/service query, and application ID; it fails if the other store's SDK/configuration is present.

Myket signed release uses the existing Myket signing secrets:

- `ANDROID_KEYSTORE_B64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`
- `MYKET_PUBLIC_KEY`

Bazaar signed release is intentionally independent and is produced only when these Bazaar-specific secrets are configured:

- `BAZAAR_ANDROID_KEYSTORE_B64`
- `BAZAAR_ANDROID_KEYSTORE_PASSWORD`
- `BAZAAR_ANDROID_KEY_ALIAS`
- `BAZAAR_ANDROID_KEY_PASSWORD`
- `BAZAAR_PUBLIC_KEY`

**Important:** `BAZAAR_ANDROID_KEYSTORE_B64` must contain the exact keystore used to sign the already-published Bazaar application. Never reuse the Myket keystore for Bazaar just to make CI green. Before uploading, compare the APK signing-certificate SHA-256 fingerprint with the corresponding live-store certificate and confirm the package ID/version code in the store console. If the original Bazaar signing key is unavailable, do not publish an APK signed with a new key; app updates will be rejected.

The RSA billing public keys are not APK-signing keys. They are store-specific and are not interchangeable. Keep service-role keys, private signing keys, and passwords out of the repository; configure them only as GitHub Actions secrets.

## What CI does not prove

A successful build or emulator launch does not verify a real purchase, receipt authenticity, store-console product IDs, production account credentials, or server-side entitlement fulfillment. Test purchases in each store's own sandbox/test environment before release.
