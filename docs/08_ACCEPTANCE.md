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
