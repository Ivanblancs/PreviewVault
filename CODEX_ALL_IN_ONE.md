# PREVIEWVAULT — ALL-IN-ONE CODEX BUILD SPECIFICATION

**Standalone use:** Put this file inside an empty repository, open the repository in Codex, and paste the paragraph below. Everything Codex needs for the MVP is included under the prompt and embedded specs in this one file.

## PASTE INTO CODEX

Implement the entire native Android project described in `CODEX_ALL_IN_ONE.md` in this workspace, end-to-end, in one sustained task. Read every section, then create all source files, Gradle project files, manifest, Compose screens, Android notification listener, parser, permission and consent flow, encryption, Room database, search, retention, pause/resume, delete controls, unit tests and documentation. Follow privacy requirements strictly. Only save Messenger notification *previews actually delivered to this device*; do not claim to recover all unsent messages, never fabricate unsent detection, never capture unrelated app notifications, and never add internet permission or network code. Choose stable compatible Android/Gradle/Kotlin/Compose/Room dependencies; minSdk 26. Test, build and lint if tooling exists, fix errors, and write `docs/IMPLEMENTATION_NOTES.md` with honest PASS/FAIL/UNVERIFIED results and any build artifact path. If required SDK/tools are unavailable, finish the code to the best extent possible and report precise remaining verification steps. Do not pause for routine implementation questions, mock the core feature, or stop after planning.

---

## IMPLEMENTATION RULES

- Native Android Kotlin, Jetpack Compose Material 3, Room, Preferences DataStore, Android Keystore AES-GCM and HMAC.
- Exact Messenger Android package `com.facebook.orca`; filter before examining notification content.
- Require explicit user-facing consent and Android Notification Access grant; capture off until explicit toggle ON.
- No backend, no `INTERNET` permission, no tracking, no credentials, no accessibility automation, no attachments or system bypass.
- Sensitive sender/conversation/body encrypted before Room; local data only, cap 3,000 records, default 30-day retention.
- Label saved items **Saved preview** not “Unsent” or “Recovered”. A removed Android notification is *not* proof of deletion.
- Honor acceptance criteria and test vectors below. Report environment limitations rather than inventing success.

---


---

<!-- START 01_PRODUCT_REQUIREMENTS.md -->

# 01 — Product requirements document (PRD)

**Version:** 1.0 | **Date:** 2026-11-18 | **Product:** PreviewVault (working name) | **Target:** Android personal-use MVP

## Problem
A person receives a Messenger message that is later removed before they open it. They want to retain the **notification preview that was actually delivered to their own device**, without logging into a third party's account or collecting data from external servers.

## Product promise
> “Save the message previews that arrive in your Android notifications, so you can revisit them later.”

Avoid: “Recover any deleted or unsent message”; “See everything people delete”; “Read hidden conversations.” The app cannot make those promises.

## Persona and context
An individual using their own unlocked Android phone and Messenger, who voluntarily enables access and wants a private, searchable history of Messenger notification previews. No employer monitoring, parental monitoring, spying, remote access, or multi-user/admin dashboard.

## MVP functional requirements
| ID | Priority | Requirement | Success criteria |
|---|---|---|---|
| FR-01 | P0 | Explain the disclosure before requesting notification access | User sees which data is read, how stored, and how to stop |
| FR-02 | P0 | Open Android Notification Access settings | System permission enabled only by user |
| FR-03 | P0 | Observe Messenger notifications from `com.facebook.orca` | NotificationListenerService processes new posts while active |
| FR-04 | P0 | Extract sender/conversation/message preview from available notification extras | Never invent missing text or bypass OS redaction |
| FR-05 | P0 | Ignore non-Messenger apps, non-message notifications, empty content, group summaries | No unrelated app content in storage |
| FR-06 | P0 | Store useful previews encrypted at rest in local Room database | Keystore AES-GCM encrypts sensitive fields before storage |
| FR-07 | P0 | Display previews in timeline newest-first | Timestamp, sender label, preview, source indicator |
| FR-08 | P0 | Search saved items on device | Sender, conversation, message text; no remote queries |
| FR-09 | P0 | Pause/resume capture | Pause means no further captures; clearly shown |
| FR-10 | P0 | Delete one saved item or all saved items | Destructive actions have meaningful confirmation where needed |
| FR-11 | P0 | Default retention and automatic cleanup | 30 days default, configurable 7/30/90 days/forever; maximum 3,000 entries |
| FR-12 | P0 | Explain inaccessible preview limits and permission errors | Accurate empty/disabled states, no fake records |
| FR-13 | P0 | Automated tests for parser, filter, dedupe, retention, encryption roundtrip | Tests run locally if tools exist |
| FR-14 | P0 | Source project/Gradle/README can build Android debug APK | Build instructions, explicit verification status |
| FR-15 | P1 | Filter timeline by source and date | Messenger only in MVP; optional date filters if time permits |
| FR-16 | P1 | Optional local app lock | **Defer** unless all P0s completed and tested |

## Core user flows
1. **First launch:** Launch -> brief benefit -> prominent disclosure -> acknowledge consent -> open Android system Notification Access -> return -> enable capture -> explain Messenger notification previews must be visible.
2. **Capture:** Messenger creates visible text notification -> OS invokes listener -> filter -> extract -> sanitize -> dedupe -> encrypt -> persist -> timeline reflects data.
3. **Review:** Open app -> timeline -> tap entry -> detail view; use search to locate remembered text.
4. **Control:** Settings -> pause capture and confirm status; settings -> adjust retention; clear all with confirmation; revoking OS access is shown as disabled.
5. **Failure:** No message body available -> skip instead of inventing it; decryption key problem -> show protected error state and explicit choice to clear local data, never silently discard.

## Functional constraints
- The first supported source is `com.facebook.orca`. Other Messenger variants, clones, dual-app work profiles, or OEM-modified package names are **not guaranteed** and are **not** in scope.
- No parsing Messenger in-app database/files, no login tokens, no network scraping, no Accessibility Service, and no screenshot recording.
- A preview may show generic text such as “sent an attachment”; record it as a preview of limited detail **only when actually present**; do not pretend attachment contents were captured.
- A notification can be replaced, grouped, removed, or redacted by the OS or Messenger. These behaviors vary by device and version.

## Non-functional requirements
| ID | Requirement |
|---|---|
| NFR-01 | Offline by construction; no internet permission or network code |
| NFR-02 | No message/sender content in logs, errors, analytics, or crash reports |
| NFR-03 | No unnecessary foreground or persistent service; use platform notification listener |
| NFR-04 | Graceful listener disconnect/reconnect and grant revoke |
| NFR-05 | Main thread never performs crypto or database work |
| NFR-06 | Responsive UI for up to 3,000 records using paging or bounded flows |
| NFR-07 | Accessibility: large text, screen-reader labels, adequate contrast, meaningful empty states |
| NFR-08 | All sensitive content remains on device and excluded from backup/transfers where possible |
| NFR-09 | Source code readable and maintainable, bounded complexity, useful tests |

## Explicit non-goals for MVP
iOS; web or desktop app; cloud backups; third-party sync; multi-device sync; Messenger credential access; Facebook APIs; retrieval of older Messenger messages; reconstruction of encrypted or hidden notifications; audio/image/video recovery; spying on another device; automatic proof of unsend; Google Play publication; monetization; background file uploads; notification reply interception.

## Metrics without telemetry
Success measured with **local manual tests**, not user tracking: permissions grant flow completed, preview captured end-to-end, preview retained after notification removal, search matches, pause enforced, delete/retention enforced, and no network permission found in merged manifest.

## Definition of done
See `08_ACCEPTANCE.md`. Never mark untestable device behaviors as verified just because unit tests pass.


<!-- END 01_PRODUCT_REQUIREMENTS.md -->


---

<!-- START 02_ARCHITECTURE.md -->

# 02 — Technical architecture

