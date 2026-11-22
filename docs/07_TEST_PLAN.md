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
