package com.example.previewvault.capture

import com.example.previewvault.domain.model.ContentKind
import com.example.previewvault.domain.model.SnapshotMessage
import com.example.previewvault.testutil.Fixtures
import com.example.previewvault.testutil.snapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CandidateExtractorTest {
    private val extractor = CandidateExtractor()
    private val now = 1_795_000_100_000L

    @Test
    fun `every fixture case yields the expected bodies and kinds`() {
        val cases = Fixtures.parserCases()
        assertTrue("fixture should contain cases", cases.isNotEmpty())
        for (case in cases) {
            val result = extractor.extract(case.snapshot, now)
            assertEquals("count for ${case.id}", case.bodies.size, result.size)
            assertEquals("bodies for ${case.id}", case.bodies, result.map { it.previewText })
            assertEquals("kinds for ${case.id}", case.kinds, result.map { it.contentKind.name })
        }
    }

    @Test
    fun `UT-01 messenger package with useful body emits a candidate`() {
        val result = extractor.extract(snapshot(text = "Are you free tomorrow?"), now)
        assertEquals(1, result.size)
        assertEquals("Alex", result[0].sender)
        assertEquals(now, result[0].capturedAtEpochMs)
    }

    @Test
    fun `UT-02 other packages produce nothing`() {
        assertTrue(extractor.extract(snapshot(pkg = "com.whatsapp", text = "Same text"), now).isEmpty())
        assertTrue(extractor.extract(snapshot(pkg = "com.facebook.orca.lite", text = "Lookalike"), now).isEmpty())
    }

    @Test
    fun `UT-03 structured messages are saved individually and not duplicated by aggregate text`() {
        val s = snapshot(
            text = "Two new messages",
            bigText = "See you soon",
            textLines = listOf("Morgan: Hi", "Alex: See you soon"),
            conversationTitle = "Planning Group",
            messages = listOf(
                SnapshotMessage("Morgan", "Hi", 1_795_000_001_000),
                SnapshotMessage("Alex", "See you soon", 1_795_000_002_000),
            ),
        )
        val result = extractor.extract(s, now)
        assertEquals(listOf("Hi", "See you soon"), result.map { it.previewText })
        assertEquals(listOf("Morgan", "Alex"), result.map { it.sender })
        assertTrue(result.all { it.conversation == "Planning Group" })
        assertEquals(listOf(1_795_000_001_000L, 1_795_000_002_000L), result.map { it.messageTimestampEpochMs })
    }

    @Test
    fun `UT-04 without structured messages bigText wins over text and exactly one is saved`() {
        val result = extractor.extract(snapshot(text = "short", bigText = "the full longer text"), now)
        assertEquals(listOf("the full longer text"), result.map { it.previewText })
    }

    @Test
    fun `fallback uses the newest text line when text is a count summary`() {
        val s = snapshot(text = "3 new messages", textLines = listOf("old one", "", "newest one"))
        assertEquals(listOf("newest one"), extractor.extract(s, now).map { it.previewText })
    }

    @Test
    fun `fallback candidates carry no message timestamp`() {
        assertNull(extractor.extract(snapshot(text = "Ping"), now).single().messageTimestampEpochMs)
    }

    @Test
    fun `UT-05 null blank summary and call notifications produce nothing`() {
        assertTrue(extractor.extract(snapshot(text = null), now).isEmpty())
        assertTrue(extractor.extract(snapshot(text = "   \n\t "), now).isEmpty())
        assertTrue(extractor.extract(snapshot(text = "3 new messages", group = true), now).isEmpty())
        assertTrue(extractor.extract(snapshot(text = "Alex is calling", category = "call"), now).isEmpty())
        assertTrue(extractor.extract(snapshot(text = "4 new messages"), now).isEmpty())
        assertTrue(extractor.extract(snapshot(text = "2 messages from 2 chats"), now).isEmpty())
    }

    @Test
    fun `ordinary text that merely contains digits is not mistaken for a summary`() {
        assertEquals(1, extractor.extract(snapshot(text = "5 messages"), now).size)
        assertEquals(1, extractor.extract(snapshot(text = "I have 4 new messages from you"), now).size)
    }

    @Test
    fun `UT-06 emoji and newlines are preserved`() {
        val result = extractor.extract(snapshot(text = "Hello 😊\nSalamat! こんにちは"), now)
        assertEquals("Hello 😊\nSalamat! こんにちは", result.single().previewText)
    }

    @Test
    fun `UT-07 control characters are stripped and huge bodies are truncated safely`() {
        val dirty = "a\u0000b\u0007c‮d⁦e\u007Ff"
        assertEquals("abcdef", extractor.extract(snapshot(text = dirty), now).single().previewText)

        val huge = "x".repeat(50_000)
        val body = extractor.extract(snapshot(text = huge), now).single().previewText
        assertEquals(CapturePolicy.MAX_BODY_CHARS, body.length)

        // A surrogate pair straddling the limit must never be split.
        val emoji = "a".repeat(CapturePolicy.MAX_BODY_CHARS - 1) + "😊😊"
        val cut = extractor.extract(snapshot(text = emoji), now).single().previewText
        assertTrue(cut.length <= CapturePolicy.MAX_BODY_CHARS)
        assertTrue(!Character.isHighSurrogate(cut.last()))
    }

    @Test
    fun `long names are bounded`() {
        val result = extractor.extract(snapshot(title = "N".repeat(1_000)), now).single()
        assertEquals(CapturePolicy.MAX_NAME_CHARS, result.sender!!.length)
    }

    @Test
    fun `too many structured messages are capped to the newest ones`() {
        val many = (1..100).map { SnapshotMessage("S", "m$it", 1_000L + it) }
        val result = extractor.extract(snapshot(messages = many), now)
        assertEquals(CapturePolicy.MAX_MESSAGES_PER_NOTIFICATION, result.size)
        assertEquals("m100", result.last().previewText)
    }

    @Test
    fun `messages from the device owner are skipped and unknown direction is kept`() {
        val s = snapshot(
            messages = listOf(
                SnapshotMessage("Me", "mine", 1_000L, isFromSelf = true),
                SnapshotMessage(null, "unknown direction", 2_000L),
            ),
        )
        assertEquals(listOf("unknown direction"), extractor.extract(s, now).map { it.previewText })
    }

    @Test
    fun `structured messages that are all blank do not fall back to aggregate text`() {
        val s = snapshot(text = "secret fallback", messages = listOf(SnapshotMessage("A", "  ", 1L)))
        assertTrue(extractor.extract(s, now).isEmpty())
    }

    @Test
    fun `missing message timestamps and non-positive timestamps are treated as unreliable`() {
        val s = snapshot(messages = listOf(SnapshotMessage("A", "x", 0L), SnapshotMessage("A", "y", null)))
        assertTrue(extractor.extract(s, now).all { it.messageTimestampEpochMs == null })
    }

    @Test
    fun `single chat sender falls back to the title but groups never invent one`() {
        val oneToOne = snapshot(title = "Alex", messages = listOf(SnapshotMessage(null, "hi", 5L)))
        assertEquals("Alex", extractor.extract(oneToOne, now).single().sender)

        val group = snapshot(title = "Team", conversationTitle = "Team", messages = listOf(SnapshotMessage(null, "hi", 5L)))
        assertNull(extractor.extract(group, now).single().sender)
    }

    @Test
    fun `ongoing notifications are rejected`() {
        assertTrue(extractor.extract(snapshot(text = "Chat heads active").copy(isOngoing = true), now).isEmpty())
    }

    @Test
    fun `limited attachment previews are classified and ordinary text is not`() {
        assertEquals(ContentKind.LIMITED_PREVIEW, CapturePolicy.classify("sent a photo"))
        assertEquals(ContentKind.LIMITED_PREVIEW, CapturePolicy.classify("Alex Smith sent 3 photos."))
        assertEquals(ContentKind.LIMITED_PREVIEW, CapturePolicy.classify("Sent an attachment"))
        assertEquals(ContentKind.TEXT, CapturePolicy.classify("I sent a photo of the report to the whole team yesterday evening after work"))
        assertEquals(ContentKind.TEXT, CapturePolicy.classify("See you at 5"))
    }
}