## Technology choices
- **Language/UI:** Kotlin + Jetpack Compose + Material 3; single-activity architecture; Navigation Compose.
- **Android compatibility:** minSdk 26. `compileSdk`/`targetSdk` set to current stable versions supported by installed Android Gradle Plugin; document actual values. For Play distribution in the future, recheck current target SDK policy.
- **Build:** Gradle Kotlin DSL, Gradle Wrapper, version catalog (`gradle/libs.versions.toml`), Kotlin 2.x Compose Compiler Gradle plugin when compatible; prefer stable versions and official Compose BOM.
- **State:** ViewModel + StateFlow; Lifecycle-aware collection in Compose.
- **Data:** Room + Kotlin coroutines/Flow; Preferences DataStore for consent, enabled flag, retention, and UI preferences.
- **Encryption:** JCA AES/GCM/NoPadding and Android Keystore, separate HMAC-SHA256 Keystore key for opaque dedupe tags. Sensitive payload encrypted as Room BLOB; no SQLCipher required for MVP.
- **Dependency injection:** Manual small AppContainer/Application wiring preferred; Hilt is optional only if it is clearly simpler and properly tested. Avoid gratuitous architecture/framework layers.
- **Tests:** JUnit + kotlinx-coroutines-test, parser/domain tests with synthetic fixtures; Room in-memory instrumented tests; Compose UI tests where feasible.

## Conceptual flow
```text
[Android system / Messenger posts notification]
                   |
     [NotificationListenerService]
                   |
            [Package gate]
                   |
      [Android notification mapper]
                   |
  [Pure Kotlin candidate extraction / sanitize]
                   |
        [Capture enabled? consent?]
                   |
        [Deduplication policy]
                   |
       [Android Keystore encrypt]
                   |
              [Room DB]
                   |
           [Repository Flow]
                   |
         [ViewModel and Compose]
```
All work triggered by service callbacks must be dispatched to an application-managed coroutine scope on `Dispatchers.IO`; do not block listener/main threads. Handle `onListenerDisconnected` and reconnect via platform lifecycle, not polling or stealth workarounds. Scope should be canceled on application termination; use structured concurrency and exception handling. Show errors without exposing content.

## Suggested directory/package tree
```text
app/src/main/java/com/example/previewvault/
  PreviewVaultApplication.kt
  MainActivity.kt
  core/
    permissions/NotificationAccessMonitor.kt
    crypto/KeystoreCrypto.kt
    crypto/KeystoreHasher.kt
    time/Clock.kt
  capture/
    MessengerNotificationListener.kt
    AndroidNotificationMapper.kt
    CandidateExtractor.kt
    CapturePolicy.kt
    CaptureProcessor.kt
  data/
    local/PreviewVaultDatabase.kt
    local/CapturedMessageDao.kt
    local/CapturedMessageEntity.kt
    preferences/UserSettingsStore.kt
    repo/MessageRepository.kt
  domain/
    model/NotificationSnapshot.kt
    model/MessageCandidate.kt
    model/SavedPreview.kt
    model/CaptureStatus.kt
    usecase/CaptureMessageUseCase.kt
  ui/
    navigation/AppNavHost.kt
    onboarding/OnboardingScreen.kt
    timeline/TimelineScreen.kt
    detail/PreviewDetailScreen.kt
    settings/SettingsScreen.kt
    components/...
    theme/...
app/src/test/...        (pure Kotlin unit tests)
app/src/androidTest/... (Room, end-to-end, UI tests where environment permits)
```
This tree is a recommendation; equivalent organization is acceptable as long as responsibilities stay separate and code compiles.

## Interfaces and input contracts
### NotificationSnapshot
An immutable **non-Android** type, built at the OS boundary:
```kotlin
data class NotificationSnapshot(
  val packageName: String,
  val notificationKey: String,
  val postedAtEpochMs: Long,
  val notificationId: Int,
  val isGroupSummary: Boolean,
  val title: String?,
  val conversationTitle: String?,
  val text: String?,
  val bigText: String?,
  val textLines: List<String>,
  val messages: List<SnapshotMessage>,
  val category: String?
)
data class SnapshotMessage(
  val sender: String?,
  val text: String?,
  val timestampEpochMs: Long?
)
```
Use equivalent names if clearer; preserve the data semantics and nullability.

### MessageCandidate
```kotlin
data class MessageCandidate(
  val sourcePackage: String,
  val notificationKey: String,
  val sender: String?,
  val conversation: String?,
  val previewText: String,
  val messageTimestampEpochMs: Long?,
  val capturedAtEpochMs: Long,
  val contentKind: ContentKind // TEXT or LIMITED_PREVIEW
)
```
`MessageCandidate` is ephemeral; never persist its raw text except inside encrypted payload.

### SavedPreview
ID, capturedAt, sourcePackage, *decrypted in-memory* sender/conversation/body, contentKind. Detail view should show that it is notification text, not verified Messenger chat state.

## Process boundaries
1. **OS boundary:** `MessengerNotificationListener` converts `StatusBarNotification` into a snapshot. Do not include Android objects in pure parser tests.
2. **Capture domain:** Filter allowed package, sanitize captured strings, reject summary/non-message notifications, prefer individual `MessagingStyle` items to aggregated notification text, and make deterministic dedupe decisions.
3. **Data boundary:** Repository encrypts payload before Room write, and decrypts only while retrieving user-visible records. DB schema tracks metadata and opaque dedupe tags only.
4. **Presentation boundary:** Compose UI reacts to status and repository Flow; it must never request notification access automatically or fabricate notification data.

## Permission and state handling
Model `NOT_CONSENTED`, `PERMISSION_OFF`, `PAUSED`, `ACTIVE`, and `ERROR` distinctly. State determination should be derived from persisted consent/capture flag, current OS notification-listener grant, and last known service connectivity. Treat grant as authoritative. Use `NotificationManager.isNotificationListenerAccessGranted(ComponentName)` if supported, with a tested compatible fallback; recheck in `onResume` after returning from system settings. Never assume opening the settings intent granted anything.

## Critical implementation subtleties
- The service has a process lifecycle independent of UI. Instantiate data dependencies through `Application` or safely initialized singletons, not an Activity ViewModel.
- A `NotificationListenerService` receives **updates**, not just first-time messages; avoid saving every update as a new message.
- `Notification.EXTRA_MESSAGES`, `EXTRA_TEXT_LINES`, `EXTRA_BIG_TEXT`, and `EXTRA_TEXT` are alternative representations; a single notification may contain the same text in several fields. Do not capture duplicates across these alternatives.
- Different OEMs and Messenger versions vary. Keep parsing deterministic, minimal, and testable.
- Service callbacks can occur concurrently; make insert+dedupe atomic in a Room transaction or serialized processing path.
- Capture enabled check should occur **immediately before** persistence to avoid inserting pending events after a pause request.

## Source/version hygiene
Use official, stable repositories (`google()`, `mavenCentral()`), no abandoned crypto library, no unnecessary third-party parsers, and a Gradle wrapper. Never include real passwords, keys, or an Android signing keystore in the repository.


<!-- END 02_ARCHITECTURE.md -->


---

<!-- START 03_NOTIFICATION_PIPELINE.md -->

# 03 — Notification ingestion specification

## Scope
Use Android `NotificationListenerService`. Messenger package allowlist is initially the **single exact value** `com.facebook.orca`. Do not read or store events from other apps; do not use `AccessibilityService`, app database access, remote tokens, Messenger account login, or Android system exploitation.

## Listener registration
Declare a non-exported listener service with Android's `android.permission.BIND_NOTIFICATION_LISTENER_SERVICE` **on the `<service>` element** and the `android.service.notification.NotificationListenerService` intent filter. This is a system binding permission and must not be represented as an ordinary runtime permission dialog. Open Android's `Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS` for user grant. Confirm manifest wiring against current Android documentation.

Minimal shape, to be adapted to correct class name:
```xml
<service
    android:name=".capture.MessengerNotificationListener"
    android:label="PreviewVault notification access"
    android:permission="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE"
    android:exported="false">
    <intent-filter>
        <action android:name="android.service.notification.NotificationListenerService" />
    </intent-filter>
</service>
```
Do **not** query historical notifications or reconstruct the past. `onNotificationPosted` should capture new posts only after permission/consent and capture enabled. If Android requires a service `exported` value compatible with binding on target API, validate at build/runtime and document it; the system should be the only permitted binder.

