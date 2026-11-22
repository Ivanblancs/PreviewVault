package com.example.previewvault.core.crypto

import com.example.previewvault.data.local.PayloadJson
import com.example.previewvault.data.local.PreviewPayload
import com.example.previewvault.testutil.TestKeys
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class CryptoTest {
    private val cipher = TestKeys.cipher()

    private fun reason(block: () -> Unit): CryptoException.Reason {
        try {
            block()
        } catch (e: CryptoException) {
            return e.reason
        }
        fail("expected CryptoException")
        throw IllegalStateException()
    }

    @Test
    fun `UT-14 round trip preserves multilingual content exactly`() {
        val text = "Hello 😊 Salamat! こんにちは — مرحبا\nline2 \"quoted\" \\ back"
        val payload = PayloadJson.encode(PreviewPayload("Zoë 李", "Group ✨", text))
        val decoded = PayloadJson.decode(cipher.decrypt(cipher.encrypt(payload)))
        assertEquals("Zoë 李", decoded.sender)
        assertEquals("Group ✨", decoded.conversation)
        assertEquals(text, decoded.body)
    }

    @Test
    fun `blob layout is version, iv length, 12 byte iv, ciphertext with 16 byte tag`() {
        val plain = ByteArray(40) { it.toByte() }
        val blob = cipher.encrypt(plain)
        assertEquals(1, blob[0].toInt())
        assertEquals(12, blob[1].toInt())
        assertEquals(2 + 12 + plain.size + 16, blob.size)
    }

    @Test
    fun `every encryption uses a fresh iv`() {
        val plain = "same".toByteArray()
        val ivs = (1..200).map { cipher.encrypt(plain).copyOfRange(2, 14).toList() }.toSet()
        assertEquals(200, ivs.size)
        assertNotEquals(cipher.encrypt(plain).toList(), cipher.encrypt(plain).toList())
    }

    @Test
    fun `UT-13 encrypted blob does not contain the plaintext`() {
        val secret = "TOP-SECRET-PREVIEW-TEXT"
        val blob = cipher.encrypt(PayloadJson.encode(PreviewPayload("Alex", "Chat", secret)))
        assertFalse(String(blob, Charsets.ISO_8859_1).contains(secret))
        assertFalse(String(blob, Charsets.ISO_8859_1).contains("Alex"))
    }

    @Test
    fun `UT-15 tampered ciphertext fails with a controlled error`() {
        val blob = cipher.encrypt("hello world".toByteArray())
        val flipped = blob.copyOf().also { it[20] = (it[20].toInt() xor 0x01).toByte() }
        assertEquals(CryptoException.Reason.AUTH_FAILED, reason { cipher.decrypt(flipped) })
    }

    @Test
    fun `UT-15 tampered tag or iv fails`() {
        val blob = cipher.encrypt("hello world".toByteArray())
        val badTag = blob.copyOf().also { it[it.size - 1] = (it[it.size - 1].toInt() xor 0x80).toByte() }
        val badIv = blob.copyOf().also { it[5] = (it[5].toInt() xor 0x01).toByte() }
        assertEquals(CryptoException.Reason.AUTH_FAILED, reason { cipher.decrypt(badTag) })
        assertEquals(CryptoException.Reason.AUTH_FAILED, reason { cipher.decrypt(badIv) })
    }

    @Test
    fun `wrong key fails closed`() {
        val blob = cipher.encrypt("hello".toByteArray())
        assertEquals(CryptoException.Reason.AUTH_FAILED, reason { TestKeys.cipher(TestKeys.otherAes).decrypt(blob) })
    }

    @Test
    fun `truncated or unknown-version blobs are rejected without partial data`() {
        val blob = cipher.encrypt("hello".toByteArray())
        assertEquals(CryptoException.Reason.BAD_FORMAT, reason { cipher.decrypt(ByteArray(0)) })
        assertEquals(CryptoException.Reason.BAD_FORMAT, reason { cipher.decrypt(blob.copyOf(10)) })
        assertEquals(CryptoException.Reason.UNSUPPORTED_VERSION, reason { cipher.decrypt(blob.copyOf().also { it[0] = 9 }) })
        assertEquals(CryptoException.Reason.BAD_FORMAT, reason { cipher.decrypt(blob.copyOf().also { it[1] = 16 }) })
        // Chopping the tag off breaks authentication.
        assertEquals(CryptoException.Reason.AUTH_FAILED, reason { cipher.decrypt(blob.copyOf(blob.size - 3)) })
    }

    @Test
    fun `unavailable key surfaces as KEY_UNAVAILABLE, never a raw exception`() {
        val broken = AesGcmPayloadCipher { throw IllegalStateException("keystore says secret text") }
        val r = reason { broken.encrypt(ByteArray(3)) }
        assertEquals(CryptoException.Reason.KEY_UNAVAILABLE, r)
        assertFalse(CryptoException(r).message!!.contains("secret"))
    }

    @Test
    fun `hmac signatures are stable, keyed and unambiguous`() {
        val h = TestKeys.hasher()
        val a = h.sign(listOf("ab", "c"))
        assertEquals(a, h.sign(listOf("ab", "c")))
        assertNotEquals(a, h.sign(listOf("a", "bc")))
        assertNotEquals(a, HmacSignatureHasher { TestKeys.otherAes.let { javax.crypto.spec.SecretKeySpec(it.encoded, "HmacSHA256") } }.sign(listOf("ab", "c")))
        assertFalse(a.contains("ab"))
        assertTrue(a.length >= 43)
    }

    @Test
    fun `payload json round trips awkward characters`() {
        val body = "tab\tnl\ncr\rquote\"back\\slash \u0001 😊 end"
        val back = PayloadJson.decode(PayloadJson.encode(PreviewPayload(null, null, body)))
        assertNull(back.sender)
        assertNull(back.conversation)
        assertEquals(body, back.body)
    }

    @Test
    fun `payload json rejects malformed or foreign-version input`() {
        for (bad in listOf("", "{", "[]", "{\"body\":1,\"payloadVersion\":1}", "{\"body\":\"x\"}", "not json")) {
            assertEquals(CryptoException.Reason.BAD_FORMAT, reason { PayloadJson.decode(bad.toByteArray()) })
        }
        assertEquals(
            CryptoException.Reason.UNSUPPORTED_VERSION,
            reason { PayloadJson.decode("{\"body\":\"x\",\"payloadVersion\":7}".toByteArray()) },
        )
    }

    @Test
    fun `payload never contains a notification key field`() {
        val json = String(PayloadJson.encode(PreviewPayload("a", "b", "c")), Charsets.UTF_8)
        assertFalse(json.contains("notificationKey"))
        assertArrayEquals(json.toByteArray(), PayloadJson.encode(PreviewPayload("a", "b", "c")))
    }
}
