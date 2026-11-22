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
