package com.example.previewvault.core.crypto

/**
 * Controlled crypto failure. Carries only a [Reason]; it never includes plaintext, ciphertext,
 * keys or underlying exception messages, so it is safe to surface or log by code.
 */
class CryptoException(val reason: Reason) : Exception(reason.name) {
    enum class Reason {
        /** The blob is truncated or malformed. */
        BAD_FORMAT,

        /** The blob was written by a format version this build does not know. */
        UNSUPPORTED_VERSION,

        /** The authentication tag did not verify: tampered, corrupt, or wrong key. */
        AUTH_FAILED,

        /** The Keystore key could not be obtained. */
        KEY_UNAVAILABLE,

        /** Encryption itself failed. */
        ENCRYPT_FAILED,
    }
}