## Stage-by-stage algorithm
1. Receive `onNotificationPosted(StatusBarNotification)`; catch/log only **sanitized error codes**, never raw extras or text.
2. Immediately reject if `sbn.packageName != "com.facebook.orca"`.
3. Snapshot only required fields; get `notification.extras`; reject invalid/unparseable input. Reject `Notification.FLAG_GROUP_SUMMARY` and call/ongoing/system notification categories when distinguishable.
4. Extract `MessagingStyle` messages (`Notification.EXTRA_MESSAGES`) first. Use Android's public `MessagingStyle.Message` bundle conversion as appropriate. Capture each nonblank received-message text with its own optional sender and timestamp. **Avoid outgoing/self-authored messages when reasonably identifiable from person metadata; when uncertain do not assert direction.**
5. If individual messages exist, do **not** also save `EXTRA_TEXT`, `EXTRA_BIG_TEXT`, or `EXTRA_TEXT_LINES` for the same notification. If not, select **one** best available body: `EXTRA_BIG_TEXT` (nonblank), else a useful `EXTRA_TEXT_LINES` item/sequence if reliably individual messages, else `EXTRA_TEXT`.
6. Use title/conversation title as display metadata; sender may be title for single-person chats and may differ in groups. Do not manufacture sender names. UI fallback: `Unknown sender`.
7. Trim whitespace, remove control characters that make UI unsafe, limit each field (e.g., body max 2,000 characters; sender/conversation max 150), preserve useful UTF-8 and newlines; do not silently replace an unavailable body with fabricated prose.
8. Reject empty/non-informative previews (`null`, blank, generic “new message” without actual preview, e.g. count summaries) using conservative documented rules. Do not overfit English-only phrases to suppress legitimate content. A real phrase like “sent a photo” may be stored as **LIMITED_PREVIEW** if it appeared in the notification.
9. Recheck consent, app enabled flag, and system grant just before inserting.
10. Compute opaque HMAC dedupe signature and apply dedupe policy; encrypt the sensitive JSON payload; persist transactionally; enforce retention and cap asynchronously.
11. UI repository emits updated records. Never show a `Deleted` badge solely because a notification was subsequently removed.

## Data priority and duplicate policy
- **Primary source:** `EXTRA_MESSAGES` individually timestamped. Prefer these over aggregate text. Do not duplicate text pulled from multiple keys in the same notification.
- **Fallback:** one preview per notification update when structured messages unavailable.
- **Timestamped messages:** HMAC input consists of source package + notification key + sender + conversation + exact normalized text + reliable message timestamp. Same signature should save only once indefinitely; later different message timestamp is a distinct item.
- **No reliable message timestamp:** HMAC of source package + notification key + sender + conversation + normalized text. Treat as duplicate **only if** the same signature was inserted within the past 90 seconds; later repeats may be distinct. This is a deliberate heuristic; document rare duplicate/missed-repeat tradeoffs.
- Perform dedupe lookup + insert in a transaction or single serialized worker so parallel callbacks cannot race.
- Store no plaintext message hash. An opaque keyed HMAC signature is acceptable metadata.

## Removal/unsend behavior
`onNotificationRemoved` may fire for taps, swipes, channel changes, clear-all, timeouts, notification replacements, app logic, and OS cleanup. Therefore:
- **MUST NOT** equate removal with an unsend.
- Do not mark message deleted/unsent based on removal or edit the saved text.
- Never promise that message was retained after an unsend unless the user visually verifies it in Messenger. UI label **Saved preview**.
- If Messenger emits an explicit unsent-message notification, treat it as an independent ordinary notification if it passes the content policy; do not infer precise mapping to an earlier record in MVP.

## Limits and failure behavior
| Situation | Required outcome |
|---|---|
| User has not enabled notification access | No capture; show setup path |
| Capture paused in app | Do not write further records |
| Notification preview hidden in Messenger settings | Don't store unseen body; show educational guidance |
| Phone is offline | Capture still works locally if notifications arrive |
| App is force-stopped/OEM restricted | No promise of guaranteed capture; explain OS limitations |
| App opened while notification arrives | Captures only if Messenger/OS actually posts the notification |
| Notification updated/reposted | Avoid duplicates as specified |
| A notification is swiped away | Stored preview remains; never badge `unsent` |
| A message contains only image/media | Store limited visible text only; no image extraction |
| Secret/OTP content redacted by Android | Don't reconstruct or bypass; skip empty/redacted content |
| A malformed/huge extra arrives | Safely skip/truncate, no crash/no raw logs |
| User grants then revokes access | Show permission off, stop captures |

## Testability
The Android mapper converts platform objects into `NotificationSnapshot`. The extractor + policy are **pure Kotlin** functions taking that snapshot. No Android runtime is necessary for these unit tests. Android integration tests can construct platform `Notification` objects and validate mapping separately. Synthetic cases are in `testdata/notification_cases.json`.

## Performance
No network, no file writes outside Room, no bitmap/audio extraction. Set bounds on string lengths and list counts. Avoid repeated heavy parsing on main thread. Keep UI smooth when multiple notification updates arrive.


<!-- END 03_NOTIFICATION_PIPELINE.md -->


---

<!-- START 04_DATA_AND_ENCRYPTION.md -->

# 04 — Data model, security at rest, and retention

## Trust and storage model
A user intentionally grants the app notification access. The Android system may deliver private third-party conversation previews. PreviewVault stores **only Messenger preview data** and must protect it. The Room DB is app-private, but plaintext sensitive fields must additionally be encrypted using Android Keystore.

## Database schema — version 1
Implement a `CapturedMessageEntity` (Room):
| Column | Type | Notes |
|---|---|---|
| `id` | LONG PK auto-generated | Internal only |
| `source_package` | TEXT NOT NULL | Always `com.facebook.orca` for MVP |
| `captured_at_ms` | LONG NOT NULL | Wall-clock capture timestamp |
| `message_at_ms` | LONG NULL | Notification-supplied timestamp when available |
| `content_kind` | TEXT/INT NOT NULL | `TEXT` or `LIMITED_PREVIEW` |
| `dedupe_signature` | TEXT/BLOB NOT NULL | HMAC, no raw text, indexed |
| `signature_has_message_time` | BOOLEAN NOT NULL | Determines dedupe uniqueness policy |
| `encrypted_payload` | BLOB NOT NULL | Sensitive data; encrypted UTF-8 JSON |
| `schema_version` | INT NOT NULL DEFAULT 1 | Crypto payload version / migration readiness |

`encrypted_payload` plaintext before encryption:
```json
{
  "sender": "Alex",
  "conversation": "Project chat",
  "body": "Can we talk tomorrow?",
  "notificationKey": "not persisted in cleartext",
  "payloadVersion": 1
}
```
**Do not put the raw notification key inside plaintext persistent metadata.** Including it inside encrypted JSON is optional; avoid retaining it unless needed. `sender`, `conversation`, and `body` **must** be encrypted together. No message content in file names, SQL query strings, debug artifacts, app logs, or backups. `source_package` and timestamps are allowed as plaintext metadata; therefore do **not** describe the entire database file as fully encrypted.

## Encryption specification
- Use Android Keystore with an **app-local non-exportable AES-256 key**, algorithm `AES`, block mode `GCM`, padding `NoPadding`, and `Cipher.getInstance("AES/GCM/NoPadding")`.
- Generate a fresh unique 12-byte (96-bit) IV per encrypted payload via the JCA Cipher/random provider; authentication tag length 128 bits. Never reuse an IV with the same key.
- Serialized binary blob should be versioned: `[1-byte version = 1][1-byte IV length = 12][12-byte IV][ciphertext || 16-byte GCM tag]`. Validate lengths before decrypting; fail closed on bad tag/unknown version.
- Keystore alias: `previewvault_local_aes_v1`; keys may be software- or hardware-backed depending on device. Do not claim universal hardware-backed security.
- Separate Keystore `HmacSHA256` key `previewvault_dedupe_hmac_v1` for dedupe signatures (or another equivalently secure keyed MAC). Do not use raw SHA-256 of message bodies, which may leak short known plaintext by dictionary matching.
- Keystore keys persist over ordinary app restarts. Disable app backup/cloud transfer because restored DBs cannot assume restored Keystore keys.
- Do not log plaintext exception details that might include payload. Avoid logging authentication tags or keys. Wipe plaintext buffers where practical, but do not claim complete memory erasure under Kotlin/Java GC.
- No default user-authentication requirement on the AES key (this would prevent background capture while the device is locked); optional app-open biometric gate can be added later independently.

