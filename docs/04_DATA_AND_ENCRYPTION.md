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
