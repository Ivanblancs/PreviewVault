package com.example.previewvault.data.local

import com.example.previewvault.core.crypto.CryptoException

/** Decrypted content of `encrypted_payload` (docs/04). The notification key is intentionally absent. */
data class PreviewPayload(
    val sender: String?,
    val conversation: String?,
    val body: String,
    val payloadVersion: Int = CURRENT_VERSION,
) {
    companion object {
        const val CURRENT_VERSION = 1
    }
}

/**
 * Minimal flat-object JSON codec (strings, null, integers). Hand-rolled so it runs identically on the
 * JVM and Android (org.json is stubbed in unit tests) and never builds extra copies of the text in logs.
 * Malformed input raises [CryptoException] with BAD_FORMAT and no content.
 */
object PayloadJson {

    fun encode(payload: PreviewPayload): ByteArray {
        val sb = StringBuilder(payload.body.length + 96)
        sb.append('{')
        sb.append("\"sender\":"); appendString(sb, payload.sender); sb.append(',')
        sb.append("\"conversation\":"); appendString(sb, payload.conversation); sb.append(',')
        sb.append("\"body\":"); appendString(sb, payload.body); sb.append(',')
        sb.append("\"payloadVersion\":").append(payload.payloadVersion)
        sb.append('}')
        return sb.toString().toByteArray(Charsets.UTF_8)
    }

    fun decode(bytes: ByteArray): PreviewPayload {
        try {
            val parser = Parser(String(bytes, Charsets.UTF_8))
            val map = parser.parseObject()
            val body = map["body"] as? String ?: throw bad()
            val version = (map["payloadVersion"] as? Long)?.toInt() ?: throw bad()
            if (version != PreviewPayload.CURRENT_VERSION) {
                throw CryptoException(CryptoException.Reason.UNSUPPORTED_VERSION)
            }
            return PreviewPayload(
                sender = map["sender"] as? String,
                conversation = map["conversation"] as? String,
                body = body,
                payloadVersion = version,
            )
        } catch (e: CryptoException) {
            throw e
        } catch (e: RuntimeException) {
            throw bad()
        }
    }

    private fun bad() = CryptoException(CryptoException.Reason.BAD_FORMAT)

    private fun appendString(sb: StringBuilder, value: String?) {
        if (value == null) {
            sb.append("null")
            return
        }
        sb.append('"')
        for (ch in value) {
            when {
                ch == '"' -> sb.append("\\\"")
                ch == '\\' -> sb.append("\\\\")
                ch == '\n' -> sb.append("\\n")
                ch == '\r' -> sb.append("\\r")
                ch == '\t' -> sb.append("\\t")
                ch < ' ' -> sb.append("\\u").append(String.format("%04x", ch.code))
                else -> sb.append(ch) // includes surrogate pairs, emitted unchanged
            }
        }
        sb.append('"')
    }

    private class Parser(private val s: String) {
        private var i = 0

        fun parseObject(): Map<String, Any?> {
            skipWs(); expect('{')
            val out = HashMap<String, Any?>()
            skipWs()
            if (peek() == '}') { i++; return out }
            while (true) {
                skipWs()
                val key = parseString()
                skipWs(); expect(':'); skipWs()
                out[key] = parseValue()
                skipWs()
                when (next()) {
                    ',' -> continue
                    '}' -> break
                    else -> throw bad()
                }
            }
            skipWs()
            if (i != s.length) throw bad()
            return out
        }

        private fun parseValue(): Any? {
            return when (peek()) {
                '"' -> parseString()
                'n' -> { literal("null"); null }
                '-', in '0'..'9' -> parseInteger()
                else -> throw bad()
            }
        }

        private fun parseInteger(): Long {
            val start = i
            if (peek() == '-') i++
            while (i < s.length && s[i] in '0'..'9') i++
            return s.substring(start, i).toLong()
        }

        private fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (true) {
                if (i >= s.length) throw bad()
                val c = s[i++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (i >= s.length) throw bad()
                        when (s[i++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'u' -> {
                                if (i + 4 > s.length) throw bad()
                                sb.append(s.substring(i, i + 4).toInt(16).toChar())
                                i += 4
                            }
                            else -> throw bad()
                        }
                    }
                    else -> sb.append(c)
                }
            }
        }

        private fun literal(word: String) {
            if (!s.startsWith(word, i)) throw bad()
            i += word.length
        }

        private fun skipWs() { while (i < s.length && s[i].isWhitespace()) i++ }
        private fun peek(): Char = if (i < s.length) s[i] else throw bad()
        private fun next(): Char = if (i < s.length) s[i++] else throw bad()
        private fun expect(c: Char) { if (next() != c) throw bad() }
    }
}
