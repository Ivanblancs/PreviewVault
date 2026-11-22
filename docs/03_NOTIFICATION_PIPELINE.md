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
