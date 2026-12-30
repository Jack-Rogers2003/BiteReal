# 🥑 BiteReal — BeReal for Food

[![Android CI](../../actions/workflows/ci.yml/badge.svg)](../../actions/workflows/ci.yml)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-blue.svg?logo=kotlin)](https://kotlinlang.org)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-2024.09.00-green.svg?logo=android)](https://developer.android.com/jetpack/compose)
[![Material 3](https://img.shields.io/badge/Material%203-Enabled-purple.svg)](https://m3.material.io)
[![Firebase](https://img.shields.io/badge/Firebase-Auth%20%7C%20Firestore-orange.svg?logo=firebase)](https://firebase.google.com)
[![Code Style](https://img.shields.io/badge/code%20style-Spotless%20%2B%20ktlint-brightgreen.svg)](https://github.com/diffplug/spotless)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

> **BiteReal** brings the spontaneity and authenticity of BeReal to the culinary world. Share your daily meals in real time, snap the dish + your foodie reaction, unlock friends' bites by posting your own, view past food memories on a visual calendar, and attach rich recipes or restaurant recommendations.

[Try the App here](https://appetize.io/embed/b_gcybqi4j37wygncg6vppznzjqq)

[Download the latest APK](https://github.com/Jack-Rogers2003/BiteReal/releases/latest/download/app-release.apk)

---
<div align="center">
  <img src="https://github.com/user-attachments/assets/41161a36-73b7-4027-8732-f820b94685ad" width="30%" />
  <img src="https://github.com/user-attachments/assets/f82907cb-f15c-44a6-9e17-193583b134d6" width="30%" />
  <img src="https://github.com/user-attachments/assets/952bc569-a5d5-49d9-9c6a-f5e5e11bad58" width="30%" />
</div>


## 📸 Key Features

### 1. ⚠️ The "Daily Bite" BeReal Mechanic
* **Post-to-View Blur Lock**: Friends' meals for today remain frosted and locked with a blur effect until you publish your own daily bite.
* **Dual-Camera Perspective**: Captures both the culinary creation (rear) and your authentic dining reaction (front/PIP). Tapping the floating PIP badge seamlessly swaps the two angles!
* **On-Time vs. Late**: Tracks whether you posted within the window (e.g. `on time` vs `35m late`).
* **FoodMoji Reactions**: Real-time interactive reactions (🤤 Drool, 😋 Yum, 🔥 Fire, 🧑‍🍳 Chef's Kiss, 🤌 Perfection, ❤️ Love).

### 2. 🍳 Rich Food Attachments
Every meal can be tagged as **Homemade** or **Dining Out**:
* **🍽️ Dining Out / Restaurant**:
  * Restaurant name & location pin
  * Price tier indicators (`$`, `$$`, `$$$`, `$$$$`)
  * Star rating (1 to 5 stars)
  * "Must-Try Dish" recommendation badge
  * Cuisine classification
* **🍳 Homemade Recipe**:
  * Recipe title, prep time, and cook time
  * Difficulty level (`Easy`, `Medium`, `Hard`)
  * Dynamic ingredients list (add & remove tags on the fly)
  * Step-by-step instructions
  * Secret "Chef Tip"

### 3. 👥 Friend System & Dual Feeds
* **Find Foodies**: Search users by their `@username` and send friend requests.
* **Request Drawer**: Accept or decline incoming friend requests with 1 tap.
* **Social Feeds**:
  * **Friends Feed**: Only meals from accepted friends.
  * **Discovery Feed**: Curated inspiration from the broader foodie community.
* **Badges & Streaks**: View friends' foodie bios and active posting streaks (`🔥 12`).

### 4. 🗓️ Memories & Previous Days Log
* **14-Day Visual Calendar**: Every past day you posted displays a circular thumbnail of the food you ate.
* **Streak Counter**: Track your consecutive days of posting meals.
* **Memory Detail Sheet**: Tap any previous day to view the full dual-photo card, timestamp, and attached restaurant or recipe instructions.

### 5. 🔐 Dual-Mode Authentication (Firebase + Google SSO + Demo)
* **Google Single Sign-On (SSO)**: 1-tap sign-in via Google Play Services / Credential Manager.
* **Firebase Auth**: Email & password login and registration.
* **Offline / Demo Mode**: Explore and test the entire app immediately without any credentials or network requirements.

---

## 🛠️ Architecture & Tech Stack

BiteReal follows **Modern Android Architecture** recommendations with Clean Architecture and unidirectional data flow (UDF):

```
app/
 ├── data/
 │    ├── model/             # Immutable data classes (FoodPost, User, RecipeInfo, RestaurantInfo, etc.)
 │    └── repository/        # FirebaseFoodRepository (Firestore, Auth, Storage & Offline fallback)
 ├── ui/
 │    ├── components/        # DualPhotoCard, FoodAttachmentDetails, ReactionBar
 │    ├── navigation/        # Compose NavHost and Screen routing definitions
 │    ├── screens/
 │    │    ├── auth/         # AuthScreen (Email, Google SSO, Demo Mode)
 │    │    ├── create/       # CreatePostScreen (Dual photos, recipe/restaurant forms)
 │    │    ├── feed/         # FeedScreen (Daily prompt banner, blur lock, post cards)
 │    │    ├── friends/      # FriendsScreen (Search, pending requests, friend cards)
 │    │    └── memories/     # MemoriesScreen (14-day calendar grid, streak summary)
 │    ├── theme/             # Color.kt, Theme.kt, Type.kt (Dark-mode foodie aesthetic)
 │    └── BiteRealViewModel  # AndroidViewModel managing UI state & reactive flows
 └── MainActivity.kt         # Edge-to-edge entry point
```

### Dependencies
* **UI Toolkit**: [Jetpack Compose](https://developer.android.com/jetpack/compose) with [Material 3](https://m3.material.io)
* **Image Loading**: [Coil](https://coil-kt.github.io/coil/) (`io.coil-kt:coil-compose`)
* **Navigation**: [Navigation Compose](https://developer.android.com/jetpack/compose/navigation)
* **Backend & Auth**: [Firebase Android BOM](https://firebase.google.com/docs/android/setup), Firebase Auth, Cloud Firestore, Firebase Storage
* **SSO**: [Google Play Services Auth](https://developers.google.com/identity/sign-in/android)
* **Code Formatting & Linting**: [Spotless](https://github.com/diffplug/spotless) + [ktlint](https://pinterest.github.io/ktlint/)
* **Testing**: JUnit 4, Compose instrumented smoke tests, and Android Emulator CI
* **Release hardening**: R8 shrinking/resource shrinking, Firebase Firestore and Storage Rules, and Play App Signing hooks

---

## 🚀 Getting Started

### Prerequisites
* **Android Studio Ladybug (2024.2+)** or newer
* **JDK 17** or **JDK 21**
* **Android SDK**: `minSdk = 24`, `targetSdk = 37`, `compileSdk = 37`
* **Release builds**: use JDK 17 and configure the `BITEREAL_RELEASE_*` environment variables described below

### 1. Clone & Build
```bash
git clone <repository-url>
cd bitereal
./gradlew assembleDebug
```

### 2. Connect Your Firebase Project (Optional for cloud sync)
The app runs out-of-the-box in **Demo Mode**. To link your live Firebase cloud:

1. Create a project at [Firebase Console](https://console.firebase.google.com/).
2. Add an Android app with package name `com.example.myapplication`.
3. Download `google-services.json` and place it in the `app/` folder (refer to [`app/google-services.json.example`](app/google-services.json.example)).
4. In Firebase Console:
   * **Authentication**: Enable **Email/Password** and **Google**.
   * **Firestore Database and Storage**: Create both services, then deploy the checked-in rules:
     ```bash
     firebase deploy --only firestore:rules,storage
     ```
   * Keep production and test Firebase projects separate. Do not use permissive catch-all rules.

---

## 🧪 Testing & Code Quality

### Code Formatting (Spotless + ktlint)
Check and automatically apply ktlint code formatting:
```bash
# Check code formatting
./gradlew spotlessCheck

# Automatically format all Kotlin files
./gradlew spotlessApply
```

### Run Unit Tests
```bash
./gradlew testDebugUnitTest
```

### Run Android Lint
```bash
./gradlew lintDebug
```

### Run device-level Compose smoke tests
Start an emulator or connect a device, then run:
```bash
./gradlew connectedDebugAndroidTest
```

The smoke test covers the main guest journey from authentication to the feed and create-post screen. It uses Compose semantics selectors, which are the native Android equivalent of browser accessibility-oriented smoke selectors; Playwright is not required because BiteReal has no web runtime.

### Build the release bundle
For local release signing, set these environment variables to your protected upload keystore values:
```text
BITEREAL_RELEASE_STORE_FILE
BITEREAL_RELEASE_STORE_PASSWORD
BITEREAL_RELEASE_KEY_ALIAS
BITEREAL_RELEASE_KEY_PASSWORD
```

For GitHub Actions, store the base64-encoded keystore as `BITEREAL_RELEASE_KEYSTORE_BASE64`; the workflow decodes it into the runner's temporary directory.

Then run:
```bash
./gradlew bundleRelease
```

Without those variables, Gradle can still compile the release bundle for CI verification, but it will not be suitable for Play upload until it is signed with your upload key. Never commit a keystore or its passwords.

### Deploy Firebase rules
After reviewing the rules for your production Firebase project:
```bash
firebase deploy --only firestore:rules,storage
```

The current rules are intentionally deny-by-default for unauthenticated users. Keep production and test Firebase projects separate.

---

## 🤖 Continuous Integration (GitHub Actions)

A CI pipeline is configured at [`.github/workflows/ci.yml`](.github/workflows/ci.yml) and runs on every push and pull request:
1. **Code Quality**: Validates formatting with `spotlessCheck` (ktlint).
2. **Unit Tests**: Runs `testDebugUnitTest` and Android lint.
3. **Instrumented Tests**: Boots an API 35 emulator and runs `connectedDebugAndroidTest`.
4. **Release Verification**: Builds the debug APK and release AAB. Configure `BITEREAL_RELEASE_KEYSTORE_BASE64`, `BITEREAL_RELEASE_STORE_PASSWORD`, `BITEREAL_RELEASE_KEY_ALIAS`, and `BITEREAL_RELEASE_KEY_PASSWORD` GitHub Actions secrets to make the release artifact signed for Play upload.
5. **Artifacts**: Uploads test reports, the debug APK, and the release bundle.

---

## 📄 License

This project is open-source and available under the [MIT License](LICENSE).
