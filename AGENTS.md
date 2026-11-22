# Codex implementation contract — PreviewVault

You are the lead Android engineer, security reviewer, UX implementer, and QA engineer for this repository. Your task is to implement the complete Android MVP from the accompanying specifications in **one sustained implementation pass**. Do not stop after scaffolding or a UI mockup.

## Instruction precedence
1. Respect system/developer policies and Android platform restrictions.
2. This `AGENTS.md` and `CODEX_PROMPT.md` direct the implementation.
3. The detailed specifications in `docs/` determine behavior; if specifications conflict, prefer the stricter privacy/safety constraint and document the decision in `docs/IMPLEMENTATION_NOTES.md`.
4. Do not silently expand scope to cloud sync, remote data collection, or iOS.

## Read before writing code
Read, in order: `README.md`; `docs/01_PRODUCT_REQUIREMENTS.md`; `docs/02_ARCHITECTURE.md`; `docs/03_NOTIFICATION_PIPELINE.md`; `docs/04_DATA_AND_ENCRYPTION.md`; `docs/05_UI_UX.md`; `docs/06_PRIVACY_AND_POLICY.md`; `docs/07_TEST_PLAN.md`; `docs/08_ACCEPTANCE.md`; `docs/09_BUILD_AND_RELEASE.md`; `docs/10_DECISIONS_AND_REFERENCES.md`; `testdata/notification_cases.json`.

## Non-negotiable rules
- App: **PreviewVault** (working name); application ID `com.example.previewvault` for MVP (make changing it straightforward).
- Platform: native Android; Kotlin; Jetpack Compose; Material 3; Room; coroutines/Flow; Android Keystore AES-GCM; Preference DataStore. Minimum SDK 26. Use compatible **stable** Gradle/AGP/Kotlin/Compose BOM/AndroidX versions, not random unverified versions or prerelease dependencies.
- Offline only: **do not request `INTERNET`**; no analytics, telemetry, ad SDKs, crash upload, cloud, backend, account login, Facebook credentials, accessibility services, SMS, contacts, media permissions, or notification scraping using UI automation.
- User voluntarily enables Android's **Notification Access** in system settings. Never bypass it. Capture only from the Messenger Android package `com.facebook.orca` by default, and only when user-facing capture switch is enabled and consent recorded.
- Save only text actually exposed in received notifications. Never state or imply that the app can always recover an unsent message, detect an unsend, or retrieve conversation history from Messenger servers.
- No automatic `Deleted`/`Unsent` claims. Label records **Saved preview** / **Captured notification**. Notification removal or silence is not proof of unsending.
- Disclose notification access and sensitive data handling before opening settings, then display the ongoing access/capture state in-app. User can pause capture, delete one entry, clear all, and change retention.
- Encrypt sender, conversation label, and preview body at rest using Android Keystore AES-256-GCM. Avoid sensitive plaintext in Room, logs, error messages, clipboard, backups, or crash reports. See crypto spec for precise formats/limitations.
- All code must compile, have tests of the pure capture pipeline, and include truthful run/test instructions. If no Android SDK/device exists, make the best possible static checks, report the unverified items, and do not assert a successful build.

## Execution methodology
1. Inspect project environment and available tools; initialize Android Gradle project in this repo without deleting these docs.
2. Implement services, domain parsing/filtering/deduplication, crypto, Room, preferences, repository, UI/navigation, lifecycle/permission state, cleanup, and error handling.
3. Implement offline unit tests plus Android/instrumentation tests where feasible; include simulated notifications fixture path for parser tests.
4. Run Gradle assemble + unit tests + lint if environment allows. Fix failures rather than only noting them. Do not use placeholder TODOs for core MVP functionality.
5. Update `README.md` with actual generated code paths/commands and create `docs/IMPLEMENTATION_NOTES.md` listing choices, dependencies, constraints, verification, and known limitations.
6. Report: exact files created; implemented checklist against acceptance criteria; commands and results; any remaining manual-device checks; APK path only if it was actually built.

## Definition of done
The acceptance checklist in `docs/08_ACCEPTANCE.md` is the shipping gate. If a gate cannot be verified in your environment, mark it **UNVERIFIED** with why and the exact manual verification step; never mark it passed by assumption.
