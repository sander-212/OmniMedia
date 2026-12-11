<div align="center">
  <img src="iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/app-icon-1024.png" alt="OmniMedia App Icon" width="112" height="112" />

  <h1>OmniMedia</h1>

  <p>
    <strong>Track, discover, rate, and pick movies, TV series, and anime together with friends — built with Kotlin &amp; Compose Multiplatform for Android and iOS.</strong>
  </p>

  <p>
    <a href="https://omnimedia-8d0bf.web.app"><strong>🌐 Download Website</strong></a>
    &nbsp;·&nbsp;
    <a href="https://github.com/sander-212/OmniMedia/releases/latest"><strong>📦 Latest Release (APK &amp; IPA)</strong></a>
    &nbsp;·&nbsp;
    <a href="https://omnimedia-8d0bf.web.app/#install-ios"><strong>📱 iOS Sideloadly Guide</strong></a>
    &nbsp;·&nbsp;
    <a href="https://github.com/sander-212/OmniMedia/issues"><strong>🐛 Report a Bug</strong></a>
  </p>

  <p>
    <img src="https://img.shields.io/badge/Kotlin-2.4.20-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
    <img src="https://img.shields.io/badge/Compose%20Multiplatform-1.12.1-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Compose Multiplatform" />
    <img src="https://img.shields.io/badge/Android-API%2024%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android API 24+" />
    <img src="https://img.shields.io/badge/iOS-16%2B-000000?style=flat-square&logo=apple&logoColor=white" alt="iOS 16+" />
    <img src="https://img.shields.io/badge/Firebase-Auth%20%7C%20Firestore%20%7C%20Storage-FFCA28?style=flat-square&logo=firebase&logoColor=black" alt="Firebase" />
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-5A75B3?style=flat-square" alt="MIT License" /></a>
  </p>
</div>

---

## ✨ What is OmniMedia?

**OmniMedia** is an open-source, cross-platform media companion for **movies, TV series, and anime**. Keep your personal library synced across Android and iOS, discover tonight's watch with Tinder-style swipe sessions, host real-time **Party Mode** rooms with up to 8 friends to reach a unanimous movie pick, write spoiler-protected reviews, and import your existing watchlists in seconds.

> **Disclaimer:** OmniMedia is a personal tracking, discovery, and social catalog application. It does not host, stream, or distribute copyrighted video files.

---

## 🚀 Key Features

| Area | Highlights |
| :--- | :--- |
| **🎬 Unified Catalog & Actors** | Browse trending and popular **Movies, TV Series, and Anime** powered by TMDb. Open rich detail pages with trailers, TMDb + Omni community ratings, genres, cast lists, and dedicated **Actor Filmography** screens. |
| **🔍 Smart Search & Filters** | Instant debounced search with category tabs, multi-genre filtering, decades & exact release year, age certifications, and infinite pagination. |
| **✨ Solo Discover (Swipe Mode)** | Pick your mood, media type, genres, and era — swipe cards left/right until you shortlist your top picks, then let **Surprise Me** choose tonight's winner. |
| **🎉 Real-Time Party Mode** | Create a 6-character room code (`X7K-9P2`), invite friends via in-app mail or shareable link, customize filters together, and swipe the same deck in real time until everyone matches unanimously (or see ranked group results). |
| **📚 Personal Library & Sync** | Organize titles across **Favorites**, **Plan to Watch**, **Watched**, and **Dropped** with real-time Firebase Firestore sync, instant search inside your library, and cross-device consistency. |
| **📥 Universal Watchlist Importer** | Migrate your history from **AniList**, **MyAnimeList**, **Shikimori**, **Letterboxd** (RSS or CSV), **IMDb** (CSV), or **pasted plain-text lists**, with automatic TMDb matching, duplicate detection, and rating transfer. |
| **👥 Friends, Reviews & Profiles** | Send friend requests, share titles/profiles via deep links (`omnimedia://` & HTTPS App Links), write 1–10 rated reviews with spoiler guards & likes, and customize your profile with an interactive **circular avatar cropper**. |
| **🌍 Bilingual & Adaptive UI** | Full **English** and **Ukrainian** localization (100% key parity), polished Light & Dark themes, edge-to-edge layouts, and WCAG AA contrast. |

---

## 📲 Download & Install

Visit the official download portal hosted on Firebase:

