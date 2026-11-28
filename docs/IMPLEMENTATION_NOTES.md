# PreviewVault — implementation notes and build report

Date of this report: 2026-11-19. Everything below distinguishes **what was actually run** from **what is only implemented**. Nothing here was verified against a real Messenger account or a physical phone.

## 1. Summary of results

| Check | Command | Result |
|---|---|---|
| Debug build | `gradlew :app:assembleDebug` | **PASS** → `app/build/outputs/apk/debug/app-debug.apk` (≈14 MB) |
| Release build (R8, unsigned) | `gradlew :app:assembleRelease` | **PASS** → `app/build/outputs/apk/release/app-release-unsigned.apk` (≈1.8 MB, not signed/installable as-is) |
| JVM unit tests | `gradlew :app:testDebugUnitTest` | **PASS** — 102 tests, 0 failures, 0 skipped |
| Android lint | `gradlew :app:lintDebug` | **PASS** — 0 errors, 17 warnings (see §7) |
| Instrumented tests | `gradlew :app:connectedDebugAndroidTest` | **PASS** — 17 tests on an Android 36 x86_64 **emulator** (Keystore + Room 5, notification mapper 4, Compose UI 8). Emulator only; no physical device |
| Emulator smoke test | manual via `adb` | Installed, launched, welcome/disclosure copy rendered, "Not now" → home screen "Saving is not set up", no crashes in `logcat -b crash` |
| Listener binding | `adb shell cmd notification allow_listener …` then `dumpsys notification` | System **bound** the non-exported `MessengerNotificationListener` (API 36 emulator) |
| Real Messenger capture | — | **NOT RUN** (needs a phone with Messenger and a second account) |

Test counts per class (unit): CandidateExtractorTest 19, CaptureProcessorTest 10, CryptoTest 13, MessageRepositoryTest 20, SettingsStoreTest 8, PreviewFilterTest 9, TimeFormatTest 5, ViewModelTests 18.