## Key-loss/error handling
If Keystore key is inaccessible, authentication fails, or data is corrupt:
1. Never silently recreate the key while leaving unreadable records to appear as empty messages.
2. Do not crash in a loop or print raw message values.
3. Show a protected error view: “Saved previews can't be opened on this device. You can clear local history and start fresh.”
4. Provide **explicit** confirm-to-clear action; after clearing, reinitialize keys safely. Report any continuing error.
5. Never upload data or ask for Messenger credentials to recover the local key.

## De-duplication / integrity
- Implement timestamps and HMAC signatures per `03_NOTIFICATION_PIPELINE.md`.
- For `signature_has_message_time=true`, insert only if an identical signature does not exist (unique if implementing a separate indexed lookup); for timestampless signatures, same tag is duplicate only if the newest matching row was captured within 90 seconds.
- A single unconditional unique DB index on signature **cannot** support recurring timestampless messages after 90 seconds. Use an appropriate composite key, nullable context, or query+transaction; explain the choice.
- Cryptographic GCM tag detection must reject modified ciphertext. Parser catches malformed or truncated data safely.

## Retention and deletion
- Default retention = 30 days. User options = 7, 30, 90 days, Forever.
- Default maximum = 3,000 records; trim oldest records when exceeded, even with `Forever` retention, to bound resources. Mention this in settings.
- Apply cleanup at startup, after successful writes (batched/debounced where necessary), and when retention setting changes; no persistent foreground service or alarm required.
- User can delete a single entry from detail view and delete **all** saved entries after confirmation. Clear-all must remove actual persisted records and in-memory UI state.
- App should be backup-excluded by explicit manifest/backup settings; disable backup and test data extraction behavior for target API where possible.
- Don't implement data exports/share/clipboard in MVP (sensitive content leakage concern).

## Query and search performance
- Room exposes ordered pages or limited Flow of metadata/ciphertext records; decryption on `Dispatchers.IO`, never Compose thread.
- With max 3,000 entries, decrypting bounded results in-memory for local search is feasible. If using pagination, search may query in-memory cached decrypted content; avoid storing plaintext full-text search indexes on disk.
- Filter by date/source via plaintext metadata, search sender/conversation/body **after decrypting**. Case-insensitive search should support normal Unicode text. No network calls or background data exfiltration.

## Migrations and reproducibility
Export Room schema JSON in `app/schemas/`, implement named DB migrations when fields change, keep schema version 1 for MVP, and test schema validation. Avoid `fallbackToDestructiveMigration` for users' saved private history. App uninstall necessarily deletes history and Keystore keys; communicate this.


<!-- END 04_DATA_AND_ENCRYPTION.md -->


---

<!-- START 05_UI_UX.md -->

# 05 — UI/UX specification and exact product copy

## UX principles
Friendly, straightforward, private. The app must never claim to recover messages it did not actually capture. Use Material 3 and a calm neutral theme; system dark/light mode. Compose components should be readable with large font settings. No fake screenshots, demo records, or marketing banners on production screens.

## App navigation
```text
Launch
  ├── Not consented -> Welcome / Privacy disclosure -> Android Notification Access -> Setup status
  └── Already consented -> Timeline
Timeline <-> Search field
  ├── Message row -> Preview detail -> Delete single entry
  └── Settings -> Capture toggle / Access status / Retention / Clear all / About
```
On reopening from Android Settings, check actual listener access; permissions may be off even though the user visited the Settings page.

## Screen A — Welcome and first-run disclosure
**Heading:** `Keep the previews you receive`

**Description:** `PreviewVault saves the text shown in Messenger notifications on this Android device, so you can find it later. It can't retrieve past messages, hidden text, or messages that never appeared in a notification.`

**Disclosure block (must be prominent before opening OS Settings):**
> Notification access lets PreviewVault receive notifications posted on this phone. PreviewVault is built to process only Facebook Messenger notifications, and stores available sender names and message preview text locally with encryption. Other apps' notification content is ignored. Nothing is uploaded. You can pause capture, revoke access in Android Settings, or delete history at any time.

**Checkbox:** `I understand what notification access permits and agree to local capture of Messenger notification previews.`

**Primary CTA:** `Continue to notification access` (disabled until user actively checks acknowledgement).

**Secondary:** `Not now` (enters app read-only; no capture).

System settings must be opened by explicit user gesture and not silently enabled.

## Screen B — Setup status
At top, clear status row:
- `Notification access: Off` / `On` based on OS grant.
- `Saving previews: Paused` / `Active` based on consent, OS grant, and toggle.
- `Messenger notifications: Must be enabled in Messenger and Android` (show as guidance, not a detected assertion unless measurable).

CTAs by state:
- Access off: `Open Android settings`, explanatory note: `Grant notification access to PreviewVault, then come back.`
- Access on and capture off: `Start saving previews`.
- Active: `Go to saved previews`.

A help note: `If Messenger hides message previews, PreviewVault won't be able to read them.`

## Screen C — Timeline/home
**Top bar:** `Saved previews` and Settings icon.

**Status strip:**
- Green-ish subtle indicator: `Capture active` only when consent + system grant + toggle are all true.
- Muted indicator: `Capture paused` when switch off.
- Warning text: `Notification access is off` when OS revoked; `Manage access` actionable.

**Search:** placeholder `Search names or previews`; search within local saved records. Show empty-query full timeline, case-insensitive substring matching. Clear query button.

**Message row:**
```text
[icon]  Alex                           Today 2:15 PM
        Saved preview
        Can we talk tomorrow?
```
For group chat include conversation label as a secondary line when known. Display only persisted values, never invent `unsent` status. Tap -> detail.

**Empty states:**
- Permission off: `Notification access is off` + `Enable access to start saving previews.`
- Capture paused: `Capture is paused` + `Saved previews will remain here, but new ones won't be saved.`
- No data, active: `No previews saved yet` + `When Messenger sends a notification with visible message text, it'll appear here.`
- Search no results: `No matches` + `Try another word or sender name.`
- Error decrypting: show limited recovery copy, never raw exception.

Use LazyColumn with stable keys, accessible touch targets, timestamps using device locale/timezone, and notched screen safe areas.

## Screen D — Detail
**Title:** `Saved preview`

Fields: sender (or `Unknown sender`), group/conversation if available, local date/time captured, source `Messenger notification`, preview text (selectable? no; clipboard export disabled for MVP), optional tag `Limited preview` if generic attachment/text-only description.

**Context note:** `This is what appeared in an Android notification, not a live view of Messenger.`

**Action:** `Delete preview` -> confirm dialog `Delete this saved preview? This can't be undone.` -> perform deletion -> return to timeline.

## Screen E — Settings
Sections:

**Capture**
- Switch: `Save new Messenger previews` (default OFF until consent and OS access).
- Access row: `Android notification access` [Granted/Not granted], CTA `Manage access`.
- Note: `Notification access remains enabled in Android even if saving is paused here. Revoke it in system settings to remove access completely.`

**History**
- Retention dropdown: `Automatically delete after` [7 days, 30 days (default), 90 days, Keep until storage limit].
- Note: `To protect your storage, the app keeps up to 3,000 entries, deleting oldest items first.`
- Dangerous action: `Clear all saved previews` -> confirm `Delete all saved previews? This can't be undone.`

**Privacy & about**
- `All previews stay on this device. Sensitive fields are encrypted locally. No accounts or cloud sync.`
- `View privacy explanation` opens in-app About page (not remote website).
- `PreviewVault is independent and is not affiliated with Meta or Messenger.`
- `Version` from actual BuildConfig/package information.

