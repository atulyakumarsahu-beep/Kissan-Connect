# Freshunt Plus – Kisan Connect

**Tagline:** *Farmers Connect, Grow Together.*

Freshunt Plus – Kisan Connect is a multilingual agricultural social networking and Mandi discovery Android application built for the Indian farming community using **Kotlin**, **Jetpack Compose**, **Material 3**, **MVVM**, and **Firebase**.

---

## Core Features

- **Trilingual Support (`English`, `हिन्दी`, `ଓଡ଼ିଆ`)**: Instant in-app language switching persisted via Jetpack DataStore, plus localized Android string resources (`values`, `values-hi`, `values-or`).
- **Authenticated Farmer Onboarding**:
  - Google Sign-In powered by **Jetpack Credential Manager** (`GetSignInWithGoogleOption` + silent auto sign-in).
  - Mandatory farmer-only profile registration (name, 10-digit Indian mobile verification, state, district, village, farm size in acres, farming type, and primary crops).
  - One-account-per-mobile enforcement via `/mobileRegistry/{mobileKey}`.
  - Zero administrator role selection or admin promotion flows in the Android client.
- **Kisan Community Feed**:
  - Category filters (*Crop Advice*, *Mandi Rate*, *Weather & Soil*, *Success Story*, *Equipment*).
  - Share crop updates with optional field photos via the zero-permission Android **Photo Picker** (`PickVisualMedia`).
  - Real-time post likes and threaded comments.
- **Kisan Connect & Messenger**:
  - Searchable directory of verified farmers by name, district, state, or crop.
  - Real-time 1-on-1 direct messaging between farmers.
- **Mandi Rates & Interactive India Map**:
  - Interactive regional Mandi map displaying market hubs and live farmer-reported quintal prices (Min / Modal / Max ₹).
  - One-tap directions via Google Maps (`geo:` intent) and a modal form to publish new Mandi rates.
- **Adaptive Material 3 UI**:
  - Edge-to-edge layout with responsive `NavigationBar` on phones and `NavigationRail` on tablets/foldables (`>= 600dp`).
  - Custom adaptive launcher icon and locally bundled `Outfit` and `Plus Jakarta Sans` typography.

---

## Technology & Dependency Versions

| Component | Library / Version |
| :--- | :--- |
| **Android Gradle Plugin (AGP)** | `9.1.1` |
| **Kotlin** | `2.4.21` |
| **Compile / Target / Min SDK** | `36` / `36` / `24` |
| **Jetpack Compose BOM** | `2024.09.00` |
| **Material 3 & Icons** | Managed by Compose BOM |
| **Navigation Compose** | `2.8.9` |
| **Lifecycle / ViewModel Compose** | `2.8.7` |
| **Activity Compose** | `1.10.1` |
| **DataStore Preferences** | `1.1.7` |
| **Coil Compose** | `2.7.0` |
| **Firebase BoM** | `35.1.0` |
| **Firebase Auth & Cloud Firestore** | Managed by Firebase BoM |
| **Jetpack Credentials & Google ID** | `androidx.credentials` `1.5.0`, `googleid` `1.1.1` |
| **Coroutines** | `1.10.2` |

---

## Architecture & Security

```text
app/src/main/java/com/example/
├── MainActivity.kt                      # Edge-to-edge entry point
├── localization/
│   ├── AppLanguage.kt                   # English, Hindi, and Odia string tables
│   └── LanguageStore.kt                 # DataStore language persistence
├── model/
│   └── KisanModels.kt                   # @Keep @IgnoreExtraProperties Firestore models
├── data/
│   ├── AuthHelper.kt                    # Credential Manager Google Sign-In & NonCancellable sign-out
│   ├── FirestoreErrorHandler.kt         # Structured JSON Firestore error logger
│   ├── ImageCompressionHelper.kt        # Background JPEG thumbnail compression
│   └── KisanRepository.kt               # Named Firestore instance + scoped queries & batches
├── viewmodel/
│   └── KisanViewModel.kt                # StateFlows with CancellationException unwrapping
└── ui/
    ├── KisanAppRoot.kt                  # Auth-gated navigation & responsive NavigationBar/Rail
    ├── components/KisanComponents.kt    # Shared badges, avatars, language pills
    ├── screens/                         # Auth, Onboarding, Feed, Connect, Chat, MandiMap, Profile
    └── theme/                           # Harvest Green & Amber M3 ColorScheme, Typography, Shapes
```

### Firestore Collections & Zero-Trust Rules

- `/publicFarmers/{userId}` — Non-PII public farmer discovery cards.
- `/farmerPrivate/{userId}` — Strictly owner-isolated PII (verified mobile number & email).
- `/mobileRegistry/{mobileKey}` — Immutable mobile number uniqueness lock (`ownerUid`).
- `/posts/{postId}` (+ `likes`, `comments`) — Community posts, per-user likes, and comments.
- `/chats/{chatId}` (+ `messages`) — 1-on-1 conversations gated to `participantUids`.
- `/mandiRates/{rateId}` — Public regional Mandi quintal prices with coordinates.
- `/superAdmin/{docId}` — Client writes strictly disabled (`allow write: if false`); reserved for one-time backend Admin SDK initialization.

---

## Build & Test Commands

```bash
# Build Debug APK
./gradlew :app:assembleDebug

# Build Release APK & App Bundle (requires KEYSTORE_PATH, STORE_PASSWORD, KEY_PASSWORD)
./gradlew :app:assembleRelease :app:bundleRelease

# Run Firestore Security Rules Unit Tests (with local emulator on port 8085)
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```

### GitHub Actions (Automatic `.apk` & `.aab` Downloads)

This repository includes `.github/workflows/android-build.yml`. Whenever you push to GitHub:

1. Open your repository's **Actions** tab on GitHub and select the latest **Build Android APK & AAB** workflow run.
2. Scroll to **Artifacts** at the bottom of the run summary to download:
   - `freshunt-plus-debug-apk` (`app-debug.apk` for direct device testing with Google Sign-In)
   - `freshunt-plus-release-apk` (`app-release.apk`)
   - `freshunt-plus-release-aab` (`app-release.aab` for Google Play Console)
3. *(Optional for Play Store publishing)* Add repository secrets `RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, and `RELEASE_KEY_PASSWORD` (alias `upload`) in **Settings → Secrets and variables → Actions**; if omitted, CI signs release artifacts with a temporary build keystore automatically.

> **Note on Additional Firebase Console Services:**  
> This workspace provisions **Cloud Firestore** and **Google Sign-In** automatically. To enable **Phone Auth SMS OTP**, **Firebase Storage**, **Cloud Functions** (for one-time Super Admin provisioning), **Firebase Cloud Messaging**, **Firebase Crashlytics**, and the **Web Super Admin Dashboard**, configure those products in the Firebase Console for project `gen-lang-client-0442065248`.
