package com.example.previewvault

import android.app.Notification
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.previewvault.capture.AndroidNotificationMapper
import com.example.previewvault.capture.CandidateExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** IT-01: builds real platform Notification objects and checks the mapper -> extractor chain. */
@RunWith(AndroidJUnit4::class)
class NotificationMapperInstrumentedTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun map(notification: Notification, pkg: String = "com.facebook.orca") =
        AndroidNotificationMapper.mapNotification(pkg, "$pkg|7", 1_795_000_000_000L, 7, notification)

    private fun builder() = NotificationCompat.Builder(context, "test").setSmallIcon(android.R.drawable.sym_def_app_icon)

    @Test
    fun messagingStyleProducesOneCandidatePerMessage() {
        val other = Person.Builder().setName("Morgan").setKey("morgan").build()
        val me = Person.Builder().setName("Me").setKey("me").build()
        val style = NotificationCompat.MessagingStyle(me)
            .setConversationTitle("Planning Group")
            .addMessage("Hi", 1_795_000_001_000L, other)
            .addMessage("my reply", 1_795_000_002_000L, me)
            .addMessage("See you soon", 1_795_000_003_000L, other)
        val n = builder().setStyle(style).setContentText("Two new messages").build()

        val snapshot = map(n)
        assertEquals("com.facebook.orca", snapshot.packageName)
        assertEquals("Planning Group", snapshot.conversationTitle)

        val bodies = CandidateExtractor().extract(snapshot, 1L).map { it.previewText }
        assertTrue(bodies.contains("Hi"))
        assertTrue(bodies.contains("See you soon"))
        // The owner's own message is skipped when the notification identifies the owner positively (API 28+).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) assertFalse(bodies.contains("my reply"))
        // Aggregate text must not be added on top of structured messages.
        assertFalse(bodies.contains("Two new messages"))
    }

    @Test
    fun plainBigTextNotificationMapsToSingleBody() {
        val n = builder().setContentTitle("Alex").setContentText("short")
            .setStyle(NotificationCompat.BigTextStyle().bigText("the full longer text")).build()
        val candidates = CandidateExtractor().extract(map(n), 1L)
        assertEquals(listOf("the full longer text"), candidates.map { it.previewText })
        assertEquals("Alex", candidates.single().sender)
    }

    @Test
    fun groupSummaryAndOtherPackagesAreRejected() {
        val summary = builder().setContentText("3 new messages").setGroupSummary(true).setGroup("g").build()
        assertTrue(CandidateExtractor().extract(map(summary), 1L).isEmpty())

        val other = builder().setContentText("hello").build()
        assertTrue(CandidateExtractor().extract(map(other, "com.whatsapp"), 1L).isEmpty())
    }

    @Test
    fun missingTextProducesNoCandidate() {
        val n = builder().setContentTitle("Messenger").build()
        assertTrue(CandidateExtractor().extract(map(n), 1L).isEmpty())
    }
}