## Accessible UX and visual details
- Respect large text/font scaling, TalkBack, display scaling, screen insets, keyboard navigation.
- Buttons and toggles must have semantic labels; contrast ratio target WCAG AA for ordinary text.
- No manipulative permission dark patterns. Users can keep app installed without granting access.
- Do not hide system-granted-but-in-app-paused status; show both clearly.
- Suppress sensitive content in Android recent-app thumbnails when practical (`FLAG_SECURE` on timeline/detail by default); test Android API behavior and disclose any exceptions.
- Use preview body text with maximum display lines in list; full available stored text in detail. Support emoji/Unicode.

## Copy rules
Never use: `Recovered deleted message`, `Sender unsent this`, `Read any message`, `100% guaranteed`, `See private messages`. Prefer: `Saved preview`, `Received notification`, `Notification access`, `Captured at`, `Limited preview`, `Unavailable text`.


<!-- END 05_UI_UX.md -->


---

<!-- START 06_PRIVACY_AND_POLICY.md -->

# 06 — Security, privacy, platform policies, and threat model

## Sensitive-data handling
This app reads **notification previews on the owner's phone** and stores sender and conversation text. Such content may be personal/sensitive information about the user and other people. Collect only what is essential to the user's requested local saved-history functionality. The permission request must be specific, opt-in, clearly explained, and revocable.

## Boundaries (hard requirements)
- **No network permission, network client, background upload, cloud, ad SDK, analytics, remote monitoring, or remote debugging endpoint.** Inspect final merged Android manifest for `android.permission.INTERNET` and remove if pulled in unintentionally.
- **No Facebook login, account cookies, credentials, token collection, Messenger private APIs, in-app conversation database access, Accessibility Service, screen recording, rooting, or hidden bypass.**
- **No reading notifications from other packages beyond the exact Messenger allowlist**; service is necessarily granted broad OS access but should discard unrelated notification objects immediately.
- **No collection of OTP/SMS/2FA**; not in source allowlist and never attempt to circumvent Android redaction.
- **No media recovery.** Do not read URI permissions, attachments, screenshots, bitmaps, audio, video, or photos. Store visible text only.
- **No hidden monitoring**. The app must visibly explain its function, active/pause state, and how to revoke access.
- **No sharing/export in v1**; especially no one-tap sharing of private conversations.

## Threat model
| Threat | Risk | Mitigation |
|---|---|---|
| Another installed app reads app files | Local confidentiality | Android app sandbox + AES-GCM encrypted sensitive fields |
| Phone backup exposes or restores data without key | Confidentiality/data corruption | Disable backups/transfers; handle missing keys explicitly |
| Notification service sees unrelated notifications | Over-collection | Filter package before inspecting extras; drop all other apps |
| Wrong status suggests sender unsent | Misleading inference | Label `Saved preview`; no deletion detection from removal |
| Debug logs leak content | Confidentiality | Never log text/title/notification extras/keys |
| App crash leaves raw content in exception | Confidentiality | Sanitize errors, no raw payload logging |
| Tampered DB payload | Integrity | AES-GCM authentication; safe error state |
| Unauthorized shoulder-surfing | Visual privacy | FLAG_SECURE in sensitive screens when supported; device lock recommended |
| Denial by many notifications | Storage/performance | Trim/size limits and 3,000-entry cap |
| Permission revoked while processing | Unexpected capture | Gate again before insert and update status on resume |

## Consent
- Show product-specific **prominent disclosure before** sending user to system notification access settings. A checkbox must be actively checked, or an equivalent explicit consent interaction performed.
- Consent at rest: store acknowledgement timestamp (UTC milliseconds) and disclosure version. Do not treat OS grant alone as consent to PreviewVault's app-level capture feature.
- Default app capture toggle OFF until consent and explicit Start action. If user revokes consent (via settings optional), stop storing new events and explain existing saved history remains unless cleared.
- Notification listener access is controlled through Android Settings; explain that pausing within PreviewVault **does not revoke system-level access**.
- Do not open system settings without user interaction.

## Google Play policy and distribution
MVP is intended for local development/private sideload testing. A future public release needs a fresh policy and content review, especially Google Play's Personal and Sensitive User Data and prominent disclosure requirements. Do not assert that Play approval is guaranteed. Prepare a truthful data-safety statement based on actual final code. Verify third-party app names/branding are not confusing.

## Android platform behavior
- Android's notification APIs and restrictions vary by OS/version, OEM, work profile, and Messenger release.
- Android 15 introduced OTP/sensitive-notification redaction changes. Never bypass redaction; show only delivered text if available.
- A NotificationListenerService sees posted notifications, not a guaranteed comprehensive history. App stop, force stop, permission revoke, notification suppression, and OEM restrictions can cause misses.
- A notification's removal or modification **is not evidence** of a sender unsending a message.

## Privacy explanation for About screen
`PreviewVault uses Android's notification access permission to save text previews received from Messenger on this phone. It stores the visible text and available sender/conversation labels locally, encrypts sensitive fields, and does not transmit them to a server. You can pause saving, delete records, or revoke notification access in Android Settings. It cannot recover messages that were never displayed in a notification.`

## Developer security checklist
- [ ] Manifest contains no `INTERNET`, `READ_SMS`, `READ_CONTACTS`, `QUERY_ALL_PACKAGES`, `READ_MEDIA_*`, `BIND_ACCESSIBILITY_SERVICE`, or unneeded permissions.
- [ ] Code has no `android.util.Log` with message payload, content title, conversation, or raw extras.
- [ ] Only Messenger package filtered before extras extraction.
- [ ] Listener not exposed in a way that lets arbitrary apps invoke data extraction.
- [ ] Consent recorded and enforced at write time.
- [ ] Sensitive fields encrypted with authenticated encryption and fresh IV.
- [ ] Dedupe tag is keyed HMAC, not plain content hash.
- [ ] Backups off; debug configurations do not export sensitive data.
- [ ] Android recent-app/screenshot leak mitigations evaluated.
- [ ] Clear/delete actually deletes rows; no hidden second plaintext cache.
- [ ] Third-party dependency list/license and versions documented.
- [ ] UI and README reflect limits without sensational claims.

## Official policy references
- Android NotificationListenerService: https://developer.android.com/reference/android/service/notification/NotificationListenerService
- Notification data and extras: https://developer.android.com/reference/android/app/Notification
- Android Keystore/cryptography: https://developer.android.com/privacy-and-security/cryptography
- Backup data handling: https://developer.android.com/identity/data/autobackup
- Android 15 privacy changes: https://developer.android.com/about/versions/15/behavior-changes-all
- Google Play user data policy: https://support.google.com/googleplay/android-developer/answer/10144311
- Google Play prominent disclosure: https://support.google.com/googleplay/android-developer/answer/11150561


<!-- END 06_PRIVACY_AND_POLICY.md -->


---

<!-- START 07_TEST_PLAN.md -->

# 07 — QA/test plan

## Test strategy
Tests use **synthetic messages only**. Do not collect real Messenger history or publish real chat contents in screenshots, logs, or repositories. Pure parsing/dedupe logic must have JUnit tests; Android-bound mapping/Room/Keystore should have instrumentation tests where an emulator/device is available. Integration with Messenger requires a real phone and two consenting test accounts.

