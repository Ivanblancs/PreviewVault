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
