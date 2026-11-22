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