## Automated tests: required
| Test ID | Layer | Setup/action | Expected |
|---|---|---|---|
| UT-01 | Pure filter | `packageName = com.facebook.orca` with useful body | Candidate emitted |
| UT-02 | Pure filter | Package `com.whatsapp`, same text | No candidate |
| UT-03 | Parser | MessagingStyle with two individually timestamped items plus EXTRA_TEXT | Save **two**, not three |
| UT-04 | Parser | No structured messages, BIG_TEXT and TEXT | Save **one** BIG_TEXT candidate |
| UT-05 | Parser | Null/blank text, group summary, call category | No candidate |
| UT-06 | Parser | Unicode emoji and multiline | Preserved appropriately |
| UT-07 | Parser | Control characters/huge body | Sanitized/truncated safely |
| UT-08 | Dedupe | Same timestamped update twice | One saved row |
| UT-09 | Dedupe | Same body different reliable timestamps | Two saved rows |
| UT-10 | Dedupe | No timestamps same signature within 90 sec | One row |
| UT-11 | Dedupe | No timestamps same signature >90 sec apart | Two rows |
| UT-12 | Consent | Not consented or paused | No writes |
| UT-13 | Security | Encrypted blob scanned for sample plaintext text | Plaintext absent |
| UT-14 | Crypto | Encrypt/decrypt roundtrip multilingual content | Exact original recovered |
| UT-15 | Crypto | Tamper ciphertext or GCM tag | Controlled failure, never raw data |
| UT-16 | Retention | 31-day-old data with 30-day policy | Expired row deleted |
| UT-17 | Retention | More than 3,000 saved rows | Oldest removed |
| UT-18 | Settings | Retention changes 30 to 7 days | Cleanup applied |
| UT-19 | Delete | Delete one, clear all | Correct DB rows removed |
| UT-20 | Search | Case insensitive sender/body query | Matches only expected rows, offline |
| UI-01 | Compose | No-access state | Correct CTA and explanation |
| UI-02 | Compose | Active with no records | Accurate empty state |
| UI-03 | Compose | Message row -> detail -> delete | Navigation and state update work |
| UI-04 | Compose | Search -> clear | State/filter works |
| IT-01 | Android | Build proper Notification with MessagingStyle | Mapper extracts expected snapshot |
| IT-02 | Android | App DB + Android Keystore | Rows survive process restart, decrypt locally |
| IT-03 | Android | Access revoked | Status changes on resume; no new writes |

For pure parser tests, mirror `testdata/notification_cases.json`. Introduce `Clock`/time injection and an injectable permission/consent gate for deterministic tests. Use no real private content in fixtures.

## Manual phone test matrix
Run on at least one physical Android device (prefer a second different Android API/OEM). Tester uses their own account and a second consenting account.

| Manual ID | Steps | Evidence / expected |
|---|---|---|
| M-01 | Fresh install app, do **not** grant access | No capture, visible explanation; onboarding can be declined |
| M-02 | Read disclosure, check consent, open OS Settings, grant access | App recognizes access on return |
| M-03 | Turn on capture, enable Messenger previews in Android/Messenger, lock phone, send short text from account B | Timeline saves exact visible preview with local time |
| M-04 | In account B, unsend the text **after notification posted** | Saved preview remains; **no** automatic `Unsent` badge |
| M-05 | Swipe away notification without unsending | Saved preview remains; not misclassified as unsent |
| M-06 | Send two distinct messages in rapid succession | Both saved when notification extras expose both; no duplicate copies |
| M-07 | Send repeated identical text a few minutes apart | Both may save according to 90-sec heuristic |
| M-08 | Group chat sends message | Sender and conversation displayed correctly where available |
| M-09 | Send image only | Text/limited preview only if OS displays it; no image reconstruction |
| M-10 | Disable Messenger notification previews and send message | App doesn't invent hidden text |
| M-11 | Pause in app, send a new notification | New text not saved |
| M-12 | Revoke system notification access, send message | No new saved records; app shows permission disabled |
| M-13 | Re-grant access and resume, send text | Capture resumes for future notifications |
| M-14 | Search for sender and body words | Matches correct saved records locally |
| M-15 | Delete one and clear all | UI and DB reflect deletion after restart |
| M-16 | Change retention; check cleanup | Expected old rows removed |
| M-17 | Restart app/phone | Old entries remain readable; permission status recalculated |
| M-18 | Put phone in airplane mode; trigger offline local test notification if possible | No dependency on internet for processing/storage |
| M-19 | Open sensitive screen and inspect Android recent apps thumbnail | No unintended private preview leak when supported |
| M-20 | Turn on large font and TalkBack | Essential actions accessible/readable |

## Test fixture plan
The JSON file under `testdata/` contains intentionally synthetic `NotificationSnapshot`-shaped cases and expected parser outcomes. Codex should load/adapt this into test utilities or embed the cases in pure JUnit tests. The fixture is not a representation of every Messenger version.

## Build validation commands
```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
# With emulator/phone configured:
./gradlew :app:connectedDebugAndroidTest
```
On Windows PowerShell use `./gradlew.bat` or `.\gradlew.bat`. If a command cannot run because Android SDK or internet dependency resolution is missing, mark **BLOCKED/UNVERIFIED**, not PASS.

## Performance/security validation
- 3,000 rows should list/search without ANR (test on mid-range phone).
- Review dependency tree and final merged manifest to confirm no network permission.
- `rg -n 'INTERNET|READ_SMS|READ_CONTACTS|AccessibilityService|android.util.Log|http[s]?://' app/src/main` as a *review aid* (URLs may appear only in docs). Do not treat a string scan as a complete security audit.
- Never save or upload test users' private Messenger messages as test artifacts.

## Reporting format
In `docs/IMPLEMENTATION_NOTES.md`, list every automated command with outcome PASS/FAIL/NOT RUN plus concise reason. Attach a short manual runbook, not claims that real Messenger behavior was verified without a device.


<!-- END 07_TEST_PLAN.md -->


---

<!-- START 08_ACCEPTANCE.md -->

# 08 — Acceptance criteria / release gate

**Status vocabulary:** `PASS` = demonstrably verified; `FAIL` = implemented but failed; `UNVERIFIED` = unable to exercise in available environment; `NOT IMPLEMENTED` = missing. Codex must complete this checklist in `docs/IMPLEMENTATION_NOTES.md` with evidence/commands.

## Build & static checks
- [ ] A-01: Root contains valid Gradle wrapper, Android settings/build scripts, source, resource files, and reproducible build instructions.
- [ ] A-02: `:app:assembleDebug` completes successfully (or `UNVERIFIED` with missing SDK/dependency/tool evidence).
- [ ] A-03: Unit test task completes and tests cover all UT-01..UT-20.
- [ ] A-04: Lint task completes without blocking high-priority issues; any exceptions are explained.
- [ ] A-05: Stable, mutually compatible dependency versions listed in implementation notes; minSdk 26.
- [ ] A-06: No unimplemented P0 TODOs, fake placeholder capture, or permanent seeded demo content in release source.

## Permissions and trust
- [ ] A-07: First-launch prominent disclosure + active consent before permission flow, with Not Now available.
- [ ] A-08: Manual system Notification Access setting opens; returning UI rechecks actual OS grant.
- [ ] A-09: Service declared with appropriate OS binder permission and works only with access manually granted.
- [ ] A-10: Capture is OFF until consent and explicit enable; pause disables all new writes.
- [ ] A-11: A revocation turns status OFF, prevents new data, and does not erase prior saved entries.
- [ ] A-12: No `INTERNET`, unrelated dangerous permissions, secrets, analytics, cloud, account login, Accessibility Service, or third-party notification collection code.

## Core notifications
- [ ] A-13: Only exact `com.facebook.orca` notifications enter extraction.
- [ ] A-14: Notification with visible message body yields one stored entry; structured multi-message notification yields distinct items without fallback duplicates.
- [ ] A-15: Empty/summary/call/blocked preview does not produce fabricated message body.
- [ ] A-16: Duplicate repost and update handling meets documented timestamp/90-second rules.
- [ ] A-17: App makes no unsupported deleted/unsent status claim, including after `onNotificationRemoved`.
- [ ] A-18: Notification parsing failures cannot crash service in a loop or leak content to logs.

## Local data and security
- [ ] A-19: Sensitive sender/conversation/body are encrypted in BLOB before Room persistence; integrity tampering fails cleanly.
- [ ] A-20: Separate keyed-HMAC dedupe; no raw message body or unhashed notification key in persistent metadata.
- [ ] A-21: No sensitive payload text in debug logs/telemetry; backups configured off.
- [ ] A-22: Keystore key-loss or decryption errors produce a protected recovery state requiring explicit destructive confirmation.
- [ ] A-23: Delete single, clear all, default 30-day retention, alternate retention, and 3,000-record cap work.
- [ ] A-24: Data persists after normal app restarts without depending on network access.

