package com.example.previewvault.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Persisted row. Only non-sensitive metadata is plaintext (package, timestamps, kind, opaque HMAC).
 * Sender, conversation and body live together inside [encryptedPayload]; the database file as a whole
 * is therefore NOT fully encrypted, and the app never claims it is.
 */
@Entity(
    tableName = "captured_messages",
    indices = [
        Index(value = ["dedupe_signature"]),
        Index(value = ["captured_at_ms"]),
    ],
)
data class CapturedMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "source_package") val sourcePackage: String,
    @ColumnInfo(name = "captured_at_ms") val capturedAtMs: Long,
    @ColumnInfo(name = "message_at_ms") val messageAtMs: Long?,
    @ColumnInfo(name = "content_kind") val contentKind: String,
    @ColumnInfo(name = "dedupe_signature") val dedupeSignature: String,
    @ColumnInfo(name = "signature_has_message_time") val signatureHasMessageTime: Boolean,
    @ColumnInfo(name = "encrypted_payload", typeAffinity = ColumnInfo.BLOB) val encryptedPayload: ByteArray,
    @ColumnInfo(name = "schema_version", defaultValue = "1") val schemaVersion: Int = 1,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CapturedMessageEntity) return false
        return id == other.id &&
            sourcePackage == other.sourcePackage &&
            capturedAtMs == other.capturedAtMs &&
            messageAtMs == other.messageAtMs &&
            contentKind == other.contentKind &&
            dedupeSignature == other.dedupeSignature &&
            signatureHasMessageTime == other.signatureHasMessageTime &&
            encryptedPayload.contentEquals(other.encryptedPayload) &&
            schemaVersion == other.schemaVersion
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + sourcePackage.hashCode()
        result = 31 * result + capturedAtMs.hashCode()
        result = 31 * result + (messageAtMs?.hashCode() ?: 0)
        result = 31 * result + contentKind.hashCode()
        result = 31 * result + dedupeSignature.hashCode()
        result = 31 * result + signatureHasMessageTime.hashCode()
        result = 31 * result + encryptedPayload.contentHashCode()
        result = 31 * result + schemaVersion
        return result
    }
}
