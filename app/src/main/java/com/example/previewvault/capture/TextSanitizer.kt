package com.example.previewvault.capture

/** Pure text cleanup applied to every string taken from a notification before it is stored. */
object TextSanitizer {

    /**
     * Normalizes line breaks, removes control characters and bidi-override characters that could
     * make the UI misleading, trims, and bounds the length without splitting a surrogate pair.
     * Returns null when nothing meaningful remains. Emoji, other Unicode and newlines are preserved.
     */
    fun clean(raw: CharSequence?, maxChars: Int, keepNewlines: Boolean = true): String? {
        if (raw == null) return null
        val normalized = raw.toString()
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace(' ', '\n')
            .replace(' ', '\n')
        val out = StringBuilder(minOf(normalized.length, maxChars + 2))
        var i = 0
        var blankLineRun = 0
        while (i < normalized.length) {
            val cp = normalized.codePointAt(i)
            i += Character.charCount(cp)
            when {
                cp == '\n'.code -> {
                    if (keepNewlines) {
                        blankLineRun++
                        // Collapse long runs of blank lines to at most one empty line.
                        if (blankLineRun <= 2) out.append('\n')
                    } else {
                        out.append(' ')
                    }
                }
                cp == '\t'.code -> {
                    blankLineRun = 0
                    out.append(' ')
                }
                Character.isISOControl(cp) -> Unit // dropped
                isBidiOverride(cp) -> Unit // dropped
                else -> {
                    blankLineRun = 0
                    out.appendCodePoint(cp)
                }
            }
        }
        var result = out.toString().trim()
        if (result.length > maxChars) {
            var end = maxChars
            if (end > 0 && Character.isHighSurrogate(result[end - 1])) end--
            result = result.substring(0, end).trimEnd()
        }
        return result.ifEmpty { null }
    }

    private fun isBidiOverride(cp: Int): Boolean =
        cp in 0x202A..0x202E || cp in 0x2066..0x2069
}