👉 **[https://omnimedia-8d0bf.web.app](https://omnimedia-8d0bf.web.app)**

The website automatically pulls the latest **Android `.apk`** and **iOS `.ipa`** builds from [GitHub Releases](https://github.com/sander-212/OmniMedia/releases/latest) and includes full bilingual installation instructions.

### 🤖 Android (`.apk`)
1. Download `OmniMedia-Android.apk` from the [download website](https://omnimedia-8d0bf.web.app) or [GitHub Releases](https://github.com/sander-212/OmniMedia/releases/latest).
2. Open the `.apk` file on your Android device (Android 7.0 / API 24+).
3. If prompted, allow **Install unknown apps** for your browser or file manager, then tap **Install**.

### 🍎 iOS (`.ipa` via Sideloadly)
Because OmniMedia is distributed as an unsigned open-source `.ipa`, iOS users can install it for free using **Sideloadly** (Windows or macOS) without jailbreak:
1. Download `OmniMedia-iOS.ipa` from the [download website](https://omnimedia-8d0bf.web.app).
2. Install [Sideloadly](https://sideloadly.io) *(on Windows, also install Apple's non-Microsoft Store versions of iTunes & iCloud)*.
3. Connect your iPhone via USB, drag `OmniMedia-iOS.ipa` into Sideloadly, enter your Apple ID, enable **Wi-Fi Refresh**, and click **Start**.
4. On your iPhone:
   - Trust the certificate: **Settings → General → VPN & Device Management → [Your Apple ID] → Trust**.
   - Enable Developer Mode *(iOS 16+)*: **Settings → Privacy & Security → Developer Mode → On** and reboot.
5. **7-Day Renewal:** Free Apple ID signatures expire every 7 days. With **Wi-Fi Refresh** enabled in Sideloadly, the app renews automatically over Wi-Fi; or simply re-sideload the `.ipa` over the existing app with the same Apple ID — **your data and account stay intact**.

📖 See the complete, illustrated step-by-step guide + troubleshooting FAQ on **[omnimedia-8d0bf.web.app](https://omnimedia-8d0bf.web.app/#install-ios)**.

---

## 🏗️ Architecture & Tech Stack

OmniMedia follows **Clean Architecture** combined with **Unidirectional Data Flow (MVI)** per feature module inside `:shared/commonMain`, with platform-specific `expect/actual` bindings in `androidMain` and `iosMain`.

```text
OmniMedia/
├── androidApp/                 # Android entry point, Manifest, Material themes, deep link intent filters
├── iosApp/                     # SwiftUI entry point, XcodeGen spec (project.yml), AppIcon, Info.plist
├── hosting/public/             # Firebase Hosting download portal, deep link router, Privacy & Terms pages
├── shared/
│   └── src/
│       ├── commonMain/kotlin/dev/sander212/omnimedia/
│       │   ├── core/           # DI (Koin), Ktor/TMDb client, DeepLinkHandler, Theme, Reusable UI components
│       │   └── features/       # 13 modular Clean Architecture features (data / domain / presentation / di):
│       │       ├── auth        # Email/Password + Google Sign-In, email verification, password reset
│       │       ├── discover    # Solo swipe discovery engine & surprise picker
│       │       ├── friends     # Friends list, search, inbox notifications, in-app & external sharing
│       │       ├── home        # Home dashboard & 5-tab HorizontalPager navigation
│       │       ├── importer    # AniList, MAL, Shikimori, Letterboxd, IMDb & plain-text parsers + resolver
│       │       ├── library     # Favorites, Plan to Watch, Watched, Dropped lists + instant search
│       │       ├── media       # Catalog, MediaDetail, MediaList, ActorDetail & filmography
│       │       ├── party       # Real-time multiplayer swipe rooms via Firestore transactions
│       │       ├── profile     # Own/other profiles, interactive avatar cropper, settings, account deletion
│       │       ├── review      # 1–10 ratings, spoiler-guarded reviews, likes, community score aggregation
│       │       ├── search      # Search, multi-filter modal sheet & pagination
│       │       ├── splash      # Session bootstrap & deep link handoff
│       │       └── user        # Cached user profile repository & Storage avatar lifecycle
│       ├── androidMain/        # OkHttp + DoH resilient DNS, CredentialManager Google Sign-In, Bitmap cropper
│       ├── iosMain/            # Darwin HTTP client, UIWindowScene share sheet, UIGraphicsImageRenderer cropper
│       └── commonTest/         # Unit tests for parsers, deep links, crop math & business logic
├── firestore.rules             # Production Cloud Firestore security rules
├── storage.rules               # Production Firebase Storage security rules
└── .github/workflows/          # Automated Android APK & iOS IPA builds & GitHub Releases
```

### Core Libraries

| Category | Technology |
| :--- | :--- |
| **Language & UI** | Kotlin `2.4.20`, Compose Multiplatform `1.12.1`, Material 3 |
| **Navigation** | Voyager (`voyager-navigator`, `voyager-screenmodel`, `voyager-transitions`, `voyager-koin`) |
| **Dependency Injection** | Koin `4.2.2` |
| **Networking & Serialization** | Ktor `3.6.0` (OkHttp on Android with resilient DoH fallback, Darwin on iOS), `kotlinx.serialization` |
| **Image Loading** | Coil 3 (`3.6.3`) with Ktor network fetcher |
| **Backend & Auth** | Firebase Auth, Cloud Firestore, Cloud Storage (via GitLive Firebase KMP), Android Credential Manager & KMPAuth |
| **File Picking & Secrets** | FileKit `0.8.8`, BuildKonfig `0.23.0` |

---

## 🛠️ Build From Source

### Prerequisites
- **JDK 17+** (Android Studio bundled JBR or Zulu JDK 21)
- **Android Studio** (for Android builds & emulators)
- **macOS + Xcode 16+ + XcodeGen** (`brew install xcodegen`) for local iOS builds
- A free **[TMDb API Read Access Token (v4 Bearer)](https://www.themoviedb.org/settings/api)**
- A **Firebase project** with Authentication (Email/Password + Google), Cloud Firestore, and Cloud Storage enabled

### 1. Clone & Configure Secrets

```bash
git clone https://github.com/sander-212/OmniMedia.git
cd OmniMedia
```

Create a `local.properties` file in the project root (ignored by Git):

```properties
TMDB_API_KEY=your_tmdb_v4_read_access_token_here

# Optional: Android release signing (required for signed release APKs)
RELEASE_STORE_FILE=path/to/release-keystore.jks
RELEASE_STORE_PASSWORD=your_store_password
RELEASE_KEY_ALIAS=your_key_alias
RELEASE_KEY_PASSWORD=your_key_password
```

Add your Firebase configuration files (also git-ignored):
- **Android:** `androidApp/google-services.json`
- **iOS:** `iosApp/iosApp/GoogleService-Info.plist`

Deploy Firestore & Storage rules from this repository to your Firebase project:
```bash
firebase deploy --only firestore:rules,storage
```

### 2. Run on Android

```bash
# Debug APK
./gradlew :androidApp:assembleDebug

# Minified Release APK (R8 + resource shrinking)
./gradlew :androidApp:assembleRelease
```

### 3. Run on iOS (macOS)

```bash
cd iosApp
xcodegen generate
cd ..
./gradlew :shared:integrateLinkagePackage
open iosApp/iosApp.xcodeproj
```

Select your signing team in Xcode and press **Run**.

### 4. Run Tests

```bash
./gradlew :shared:testAndroidHostTest
```

---

## 🤖 Automated Releases (CI/CD)

This repository includes GitHub Actions workflows in `.github/workflows/`:

- **[`release.yml`](.github/workflows/release.yml):** Triggered automatically when pushing a version tag (`git tag v1.0.0 && git push origin v1.0.0`) or manually via **Actions → Build & Publish Release**. It builds both `OmniMedia-Android.apk` and `OmniMedia-iOS.ipa` and attaches them to a GitHub Release — which immediately becomes available on [omnimedia-8d0bf.web.app](https://omnimedia-8d0bf.web.app).
- **[`ios-build.yml`](.github/workflows/ios-build.yml):** Manual workflow to build an unsigned `OmniMedia-iOS.ipa` artifact for quick testing.

#### Required GitHub Actions Secrets
| Secret | Required? | Purpose |
| :--- | :---: | :--- |
| `TMDB_API_KEY` | Yes | TMDb v4 Bearer token injected via BuildKonfig |
| `GOOGLE_SERVICES_JSON` | Yes (for Release workflow) | Contents of `androidApp/google-services.json` |
| `GOOGLE_SERVICE_INFO_PLIST` | Yes | Contents of `iosApp/iosApp/GoogleService-Info.plist` |
| `ANDROID_KEYSTORE_BASE64` | Optional | Base64-encoded `.jks` keystore for signed release APKs *(falls back to installable debug-signed APK if omitted)* |
| `ANDROID_KEYSTORE_PASSWORD` | Optional | Keystore password |
| `ANDROID_KEY_ALIAS` | Optional | Signing key alias |
| `ANDROID_KEY_PASSWORD` | Optional | Signing key password |

---

## 🤝 Contributing

Contributions, bug reports, and feature suggestions are welcome!

1. Fork the repository.
2. Create a feature branch (`git checkout -b feat/amazing-feature`).
3. Keep strings localized in both `values/strings.xml` and `values-uk/strings.xml`.
4. Run `./gradlew :shared:testAndroidHostTest` before opening a Pull Request.

---

## 🙏 Attribution & Legal

- This product uses the **TMDb API** but is not endorsed or certified by [The Movie Database (TMDb)](https://www.themoviedb.org/).
- [Privacy Policy](https://omnimedia-8d0bf.web.app/privacy) · [Terms of Service](https://omnimedia-8d0bf.web.app/terms)

## 📄 License

Distributed under the **MIT License**. See [LICENSE](LICENSE) for more information.
