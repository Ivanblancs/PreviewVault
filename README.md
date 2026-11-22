# PreviewVault — offline Android app that keeps the Messenger notification previews you receive

> **Working title.** PreviewVault is an independent app and is not affiliated with Meta, Facebook, or Messenger.

## What it does (and does not)
With your explicit permission, an Android `NotificationListenerService` sees notification previews posted by Messenger (`com.facebook.orca`) and stores the readable text **locally, encrypted**, so you can find it later. A saved copy can outlive the notification **only if the notification was received and captured first**.

It is **not** a deleted-message recovery tool. It cannot read past messages, hidden or redacted previews, or anything that never appeared in a notification. A notification disappearing is never treated as proof of an unsend, so records are only ever labeled **“Saved preview”**.

- Android only, minSdk 26. Kotlin, Jetpack Compose, Material 3, Room, DataStore, Android Keystore (AES-256-GCM + HMAC-SHA256).
- Fully offline: **no `INTERNET` permission**, no analytics, no accounts, no Facebook login, no accessibility service.
- Capture is OFF until you read the disclosure, agree, grant Android's Notification Access yourself, and press *Start saving previews*. You can pause, delete one entry, clear everything, and change retention at any time.

## Build & run

### Prerequisites
| Need | Version used here |
|---|---|
| JDK | 17 or newer (built with Temurin 21; bytecode targets Java 17) |
| Android SDK | Platform **36**, Build-Tools **36.0.0**, Platform-Tools |
| Gradle | 9.9.1 (use the included wrapper) |

Put the SDK path in `local.properties` (git-ignored):
```properties
sdk.dir=C\:\\Users\\<you>\\AppData\\Local\\Android\\Sdk
```
Or open the folder in Android Studio, which writes it for you.

### Commands (PowerShell; use `./gradlew` on macOS/Linux)
```powershell
.\gradlew.bat :app:assembleDebug          # debug APK
.\gradlew.bat :app:testDebugUnitTest      # JVM unit tests (no device needed)
.\gradlew.bat :app:lintDebug              # Android lint
.\gradlew.bat :app:connectedDebugAndroidTest   # needs an emulator or device
.\gradlew.bat :app:assembleRelease        # unsigned, R8-shrunk release APK
```
Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`

Install on a phone (USB debugging on):
```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
```
To use a different application ID: `.\gradlew.bat :app:assembleDebug -Ppreviewvault.applicationId=com.yourname.previewvault` (or edit `gradle.properties`).

## Trying it on your phone
1. Install the APK and open **PreviewVault**. Read the disclosure, tick the acknowledgement, tap **Continue to notification access**.
2. In Android's *Notification access* screen, switch **PreviewVault** on. Return to the app; the status rows update from the real system grant.
3. Tap **Start saving previews**. Make sure Messenger shows message previews in notifications and is not muted/blocked.
4. Have another account send you a text while Messenger is not in the foreground. The preview appears under *Saved previews*; open it for details.
5. Optional: send, then unsend, a message. The saved preview stays (if it was captured first). There is intentionally **no** “unsent” badge.

Full device checklist: [`docs/IMPLEMENTATION_NOTES.md`](docs/IMPLEMENTATION_NOTES.md#manual-qa-checklist-real-device) and [`docs/07_TEST_PLAN.md`](docs/07_TEST_PLAN.md).

## Source layout (`app/src/main/java/com/example/previewvault/`)
| Path | Responsibility |
|---|---|
| `capture/` | `MessengerNotificationListener` (service), `AndroidNotificationMapper` (OS → snapshot), `CandidateExtractor`, `CapturePolicy`, `TextSanitizer`, `CandidateSignature`, `CaptureProcessor` (gate → extract → save → limits) |
| `domain/` | Pure models (`NotificationSnapshot`, `MessageCandidate`, `SavedPreview`, `UserSettings`…), `PreviewFilter` search/filter, `CaptureStatusResolver` |
| `core/crypto/` | `AesGcmPayloadCipher`, `HmacSignatureHasher`, `KeystoreKeys`, `CryptoException` |
| `core/permissions/` | `NotificationAccessMonitor` (real OS grant, rebind) |
| `core/security/` | `DeviceAuthenticator` (optional app lock, system prompt) |
| `data/local/` | Room entity/DAO/database, `PayloadJson`, `CapturedMessageStore` seam |
| `data/preferences/` | `SettingsStore` (DataStore: consent, capture switch, retention, app lock) |
| `data/repo/` | `MessageRepository` (encrypt/decrypt, dedupe, retention, cap, delete) |
| `ui/` | Compose screens, ViewModels, navigation, theme (`onboarding/ setup/ timeline/ detail/ settings/ about/ lock/`) |
| `AppContainer.kt`, `PreviewVaultApplication.kt`, `MainActivity.kt` | Wiring |

Tests: `app/src/test` (102 JVM tests, fixtures from `testdata/notification_cases.json`) and `app/src/androidTest` (Keystore/Room, notification mapper, Compose UI). Exported Room schema: `app/schemas/`.

## Boundaries that matter
- Android notification access is **not** Messenger account access and must be granted manually in Android Settings.
- Only notifications delivered while capture is on can be saved. Hidden, blocked, redacted, silent, or expired previews cannot be recovered.
- Capture can be missed if the app is force-stopped, battery-restricted by the phone maker, or access is revoked.
- Sender, conversation and body are encrypted; capture time, source package and an opaque HMAC are not, so the database file as a whole is **not** fully encrypted.
- Uninstalling the app deletes the history and its keys. Backups and device transfer are disabled by design; there is no export or sharing.
- Personal-use sideload build. A public release needs a separate Google Play policy review.

## Specification documents
| File | Purpose |
|---|---|
| `AGENTS.md`, `CODEX_PROMPT.md`, `CODEX_ALL_IN_ONE.md` | Implementation contract |
| `docs/01_PRODUCT_REQUIREMENTS.md` | Requirements and scope |
| `docs/02_ARCHITECTURE.md` | Stack, modules, interfaces |
| `docs/03_NOTIFICATION_PIPELINE.md` | Listener behavior, parsing, dedupe |
| `docs/04_DATA_AND_ENCRYPTION.md` | Schema, crypto, retention |
| `docs/05_UI_UX.md` | Screens and exact copy |
| `docs/06_PRIVACY_AND_POLICY.md` | Threats, consent, policy |
| `docs/07_TEST_PLAN.md` | Test matrix |
| `docs/08_ACCEPTANCE.md` | Release gate |
| `docs/09_BUILD_AND_RELEASE.md` | Build order |
| `docs/10_DECISIONS_AND_REFERENCES.md` | ADRs and references |
| **`docs/IMPLEMENTATION_NOTES.md`** | **What was built, verification results, limitations, manual QA** |
| `testdata/notification_cases.json` | Synthetic parser fixtures |