## UI & usability
- [ ] A-25: Welcome/setup, timeline/search, preview detail, settings/privacy content all exist and are connected.
- [ ] A-26: Empty states distinguish permission off, capture paused, no messages, and empty search.
- [ ] A-27: Timeline shows local timestamp, sender fallback, and exact stored body; source labeled Messenger notification.
- [ ] A-28: Search matches locally on sender, conversation, and body text; list refreshes after new captures/deletion.
- [ ] A-29: Settings reflects **both** Android grant and in-app saving switch, with clear revoke explanation.
- [ ] A-30: Large fonts/TalkBack/focus targets and dark/light modes get at least basic checks.

## Real-device validation (cannot be honestly marked PASS without running it)
- [ ] A-31: Actual Messenger text notification captured on a user's test Android device.
- [ ] A-32: Preview remains visible after message is unsent in test account (only if received before unsend; limitations documented).
- [ ] A-33: Swiping away notification doesn't cause a false `unsent` indicator.
- [ ] A-34: Pausing and revoking access each prevent subsequent capture in real tests.
- [ ] A-35: OS/sender notification content hiding limitations are accurately represented on real device.

## Reporting required in final Codex response
Show `Implemented / Tested / Device verification pending / Known limitations`. If debug APK exists, give **actual** path from build output. If not built, explain exactly why and give correct build command. Do not claim 35/35 PASS based on source code inspection.


<!-- END 08_ACCEPTANCE.md -->


---

<!-- START 09_BUILD_AND_RELEASE.md -->

# 09 — One-pass implementation order, commands, and handoff

## Developer input and implementation assumptions
A new empty repository containing only this starter-document package. No application source exists yet. One Android module is sufficient. Codex can choose the precise compatible stable dependency versions it can verify from locally available SDK/Maven caches or official release metadata. The starter docs do not lock stale libraries to a date-specific version.

## Build sequence (do not stop between phases to request normal decisions)
### Phase 0 — Inspect and bootstrap
- Read `AGENTS.md`, all specs and fixtures; list files and inspect environment (`java -version`, Android SDK, Gradle/AGP availability).
- Initialize root Gradle Kotlin DSL Android project, version catalog, Gradle wrapper, `.gitignore`, Android app module, Manifest, Compose theme/resources, app entry points, and README commands.
- Choose stable dependency versions as a **compatible set**, verify Kotlin 2.x Compose compiler plugin setup, Java 17 toolchain, `compileSdk` and `targetSdk` availability. Document choices.

### Phase 1 — Pure capture domain
- Implement immutable `NotificationSnapshot`, `SnapshotMessage`, `MessageCandidate`, sanitized text and `ContentKind` models.
- Write pure `CandidateExtractor`, `CapturePolicy`, and timestamp-aware dedupe rules from the notification spec.
- Add unit tests driven by synthetic fixtures before Android listener integration.

### Phase 2 — Local persistence and crypto
- Implement Keystore AES-GCM and HMAC providers; test encryption roundtrip/error semantics.
- Add Room DB entity, DAO, schema export, repository and data migration baseline. Sensitive payload should always be encrypted before insertion.
- Add preferences for disclosure acknowledgment/version, capture enabled, retention. Gate writes on actual service access/consent and app setting; record only app-internal data.
- Implement cleanup and deletion, including safe failure when data can't decrypt.

### Phase 3 — Platform integration
- Implement Android notification mapper and NotificationListenerService correctly declared in Manifest.
- Filter **exact package** before inspecting notification fields. Extract available text using `EXTRA_MESSAGES` and fallbacks.
- Dispatch processing to IO, keep callbacks lightweight, guard malformed payloads, and prevent duplicates during updates.
- Implement NotificationAccessMonitor plus Settings intent, permission refresh on UI resume, and status flow.

### Phase 4 — Complete UI
- Implement onboarding + disclosure, setup status, timeline, search, detail, settings, retention, delete confirmations, About/privacy explanation, empty/error screens, light/dark Material theme.
- Wire ViewModels, repository Flows, and Compose navigation so UI reflects live DB changes and capture state accurately.
- Use explicit capture controls; no auto-consent and no auto-triggering permission screen.

### Phase 5 — Verify, fix, harden
- Run build/Gradle unit tests/lint. Resolve compile errors and test failures; record real command outputs.
- Add Android instrumented tests if emulator/device is available; if none, leave exact instructions/`UNVERIFIED` status.
- Inspect merged manifest, Android services, dependency tree, and source for dangerous permissions, secrets, unintended traffic, verbose sensitive logging.
- Confirm each item in `08_ACCEPTANCE.md`. Make documentation reflect actual implementation, not aspirations.

### Phase 6 — Handoff
- Update root README with exact prerequisites (`JDK 17`, Android Studio, SDK install, SDK platform), source layout, build/test/run instructions, and privacy limitations.
- Create `docs/IMPLEMENTATION_NOTES.md` with actual versions, architecture deviations, pass/fail/unverified matrix, known risks, future improvements, and real-device manual verification steps.
- Produce APK only if build succeeds. Never state that an APK exists without checking the actual path.

