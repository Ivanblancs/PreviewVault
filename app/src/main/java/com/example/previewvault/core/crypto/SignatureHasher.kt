package com.example.previewvault.core.crypto

import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.SecretKey

/** Produces opaque keyed signatures used only to detect duplicate notification updates. */
interface SignatureHasher {
    fun sign(parts: List<String>): String
}

/**
 * HMAC-SHA256 over length-prefixed parts (so ["ab","c"] and ["a","bc"] differ), Base64URL encoded.
 * A keyed MAC is used instead of a plain hash so short known messages cannot be confirmed by
 * dictionary attack against the stored column.
 */
class HmacSignatureHasher(private val keySource: () -> SecretKey) : SignatureHasher {
    override fun sign(parts: List<String>): String {
        val key = try {
            keySource()
        } catch (e: Exception) {
            throw CryptoException(CryptoException.Reason.KEY_UNAVAILABLE)
        }
        val mac = Mac.getInstance(ALGORITHM)
        mac.init(key)
        for (part in parts) {
            val bytes = part.toByteArray(StandardCharsets.UTF_8)
            mac.update(ByteBuffer.allocate(4).putInt(bytes.size).array())
            mac.update(bytes)
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal())
    }

    companion object {
        const val ALGORITHM = "HmacSHA256"
    }
}
