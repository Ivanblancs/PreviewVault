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
