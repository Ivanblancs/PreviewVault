# 10 — Decisions, assumptions, risks, and official references

## Design decisions (ADRs)
| ID | Decision | Reason |
|---|---|---|
| ADR-001 | Android-only native Kotlin | Only Android exposes suitable notification listener to a regular third-party app; no equivalent iOS third-party notification-access implementation |
| ADR-002 | No server or network permission | Minimizes privacy and operational complexity |
| ADR-003 | MVP target exact `com.facebook.orca` | Clear narrow collection boundary; avoid accidentally collecting other notifications |
| ADR-004 | Save **previews**, not “deleted messages” | Notification removal does not prove an unsend and not all messages generate readable notifications |
| ADR-005 | Room with encrypted sensitive JSON payload | Offlines, testable; keeps essential indexes in DB without persisting chat text in plaintext |
| ADR-006 | Android Keystore AES-GCM and HMAC keys | Authenticated local encryption and keyed dedupe with no hardcoded secret |
| ADR-007 | Default 30-day retention plus 3,000-entry cap | Limits sensitive data exposure and local storage |
| ADR-008 | No biometric app-lock in P0 | Keystore keys need to decrypt in background while device may be locked; app-open lock is a separate optional improvement |
| ADR-009 | No source-controlled APK or real chat fixtures | Prevents accidental publishing of private messages or misleading build artifacts |
| ADR-010 | Use official stable build versions at execution | Version constraints change; avoid a frozen incompatible combination |

## Default decisions to avoid repeated questions
- **Product name:** PreviewVault (working title; not trademark-cleared).
- **Package:** `com.example.previewvault` until renamed for distribution.
- **UI:** English, Material 3, system dark/light.
- **Users:** Local personal use, one profile, no login.
- **Captured apps:** Facebook Messenger for Android exact package `com.facebook.orca` only.
- **SDK:** minSdk 26; target/compile stable latest compatible with toolchain and current distribution policy.
- **Storage:** Room with sensitive fields in Keystore AES-GCM encrypted payload. No backend.
- **Consent:** Required; capture default disabled.
- **Retention:** 30 days, selectable 7/30/90/forever; max 3,000 rows.
- **Public release:** Not part of MVP. Provide debug build if possible.
- **Copy:** `Saved preview`, not `Unsent` or `Recovered`.

## Technical risks
- Messenger may not publish a notification, or may hide message text. This is outside the app's control.
- Android version, OEM battery restrictions, user force-stop, listener disconnection, notification groupings and updates may affect capture reliability.
- Exact Messenger notification extras are not guaranteed or formally version-stable; app must handle missing fields gracefully.
- `NotificationListenerService` permission gives broader system-level access than app's functional filter: consent and package gating matter.
- The absence of a stable message ID means best-effort duplicate handling, not mathematically perfect reconstruction.
- Keystore keys are generally not restored on reinstallation or migration; backed-up ciphertext may be undecipherable; therefore back up nothing.
- User might expect iPhone support, media recovery, automatic “unsent” status, or old history; explicitly explain these are unsupported.
- Public Play Store eligibility/approval should be re-evaluated against policies when ready; this package is for development and local testing.

## Sources — Android & policy (checked 2026-11-18)
1. Android `NotificationListenerService` reference — https://developer.android.com/reference/android/service/notification/NotificationListenerService
2. Android `Notification` extras and MessagingStyle reference — https://developer.android.com/reference/android/app/Notification
3. Android notification permission/access entry points — https://developer.android.com/reference/android/app/NotificationManager
4. Android Keystore/cryptography — https://developer.android.com/privacy-and-security/cryptography
5. Keystore key generation (`KeyGenParameterSpec`) — https://developer.android.com/reference/android/security/keystore/KeyGenParameterSpec
6. Jetpack Compose BOM — https://developer.android.com/develop/ui/compose/bom
7. Compose Compiler Gradle plugin — https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler
8. Room overview/releases — https://developer.android.com/jetpack/androidx/releases/room
9. Android DataStore architecture — https://developer.android.com/topic/libraries/architecture/datastore
10. Android auto-backup behavior — https://developer.android.com/identity/data/autobackup
11. Android 15 behavior changes, notification redaction — https://developer.android.com/about/versions/15/behavior-changes-all
12. Google Play User Data policy — https://support.google.com/googleplay/android-developer/answer/10144311
13. Google Play disclosure & consent — https://support.google.com/googleplay/android-developer/answer/11150561

## Source interpretation
Official Android APIs document notification events and fields but do **not** guarantee preview delivery from Messenger. Google Play requirements may change before public distribution. These references inform implementation but are not a substitute for compiling against actual SDKs or testing on a physical device.
