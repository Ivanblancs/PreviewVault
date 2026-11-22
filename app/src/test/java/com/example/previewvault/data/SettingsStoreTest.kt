package com.example.previewvault.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.example.previewvault.data.preferences.DataStoreSettingsStore
import com.example.previewvault.domain.model.RetentionPolicy
import com.example.previewvault.domain.model.UserSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * The real [DataStoreSettingsStore] logic is exercised against an in-memory [DataStore]. A real-file
 * store is used only for the cross-instance persistence check, with a single write: DataStore's file
 * rename cannot replace an existing file on Windows JVMs (it can on Android), so multi-write file
 * tests are not portable to Windows development machines.
 */
class SettingsStoreTest {

    private class MemoryDataStore : DataStore<Preferences> {
        private val state = MutableStateFlow(emptyPreferences())
        override val data: Flow<Preferences> = state
        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
            val updated = transform(state.value)
            state.value = updated
            return updated
        }
    }

    private fun open() = DataStoreSettingsStore(MemoryDataStore())

    private lateinit var dir: File

    @Before fun setUp() { dir = Files.createTempDirectory("pv-settings").toFile() }
    @After fun tearDown() { dir.deleteRecursively() }

    @Test
    fun `defaults are safe`() = runTest {
        val s = open().current()
        assertFalse(s.hasConsent)
        assertFalse(s.captureEnabled)
        assertEquals(RetentionPolicy.DAYS_30, s.retention)
        assertFalse(s.appLockEnabled)
        assertFalse(s.onboardingCompleted)
    }

    @Test
    fun `capture cannot be enabled before consent`() = runTest {
        val store = open()
        assertFalse(store.setCaptureEnabled(true))
        assertFalse(store.current().captureEnabled)
    }

    @Test
    fun `recording consent does not turn capture on`() = runTest {
        val store = open()
        store.recordConsent(1234L)
        val s = store.current()
        assertTrue(s.hasConsent)
        assertEquals(1234L, s.consentAtEpochMs)
        assertEquals(UserSettings.CURRENT_DISCLOSURE_VERSION, s.consentVersion)
        assertFalse(s.captureEnabled)
    }

    @Test
    fun `capture can be toggled once consent exists`() = runTest {
        val store = open()
        store.recordConsent(1L)
        assertTrue(store.setCaptureEnabled(true))
        assertTrue(store.current().captureEnabled)
        assertFalse(store.setCaptureEnabled(false))
        assertFalse(store.current().captureEnabled)
    }

    @Test
    fun `revoking consent pauses capture and clears consent`() = runTest {
        val store = open()
        store.recordConsent(1L)
        store.setCaptureEnabled(true)
        store.revokeConsent()
        val s = store.current()
        assertFalse(s.hasConsent)
        assertNull(s.consentAtEpochMs)
        assertFalse(s.captureEnabled)
    }

    @Test
    fun `not now completes onboarding without consent`() = runTest {
        val store = open()
        store.completeOnboarding()
        val s = store.current()
        assertTrue(s.onboardingCompleted)
        assertFalse(s.hasConsent)
    }

    @Test
    fun `retention and app lock round trip`() = runTest {
        val store = open()
        for (policy in RetentionPolicy.entries) {
            store.setRetention(policy)
            assertEquals(policy, store.current().retention)
        }
        store.setAppLockEnabled(true)
        assertTrue(store.current().appLockEnabled)
        store.setAppLockEnabled(false)
        assertFalse(store.current().appLockEnabled)
    }

    @Test
    fun `settings persist in a file across a fresh instance`() = runTest {
        val file = File(dir, "settings.preferences_pb")
        val firstScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        DataStoreSettingsStore(PreferenceDataStoreFactory.create(scope = firstScope, produceFile = { file }))
            .recordConsent(99L)
        // Only one DataStore may be active per file: shut the first one down, as a process restart would.
        firstScope.coroutineContext[Job]!!.cancelAndJoin()

        val secondScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val reopened = DataStoreSettingsStore(PreferenceDataStoreFactory.create(scope = secondScope, produceFile = { file }))
        val s = reopened.current()
        secondScope.coroutineContext[Job]!!.cancelAndJoin()
        assertEquals(99L, s.consentAtEpochMs)
        assertTrue(s.hasConsent)
        assertTrue(s.onboardingCompleted)
        assertFalse(s.captureEnabled)
    }
}