## 2. What was built
- **Onboarding/consent** (Welcome → disclosure → unticked checkbox → *Continue to notification access* opens Android's settings only on that tap; *Not now* opens the app read-only). Consent timestamp and disclosure version are stored; capture is OFF until *Start saving previews*.
- **Setup status** screen, **home/timeline** with status banner (active / paused / access off / not set up / error), search (case-insensitive over sender, conversation, body), date presets, sender filter, sort order, empty/loading/error states, **detail** screen with delete confirmation, **settings** (save switch, access row, retention, clear all, withdraw consent, optional app lock, privacy, version) and an in-app **privacy explanation**.
- **Capture pipeline** (pure Kotlin, JVM-tested): exact-package gate → snapshot → `CandidateExtractor` (MessagingStyle messages first, never duplicated by aggregate text; else one body: BIG_TEXT → TEXT → newest text line) → sanitize (control/bidi chars removed, length caps, surrogate-safe) → reject summaries/ongoing/call/blank/count-only → keyed-HMAC dedupe → AES-GCM encrypt → Room.
- **Gate checked twice**: before extraction and again inside the repository write lock immediately before insert (pause/revoke wins races).
- **Encryption**: Android Keystore AES-256-GCM (`previewvault_local_aes_v1`), blob `[v=1][ivLen=12][IV][ct‖tag]`, fresh provider-generated IV each time, fail-closed on tamper/truncation/unknown version; separate Keystore HMAC-SHA256 key (`previewvault_dedupe_hmac_v1`). Sender, conversation and body are encrypted together; the raw notification key is never persisted.
- **Key loss/corruption**: rows that cannot be decrypted are counted and never silently dropped or shown blank; the timeline shows a protected-error banner and an explicit confirm-to-clear that also replaces the keys.
- **Retention/limits**: 7/30 (default)/90 days/forever, hard cap of 3,000 rows (oldest first), applied at app start, after each successful write, and immediately when retention changes.
- **Listener lifecycle**: `onListenerDisconnected` triggers `requestRebind` when access is still granted; access is re-read from the OS on every `onResume`; `onNotificationRemoved` is deliberately a no-op.
- **Privacy hardening**: no `INTERNET`, `allowBackup=false` plus data-extraction rules excluding everything, `FLAG_SECURE`, no logging of any kind, no export/share/clipboard.

## 3. Versions and dependencies (all stable, mutually compatible, verified by a real build)
| Component | Version |
|---|---|
| Gradle (wrapper) | 9.9.1 |
| Android Gradle Plugin | 9.5.1 (built-in Kotlin) |
| Kotlin / Compose compiler plugin | 2.4.21 |
| KSP | 2.3.14 |
| compileSdk / targetSdk / minSdk | 36 / 36 / 26 |
| Compose BOM | 2026.01.01 (Material 3, icons-core, tooling-preview) |
| Activity Compose / Navigation Compose | 1.12.0 / 2.9.8 |
| Lifecycle (runtime/viewmodel compose) | 2.10.0 |
| Room (runtime, ktx, compiler) | 2.8.4 |
| DataStore Preferences | 1.2.0 |
| core-ktx | 1.17.0 |
| kotlinx-coroutines (android/test) | 1.10.2 |
| Tests | JUnit 4.13.2, org.json 20240303 (fixtures only), AndroidX Test ext-junit 1.3.0 / runner 1.7.0, Compose ui-test-junit4, room-testing |

No third-party libraries beyond AndroidX/Kotlin/JetBrains. Newer stable releases of most of these exist (lint reports them); they were deliberately not adopted because the chosen set is the one that was built and tested end to end.

## 4. Decisions and deviations (documented per AGENTS.md precedence rules)
1. **Product wording conflict.** The task prompt describes reading messages "even after the sender unsends them". `AGENTS.md` and `docs/01/05/06` forbid claiming that. The stricter rule won: the app only says *Saved preview*, never *Unsent/Deleted/Recovered*, and the UI explains the limits.
2. **targetSdk 36, not 37.** API 37 is installable, but its behavior changes could not be validated without a physical device, and the specification warns against unverified claims.
3. **Structured messages use `NotificationCompat.MessagingStyle` (AndroidX).** Lint caught that the platform `Notification.MessagingStyle.Message.getMessagesFromBundleArray` exists only on API 30+ (it would have crashed on Android 8–10) and `Person` getters need API 28. The AndroidX reader works on all supported versions. Consequence: a Messenger notification that does not declare a MessagingStyle template is handled by the aggregate-text fallback.
4. **Dedupe atomicity** uses a coroutine `Mutex` around lookup+insert (the doc's "single serialized path" option) instead of a Room transaction; the signature column is a non-unique index because timestamp-less repeats are legitimate after 90 s.
5. **In-memory decrypted cache.** Keystore round-trips are slow, so decrypted rows are cached per process (never on disk) and pruned when rows disappear or on clear-all.
6. **Optional app lock (FR-16, P1) was implemented** as a UI gate using the system prompt: platform `BiometricPrompt` on API 30+ (biometric or screen lock), the device-credential screen on API 26–29. It needs the `USE_BIOMETRIC` permission and does **not** bind the Keystore keys to authentication, so background capture keeps working while the phone is locked (consistent with ADR-008).
7. **`FLAG_SECURE` is always on**, which also blocks screenshots and `adb screencap` of the app. There is no toggle in the MVP.
8. **Fallback heuristics are intentionally narrow:** one-to-one chats use the notification title as sender; count-only summaries (`N new messages`, `N messages from M chats`) are dropped; attachment descriptions (`sent a photo`, …) are tagged *Limited preview* by an English-only pattern, and anything it misses is still stored as ordinary text.
9. **JVM DataStore test limitation:** DataStore's file rename cannot replace an existing file on Windows JVMs, so settings logic is tested against an in-memory `DataStore`, with one real-file persistence test (single write). On Android this limitation does not apply.
10. **Detail/timestamps:** the list and detail show the *capture* time (reliable), not the notification's own time.
11. **JDK:** the build was run with JDK 21 (no JDK 17 on the machine); bytecode targets Java 17 and no `jvmToolchain` is pinned.
12. The merged manifest also contains `com.example.previewvault.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, a signature-level permission AndroidX adds for itself; it grants nothing and is unrelated to networking.

## 5. Acceptance checklist (`docs/08_ACCEPTANCE.md`)
Legend: **PASS** = verified by something that was run; **PARTIAL** = logic verified but an on-device step remains; **UNVERIFIED** = not exercised here.

| ID | Status | Evidence / what remains |
|---|---|---|
| A-01 | PASS | Wrapper (`gradlew`, `gradlew.bat`, `gradle/wrapper/*`), Gradle scripts, sources, resources, README |
| A-02 | PASS | `assembleDebug` succeeded; APK path in §1 |
| A-03 | PASS | All UT-01…UT-20 covered (mapping in §6); 102/102 pass |
| A-04 | PASS | `lintDebug`: 0 errors, 17 warnings explained in §7 |
| A-05 | PASS | §3; minSdk 26 |
| A-06 | PASS | No TODO/FIXME in `app/src`; no seeded or demo data |
| A-07 | PARTIAL | Disclosure, unticked consent, disabled CTA (Compose test) and *Not now* (emulator) verified. Tapping *Continue* into the real Android settings screen was not exercised |
| A-08 | UNVERIFIED | Opening the system screen and the on-resume re-check need a manual run (M-02) |
| A-09 | PARTIAL | Manifest declares the system bind permission; the system bound the service after a shell-level grant on API 36. Not tried through the Settings UI or on other OEMs |
| A-10 | PASS (unit) | Defaults OFF; writes blocked when not consented/paused (CaptureProcessorTest, SettingsStoreTest). Device behavior: M-11 |
| A-11 | PARTIAL | Revocation blocks writes and keeps rows (unit); real revoke on device: M-12 |
| A-12 | PASS | Merged manifest + `aapt2 dump permissions`: only `USE_BIOMETRIC` (+ AndroidX internal); no INTERNET, SMS, contacts, media, accessibility |
| A-13 | PASS | Package gate (unit + instrumented) |
| A-14 | PASS | Unit + instrumented MessagingStyle test (one candidate per message, no aggregate duplicate) |
| A-15 | PASS | Blank/summary/call/redacted fixtures yield nothing |
| A-16 | PASS | Timestamped, 90-second and repeated-message cases incl. fixture scenarios and concurrency |
| A-17 | PASS | Listener removal callback is empty; no unsent/deleted UI strings (grep) |
| A-18 | PARTIAL | Mapper/extractor/storage failures are caught and never logged; no crash seen on emulator. Malformed real Messenger extras: M-06+ |
| A-19 | PASS | Unit (plaintext absent from blob/row, tamper fails cleanly) + instrumented real Keystore |
| A-20 | PASS | HMAC signature only; raw key/body absent from the row (unit) |
| A-21 | PARTIAL | No `Log`/`println` in source (scan) and backups off in merged manifest. Runtime logcat with real content not inspected |
| A-22 | PASS | Unit + instrumented key-reset path; UI banner + confirm. Visual check of banner not done on device |
| A-23 | PASS | Delete one, clear all, 7/30/90/forever, 3,000-row cap (unit; Room retention instrumented) |
| A-24 | PARTIAL | Room + Keystore round trip verified; "survives app/phone restart" is M-17 |
| A-25 | PASS | All screens exist and are connected; launch + navigation smoke-tested on emulator |
| A-26 | PASS | Compose tests for access-off, paused, none-yet and no-match states |
| A-27 | PARTIAL | Row/detail content verified in Compose tests, timestamp formatting in unit tests; visual review on a phone pending |
| A-28 | PASS | ViewModel tests: search/filter and live refresh after capture and delete |
| A-29 | PARTIAL | Logic tested (both access and switch shown, state matrix); visual check pending |
| A-30 | UNVERIFIED | Touch targets ≥48 dp, semantics/headings set, light+dark palettes defined, but TalkBack, large-font and visual dark-mode checks were not run (M-19/M-20) |
| A-31…A-35 | UNVERIFIED | Require a real Messenger notification on a physical phone (see §8) |

## 6. UT/UI/IT traceability
| ID | Where |
|---|---|
| UT-01, 02 | `CandidateExtractorTest` (+ fixtures `messenger_simple_text`, `reject_other_app`) |
| UT-03, 04, 05, 06, 07 | `CandidateExtractorTest` (+ all 12 fixture cases) |
| UT-08, 09, 10, 11 | `MessageRepositoryTest` (+ 4 fixture dedupe scenarios) |
| UT-12 | `CaptureProcessorTest` |
| UT-13, 14, 15 | `CryptoTest`; instrumented tamper test with real Keystore |
| UT-16, 17 | `MessageRepositoryTest` |
| UT-18 | `ViewModelTests` (30 → 7 days applies cleanup) |
| UT-19 | `MessageRepositoryTest` |
| UT-20 | `PreviewFilterTest` |
| Settings persistence, permission-state logic, ViewModels | `SettingsStoreTest`, `PreviewFilterTest` (status resolver), `ViewModelTests` |
| UI-01…04 | `ComposeUiTest` (instrumented, emulator PASS; UI-03/04 exercise the stateless screens, row→detail→delete confirm, search field) |
| IT-01 | `NotificationMapperInstrumentedTest` (PASS on emulator) |
| IT-02 | `KeystoreAndRoomInstrumentedTest` (PASS on emulator; in-memory DB, cross-process restart not covered) |
| IT-03 | NOT RUN (access revocation on a device); logic covered by `CaptureProcessorTest` |

## 7. Lint warnings (17, none blocking)
Newer-version notices for AndroidX/Kotlin/coroutines/org.json, `OldTargetApi` (36 vs 37, see decision 2), `GradleDependency` for compileSdk 37, and `ObsoleteSdkInt` for `mipmap-anydpi-v26` (renaming it to `mipmap-anydpi` broke resource resolution with this AGP, so the working qualified folder was kept).

## 8. Manual QA checklist (real device)
Everything below **requires a physical Android phone** with Messenger and a second consenting account unless marked *(emulator ok)*. Record device/OS/Messenger versions, never message contents.

| ID | Steps | Expected |
|---|---|---|
| M-01 | Fresh install, tap *Not now* *(emulator ok)* | Read-only app, "Saving is not set up", nothing captured |
| M-02 | Reopen disclosure, tick box, *Continue*, enable PreviewVault in Android's Notification access, return | Status rows show access On |
| M-03 | *Start saving previews*; lock phone; account B sends a short text | Entry with exact preview and local time appears |
| M-04 | B unsends the message after the notification arrived | Saved preview remains; no "unsent" badge anywhere |
| M-05 | Swipe the notification away | Saved preview remains |
| M-06 | B sends two messages quickly | Both saved (if extras expose both); no duplicates |
| M-07 | B sends the same text minutes apart | Both saved |
| M-08 | Group chat message | Sender and conversation shown where Android exposes them |
| M-09 | B sends only an image | Only visible text (e.g. "sent a photo") saved as *Limited preview*, no image |
| M-10 | Hide previews in Messenger/Android, receive a message | Nothing invented; empty preview skipped |
| M-11 | Pause saving, B sends a message | Nothing new saved; banner "Capture paused" |
| M-12 | Revoke notification access in Android | Banner "Notification access is off"; no new records; old ones kept |
| M-13 | Re-grant access, resume | Capture works again for new notifications |
| M-14 | Search sender and body words; filter by sender/date | Correct matches, local only |
| M-15 | Delete one entry, then *Clear all saved previews*; restart app | Deletions persist |
| M-16 | Change retention to 7 days with older entries present | Older entries removed immediately |
| M-17 | Force-close the app, then reboot the phone | Entries still readable; access status recomputed; listener reconnects (check capture still works after reboot) |
| M-18 | Airplane mode, receive a notification | Still saved (no network use) |
| M-19 | Open app, check Recent apps thumbnail and try a screenshot | Content hidden/blocked (`FLAG_SECURE`) |
| M-20 | Large font + TalkBack | Actions reachable and readable; also eyeball dark mode |
| M-21 | Turn on *Require device unlock*, background and reopen the app | Unlock prompt appears; capture still works while locked |
| M-22 | Disable battery optimization restrictions on the OEM and retest M-03 after hours idle | Note whether the OEM kills the listener |

## 9. Known limitations
- Cannot recover anything that never appeared in a notification; hidden, redacted, silent, grouped-away or expired previews are lost.
- Messenger's real notification extras are not formally stable; the extraction is validated with synthetic fixtures and platform-built notifications, not live Messenger traffic. Direction (own vs incoming) is only filtered when the notification positively identifies the owner.
- Only `com.facebook.orca`; Messenger Lite, clones, work-profile copies and other apps are out of scope.
- OEM battery managers or *Force stop* can stop capture; the app does not use a foreground service or alarms.
- Loading a full 3,000-row history decrypts each row once through the Keystore on first open; this was not benchmarked on a mid-range phone.
- The whole database file is not encrypted; only sender/conversation/body are, and capture time/source package/HMAC remain plaintext.
- Hardware-backed key storage is device-dependent and is not claimed.
- The app lock protects the UI only.
- Not signed for release; no Play Store review has been done.

## 10. Environment setup performed (for reproducibility)
Installed on this machine, with the user's permission: Android command-line tools (SHA-256 verified against developer.android.com) into `%LOCALAPPDATA%\Android\Sdk`, SDK licenses accepted, packages `platform-tools`, `platforms;android-36`, `build-tools;36.0.0`, `emulator`, `system-images;android-36-ext18;google_apis;x86_64`, an AVD named `pv_test`, and Gradle 9.9.1 (checksum verified) in `C:\DevTools\gradle`. `local.properties` (git-ignored) points Gradle at the SDK. The emulator was shut down afterwards; the AVD/system image can be deleted via SDK Manager if the disk space is not wanted.

## Diagnostics build (0.1.1-diagnostics)
Added after a real-phone report that lock-screen messages were not saved. Settings -> "Diagnostics: why is nothing saved?" shows counters and yes/no facts only (never message text, names or conversations): whether Android granted access, whether the listener service is connected, how many notifications of any app / other Facebook apps / Messenger were received, why each Messenger notification was skipped, and the structure (not content) of the last one, plus plain-language findings. Counters persist in app-private SharedPreferences (excluded from backup) and can be reset. Code: `domain/diagnostics/`, `data/diagnostics/`, `ui/diagnostics/`. Verification: 127 JVM unit tests pass (25 new), `assembleDebug` and `lintDebug` succeed. Not yet verified on a physical phone with real Messenger notifications.
