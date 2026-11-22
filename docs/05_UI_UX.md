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