## Tool commands (typical)
```bash
# Linux/macOS environment
chmod +x ./gradlew
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug

# Windows PowerShell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:lintDebug

# Requires a connected emulator/device
./gradlew :app:connectedDebugAndroidTest
# Install built APK, if Android SDK adb is present
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Suggested tracked files / gitignore
Track Gradle wrapper, sources, tests, `app/schemas`, non-sensitive docs, drawables, build scripts. Ignore `.gradle/`, `.idea/` machine-local configs, `local.properties`, `.cxx/`, `build/`, `app/build/`, keystores, local secrets, `.DS_Store` and temporary test artifacts. Don't add a release signing key or Google service credentials.

## Real-world handoff test procedure
1. Install debug APK on own Android phone and open first run.
2. Read disclosure, opt in, go to system Notification Access settings, grant and return.
3. Enable saving inside PreviewVault and ensure Messenger notification preview is visible in Android settings.
4. With Messenger not foregrounded, have a second consenting test account send a text.
5. Confirm timeline and detail show the **visible notification text**, not a fetched chat item.
6. Have sender unsend it and confirm PreviewVault's saved text remains (if captured before unsend).
7. Pause capture, send another message and confirm no new entry. Revoke access to confirm status changes.
8. Search, delete, clear all and change retention. Record OS/device/Messenger version when logging bugs, not message contents.

## Future milestones (DO NOT implement in MVP)
Optional biometric app-open lock; selected-app allowlist; support for other messengers after policy review; encrypted local manual export/import; better duplicate processing; richer local filters. Release to Play only after independent policy review and production signing/reproducibility.


<!-- END 09_BUILD_AND_RELEASE.md -->


---

<!-- START 10_DECISIONS_AND_REFERENCES.md -->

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


<!-- END 10_DECISIONS_AND_REFERENCES.md -->


---

# SYNTHETIC TEST FIXTURES

```json
{
  "description": "Synthetic, privacy-safe NotificationSnapshot parser fixtures. Expected counts cover extraction before repository dedupe unless otherwise noted.",
  "snapshotSchema": "docs/02_ARCHITECTURE.md#NotificationSnapshot",
  "cases": [
    {
      "id": "messenger_simple_text",
      "snapshot": {
        "packageName": "com.facebook.orca",
        "notificationKey": "test|101",
        "postedAtEpochMs": 1795000000000,
        "notificationId": 101,
        "isGroupSummary": false,
        "title": "Alex",
        "conversationTitle": null,
        "text": "Are you free tomorrow?",
        "bigText": null,
        "textLines": [],
        "messages": [],
        "category": "msg"
      },
      "expectedCount": 1,
      "expectedBodies": ["Are you free tomorrow?"],
      "expectedKinds": ["TEXT"]
    },
    {
      "id": "reject_other_app",
      "snapshot": {
        "packageName": "com.whatsapp",
        "notificationKey": "test|102",
        "postedAtEpochMs": 1795000001000,
        "notificationId": 102,
        "isGroupSummary": false,
        "title": "Taylor",
        "conversationTitle": null,
        "text": "Not your supported source",
        "bigText": null,
        "textLines": [],
        "messages": [],
        "category": "msg"
      },
      "expectedCount": 0,
      "expectedBodies": [],
      "expectedKinds": []
    },
    {
      "id": "structured_two_messages_no_fallback_dup",
      "snapshot": {
        "packageName": "com.facebook.orca",
        "notificationKey": "test|103",
        "postedAtEpochMs": 1795000002000,
        "notificationId": 103,
        "isGroupSummary": false,
        "title": "Group Chat",
        "conversationTitle": "Planning Group",
        "text": "Two new messages",
        "bigText": "See you soon",
        "textLines": ["Morgan: Hi", "Alex: See you soon"],
        "messages": [
          {"sender": "Morgan", "text": "Hi", "timestampEpochMs": 1795000001000},
          {"sender": "Alex", "text": "See you soon", "timestampEpochMs": 1795000002000}
        ],
        "category": "msg"
      },
      "expectedCount": 2,
      "expectedBodies": ["Hi", "See you soon"],
      "expectedKinds": ["TEXT", "TEXT"]
    },
    {
      "id": "prefer_bigtext_over_text",
      "snapshot": {
        "packageName": "com.facebook.orca",
        "notificationKey": "test|104",
        "postedAtEpochMs": 1795000003000,
        "notificationId": 104,
        "isGroupSummary": false,
        "title": "Alex",
        "conversationTitle": null,
        "text": "This is only the short",
        "bigText": "This is the full longer preview text",
        "textLines": [],
        "messages": [],
        "category": "msg"
      },
      "expectedCount": 1,
      "expectedBodies": ["This is the full longer preview text"],
      "expectedKinds": ["TEXT"]
    },
    {
      "id": "reject_group_summary",
      "snapshot": {
        "packageName": "com.facebook.orca",
        "notificationKey": "test|105",
        "postedAtEpochMs": 1795000004000,
        "notificationId": 105,
        "isGroupSummary": true,
        "title": "Messenger",
        "conversationTitle": null,
        "text": "3 new messages",
        "bigText": null,
        "textLines": [],
        "messages": [],
        "category": "msg"
      },
      "expectedCount": 0,
      "expectedBodies": [],
      "expectedKinds": []
    },
    {
      "id": "reject_blank_text",
      "snapshot": {
        "packageName": "com.facebook.orca",
        "notificationKey": "test|106",
        "postedAtEpochMs": 1795000005000,
        "notificationId": 106,
        "isGroupSummary": false,
        "title": "Alex",
        "conversationTitle": null,
        "text": "  \n\t ",
        "bigText": null,
        "textLines": [],
        "messages": [],
        "category": "msg"
      },
      "expectedCount": 0,
      "expectedBodies": [],
      "expectedKinds": []
    },
    {
      "id": "unicode_and_newline",
      "snapshot": {
        "packageName": "com.facebook.orca",
        "notificationKey": "test|107",
        "postedAtEpochMs": 1795000006000,
        "notificationId": 107,
        "isGroupSummary": false,
        "title": "Sam",
        "conversationTitle": null,
        "text": "Hello 😊\nSalamat!",
        "bigText": null,
        "textLines": [],
        "messages": [],
        "category": "msg"
      },
      "expectedCount": 1,
      "expectedBodies": ["Hello 😊\nSalamat!"],
      "expectedKinds": ["TEXT"]
    },
    {
      "id": "limited_media_preview",
      "snapshot": {
        "packageName": "com.facebook.orca",
        "notificationKey": "test|108",
        "postedAtEpochMs": 1795000007000,
        "notificationId": 108,
        "isGroupSummary": false,
        "title": "Alex",
        "conversationTitle": null,
        "text": "sent a photo",
        "bigText": null,
        "textLines": [],
        "messages": [],
        "category": "msg"
      },
      "expectedCount": 1,
      "expectedBodies": ["sent a photo"],
      "expectedKinds": ["LIMITED_PREVIEW"]
    },
    {
      "id": "reject_nonmessage_call",
      "snapshot": {
        "packageName": "com.facebook.orca",
        "notificationKey": "test|109",
        "postedAtEpochMs": 1795000008000,
        "notificationId": 109,
        "isGroupSummary": false,
        "title": "Incoming call",
        "conversationTitle": null,
        "text": "Alex is calling",
        "bigText": null,
        "textLines": [],
        "messages": [],
        "category": "call"
      },
      "expectedCount": 0,
      "expectedBodies": [],
      "expectedKinds": []
    },
    {
      "id": "reject_generic_count",
      "snapshot": {
        "packageName": "com.facebook.orca",
        "notificationKey": "test|110",
        "postedAtEpochMs": 1795000009000,
        "notificationId": 110,
        "isGroupSummary": false,
        "title": "Messenger",
        "conversationTitle": null,
        "text": "4 new messages",
        "bigText": null,
        "textLines": [],
        "messages": [],
        "category": "msg"
      },
      "expectedCount": 0,
      "expectedBodies": [],
      "expectedKinds": []
    },
    {
      "id": "structured_without_sender",
      "snapshot": {
        "packageName": "com.facebook.orca",
        "notificationKey": "test|111",
        "postedAtEpochMs": 1795000010000,
        "notificationId": 111,
        "isGroupSummary": false,
        "title": null,
        "conversationTitle": null,
        "text": "Question?",
        "bigText": null,
        "textLines": [],
        "messages": [
          {"sender": null, "text": "Question?", "timestampEpochMs": 1795000010000}
        ],
        "category": "msg"
      },
      "expectedCount": 1,
      "expectedBodies": ["Question?"],
      "expectedKinds": ["TEXT"]
    },
    {
      "id": "redacted_no_body",
      "snapshot": {
        "packageName": "com.facebook.orca",
        "notificationKey": "test|112",
        "postedAtEpochMs": 1795000011000,
        "notificationId": 112,
        "isGroupSummary": false,
        "title": "Messenger",
        "conversationTitle": null,
        "text": null,
        "bigText": null,
        "textLines": [],
        "messages": [],
        "category": "msg"
      },
      "expectedCount": 0,
      "expectedBodies": [],
      "expectedKinds": []
    }
  ],
  "repositoryDedupeScenarios": [
    {
      "id": "timestamped_repeat_same",
      "input": [
        {"signatureParts": ["com.facebook.orca", "test|201", "Alex", "", "Hi", "1795000020000"], "hasReliableMessageTimestamp": true, "capturedAtEpochMs": 1795000021000},
        {"signatureParts": ["com.facebook.orca", "test|201", "Alex", "", "Hi", "1795000020000"], "hasReliableMessageTimestamp": true, "capturedAtEpochMs": 1795000022000}
      ],
      "expectedPersistedCount": 1
    },
    {
      "id": "timestamped_same_body_different_message_time",
      "input": [
        {"signatureParts": ["com.facebook.orca", "test|202", "Alex", "", "Hi", "1795000030000"], "hasReliableMessageTimestamp": true, "capturedAtEpochMs": 1795000031000},
        {"signatureParts": ["com.facebook.orca", "test|202", "Alex", "", "Hi", "1795000031000"], "hasReliableMessageTimestamp": true, "capturedAtEpochMs": 1795000032000}
      ],
      "expectedPersistedCount": 2
    },
    {
      "id": "untimestamped_same_body_within_ninety_seconds",
      "input": [
        {"signatureParts": ["com.facebook.orca", "test|203", "Alex", "", "Ping"], "hasReliableMessageTimestamp": false, "capturedAtEpochMs": 1795000040000},
        {"signatureParts": ["com.facebook.orca", "test|203", "Alex", "", "Ping"], "hasReliableMessageTimestamp": false, "capturedAtEpochMs": 1795000080000}
      ],
      "expectedPersistedCount": 1
    },
    {
      "id": "untimestamped_same_body_after_ninety_seconds",
      "input": [
        {"signatureParts": ["com.facebook.orca", "test|204", "Alex", "", "Ping"], "hasReliableMessageTimestamp": false, "capturedAtEpochMs": 1795000050000},
        {"signatureParts": ["com.facebook.orca", "test|204", "Alex", "", "Ping"], "hasReliableMessageTimestamp": false, "capturedAtEpochMs": 1795000150000}
      ],
      "expectedPersistedCount": 2
    }
  ]
}

```
